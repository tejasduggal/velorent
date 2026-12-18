package com.velorent.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {

    private LinearLayout renterSection, hostSection, layoutPriceDayContainer, layoutPriceHourContainer;
    private Button btnRenterMode, btnHostMode, btnHostModeBoth, btnHostModeDaily, btnHostModeHourly, btnSubmitListing;
    private RecyclerView rvBookings, rvMyListings, rvHostBookings;
    private TextView tvNoBookings, tvNoListings, tvNoHostBookings, tvProfileName, tvProfileEmail, tvProfilePhone, tvProfileRating, tvProfileInitial;
    private ProgressBar bookingsProgress, hostProgress;

    private ImageView ivHostPhotoPreview;
    private TextView tvHostPhotoStatus;
    private EditText etHostVehicleName, etHostModel, etHostRegistration, etHostCity, etHostPickupAddress;
    private EditText etPriceDay, etPriceHour, etSecurityDeposit, etHostSeats, etHostYear, etHostMileage, etHostDescription;
    private TextView tvHostAvailFromDate, tvHostAvailFromTime, tvHostAvailToDate, tvHostAvailToTime;
    private CheckBox chkHostRcValid, chkHostInsuranceValid, chkHostTerms;
    private Spinner spinnerCategory, spinnerFuelType, spinnerTransmission;
    private String selectedBookingMode = "both";

    private final Calendar availFromCal = Calendar.getInstance();
    private final Calendar availToCal = Calendar.getInstance();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

    private Uri cameraPhotoUri;
    private String capturedPhotoBase64 = null;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private SharedPreferences prefs;
    private String token;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraPhotoUri != null) {
                    processVehiclePhoto(cameraPhotoUri);
                }
            });

    private final ActivityResultLauncher<String> pickGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processVehiclePhoto(uri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCamera();
                else Toast.makeText(this, "Camera permission is required to capture a vehicle photo", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<String[]> locationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean fine = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION));
                boolean coarse = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (fine || coarse) fetchCurrentLocation();
                else Toast.makeText(this, "Location permission denied. Enter city & address manually.", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        prefs = getSharedPreferences("velorent", MODE_PRIVATE);
        token = prefs.getString("token", "");
        if (token.isEmpty()) {
            UiUtils.clearSessionAndGoAuth(this);
            return;
        }

        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfilePhone = findViewById(R.id.tvProfilePhone);
        tvProfileRating = findViewById(R.id.tvProfileRating);
        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        renterSection = findViewById(R.id.renterSection);
        hostSection = findViewById(R.id.hostSection);
        btnRenterMode = findViewById(R.id.btnRenterMode);
        btnHostMode = findViewById(R.id.btnHostMode);
        rvBookings = findViewById(R.id.rvBookings);
        rvMyListings = findViewById(R.id.rvMyListings);
        rvHostBookings = findViewById(R.id.rvHostBookings);
        tvNoBookings = findViewById(R.id.tvNoBookings);
        tvNoListings = findViewById(R.id.tvNoListings);
        tvNoHostBookings = findViewById(R.id.tvNoHostBookings);
        bookingsProgress = findViewById(R.id.bookingsProgress);
        hostProgress = findViewById(R.id.hostProgress);

        ivHostPhotoPreview = findViewById(R.id.ivHostPhotoPreview);
        tvHostPhotoStatus = findViewById(R.id.tvHostPhotoStatus);
        etHostVehicleName = findViewById(R.id.etHostVehicleName);
        etHostModel = findViewById(R.id.etHostModel);
        etHostRegistration = findViewById(R.id.etHostRegistration);
        etHostCity = findViewById(R.id.etHostCity);
        etHostPickupAddress = findViewById(R.id.etHostPickupAddress);
        tvHostAvailFromDate = findViewById(R.id.tvHostAvailFromDate);
        tvHostAvailFromTime = findViewById(R.id.tvHostAvailFromTime);
        tvHostAvailToDate = findViewById(R.id.tvHostAvailToDate);
        tvHostAvailToTime = findViewById(R.id.tvHostAvailToTime);
        btnHostModeBoth = findViewById(R.id.btnHostModeBoth);
        btnHostModeDaily = findViewById(R.id.btnHostModeDaily);
        btnHostModeHourly = findViewById(R.id.btnHostModeHourly);
        layoutPriceDayContainer = findViewById(R.id.layoutPriceDayContainer);
        layoutPriceHourContainer = findViewById(R.id.layoutPriceHourContainer);
        etPriceDay = findViewById(R.id.etPriceDay);
        etPriceHour = findViewById(R.id.etPriceHour);
        etSecurityDeposit = findViewById(R.id.etSecurityDeposit);
        etHostSeats = findViewById(R.id.etHostSeats);
        etHostYear = findViewById(R.id.etHostYear);
        etHostMileage = findViewById(R.id.etHostMileage);
        etHostDescription = findViewById(R.id.etHostDescription);
        chkHostRcValid = findViewById(R.id.chkHostRcValid);
        chkHostInsuranceValid = findViewById(R.id.chkHostInsuranceValid);
        chkHostTerms = findViewById(R.id.chkHostTerms);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        spinnerFuelType = findViewById(R.id.spinnerFuelType);
        spinnerTransmission = findViewById(R.id.spinnerTransmission);
        btnSubmitListing = findViewById(R.id.btnSubmitListing);

        bindProfileHeader();
        initDefaultAvailability();

        setupDarkSpinner(spinnerCategory, new String[]{"Sedan", "SUV", "Luxury", "Compact", "Electric"});
        setupDarkSpinner(spinnerFuelType, new String[]{"Petrol", "Diesel", "Electric", "CNG", "Hybrid"});
        setupDarkSpinner(spinnerTransmission, new String[]{"Manual", "Automatic"});

        rvBookings.setLayoutManager(new LinearLayoutManager(this));
        rvMyListings.setLayoutManager(new LinearLayoutManager(this));
        rvHostBookings.setLayoutManager(new LinearLayoutManager(this));

        btnRenterMode.setOnClickListener(v -> switchMode(false));
        btnHostMode.setOnClickListener(v -> switchMode(true));
        findViewById(R.id.btnProfileBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEditProfile).setOnClickListener(v -> showEditProfileDialog());
        findViewById(R.id.btnLogout).setOnClickListener(v -> UiUtils.clearSessionAndGoAuth(this));
        findViewById(R.id.btnPrivacyPolicy).setOnClickListener(v -> showPrivacyDialog());

        findViewById(R.id.btnTakeVehiclePhoto).setOnClickListener(v -> onClickCamera());
        findViewById(R.id.btnPickVehiclePhoto).setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));
        findViewById(R.id.btnUseCurrentLocation).setOnClickListener(v -> onClickUseGps());

        tvHostAvailFromDate.setOnClickListener(v -> showAvailDatePicker(true));
        tvHostAvailToDate.setOnClickListener(v -> showAvailDatePicker(false));
        tvHostAvailFromTime.setOnClickListener(v -> showAvailTimePicker(true));
        tvHostAvailToTime.setOnClickListener(v -> showAvailTimePicker(false));

        btnHostModeBoth.setOnClickListener(v -> setHostBookingMode("both"));
        btnHostModeDaily.setOnClickListener(v -> setHostBookingMode("daily"));
        btnHostModeHourly.setOnClickListener(v -> setHostBookingMode("hourly"));
        setHostBookingMode("both");

        btnSubmitListing.setOnClickListener(v -> submitListing());

        String tab = getIntent().getStringExtra("tab");
        switchMode("host".equals(tab));
        refreshProfileRating();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void initDefaultAvailability() {
        availFromCal.setTimeInMillis(System.currentTimeMillis());
        availFromCal.add(Calendar.HOUR_OF_DAY, 1);
        availFromCal.set(Calendar.MINUTE, 0);
        availFromCal.set(Calendar.SECOND, 0);
        availFromCal.set(Calendar.MILLISECOND, 0);

        availToCal.setTimeInMillis(availFromCal.getTimeInMillis());
        availToCal.add(Calendar.DAY_OF_MONTH, 7);
        availToCal.set(Calendar.HOUR_OF_DAY, 21);
        availToCal.set(Calendar.MINUTE, 0);
        availToCal.set(Calendar.SECOND, 0);
        availToCal.set(Calendar.MILLISECOND, 0);

        tvHostAvailFromDate.setText(dateFmt.format(availFromCal.getTime()));
        tvHostAvailFromTime.setText(timeFmt.format(availFromCal.getTime()));
        tvHostAvailToDate.setText(dateFmt.format(availToCal.getTime()));
        tvHostAvailToTime.setText(timeFmt.format(availToCal.getTime()));
    }

    private void setHostBookingMode(String mode) {
        selectedBookingMode = mode;
        Button active = "daily".equals(mode) ? btnHostModeDaily
                : ("hourly".equals(mode) ? btnHostModeHourly : btnHostModeBoth);
        UiUtils.styleSegmentGroup(this, active, btnHostModeBoth, btnHostModeDaily, btnHostModeHourly);

        boolean showDay = !"hourly".equals(mode);
        boolean showHour = !"daily".equals(mode);
        layoutPriceDayContainer.setVisibility(showDay ? View.VISIBLE : View.GONE);
        layoutPriceHourContainer.setVisibility(showHour ? View.VISIBLE : View.GONE);

        LinearLayout.LayoutParams dayLp = (LinearLayout.LayoutParams) layoutPriceDayContainer.getLayoutParams();
        dayLp.setMarginEnd(showDay && showHour ? (int) (8 * getResources().getDisplayMetrics().density) : 0);
        layoutPriceDayContainer.setLayoutParams(dayLp);
    }

    private void showAvailDatePicker(boolean isFrom) {
        Calendar cal = isFrom ? availFromCal : availToCal;
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, y, m, d) -> {
                    cal.set(Calendar.YEAR, y);
                    cal.set(Calendar.MONTH, m);
                    cal.set(Calendar.DAY_OF_MONTH, d);
                    if (isFrom) {
                        tvHostAvailFromDate.setText(dateFmt.format(availFromCal.getTime()));
                        if (availToCal.getTimeInMillis() < availFromCal.getTimeInMillis()) {
                            availToCal.setTimeInMillis(availFromCal.getTimeInMillis());
                            availToCal.add(Calendar.DAY_OF_MONTH, 1);
                            tvHostAvailToDate.setText(dateFmt.format(availToCal.getTime()));
                        }
                    } else {
                        tvHostAvailToDate.setText(dateFmt.format(availToCal.getTime()));
                    }
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        long min = isFrom ? System.currentTimeMillis() - 1000L : availFromCal.getTimeInMillis();
        dialog.getDatePicker().setMinDate(min);
        dialog.show();
    }

    private void showAvailTimePicker(boolean isFrom) {
        Calendar cal = isFrom ? availFromCal : availToCal;
        new TimePickerDialog(
                this,
                R.style.Theme_Velorent_PickerDialog,
                (view, hourOfDay, minute) -> {
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    cal.set(Calendar.MINUTE, minute);
                    cal.set(Calendar.SECOND, 0);
                    cal.set(Calendar.MILLISECOND, 0);
                    if (isFrom) tvHostAvailFromTime.setText(timeFmt.format(cal.getTime()));
                    else tvHostAvailToTime.setText(timeFmt.format(cal.getTime()));
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
        ).show();
    }

    private void onClickCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File photoFile = new File(getCacheDir(), "vehicle_" + System.currentTimeMillis() + ".jpg");
            cameraPhotoUri = FileProvider.getUriForFile(this, BuildConfig.APPLICATION_ID + ".fileprovider", photoFile);
            takePictureLauncher.launch(cameraPhotoUri);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void processVehiclePhoto(Uri uri) {
        tvHostPhotoStatus.setText("Optimizing photo...");
        tvHostPhotoStatus.setTextColor(ContextCompat.getColor(this, R.color.neon_blue));
        Glide.with(this).load(uri).centerCrop().into(ivHostPhotoPreview);

        executor.execute(() -> {
            String dataUri = ImageUtils.uriToCompressedDataUri(this, uri);
            mainHandler.post(() -> {
                if (dataUri != null) {
                    capturedPhotoBase64 = dataUri;
                    tvHostPhotoStatus.setText("Photo ready ✓");
                    tvHostPhotoStatus.setTextColor(ContextCompat.getColor(this, R.color.success));
                } else {
                    capturedPhotoBase64 = null;
                    tvHostPhotoStatus.setText("Failed to read photo. Try again.");
                    tvHostPhotoStatus.setTextColor(ContextCompat.getColor(this, R.color.error));
                }
            });
        });
    }

    private void onClickUseGps() {
        boolean fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (fine || coarse) {
            fetchCurrentLocation();
        } else {
            locationPermLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchCurrentLocation() {
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            Toast.makeText(this, "Location service unavailable", Toast.LENGTH_SHORT).show();
            return;
        }
        Location loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (loc == null) loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        if (loc == null) {
            Toast.makeText(this, "Turn on GPS and try again, or enter location manually.", Toast.LENGTH_SHORT).show();
            return;
        }

        final double lat = loc.getLatitude();
        final double lng = loc.getLongitude();
        executor.execute(() -> {
            String cityText = "";
            String addrText = "";
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> list = geocoder.getFromLocation(lat, lng, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    cityText = a.getLocality() != null ? a.getLocality() : (a.getSubAdminArea() != null ? a.getSubAdminArea() : "");
                    addrText = a.getAddressLine(0) != null ? a.getAddressLine(0) : "";
                }
            } catch (Exception ignored) {
            }
            final String finalCity = cityText;
            final String finalAddr = addrText.isEmpty()
                    ? String.format(Locale.US, "%.4f, %.4f", lat, lng)
                    : addrText;
            mainHandler.post(() -> {
                if (!finalCity.isEmpty()) etHostCity.setText(finalCity);
                etHostPickupAddress.setText(finalAddr);
                Toast.makeText(this, "Location filled from GPS", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void setupDarkSpinner(Spinner spinner, String[] items) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item_dark, items);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_dark);
        spinner.setAdapter(adapter);
    }

    private void bindProfileHeader() {
        String name = prefs.getString("userName", "User");
        String email = prefs.getString("userEmail", "");
        String phone = prefs.getString("userPhone", "");
        float avg = prefs.getFloat("ratingAverage", 0f);
        int count = prefs.getInt("ratingCount", 0);
        tvProfileName.setText(name);
        tvProfileEmail.setText(email);
        tvProfilePhone.setText(phone);
        tvProfileInitial.setText(UiUtils.safeInitial(name));
        tvProfileRating.setText(count > 0
                ? String.format(Locale.US, "★ %.1f Rating (%d %s)", avg, count, count == 1 ? "review" : "reviews")
                : "★ New Member • Complete rides to build rating");
    }

    private void refreshProfileRating() {
        ApiClient.getService().getMe(token).enqueue(new Callback<Models.AuthResponse>() {
            @Override
            public void onResponse(Call<Models.AuthResponse> call, Response<Models.AuthResponse> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().user != null) {
                    Models.User u = r.body().user;
                    prefs.edit()
                            .putString("userName", u.name)
                            .putString("userPhone", u.phone)
                            .putFloat("ratingAverage", (float) u.ratingAverage)
                            .putInt("ratingCount", u.ratingCount)
                            .apply();
                    bindProfileHeader();
                }
            }

            @Override
            public void onFailure(Call<Models.AuthResponse> call, Throwable t) {
            }
        });
    }

    private void switchMode(boolean host) {
        renterSection.setVisibility(host ? View.GONE : View.VISIBLE);
        hostSection.setVisibility(host ? View.VISIBLE : View.GONE);

        if (host) {
            UiUtils.styleSegmentButtons(this, btnHostMode, btnRenterMode);
            loadMyListings();
            loadHostBookings();
        } else {
            UiUtils.styleSegmentButtons(this, btnRenterMode, btnHostMode);
            loadBookings();
        }
    }

    private void showEditProfileDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etName = buildDarkInput("Full Name", prefs.getString("userName", ""), InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        EditText etPhone = buildDarkInput("Phone Number", prefs.getString("userPhone", ""), InputType.TYPE_CLASS_PHONE);
        container.addView(etName);
        container.addView(etPhone);

        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Edit Profile")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = etName.getText().toString().trim();
                    String newPhone = etPhone.getText().toString().trim();
                    if (newName.isEmpty() || newPhone.length() < 8) {
                        Toast.makeText(this, "Enter valid name and phone number", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, String> body = new HashMap<>();
                    body.put("name", newName);
                    body.put("phone", newPhone);

                    ApiClient.getService().updateMe(token, body).enqueue(new Callback<Models.AuthResponse>() {
                        @Override
                        public void onResponse(Call<Models.AuthResponse> call, Response<Models.AuthResponse> r) {
                            if (r.code() == 401) {
                                UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                                return;
                            }
                            if (r.isSuccessful() && r.body() != null && r.body().success && r.body().user != null) {
                                prefs.edit()
                                        .putString("userName", r.body().user.name)
                                        .putString("userPhone", r.body().user.phone)
                                        .apply();
                                bindProfileHeader();
                                Toast.makeText(ProfileActivity.this, "Profile updated", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(ProfileActivity.this,
                                        ApiClient.parseErrorMessage(r, "Update failed"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Models.AuthResponse> call, Throwable t) {
                            Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private EditText buildDarkInput(String hint, String value, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setInputType(inputType);
        et.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        et.setHintTextColor(ContextCompat.getColor(this, R.color.text_hint));
        et.setBackgroundResource(R.drawable.bg_input);
        int p = (int) (12 * getResources().getDisplayMetrics().density);
        et.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (10 * getResources().getDisplayMetrics().density);
        et.setLayoutParams(lp);
        return et;
    }

    private void showPrivacyDialog() {
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Velorent v" + BuildConfig.VERSION_NAME)
                .setMessage("Privacy & Data Policy:\n\n"
                        + "• We store your name, email, phone number, masked ID verification (DL / Aadhaar / PAN + protected upload), and booking history solely to operate vehicle rentals and host listings.\n"
                        + "• Passwords are encrypted with bcrypt and sessions use JWT over HTTPS.\n"
                        + "• Online payments are processed securely via Razorpay / UPI.\n"
                        + "• You can delete your vehicle listings or cancel bookings at any time.")
                .setPositiveButton("Close", null)
                .show();
    }

    private void loadBookings() {
        bookingsProgress.setVisibility(View.VISIBLE);
        tvNoBookings.setVisibility(View.GONE);
        ApiClient.getService().getUserBookings(token).enqueue(new Callback<Models.BookingsResponse>() {
            @Override
            public void onResponse(Call<Models.BookingsResponse> call, Response<Models.BookingsResponse> r) {
                bookingsProgress.setVisibility(View.GONE);
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().bookings != null) {
                    List<Models.Booking> list = r.body().bookings;
                    tvNoBookings.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    rvBookings.setAdapter(new BookingAdapter(ProfileActivity.this, list, false, new BookingActionListener() {
                        @Override public void onCancel(Models.Booking b) { confirmCancelBooking(b); }
                        @Override public void onComplete(Models.Booking b) { confirmCompleteRide(b, false); }
                        @Override public void onRate(Models.Booking b) { showFeedbackDialog(b, false); }
                    }));
                } else {
                    tvNoBookings.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<Models.BookingsResponse> call, Throwable t) {
                bookingsProgress.setVisibility(View.GONE);
                tvNoBookings.setVisibility(View.VISIBLE);
                Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadHostBookings() {
        ApiClient.getService().getHostBookings(token).enqueue(new Callback<Models.BookingsResponse>() {
            @Override
            public void onResponse(Call<Models.BookingsResponse> call, Response<Models.BookingsResponse> r) {
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().bookings != null) {
                    List<Models.Booking> list = r.body().bookings;
                    tvNoHostBookings.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    rvHostBookings.setAdapter(new BookingAdapter(ProfileActivity.this, list, true, new BookingActionListener() {
                        @Override public void onCancel(Models.Booking b) {}
                        @Override public void onComplete(Models.Booking b) { confirmCompleteRide(b, true); }
                        @Override public void onRate(Models.Booking b) { showFeedbackDialog(b, true); }
                    }));
                } else {
                    tvNoHostBookings.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<Models.BookingsResponse> call, Throwable t) {
                tvNoHostBookings.setVisibility(View.VISIBLE);
            }
        });
    }

    private void confirmCompleteRide(Models.Booking booking, boolean hostView) {
        String person = hostView
                ? (booking.renterName != null && !booking.renterName.isEmpty() ? booking.renterName : "the renter")
                : (booking.hostName != null && !booking.hostName.isEmpty() ? booking.hostName : "the host");
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Complete Ride")
                .setMessage("Mark your ride in " + (booking.vehicleName != null ? booking.vehicleName : "this vehicle")
                        + " as completed? You can rate " + person + " right after.")
                .setNegativeButton("Not Yet", null)
                .setPositiveButton("Complete Ride", (d, w) -> {
                    bookingsProgress.setVisibility(View.VISIBLE);
                    ApiClient.getService().completeBooking(token, booking.id).enqueue(new Callback<Models.BookingResponse>() {
                        @Override
                        public void onResponse(Call<Models.BookingResponse> call, Response<Models.BookingResponse> r) {
                            bookingsProgress.setVisibility(View.GONE);
                            if (r.code() == 401) {
                                UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                                return;
                            }
                            if (r.isSuccessful() && r.body() != null && r.body().success && r.body().booking != null) {
                                Toast.makeText(ProfileActivity.this, "Ride completed! Share your feedback.", Toast.LENGTH_SHORT).show();
                                if (hostView) {
                                    loadHostBookings();
                                    loadMyListings();
                                } else {
                                    loadBookings();
                                }
                                showFeedbackDialog(r.body().booking, hostView);
                            } else {
                                Toast.makeText(ProfileActivity.this,
                                        ApiClient.parseErrorMessage(r, "Could not complete ride"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Models.BookingResponse> call, Throwable t) {
                            bookingsProgress.setVisibility(View.GONE);
                            Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showFeedbackDialog(Models.Booking booking, boolean hostView) {
        String targetRole = hostView ? "Renter" : "Host";
        String targetName = hostView
                ? (booking.renterName != null && !booking.renterName.isEmpty() ? booking.renterName : "Renter")
                : (booking.hostName != null && !booking.hostName.isEmpty() ? booking.hostName : "Vehicle Host");

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * density);
        container.setPadding(pad, (int) (10 * density), pad, 0);

        TextView subtitle = new TextView(this);
        subtitle.setText((booking.vehicleName != null ? booking.vehicleName : "Ride") + " • Feedback for " + targetName);
        subtitle.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        subtitle.setTextSize(13f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.bottomMargin = (int) (12 * density);
        subtitle.setLayoutParams(subLp);
        container.addView(subtitle);

        RatingBar ratingBar = new RatingBar(this, null, android.R.attr.ratingBarStyle);
        ratingBar.setNumStars(5);
        ratingBar.setStepSize(1.0f);
        ratingBar.setRating(5.0f);
        ratingBar.setIsIndicator(false);
        ColorStateList goldTint = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.warning));
        ratingBar.setProgressTintList(goldTint);
        ratingBar.setSecondaryProgressTintList(goldTint);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rbLp.gravity = Gravity.CENTER_HORIZONTAL;
        ratingBar.setLayoutParams(rbLp);
        container.addView(ratingBar);

        TextView ratingCaption = new TextView(this);
        ratingCaption.setGravity(Gravity.CENTER);
        ratingCaption.setText("5 ★ — Excellent");
        ratingCaption.setTextColor(ContextCompat.getColor(this, R.color.neon_blue));
        ratingCaption.setTextSize(13f);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = (int) (6 * density);
        capLp.bottomMargin = (int) (12 * density);
        ratingCaption.setLayoutParams(capLp);
        container.addView(ratingCaption);

        String[] labels = {"Poor", "Fair", "Good", "Great", "Excellent"};
        ratingBar.setOnRatingBarChangeListener((bar, r, fromUser) -> {
            int stars = Math.max(1, Math.min(5, Math.round(r)));
            if (r < 1.0f) bar.setRating(1.0f);
            ratingCaption.setText(stars + " ★ — " + labels[stars - 1]);
        });

        EditText etComment = buildDarkInput("Write feedback about " + targetName + " (optional)", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etComment.setMinLines(3);
        etComment.setGravity(Gravity.TOP | Gravity.START);
        container.addView(etComment);

        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Rate " + targetRole + ": " + targetName)
                .setView(container)
                .setNegativeButton("Later", null)
                .setPositiveButton("Submit Feedback", (d, w) -> {
                    int stars = Math.max(1, Math.min(5, Math.round(ratingBar.getRating())));
                    String comment = etComment.getText().toString().trim();

                    Map<String, Object> body = new HashMap<>();
                    body.put("rating", stars);
                    body.put("comment", comment);
                    body.put("role", hostView ? "host_to_renter" : "renter_to_host");

                    ApiClient.getService().submitFeedback(token, booking.id, body)
                            .enqueue(new Callback<Models.FeedbackResponse>() {
                                @Override
                                public void onResponse(Call<Models.FeedbackResponse> call, Response<Models.FeedbackResponse> r) {
                                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                                        Toast.makeText(ProfileActivity.this, "Feedback submitted! Thank you.", Toast.LENGTH_SHORT).show();
                                        if (hostView) loadHostBookings();
                                        else loadBookings();
                                        refreshProfileRating();
                                    } else {
                                        Toast.makeText(ProfileActivity.this,
                                                ApiClient.parseErrorMessage(r, "Could not submit feedback"),
                                                Toast.LENGTH_LONG).show();
                                    }
                                }

                                @Override
                                public void onFailure(Call<Models.FeedbackResponse> call, Throwable t) {
                                    Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .show();
    }

    private void confirmCancelBooking(Models.Booking booking) {
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Cancel Booking")
                .setMessage("Cancel your booking for " + (booking.vehicleName != null ? booking.vehicleName : "this vehicle") + "?")
                .setNegativeButton("Keep Trip", null)
                .setPositiveButton("Cancel Trip", (d, w) -> {
                    bookingsProgress.setVisibility(View.VISIBLE);
                    ApiClient.getService().cancelBooking(token, booking.id).enqueue(new Callback<Models.BookingResponse>() {
                        @Override
                        public void onResponse(Call<Models.BookingResponse> call, Response<Models.BookingResponse> r) {
                            bookingsProgress.setVisibility(View.GONE);
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                Toast.makeText(ProfileActivity.this, "Booking cancelled", Toast.LENGTH_SHORT).show();
                                loadBookings();
                            } else {
                                Toast.makeText(ProfileActivity.this,
                                        ApiClient.parseErrorMessage(r, "Could not cancel booking"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Models.BookingResponse> call, Throwable t) {
                            bookingsProgress.setVisibility(View.GONE);
                            Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void loadMyListings() {
        ApiClient.getService().getMyListings(token).enqueue(new Callback<Models.VehiclesResponse>() {
            @Override
            public void onResponse(Call<Models.VehiclesResponse> call, Response<Models.VehiclesResponse> r) {
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().vehicles != null) {
                    List<Models.Vehicle> list = r.body().vehicles;
                    tvNoListings.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    rvMyListings.setAdapter(new HostListingAdapter(
                            ProfileActivity.this,
                            list,
                            ProfileActivity.this::toggleListing,
                            ProfileActivity.this::confirmDeleteListing));
                } else {
                    tvNoListings.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<Models.VehiclesResponse> call, Throwable t) {
                tvNoListings.setVisibility(View.VISIBLE);
            }
        });
    }

    private void toggleListing(Models.Vehicle v) {
        ApiClient.getService().toggleVehicle(token, v.id).enqueue(new Callback<Models.VehicleResponse>() {
            @Override
            public void onResponse(Call<Models.VehicleResponse> call, Response<Models.VehicleResponse> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    loadMyListings();
                } else {
                    Toast.makeText(ProfileActivity.this,
                            ApiClient.parseErrorMessage(r, "Could not update listing"),
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Models.VehicleResponse> call, Throwable t) {
                Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmDeleteListing(Models.Vehicle v) {
        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Delete Listing")
                .setMessage("Remove " + v.name + " from Velorent?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> ApiClient.getService().deleteVehicle(token, v.id)
                        .enqueue(new Callback<Models.GenericResponse>() {
                            @Override
                            public void onResponse(Call<Models.GenericResponse> call, Response<Models.GenericResponse> r) {
                                if (r.isSuccessful() && r.body() != null && r.body().success) {
                                    Toast.makeText(ProfileActivity.this, "Listing deleted", Toast.LENGTH_SHORT).show();
                                    loadMyListings();
                                } else {
                                    Toast.makeText(ProfileActivity.this,
                                            ApiClient.parseErrorMessage(r, "Could not delete listing"),
                                            Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onFailure(Call<Models.GenericResponse> call, Throwable t) {
                                Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    private void submitListing() {
        if (capturedPhotoBase64 == null || capturedPhotoBase64.isEmpty()) {
            Toast.makeText(this, "Please click or select a photo of your vehicle first", Toast.LENGTH_LONG).show();
            return;
        }

        String vName = etHostVehicleName.getText().toString().trim();
        String model = etHostModel.getText().toString().trim();
        String regNo = etHostRegistration.getText().toString().trim().toUpperCase(Locale.ROOT);
        String city = etHostCity.getText().toString().trim();
        String pickupAddr = etHostPickupAddress.getText().toString().trim();
        String pDay = etPriceDay.getText().toString().trim();
        String pHour = etPriceHour.getText().toString().trim();
        String depStr = etSecurityDeposit.getText().toString().trim();
        String seatsStr = etHostSeats.getText().toString().trim();
        String yearStr = etHostYear.getText().toString().trim();
        String mileage = etHostMileage.getText().toString().trim();
        String desc = etHostDescription.getText().toString().trim();
        String cat = spinnerCategory.getSelectedItem().toString();
        String fuel = spinnerFuelType.getSelectedItem().toString();
        String trans = spinnerTransmission.getSelectedItem().toString();

        boolean requireDay = !"hourly".equals(selectedBookingMode);
        boolean requireHour = !"daily".equals(selectedBookingMode);

        if (vName.isEmpty() || model.isEmpty() || regNo.length() < 4 || city.isEmpty() || pickupAddr.isEmpty()) {
            Toast.makeText(this, "Please fill in vehicle name, model, plate number, city, and pickup address", Toast.LENGTH_LONG).show();
            return;
        }
        if ((requireDay && pDay.isEmpty()) || (requireHour && pHour.isEmpty())) {
            Toast.makeText(this, "Enter the exact rental rate for your selected booking type", Toast.LENGTH_LONG).show();
            return;
        }
        if (!chkHostRcValid.isChecked() || !chkHostInsuranceValid.isChecked() || !chkHostTerms.isChecked()) {
            Toast.makeText(this, "Please confirm all Host Formalities (RC, Insurance, and Terms)", Toast.LENGTH_LONG).show();
            return;
        }

        long availFromMs = availFromCal.getTimeInMillis();
        long availToMs = availToCal.getTimeInMillis();
        if (availToMs - availFromMs < 60L * 60L * 1000L) {
            Toast.makeText(this, "Availability end date & time must be at least 1 hour after start", Toast.LENGTH_LONG).show();
            return;
        }

        double priceDay = 0;
        double priceHour = 0;
        double deposit = 0;
        int seats = 5;
        int year = 2024;
        try {
            if (requireDay) priceDay = Double.parseDouble(pDay);
            if (requireHour) priceHour = Double.parseDouble(pHour);
            if (!depStr.isEmpty()) deposit = Double.parseDouble(depStr);
            if (!seatsStr.isEmpty()) seats = Integer.parseInt(seatsStr);
            if (!yearStr.isEmpty()) year = Integer.parseInt(yearStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Enter valid numeric values for rates, deposit, seats, and year", Toast.LENGTH_SHORT).show();
            return;
        }

        if (requireDay && priceDay <= 0) {
            etPriceDay.setError("Daily rate must be > 0");
            return;
        }
        if (requireHour && priceHour <= 0) {
            etPriceHour.setError("Hourly rate must be > 0");
            return;
        }
        if (deposit < 0) {
            etSecurityDeposit.setError("Deposit cannot be negative");
            return;
        }

        String availFrom = tvHostAvailFromDate.getText() + ", " + tvHostAvailFromTime.getText();
        String availTo = tvHostAvailToDate.getText() + ", " + tvHostAvailToTime.getText();

        hostProgress.setVisibility(View.VISIBLE);
        btnSubmitListing.setEnabled(false);

        Map<String, Object> body = new HashMap<>();
        body.put("name", vName);
        body.put("model", model);
        body.put("registrationNumber", regNo);
        body.put("category", cat);
        body.put("fuelType", fuel);
        body.put("transmission", trans);
        body.put("seats", seats);
        body.put("year", year);
        body.put("mileage", mileage.isEmpty() ? "N/A" : mileage);
        body.put("city", city);
        body.put("pickupAddress", pickupAddr);
        body.put("availableFrom", availFrom);
        body.put("availableTo", availTo);
        body.put("availableFromMs", availFromMs);
        body.put("availableToMs", availToMs);
        body.put("allowedBookingType", selectedBookingMode);
        body.put("rcVerified", true);
        body.put("insuranceValid", true);
        body.put("pricePerDay", priceDay);
        body.put("pricePerHour", priceHour);
        body.put("securityDeposit", deposit);
        body.put("imageBase64", capturedPhotoBase64);
        body.put("description", desc);

        ApiClient.getService().createVehicle(token, body).enqueue(new Callback<Models.VehicleResponse>() {
            @Override
            public void onResponse(Call<Models.VehicleResponse> call, Response<Models.VehicleResponse> r) {
                hostProgress.setVisibility(View.GONE);
                btnSubmitListing.setEnabled(true);
                if (r.code() == 401) {
                    UiUtils.clearSessionAndGoAuth(ProfileActivity.this);
                    return;
                }
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    Toast.makeText(ProfileActivity.this, "Vehicle listed successfully!", Toast.LENGTH_SHORT).show();
                    clearHostForm();
                    loadMyListings();
                } else {
                    Toast.makeText(ProfileActivity.this,
                            ApiClient.parseErrorMessage(r, "Could not create listing"),
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Models.VehicleResponse> call, Throwable t) {
                hostProgress.setVisibility(View.GONE);
                btnSubmitListing.setEnabled(true);
                Toast.makeText(ProfileActivity.this, getString(R.string.network_error), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void clearHostForm() {
        capturedPhotoBase64 = null;
        ivHostPhotoPreview.setImageResource(R.drawable.ic_car_placeholder);
        tvHostPhotoStatus.setText("Tap Camera to click a live photo of your vehicle");
        tvHostPhotoStatus.setTextColor(ContextCompat.getColor(this, R.color.text_hint));
        etHostVehicleName.setText("");
        etHostModel.setText("");
        etHostRegistration.setText("");
        etHostCity.setText("");
        etHostPickupAddress.setText("");
        etPriceDay.setText("");
        etPriceHour.setText("");
        etSecurityDeposit.setText("");
        etHostMileage.setText("");
        etHostDescription.setText("");
        setHostBookingMode("both");
        initDefaultAvailability();
        chkHostRcValid.setChecked(false);
        chkHostInsuranceValid.setChecked(false);
        chkHostTerms.setChecked(false);
    }

    interface BookingActionListener {
        void onCancel(Models.Booking booking);
        void onComplete(Models.Booking booking);
        void onRate(Models.Booking booking);
    }

    interface HostActionListener {
        void onAction(Models.Vehicle vehicle);
    }

    static class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.VH> {

        private final Context context;
        private final List<Models.Booking> data;
        private final boolean hostView;
        private final BookingActionListener actionListener;

        BookingAdapter(Context ctx, List<Models.Booking> data, boolean hostView, BookingActionListener actionListener) {
            this.context = ctx;
            this.data = data;
            this.hostView = hostView;
            this.actionListener = actionListener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_booking_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Models.Booking b = data.get(pos);
            String shortId = (b.id != null)
                    ? b.id.substring(0, Math.min(8, b.id.length())).toUpperCase(Locale.ROOT)
                    : "BOOKING";
            h.tvId.setText("#" + shortId);
            h.tvVehicle.setText(b.vehicleName != null ? b.vehicleName : "Vehicle");
            h.tvDates.setText(b.pickupDate + " – " + b.dropoffDate);
            h.tvPickup.setText("Pickup: " + (b.pickupAddress != null && !b.pickupAddress.isEmpty() ? b.pickupAddress : b.vehicleCity));
            String payLabel = (b.paymentMethod != null ? b.paymentMethod : "Paid")
                    + (b.paymentId != null && !b.paymentId.isEmpty() ? " • " + b.paymentId : "");
            h.tvPaymentInfo.setText("Paid via " + payLabel);

            String idInfo = (b.idProofMasked != null && !b.idProofMasked.isEmpty())
                    ? " • " + (b.idProofType != null ? b.idProofType : "ID") + " (" + b.idProofMasked + ")"
                    : "";
            if (hostView) {
                String renter = (b.renterName != null && !b.renterName.isEmpty()) ? b.renterName : "Renter";
                h.tvPartner.setText("Renter: " + renter + idInfo);
            } else {
                String host = (b.hostName != null && !b.hostName.isEmpty()) ? b.hostName : "Vehicle Host";
                h.tvPartner.setText("Host: " + host + idInfo);
            }
            h.tvTotal.setText(UiUtils.formatInr(b.totalAmount));

            boolean confirmed = "confirmed".equalsIgnoreCase(b.status);
            boolean completed = "completed".equalsIgnoreCase(b.status);

            if (confirmed) {
                h.tvStatus.setText("Confirmed");
                h.tvStatus.setBackgroundResource(R.drawable.bg_badge_available);
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.success));
                h.btnComplete.setVisibility(View.VISIBLE);
                h.btnComplete.setText("✓ Complete Ride");
                h.btnComplete.setOnClickListener(v -> actionListener.onComplete(b));
                h.btnCancel.setVisibility(hostView ? View.GONE : View.VISIBLE);
                h.btnCancel.setOnClickListener(v -> actionListener.onCancel(b));
                h.tvFeedbackSummary.setVisibility(View.GONE);
            } else if (completed) {
                h.tvStatus.setText("Completed");
                h.tvStatus.setBackgroundResource(R.drawable.bg_chip_active);
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.neon_blue));
                h.btnCancel.setVisibility(View.GONE);

                boolean alreadyRated = hostView ? b.hostRatedRenter : b.renterRatedHost;
                if (alreadyRated) {
                    int myStars = hostView ? b.hostToRenterRating : b.renterToHostRating;
                    String myComment = hostView ? b.hostToRenterComment : b.renterToHostComment;
                    h.btnComplete.setVisibility(View.GONE);
                    h.tvFeedbackSummary.setVisibility(View.VISIBLE);
                    h.tvFeedbackSummary.setText("✓ Feedback sent: ★" + myStars
                            + (myComment != null && !myComment.isEmpty() ? " — \"" + myComment + "\"" : ""));
                } else {
                    h.tvFeedbackSummary.setVisibility(View.GONE);
                    h.btnComplete.setVisibility(View.VISIBLE);
                    h.btnComplete.setText(hostView ? "★ Rate Renter" : "★ Rate Host");
                    h.btnComplete.setOnClickListener(v -> actionListener.onRate(b));
                }
            } else {
                h.tvStatus.setText("Cancelled");
                h.tvStatus.setBackgroundResource(R.drawable.bg_badge_booked);
                h.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.error));
                h.btnComplete.setVisibility(View.GONE);
                h.btnCancel.setVisibility(View.GONE);
                h.tvFeedbackSummary.setVisibility(View.GONE);
            }
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvId, tvVehicle, tvDates, tvPickup, tvPaymentInfo, tvPartner, tvFeedbackSummary, tvTotal, tvStatus;
            Button btnComplete, btnCancel;

            VH(View v) {
                super(v);
                tvId = v.findViewById(R.id.tvBookingId);
                tvVehicle = v.findViewById(R.id.tvBookingVehicle);
                tvDates = v.findViewById(R.id.tvBookingDates);
                tvPickup = v.findViewById(R.id.tvBookingPickup);
                tvPaymentInfo = v.findViewById(R.id.tvBookingPaymentInfo);
                tvPartner = v.findViewById(R.id.tvBookingPartner);
                tvFeedbackSummary = v.findViewById(R.id.tvBookingFeedbackSummary);
                tvTotal = v.findViewById(R.id.tvBookingTotal);
                tvStatus = v.findViewById(R.id.tvBookingStatus);
                btnComplete = v.findViewById(R.id.btnCompleteBooking);
                btnCancel = v.findViewById(R.id.btnCancelBooking);
            }
        }
    }

    static class HostListingAdapter extends RecyclerView.Adapter<HostListingAdapter.VH> {

        private final Context context;
        private final List<Models.Vehicle> data;
        private final HostActionListener toggleListener;
        private final HostActionListener deleteListener;

        HostListingAdapter(Context ctx, List<Models.Vehicle> data,
                           HostActionListener toggleListener, HostActionListener deleteListener) {
            this.context = ctx;
            this.data = data;
            this.toggleListener = toggleListener;
            this.deleteListener = deleteListener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_host_listing, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Models.Vehicle v = data.get(pos);
            h.tvName.setText(v.name);
            String plate = (v.registrationNumber != null && !v.registrationNumber.isEmpty())
                    ? " • " + v.registrationNumber : "";
            String mode = v.getNormalizedBookingType();
            String rateLabel = "hourly".equals(mode)
                    ? UiUtils.formatInr(v.pricePerHour) + "/hr"
                    : ("daily".equals(mode)
                            ? UiUtils.formatInr(v.pricePerDay) + "/day"
                            : UiUtils.formatInr(v.pricePerDay) + "/day • " + UiUtils.formatInr(v.pricePerHour) + "/hr");
            String scheduleLine = (v.availableFrom != null && !v.availableFrom.isEmpty() && v.availableTo != null && !v.availableTo.isEmpty())
                    ? "\nSchedule (" + v.getBookingTypeLabel() + "): " + v.availableFrom + " → " + v.availableTo
                    : "\nMode: " + v.getBookingTypeLabel();
            h.tvMeta.setText(v.category + " • " + v.city + plate + " • " + rateLabel + scheduleLine);
            h.tvStatus.setText(v.isAvailable ? R.string.available : R.string.booked);
            h.tvStatus.setBackgroundResource(v.isAvailable
                    ? R.drawable.bg_badge_available
                    : R.drawable.bg_badge_booked);
            h.tvStatus.setTextColor(ContextCompat.getColor(context,
                    v.isAvailable ? R.color.success : R.color.error));

            h.btnToggle.setText(v.isAvailable ? "Pause Listing" : "Mark Available");
            h.btnToggle.setOnClickListener(vw -> toggleListener.onAction(v));
            h.btnDelete.setOnClickListener(vw -> deleteListener.onAction(v));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvMeta, tvStatus;
            Button btnToggle, btnDelete;

            VH(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvHostItemName);
                tvMeta = v.findViewById(R.id.tvHostItemMeta);
                tvStatus = v.findViewById(R.id.tvHostItemStatus);
                btnToggle = v.findViewById(R.id.btnToggleListing);
                btnDelete = v.findViewById(R.id.btnDeleteListing);
            }
        }
    }
}
