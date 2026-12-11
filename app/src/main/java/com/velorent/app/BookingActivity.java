package com.velorent.app;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingActivity extends AppCompatActivity {

    private boolean isDailyMode = true;
    private int selectedHours = 4;
    private double pricePerDay, pricePerHour;
    private String vehicleId, vehicleName;

    private final Calendar pickupCal = Calendar.getInstance();
    private final Calendar dropoffCal = Calendar.getInstance();
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());

    private TextView tvPickupDate, tvDropoffDate, tvPriceBase, tvPriceBaseLabel, tvPriceTax, tvPriceTotal;
    private TextView tvBookingVehicleName, tvBookingVehicleCategory, tvBookingBaseRate, tvBookingRateLabel, tvHoursCount;
    private LinearLayout dropoffDateContainer, layoutHoursRow;
    private Button btnBookDaily, btnBookHourly, btnConfirmPay;
    private RadioGroup rgPaymentMethod;
    private LinearLayout upiForm, cardForm;
    private EditText etUpiId, etCardNumber, etExpiry, etCvv, etCardHolder;
    private ProgressBar bookingProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);

        Intent in = getIntent();
        vehicleId = in.getStringExtra("vehicleId");
        vehicleName = in.getStringExtra("vehicleName");
        String cat = in.getStringExtra("category");
        String city = in.getStringExtra("city");
        pricePerDay = in.getDoubleExtra("pricePerDay", 0);
        pricePerHour = in.getDoubleExtra("pricePerHour", 0);
        if (pricePerHour <= 0) pricePerHour = Math.round(pricePerDay / 6.0);
        isDailyMode = !"hourly".equals(in.getStringExtra("durationType"));

        tvBookingVehicleName = findViewById(R.id.tvBookingVehicleName);
        tvBookingVehicleCategory = findViewById(R.id.tvBookingVehicleCategory);
        tvBookingBaseRate = findViewById(R.id.tvBookingBaseRate);
        tvBookingRateLabel = findViewById(R.id.tvBookingRateLabel);
        tvPickupDate = findViewById(R.id.tvPickupDate);
        tvDropoffDate = findViewById(R.id.tvDropoffDate);
        dropoffDateContainer = findViewById(R.id.dropoffDateContainer);
        layoutHoursRow = findViewById(R.id.layoutHoursRow);
        tvHoursCount = findViewById(R.id.tvHoursCount);
        tvPriceBaseLabel = findViewById(R.id.tvPriceBaseLabel);
        tvPriceBase = findViewById(R.id.tvPriceBase);
        tvPriceTax = findViewById(R.id.tvPriceTax);
        tvPriceTotal = findViewById(R.id.tvPriceTotal);
        btnBookDaily = findViewById(R.id.btnBookDaily);
        btnBookHourly = findViewById(R.id.btnBookHourly);
        btnConfirmPay = findViewById(R.id.btnConfirmPay);
        rgPaymentMethod = findViewById(R.id.rgPaymentMethod);
        upiForm = findViewById(R.id.upiForm);
        cardForm = findViewById(R.id.cardForm);
        etUpiId = findViewById(R.id.etUpiId);
        etCardNumber = findViewById(R.id.etCardNumber);
        etExpiry = findViewById(R.id.etExpiry);
        etCvv = findViewById(R.id.etCvv);
        etCardHolder = findViewById(R.id.etCardHolder);
        bookingProgress = findViewById(R.id.bookingProgress);

        tvBookingVehicleName.setText(vehicleName);
        tvBookingVehicleCategory.setText((cat != null ? cat : "Car") + " • " + (city != null ? city : ""));

        // Normalize calendar hours so day diffs are exact
        zeroTime(pickupCal);
        zeroTime(dropoffCal);
        dropoffCal.add(Calendar.DAY_OF_MONTH, 1);
        tvPickupDate.setText(sdf.format(pickupCal.getTime()));
        tvDropoffDate.setText(sdf.format(dropoffCal.getTime()));

        btnBookDaily.setOnClickListener(v -> {
            isDailyMode = true;
            refreshDurationUI();
            calculatePrice();
        });
        btnBookHourly.setOnClickListener(v -> {
            isDailyMode = false;
            refreshDurationUI();
            calculatePrice();
        });

        findViewById(R.id.btnMinusHour).setOnClickListener(v -> {
            if (selectedHours > 1) {
                selectedHours--;
                tvHoursCount.setText(selectedHours + (selectedHours == 1 ? " hr" : " hrs"));
                calculatePrice();
            }
        });
        findViewById(R.id.btnPlusHour).setOnClickListener(v -> {
            if (selectedHours < 24) {
                selectedHours++;
                tvHoursCount.setText(selectedHours + " hrs");
                calculatePrice();
            }
        });

        tvPickupDate.setOnClickListener(v -> showDatePicker(true));
        tvDropoffDate.setOnClickListener(v -> showDatePicker(false));

        rgPaymentMethod.setOnCheckedChangeListener((group, checkedId) -> {
            upiForm.setVisibility(checkedId == R.id.rbUPI ? View.VISIBLE : View.GONE);
            cardForm.setVisibility(checkedId == R.id.rbCard ? View.VISIBLE : View.GONE);
        });

        findViewById(R.id.btnBookingBack).setOnClickListener(v -> finish());
        btnConfirmPay.setOnClickListener(v -> validateAndBook());

        refreshDurationUI();
        calculatePrice();
    }

    private void zeroTime(Calendar cal) {
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
    }

    private void showDatePicker(boolean isPickup) {
        Calendar cal = isPickup ? pickupCal : dropoffCal;
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, y, m, d) -> {
                    cal.set(y, m, d);
                    zeroTime(cal);
                    if (isPickup) {
                        tvPickupDate.setText(sdf.format(pickupCal.getTime()));
                        if (dropoffCal.getTimeInMillis() <= pickupCal.getTimeInMillis()) {
                            dropoffCal.setTimeInMillis(pickupCal.getTimeInMillis());
                            dropoffCal.add(Calendar.DAY_OF_MONTH, 1);
                            tvDropoffDate.setText(sdf.format(dropoffCal.getTime()));
                        }
                    } else {
                        tvDropoffDate.setText(sdf.format(dropoffCal.getTime()));
                    }
                    calculatePrice();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        long minDate = isPickup
                ? System.currentTimeMillis() - 1000L
                : pickupCal.getTimeInMillis() + (24L * 60L * 60L * 1000L);
        dialog.getDatePicker().setMinDate(minDate);
        dialog.show();
    }

    private void calculatePrice() {
        long days = PriceCalculator.computeDays(pickupCal.getTimeInMillis(), dropoffCal.getTimeInMillis());
        double base = PriceCalculator.computeBase(isDailyMode, pricePerDay, pricePerHour, days, selectedHours);
        double tax = PriceCalculator.computeTax(base);
        double total = PriceCalculator.computeTotal(base);

        tvPriceBaseLabel.setText(isDailyMode
                ? "Base Price (" + days + (days == 1 ? " day)" : " days)")
                : "Base Price (" + selectedHours + (selectedHours == 1 ? " hr)" : " hrs)"));
        tvPriceBase.setText(UiUtils.formatInr(base));
        tvPriceTax.setText(UiUtils.formatInr(tax));
        tvPriceTotal.setText(UiUtils.formatInr(total));
    }

    private void refreshDurationUI() {
        if (isDailyMode) {
            tvBookingBaseRate.setText(UiUtils.formatInr(pricePerDay));
            tvBookingRateLabel.setText("per day");
            UiUtils.styleSegmentButtons(this, btnBookDaily, btnBookHourly);
            dropoffDateContainer.setVisibility(View.VISIBLE);
            layoutHoursRow.setVisibility(View.GONE);
        } else {
            tvBookingBaseRate.setText(UiUtils.formatInr(pricePerHour));
            tvBookingRateLabel.setText("per hour");
            UiUtils.styleSegmentButtons(this, btnBookHourly, btnBookDaily);
            dropoffDateContainer.setVisibility(View.GONE);
            layoutHoursRow.setVisibility(View.VISIBLE);
            tvHoursCount.setText(selectedHours + (selectedHours == 1 ? " hr" : " hrs"));
        }
    }

    private void validateAndBook() {
        int checkedId = rgPaymentMethod.getCheckedRadioButtonId();
        String paymentMethod;
        if (checkedId == R.id.rbUPI) {
            paymentMethod = "UPI";
            String upi = etUpiId.getText().toString().trim();
            if (!upi.contains("@") || upi.length() < 5) {
                etUpiId.setError("Enter a valid UPI ID (e.g. name@upi)");
                etUpiId.requestFocus();
                return;
            }
        } else if (checkedId == R.id.rbCard) {
            paymentMethod = "Card";
            String cardNum = etCardNumber.getText().toString().replaceAll("\\s+", "");
            String exp = etExpiry.getText().toString().trim();
            String cvv = etCvv.getText().toString().trim();
            String holder = etCardHolder.getText().toString().trim();
            if (cardNum.length() < 12) {
                etCardNumber.setError("Enter a valid card number");
                etCardNumber.requestFocus();
                return;
            }
            if (!exp.matches("\\d{2}/\\d{2}")) {
                etExpiry.setError("Use MM/YY format");
                etExpiry.requestFocus();
                return;
            }
            if (cvv.length() < 3) {
                etCvv.setError("Enter CVV");
                etCvv.requestFocus();
                return;
            }
            if (holder.isEmpty()) {
                etCardHolder.setError("Enter cardholder name");
                etCardHolder.requestFocus();
                return;
            }
        } else {
            paymentMethod = "Wallet";
        }

        long days = PriceCalculator.computeDays(pickupCal.getTimeInMillis(), dropoffCal.getTimeInMillis());
        double base = PriceCalculator.computeBase(isDailyMode, pricePerDay, pricePerHour, days, selectedHours);
        double total = PriceCalculator.computeTotal(base);

        SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
        String token = prefs.getString("token", "");
        if (token.isEmpty()) {
            UiUtils.clearSessionAndGoAuth(this);
            return;
        }

        String pickupText = sdf.format(pickupCal.getTime());
        String dropoffText = isDailyMode
                ? sdf.format(dropoffCal.getTime())
                : pickupText + " (" + selectedHours + " hrs)";

        setLoading(true);
        Map<String, Object> body = new HashMap<>();
        body.put("vehicleId", vehicleId);
        body.put("vehicleName", vehicleName);
        body.put("durationType", isDailyMode ? "daily" : "hourly");
        body.put("pickupDate", pickupText);
        body.put("dropoffDate", dropoffText);
        body.put("totalAmount", total);
        body.put("paymentMethod", paymentMethod);

        ApiClient.getService().createBooking(token, body).enqueue(new Callback<Models.BookingResponse>() {
            @Override
            public void onResponse(Call<Models.BookingResponse> call, Response<Models.BookingResponse> r) {
                setLoading(false);
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(BookingActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().booking != null) {
                    showConfirmation(r.body().booking.id, total);
                } else {
                    String err = ApiClient.parseErrorMessage(r, "Could not complete booking.");
                    Toast.makeText(BookingActivity.this, err, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Models.BookingResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(BookingActivity.this, getString(R.string.network_error), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showConfirmation(String bookingId, double total) {
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Booking Confirmed")
                .setMessage("Your booking for " + vehicleName +
                        " is confirmed.\n\nBooking ID: " + bookingId +
                        "\nTotal Paid: " + UiUtils.formatInr(total))
                .setPositiveButton("Go to Home", (d, w) -> {
                    startActivity(new Intent(this, HomeActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    finish();
                })
                .setNegativeButton("My Trips", (d, w) -> {
                    Intent intent = new Intent(this, ProfileActivity.class);
                    intent.putExtra("tab", "bookings");
                    startActivity(intent);
                    finish();
                })
                .setCancelable(false)
                .show();
    }

    private void setLoading(boolean loading) {
        bookingProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnConfirmPay.setVisibility(loading ? View.GONE : View.VISIBLE);
    }
}
