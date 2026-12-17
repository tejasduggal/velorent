package com.velorent.app;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.bumptech.glide.Glide;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    private boolean isDailyMode = true;
    private int selectedHours = 4;
    private double pricePerDay, pricePerHour, securityDeposit;
    private long availableFromMs, availableToMs;
    private String vehicleId, vehicleName, pickupAddress, allowedBookingType, availableFrom, availableTo;

    private final Calendar pickupCal = Calendar.getInstance();
    private final Calendar dropoffCal = Calendar.getInstance();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private TextView tvPickupDate, tvDropoffDate, tvPickupTime, tvDropoffTime;
    private TextView tvPriceBase, tvPriceBaseLabel, tvPriceTax, tvPriceDeposit, tvPriceTotal;
    private TextView tvBookingVehicleName, tvBookingVehicleCategory, tvBookingPickupInfo;
    private TextView tvBookingScheduleBanner, tvBookingModeNotice, tvBookingBaseRate, tvBookingRateLabel;
    private TextView tvHoursCount, tvHourlyDropoffSummary, tvScheduleStatus, tvIdProofStatus;
    private LinearLayout dropoffDateContainer, layoutHoursRow, layoutDepositRow, upiForm, cardForm;
    private Button btnBookDaily, btnBookHourly, btnConfirmPay;
    private RadioGroup rgPaymentMethod;
    private Spinner spinnerIdProofType;
    private EditText etIdProofNumber, etUpiId, etCardNumber, etExpiry, etCvv, etCardHolder;
    private ImageView ivIdProofPreview;
    private CheckBox chkBookingTerms;
    private ProgressBar bookingProgress;

    private Uri cameraIdUri;
    private String idProofImageBase64 = null;
    private String selectedIdProofCode = "DL";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Pending checkout metadata used across Razorpay / Direct UPI callbacks
    private String pendingToken;
    private String pendingPaymentMethod;
    private String pendingIdProofType;
    private String pendingIdProofNumber;
    private String pendingOrderId;
    private String pendingPickupText;
    private String pendingDropoffText;
    private long pendingPickupMs;
    private long pendingDropoffMs;
    private long pendingDurationUnits;
    private double pendingTotal;

    private final ActivityResultLauncher<Uri> captureIdLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraIdUri != null) {
                    processIdProofPhoto(cameraIdUri);
                }
            });

    private final ActivityResultLauncher<String> pickIdGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processIdProofPhoto(uri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchIdCamera();
                else Toast.makeText(this, "Camera permission is required to capture your ID proof", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<Intent> upiIntentLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result ->
                    submitVerifiedBooking("UPI_APP_" + System.currentTimeMillis(), ""));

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
        availableFrom = in.getStringExtra("availableFrom");
        availableTo = in.getStringExtra("availableTo");
        availableFromMs = in.getLongExtra("availableFromMs", 0L);
        availableToMs = in.getLongExtra("availableToMs", 0L);
        allowedBookingType = in.getStringExtra("allowedBookingType");
        if (allowedBookingType == null || allowedBookingType.isEmpty()) allowedBookingType = "both";
        pricePerDay = in.getDoubleExtra("pricePerDay", 0);
        pricePerHour = in.getDoubleExtra("pricePerHour", 0);
        securityDeposit = in.getDoubleExtra("securityDeposit", 0);
        if ("daily".equalsIgnoreCase(allowedBookingType)) {
            isDailyMode = true;
        } else if ("hourly".equalsIgnoreCase(allowedBookingType)) {
            isDailyMode = false;
        } else {
            isDailyMode = !"hourly".equals(in.getStringExtra("durationType"));
        }

        tvBookingVehicleName = findViewById(R.id.tvBookingVehicleName);
        tvBookingVehicleCategory = findViewById(R.id.tvBookingVehicleCategory);
        tvBookingPickupInfo = findViewById(R.id.tvBookingPickupInfo);
        tvBookingScheduleBanner = findViewById(R.id.tvBookingScheduleBanner);
        tvBookingModeNotice = findViewById(R.id.tvBookingModeNotice);
        tvBookingBaseRate = findViewById(R.id.tvBookingBaseRate);
        tvBookingRateLabel = findViewById(R.id.tvBookingRateLabel);
        tvPickupDate = findViewById(R.id.tvPickupDate);
        tvDropoffDate = findViewById(R.id.tvDropoffDate);
        tvPickupTime = findViewById(R.id.tvPickupTime);
        tvDropoffTime = findViewById(R.id.tvDropoffTime);
        dropoffDateContainer = findViewById(R.id.dropoffDateContainer);
        layoutHoursRow = findViewById(R.id.layoutHoursRow);
        tvHoursCount = findViewById(R.id.tvHoursCount);
        tvHourlyDropoffSummary = findViewById(R.id.tvHourlyDropoffSummary);
        tvScheduleStatus = findViewById(R.id.tvScheduleStatus);
        tvPriceBaseLabel = findViewById(R.id.tvPriceBaseLabel);
        tvPriceBase = findViewById(R.id.tvPriceBase);
        tvPriceTax = findViewById(R.id.tvPriceTax);
        layoutDepositRow = findViewById(R.id.layoutDepositRow);
        tvPriceDeposit = findViewById(R.id.tvPriceDeposit);
        tvPriceTotal = findViewById(R.id.tvPriceTotal);
        btnBookDaily = findViewById(R.id.btnBookDaily);
        btnBookHourly = findViewById(R.id.btnBookHourly);
        btnConfirmPay = findViewById(R.id.btnConfirmPay);
        rgPaymentMethod = findViewById(R.id.rgPaymentMethod);
        upiForm = findViewById(R.id.upiForm);
        cardForm = findViewById(R.id.cardForm);
        spinnerIdProofType = findViewById(R.id.spinnerIdProofType);
        etIdProofNumber = findViewById(R.id.etIdProofNumber);
        ivIdProofPreview = findViewById(R.id.ivIdProofPreview);
        tvIdProofStatus = findViewById(R.id.tvIdProofStatus);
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

        String scheduleWindow = (availableFrom != null && !availableFrom.isEmpty()
                && availableTo != null && !availableTo.isEmpty())
                ? availableFrom + " → " + availableTo
                : "Open Schedule";
        tvBookingScheduleBanner.setText("Host Window: " + scheduleWindow + " • " + UiUtils.formatBookingTypeLabel(allowedBookingType));

        setupIdProofSelector();
        initDefaultDates();

        btnBookDaily.setOnClickListener(v -> {
            if (!PriceCalculator.isBookingTypeAllowed(allowedBookingType, true)) {
                Toast.makeText(this, "Host allows Hourly bookings only during this window", Toast.LENGTH_SHORT).show();
                return;
            }
            isDailyMode = true;
            refreshDurationUI();
            calculatePrice();
        });
        btnBookHourly.setOnClickListener(v -> {
            if (!PriceCalculator.isBookingTypeAllowed(allowedBookingType, false)) {
                Toast.makeText(this, "Host allows Daily bookings only during this window", Toast.LENGTH_SHORT).show();
                return;
            }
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

        findViewById(R.id.btnCaptureIdProof).setOnClickListener(v -> onClickIdCamera());
        findViewById(R.id.btnPickIdProof).setOnClickListener(v -> pickIdGalleryLauncher.launch("image/*"));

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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void setupIdProofSelector() {
        String[] types = {"Driving License (DL)", "Aadhaar Card", "PAN Card"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item_dark, types);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_dark);
        spinnerIdProofType.setAdapter(adapter);
        spinnerIdProofType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                selectedIdProofCode = PriceCalculator.normalizeIdProofCode(types[pos]);
                etIdProofNumber.setError(null);
                if ("Aadhaar".equals(selectedIdProofCode)) {
                    etIdProofNumber.setHint("12-Digit Aadhaar No. (e.g. 123456789012)");
                    etIdProofNumber.setInputType(InputType.TYPE_CLASS_NUMBER);
                    etIdProofNumber.setFilters(new InputFilter[]{new InputFilter.LengthFilter(14)});
                } else if ("PAN".equals(selectedIdProofCode)) {
                    etIdProofNumber.setHint("10-Char PAN No. (e.g. ABCDE1234F)");
                    etIdProofNumber.setInputType(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
                    etIdProofNumber.setFilters(new InputFilter[]{new InputFilter.LengthFilter(10)});
                } else {
                    etIdProofNumber.setHint("Driving License No. (e.g. DL1420110012345)");
                    etIdProofNumber.setInputType(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
                    etIdProofNumber.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void onClickIdCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchIdCamera();
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchIdCamera() {
        try {
            File file = new File(getCacheDir(), "id_proof_" + System.currentTimeMillis() + ".jpg");
            cameraIdUri = FileProvider.getUriForFile(this, BuildConfig.APPLICATION_ID + ".fileprovider", file);
            captureIdLauncher.launch(cameraIdUri);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void processIdProofPhoto(Uri uri) {
        tvIdProofStatus.setText("Optimizing ID proof photo...");
        tvIdProofStatus.setTextColor(ContextCompat.getColor(this, R.color.neon_blue));
        Glide.with(this).load(uri).centerCrop().into(ivIdProofPreview);

        executor.execute(() -> {
            String dataUri = ImageUtils.uriToCompressedDataUri(this, uri);
            mainHandler.post(() -> {
                if (dataUri != null) {
                    idProofImageBase64 = dataUri;
                    tvIdProofStatus.setText(selectedIdProofCode + " photo attached ✓");
                    tvIdProofStatus.setTextColor(ContextCompat.getColor(this, R.color.success));
                } else {
                    idProofImageBase64 = null;
                    tvIdProofStatus.setText("Could not read photo. Please capture again.");
                    tvIdProofStatus.setTextColor(ContextCompat.getColor(this, R.color.error));
                }
            });
        });
    }

    private void initDefaultDates() {
        long minStart = Math.max(System.currentTimeMillis() + 5L * 60L * 1000L, availableFromMs);
        pickupCal.setTimeInMillis(minStart);
        if (availableFromMs <= System.currentTimeMillis()) {
            // Round to next crisp 15-min slot when schedule is already open
            int min = pickupCal.get(Calendar.MINUTE);
            int add = 15 - (min % 15);
            pickupCal.add(Calendar.MINUTE, add);
        }
        pickupCal.set(Calendar.SECOND, 0);
        pickupCal.set(Calendar.MILLISECOND, 0);

        dropoffCal.setTimeInMillis(pickupCal.getTimeInMillis());
        dropoffCal.add(Calendar.DAY_OF_MONTH, 1);
        if (availableToMs > 0 && dropoffCal.getTimeInMillis() > availableToMs) {
            dropoffCal.setTimeInMillis(availableToMs);
        }

        if (availableToMs > 0 && !isDailyMode) {
            long maxHrs = Math.max(1L, (availableToMs - pickupCal.getTimeInMillis()) / (60L * 60L * 1000L));
            selectedHours = (int) Math.min(4L, maxHrs);
        }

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
                            if (availableToMs > 0 && dropoffCal.getTimeInMillis() > availableToMs) {
                                dropoffCal.setTimeInMillis(availableToMs);
                            }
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
        long rawMin = isPickup
                ? Math.max(System.currentTimeMillis() - 1000L, availableFromMs > 0 ? availableFromMs : 0L)
                : pickupCal.getTimeInMillis();
        long minDate = dayBoundMs(rawMin, false);
        dialog.getDatePicker().setMinDate(minDate);
        if (availableToMs > 0) {
            long maxDate = dayBoundMs(availableToMs, true);
            if (maxDate >= minDate) {
                dialog.getDatePicker().setMaxDate(maxDate);
            }
        }
        dialog.show();
    }

    private long dayBoundMs(long epochMs, boolean endOfDay) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(epochMs);
        c.set(Calendar.HOUR_OF_DAY, endOfDay ? 23 : 0);
        c.set(Calendar.MINUTE, endOfDay ? 59 : 0);
        c.set(Calendar.SECOND, endOfDay ? 59 : 0);
        c.set(Calendar.MILLISECOND, endOfDay ? 999 : 0);
        return c.getTimeInMillis();
    }

    private void showTimePicker(boolean isPickup) {
        Calendar cal = isPickup ? pickupCal : dropoffCal;
        new TimePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, hourOfDay, minute) -> {
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    cal.set(Calendar.MINUTE, minute);
                    cal.set(Calendar.SECOND, 0);
                    cal.set(Calendar.MILLISECOND, 0);
                    if (isPickup) tvPickupTime.setText(timeFmt.format(cal.getTime()));
                    else tvDropoffTime.setText(timeFmt.format(cal.getTime()));
                    calculatePrice();
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
        ).show();
    }

    private long getEffectiveDropoffMs() {
        if (isDailyMode) return dropoffCal.getTimeInMillis();
        return pickupCal.getTimeInMillis() + (selectedHours * 60L * 60L * 1000L);
    }

    private boolean updateScheduleValidationUi() {
        long pMs = pickupCal.getTimeInMillis();
        long dMs = getEffectiveDropoffMs();

        if (!isDailyMode) {
            Calendar endCal = Calendar.getInstance();
            endCal.setTimeInMillis(dMs);
            tvHourlyDropoffSummary.setText("Drop-off: " + dateFmt.format(endCal.getTime()) + ", " + timeFmt.format(endCal.getTime()));
        }

        boolean notPast = pMs >= System.currentTimeMillis() - 5L * 60L * 1000L;
        boolean inWindow = PriceCalculator.isWithinSchedule(pMs, dMs, availableFromMs, availableToMs);

        if (!notPast) {
            tvScheduleStatus.setText("✕ Pick-up time cannot be in the past");
            tvScheduleStatus.setBackgroundResource(R.drawable.bg_badge_booked);
            tvScheduleStatus.setTextColor(ContextCompat.getColor(this, R.color.error));
            return false;
        }
        if (dMs <= pMs) {
            tvScheduleStatus.setText("✕ Drop-off time must be after pick-up time");
            tvScheduleStatus.setBackgroundResource(R.drawable.bg_badge_booked);
            tvScheduleStatus.setTextColor(ContextCompat.getColor(this, R.color.error));
            return false;
        }
        if (!inWindow) {
            tvScheduleStatus.setText("✕ Outside host availability (" + availableFrom + " → " + availableTo + ")");
            tvScheduleStatus.setBackgroundResource(R.drawable.bg_badge_booked);
            tvScheduleStatus.setTextColor(ContextCompat.getColor(this, R.color.error));
            return false;
        }

        tvScheduleStatus.setText(availableFromMs > 0
                ? "✓ Fits host schedule (" + UiUtils.formatBookingTypeLabel(allowedBookingType) + ")"
                : "✓ Flexible schedule confirmed");
        tvScheduleStatus.setBackgroundResource(R.drawable.bg_badge_available);
        tvScheduleStatus.setTextColor(ContextCompat.getColor(this, R.color.success));
        return true;
    }

    private void calculatePrice() {
        updateScheduleValidationUi();
        long days = PriceCalculator.computeDays(pickupCal.getTimeInMillis(), dropoffCal.getTimeInMillis());
        double base = PriceCalculator.computeBase(isDailyMode, pricePerDay, pricePerHour, days, selectedHours);
        double tax = PriceCalculator.computeTax(base);
        double total = PriceCalculator.computeTotalWithDeposit(base, securityDeposit);

        tvPriceBaseLabel.setText(isDailyMode
                ? "Base Price (" + days + (days == 1 ? " day)" : " days)")
                : "Base Price (" + selectedHours + (selectedHours == 1 ? " hr)" : " hrs)"));
        tvPriceBase.setText(UiUtils.formatInr(base));
        tvPriceTax.setText(UiUtils.formatInr(tax));
        if (securityDeposit > 0) {
            layoutDepositRow.setVisibility(View.VISIBLE);
            tvPriceDeposit.setText(UiUtils.formatInr(securityDeposit));
        } else {
            layoutDepositRow.setVisibility(View.GONE);
        }
        tvPriceTotal.setText(UiUtils.formatInr(total));
    }

    private void refreshDurationUI() {
        boolean allowDaily = PriceCalculator.isBookingTypeAllowed(allowedBookingType, true);
        boolean allowHourly = PriceCalculator.isBookingTypeAllowed(allowedBookingType, false);
        btnBookDaily.setEnabled(allowDaily);
        btnBookDaily.setAlpha(allowDaily ? 1.0f : 0.35f);
        btnBookHourly.setEnabled(allowHourly);
        btnBookHourly.setAlpha(allowHourly ? 1.0f : 0.35f);

        if (!allowDaily) {
            tvBookingModeNotice.setText("Host allows Hourly bookings only during this window.");
        } else if (!allowHourly) {
            tvBookingModeNotice.setText("Host allows Daily bookings only during this window.");
        } else {
            tvBookingModeNotice.setText("Host rates: " + UiUtils.formatInr(pricePerDay) + "/day • " + UiUtils.formatInr(pricePerHour) + "/hr");
        }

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
        if (!PriceCalculator.isBookingTypeAllowed(allowedBookingType, isDailyMode)) {
            Toast.makeText(this, "Selected booking type is not enabled by the host", Toast.LENGTH_LONG).show();
            return;
        }
        if (!updateScheduleValidationUi()) {
            Toast.makeText(this, tvScheduleStatus.getText(), Toast.LENGTH_LONG).show();
            return;
        }

        String rawIdNum = etIdProofNumber.getText().toString().trim();
        if (!PriceCalculator.isValidIdProof(selectedIdProofCode, rawIdNum)) {
            String msg = "Aadhaar".equals(selectedIdProofCode)
                    ? "Enter a valid 12-digit Aadhaar number"
                    : ("PAN".equals(selectedIdProofCode)
                            ? "Enter a valid 10-character PAN (e.g. ABCDE1234F)"
                            : "Enter a valid Driving License number (8-20 letters & digits)");
            etIdProofNumber.setError(msg);
            etIdProofNumber.requestFocus();
            return;
        }
        if (idProofImageBase64 == null || idProofImageBase64.isEmpty()) {
            Toast.makeText(this, "Please capture or upload a photo of your " + selectedIdProofCode, Toast.LENGTH_LONG).show();
            return;
        }
        if (!chkBookingTerms.isChecked()) {
            Toast.makeText(this, "Please confirm your ID proof and Rental Terms checkbox", Toast.LENGTH_SHORT).show();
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
        double total = PriceCalculator.computeTotalWithDeposit(base, securityDeposit);

        pendingToken = token;
        pendingPaymentMethod = method;
        pendingIdProofType = selectedIdProofCode;
        pendingIdProofNumber = rawIdNum.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        pendingTotal = total;
        pendingPickupMs = pickupCal.getTimeInMillis();
        pendingDropoffMs = getEffectiveDropoffMs();
        pendingDurationUnits = isDailyMode ? days : selectedHours;

        Calendar endCal = Calendar.getInstance();
        endCal.setTimeInMillis(pendingDropoffMs);
        pendingPickupText = dateFmt.format(pickupCal.getTime()) + ", " + timeFmt.format(pickupCal.getTime());
        pendingDropoffText = isDailyMode
                ? dateFmt.format(dropoffCal.getTime()) + ", " + timeFmt.format(dropoffCal.getTime())
                : dateFmt.format(endCal.getTime()) + ", " + timeFmt.format(endCal.getTime()) + " (" + selectedHours + " hrs)";

        setLoading(true);
        Map<String, Object> orderReq = new HashMap<>();
        orderReq.put("vehicleId", vehicleId);
        orderReq.put("durationType", isDailyMode ? "daily" : "hourly");
        orderReq.put("durationUnits", pendingDurationUnits);
        orderReq.put("pickupTimestampMs", pendingPickupMs);
        orderReq.put("dropoffTimestampMs", pendingDropoffMs);
        orderReq.put("totalAmount", total);
        orderReq.put("idProofType", pendingIdProofType);
        orderReq.put("idProofNumber", pendingIdProofNumber);
        orderReq.put("hasIdProofPhoto", true);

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
        body.put("durationUnits", pendingDurationUnits);
        body.put("pickupDate", pendingPickupText);
        body.put("dropoffDate", pendingDropoffText);
        body.put("pickupTimestampMs", pendingPickupMs);
        body.put("dropoffTimestampMs", pendingDropoffMs);
        body.put("totalAmount", pendingTotal);
        body.put("paymentMethod", pendingPaymentMethod);
        body.put("idProofType", pendingIdProofType);
        body.put("idProofNumber", pendingIdProofNumber);
        body.put("idProofImageBase64", idProofImageBase64);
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
        String idText = (booking.idProofMasked != null && !booking.idProofMasked.isEmpty())
                ? "\nID Proof: " + (booking.idProofType != null ? booking.idProofType : "ID") + " (" + booking.idProofMasked + ")"
                : "";
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Booking Confirmed")
                .setMessage("Your booking for " + vehicleName + " is confirmed.\n\n"
                        + "Booking ID: " + booking.id + "\n"
                        + "Payment ID: " + (booking.paymentId != null ? booking.paymentId : "Paid") + "\n"
                        + "Pickup: " + (booking.pickupAddress != null ? booking.pickupAddress : "")
                        + idText + "\n"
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
