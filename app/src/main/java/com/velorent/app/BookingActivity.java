package com.velorent.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.json.JSONObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    private boolean isDailyMode = true;
    private int selectedHours = 4;
    private double pricePerDay, pricePerHour;
    private String vehicleId, vehicleName, pickupAddress;

    private final Calendar pickupCal = Calendar.getInstance();
    private final Calendar dropoffCal = Calendar.getInstance();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private TextView tvPickupDate, tvDropoffDate, tvPickupTime, tvDropoffTime;
    private TextView tvPriceBase, tvPriceBaseLabel, tvPriceTax, tvPriceTotal;
    private TextView tvBookingVehicleName, tvBookingVehicleCategory, tvBookingPickupInfo;
    private TextView tvBookingBaseRate, tvBookingRateLabel, tvHoursCount;
    private LinearLayout dropoffDateContainer, layoutHoursRow, upiForm, cardForm;
    private Button btnBookDaily, btnBookHourly, btnConfirmPay;
    private RadioGroup rgPaymentMethod;
    private EditText etDriverLicense, etUpiId, etCardNumber, etExpiry, etCvv, etCardHolder;
    private CheckBox chkBookingTerms;
    private ProgressBar bookingProgress;

    // Pending checkout metadata used across Razorpay / Direct UPI callbacks
    private String pendingToken;
    private String pendingPaymentMethod;
    private String pendingDriverLicense;
    private String pendingOrderId;
    private String pendingPickupText;
    private String pendingDropoffText;
    private double pendingTotal;

    private final ActivityResultLauncher<Intent> upiIntentLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                // Confirm after external UPI app returns if user completed payment
                submitVerifiedBooking("UPI_APP_" + System.currentTimeMillis(), "");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);
        Checkout.preload(getApplicationContext());

        Intent in = getIntent();
        vehicleId = in.getStringExtra("vehicleId");
        vehicleName = in.getStringExtra("vehicleName");
        String cat = in.getStringExtra("category");
        String city = in.getStringExtra("city");
        pickupAddress = in.getStringExtra("pickupAddress");
        pricePerDay = in.getDoubleExtra("pricePerDay", 0);
        pricePerHour = in.getDoubleExtra("pricePerHour", 0);
        if (pricePerHour <= 0) pricePerHour = Math.round(pricePerDay / 6.0);
        isDailyMode = !"hourly".equals(in.getStringExtra("durationType"));

        tvBookingVehicleName = findViewById(R.id.tvBookingVehicleName);
        tvBookingVehicleCategory = findViewById(R.id.tvBookingVehicleCategory);
        tvBookingPickupInfo = findViewById(R.id.tvBookingPickupInfo);
        tvBookingBaseRate = findViewById(R.id.tvBookingBaseRate);
        tvBookingRateLabel = findViewById(R.id.tvBookingRateLabel);
        tvPickupDate = findViewById(R.id.tvPickupDate);
        tvDropoffDate = findViewById(R.id.tvDropoffDate);
        tvPickupTime = findViewById(R.id.tvPickupTime);
        tvDropoffTime = findViewById(R.id.tvDropoffTime);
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
        etDriverLicense = findViewById(R.id.etDriverLicense);
        chkBookingTerms = findViewById(R.id.chkBookingTerms);
        etUpiId = findViewById(R.id.etUpiId);
        etCardNumber = findViewById(R.id.etCardNumber);
        etExpiry = findViewById(R.id.etExpiry);
        etCvv = findViewById(R.id.etCvv);
        etCardHolder = findViewById(R.id.etCardHolder);
        bookingProgress = findViewById(R.id.bookingProgress);

        tvBookingVehicleName.setText(vehicleName);
        tvBookingVehicleCategory.setText((cat != null ? cat : "Car") + " • " + (city != null ? city : ""));
        tvBookingPickupInfo.setText("Pickup: " + (pickupAddress != null && !pickupAddress.isEmpty() ? pickupAddress : city));

        initDefaultDates();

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
        tvPickupTime.setOnClickListener(v -> showTimePicker(true));
        tvDropoffTime.setOnClickListener(v -> showTimePicker(false));

        rgPaymentMethod.setOnCheckedChangeListener((group, checkedId) -> {
            upiForm.setVisibility(checkedId == R.id.rbUPI ? View.VISIBLE : View.GONE);
            cardForm.setVisibility(checkedId == R.id.rbCard ? View.VISIBLE : View.GONE);
        });

        findViewById(R.id.btnBookingBack).setOnClickListener(v -> finish());
        btnConfirmPay.setOnClickListener(v -> validateAndStartCheckout());

        refreshDurationUI();
        calculatePrice();
    }

    private void initDefaultDates() {
        pickupCal.set(Calendar.HOUR_OF_DAY, 9);
        pickupCal.set(Calendar.MINUTE, 0);
        pickupCal.set(Calendar.SECOND, 0);
        pickupCal.set(Calendar.MILLISECOND, 0);

        dropoffCal.setTimeInMillis(pickupCal.getTimeInMillis());
        dropoffCal.add(Calendar.DAY_OF_MONTH, 1);

        tvPickupDate.setText(dateFmt.format(pickupCal.getTime()));
        tvDropoffDate.setText(dateFmt.format(dropoffCal.getTime()));
        tvPickupTime.setText(timeFmt.format(pickupCal.getTime()));
        tvDropoffTime.setText(timeFmt.format(dropoffCal.getTime()));
    }

    private void showDatePicker(boolean isPickup) {
        Calendar cal = isPickup ? pickupCal : dropoffCal;
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, y, m, d) -> {
                    cal.set(Calendar.YEAR, y);
                    cal.set(Calendar.MONTH, m);
                    cal.set(Calendar.DAY_OF_MONTH, d);
                    if (isPickup) {
                        tvPickupDate.setText(dateFmt.format(pickupCal.getTime()));
                        if (dropoffCal.getTimeInMillis() <= pickupCal.getTimeInMillis()) {
                            dropoffCal.setTimeInMillis(pickupCal.getTimeInMillis());
                            dropoffCal.add(Calendar.DAY_OF_MONTH, 1);
                            tvDropoffDate.setText(dateFmt.format(dropoffCal.getTime()));
                        }
                    } else {
                        tvDropoffDate.setText(dateFmt.format(dropoffCal.getTime()));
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

    private void showTimePicker(boolean isPickup) {
        Calendar cal = isPickup ? pickupCal : dropoffCal;
        new TimePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, hourOfDay, minute) -> {
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    cal.set(Calendar.MINUTE, minute);
                    if (isPickup) tvPickupTime.setText(timeFmt.format(cal.getTime()));
                    else tvDropoffTime.setText(timeFmt.format(cal.getTime()));
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
        ).show();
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

    private void validateAndStartCheckout() {
        String license = etDriverLicense.getText().toString().trim().toUpperCase(Locale.ROOT);
        if (license.length() < 6) {
            etDriverLicense.setError("Enter a valid Driving License number");
            etDriverLicense.requestFocus();
            return;
        }
        if (!chkBookingTerms.isChecked()) {
            Toast.makeText(this, "Please accept the Driving License & Rental Terms checkbox", Toast.LENGTH_SHORT).show();
            return;
        }

        int checkedId = rgPaymentMethod.getCheckedRadioButtonId();
        String method;
        if (checkedId == R.id.rbRazorpay) {
            method = "Razorpay";
        } else if (checkedId == R.id.rbUPI) {
            method = "UPI";
            String upi = etUpiId.getText().toString().trim();
            if (!upi.contains("@") || upi.length() < 5) {
                etUpiId.setError("Enter a valid UPI ID (e.g. name@upi)");
                etUpiId.requestFocus();
                return;
            }
        } else {
            method = "Card";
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
        }

        SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
        String token = prefs.getString("token", "");
        if (token.isEmpty()) {
            UiUtils.clearSessionAndGoAuth(this);
            return;
        }

        long days = PriceCalculator.computeDays(pickupCal.getTimeInMillis(), dropoffCal.getTimeInMillis());
        double base = PriceCalculator.computeBase(isDailyMode, pricePerDay, pricePerHour, days, selectedHours);
        double total = PriceCalculator.computeTotal(base);

        pendingToken = token;
        pendingPaymentMethod = method;
        pendingDriverLicense = license;
        pendingTotal = total;
        pendingPickupText = dateFmt.format(pickupCal.getTime()) + ", " + timeFmt.format(pickupCal.getTime());
        pendingDropoffText = isDailyMode
                ? dateFmt.format(dropoffCal.getTime()) + ", " + timeFmt.format(dropoffCal.getTime())
                : pendingPickupText + " (" + selectedHours + " hrs)";

        setLoading(true);
        Map<String, Object> orderReq = new HashMap<>();
        orderReq.put("vehicleId", vehicleId);
        orderReq.put("totalAmount", total);
        orderReq.put("driverLicense", license);

        ApiClient.getService().createPaymentOrder(token, orderReq)
                .enqueue(new Callback<Models.CreateOrderResponse>() {
                    @Override
                    public void onResponse(Call<Models.CreateOrderResponse> call, Response<Models.CreateOrderResponse> r) {
                        if (r.code() == 401) {
                            setLoading(false);
                            UiUtils.clearSessionAndGoAuth(BookingActivity.this);
                            return;
                        }
                        if (!r.isSuccessful() || r.body() == null || !r.body().success) {
                            setLoading(false);
                            Toast.makeText(BookingActivity.this,
                                    ApiClient.parseErrorMessage(r, "Could not start payment"),
                                    Toast.LENGTH_LONG).show();
                            return;
                        }

                        Models.CreateOrderResponse order = r.body();
                        pendingOrderId = order.orderId;

                        if ("razorpay".equals(order.gateway) && order.keyId != null && !order.keyId.isEmpty()) {
                            openRazorpayCheckout(order);
                        } else if ("UPI".equals(pendingPaymentMethod) && order.merchantUpiId != null && !order.merchantUpiId.isEmpty()) {
                            launchDirectUpiApp(order.merchantUpiId, total);
                        } else {
                            // Direct / Sandbox confirmation when Razorpay keys are not set on server yet
                            submitVerifiedBooking("DIRECT_" + System.currentTimeMillis(), "");
                        }
                    }

                    @Override
                    public void onFailure(Call<Models.CreateOrderResponse> call, Throwable t) {
                        setLoading(false);
                        Toast.makeText(BookingActivity.this, getString(R.string.network_error), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void openRazorpayCheckout(Models.CreateOrderResponse order) {
        try {
            Checkout checkout = new Checkout();
            checkout.setKeyID(order.keyId);

            SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
            JSONObject options = new JSONObject();
            options.put("name", "Velorent");
            options.put("description", "Rental: " + vehicleName);
            options.put("order_id", order.orderId);
            options.put("currency", order.currency != null ? order.currency : "INR");
            options.put("amount", order.amountPaise);
            options.put("theme.color", "#00B4FF");

            JSONObject prefill = new JSONObject();
            prefill.put("email", prefs.getString("userEmail", ""));
            prefill.put("contact", prefs.getString("userPhone", ""));
            options.put("prefill", prefill);

            checkout.open(this, options);
        } catch (Exception e) {
            setLoading(false);
            Toast.makeText(this, "Could not open Razorpay: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void launchDirectUpiApp(String merchantUpiId, double total) {
        Uri uri = Uri.parse("upi://pay").buildUpon()
                .appendQueryParameter("pa", merchantUpiId)
                .appendQueryParameter("pn", "Velorent Rentals")
                .appendQueryParameter("tn", "Booking " + vehicleName)
                .appendQueryParameter("am", String.format(Locale.US, "%.2f", total))
                .appendQueryParameter("cu", "INR")
                .build();
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        if (intent.resolveActivity(getPackageManager()) != null) {
            upiIntentLauncher.launch(Intent.createChooser(intent, "Pay with UPI"));
        } else {
            submitVerifiedBooking("UPI_DIRECT_" + System.currentTimeMillis(), "");
        }
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        String sig = paymentData != null ? paymentData.getSignature() : "";
        String orderId = (paymentData != null && paymentData.getOrderId() != null)
                ? paymentData.getOrderId()
                : pendingOrderId;
        pendingOrderId = orderId;
        submitVerifiedBooking(razorpayPaymentId, sig);
    }

    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        setLoading(false);
        Toast.makeText(this, "Payment cancelled or failed (" + code + ")", Toast.LENGTH_LONG).show();
    }

    private void submitVerifiedBooking(String paymentId, String signature) {
        setLoading(true);
        Map<String, Object> body = new HashMap<>();
        body.put("vehicleId", vehicleId);
        body.put("vehicleName", vehicleName);
        body.put("durationType", isDailyMode ? "daily" : "hourly");
        body.put("pickupDate", pendingPickupText);
        body.put("dropoffDate", pendingDropoffText);
        body.put("totalAmount", pendingTotal);
        body.put("paymentMethod", pendingPaymentMethod);
        body.put("driverLicense", pendingDriverLicense);
        body.put("razorpayOrderId", pendingOrderId);
        body.put("razorpayPaymentId", paymentId);
        if (signature != null && !signature.isEmpty()) {
            body.put("razorpaySignature", signature);
        }

        ApiClient.getService().verifyAndBook(pendingToken, body).enqueue(new Callback<Models.BookingResponse>() {
            @Override
            public void onResponse(Call<Models.BookingResponse> call, Response<Models.BookingResponse> r) {
                setLoading(false);
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(BookingActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().booking != null) {
                    showConfirmation(r.body().booking);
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

    private void showConfirmation(Models.Booking booking) {
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Booking Confirmed")
                .setMessage("Your booking for " + vehicleName + " is confirmed.\n\n"
                        + "Booking ID: " + booking.id + "\n"
                        + "Payment ID: " + (booking.paymentId != null ? booking.paymentId : "Paid") + "\n"
                        + "Pickup: " + (booking.pickupAddress != null ? booking.pickupAddress : "") + "\n"
                        + "Total Paid: " + UiUtils.formatInr(booking.totalAmount))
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
