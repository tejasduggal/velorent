package com.velorent.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VehicleDetailActivity extends AppCompatActivity {

    private boolean isDailyMode = true;
    private boolean isAvailable = true;
    private boolean isOfflineDemo = false;
    private boolean rcVerified = false;
    private boolean insuranceValid = false;
    private double pricePerDay, pricePerHour, securityDeposit, hostRatingAverage;
    private long availableFromMs, availableToMs;
    private String vehicleId, name, model, category, fuelType, transmission, mileage, city, description, imageUrl;
    private String pickupAddress, registrationNumber, availableFrom, availableTo, allowedBookingType, hostName;
    private int seats, year, hostRatingCount;

    private ImageView ivImage;
    private TextView tvName, tvCategory, tvLocation, tvAvailability;
    private TextView tvFuel, tvSeats, tvTrans, tvMileage, tvYear, tvCity, tvDescription;
    private TextView tvPickupAddress, tvAvailabilityWindow, tvBookingMode, tvDeposit, tvRegNumber, tvHostRating, tvVerifiedBadge, tvBookingNotice;
    private TextView tvPrice, tvPricePer;
    private LinearLayout layoutDetailReviews, containerDetailReviews;
    private Button btnDaily, btnHourly, btnBookNow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vehicle_detail);

        Intent in = getIntent();
        vehicleId = in.getStringExtra("vehicleId");
        name = in.getStringExtra("vehicleName");
        model = in.getStringExtra("model");
        category = in.getStringExtra("category");
        fuelType = in.getStringExtra("fuelType");
        seats = in.getIntExtra("seats", 5);
        transmission = in.getStringExtra("transmission");
        mileage = in.getStringExtra("mileage");
        year = in.getIntExtra("year", 2023);
        city = in.getStringExtra("city");
        pickupAddress = in.getStringExtra("pickupAddress");
        registrationNumber = in.getStringExtra("registrationNumber");
        availableFrom = in.getStringExtra("availableFrom");
        availableTo = in.getStringExtra("availableTo");
        availableFromMs = in.getLongExtra("availableFromMs", 0L);
        availableToMs = in.getLongExtra("availableToMs", 0L);
        allowedBookingType = in.getStringExtra("allowedBookingType");
        if (allowedBookingType == null || allowedBookingType.isEmpty()) allowedBookingType = "both";
        rcVerified = in.getBooleanExtra("rcVerified", false);
        insuranceValid = in.getBooleanExtra("insuranceValid", false);
        description = in.getStringExtra("description");
        pricePerDay = in.getDoubleExtra("pricePerDay", 0);
        pricePerHour = in.getDoubleExtra("pricePerHour", 0);
        securityDeposit = in.getDoubleExtra("securityDeposit", 0);
        hostName = in.getStringExtra("hostName");
        hostRatingAverage = in.getDoubleExtra("hostRatingAverage", 0);
        hostRatingCount = in.getIntExtra("hostRatingCount", 0);
        imageUrl = in.getStringExtra("imageUrl");
        isAvailable = in.getBooleanExtra("isAvailable", true);
        isOfflineDemo = in.getBooleanExtra("isOfflineDemo", false);

        ivImage = findViewById(R.id.ivDetailImage);
        tvName = findViewById(R.id.tvDetailName);
        tvCategory = findViewById(R.id.tvDetailCategory);
        tvLocation = findViewById(R.id.tvDetailLocation);
        tvAvailability = findViewById(R.id.tvDetailAvailability);
        tvFuel = findViewById(R.id.tvDetailFuel);
        tvSeats = findViewById(R.id.tvDetailSeats);
        tvTrans = findViewById(R.id.tvDetailTransmission);
        tvMileage = findViewById(R.id.tvDetailMileage);
        tvYear = findViewById(R.id.tvDetailYear);
        tvCity = findViewById(R.id.tvDetailCity);
        tvDescription = findViewById(R.id.tvDetailDescription);
        tvPickupAddress = findViewById(R.id.tvDetailPickupAddress);
        tvAvailabilityWindow = findViewById(R.id.tvDetailAvailabilityWindow);
        tvBookingMode = findViewById(R.id.tvDetailBookingMode);
        tvDeposit = findViewById(R.id.tvDetailDeposit);
        tvRegNumber = findViewById(R.id.tvDetailRegNumber);
        tvHostRating = findViewById(R.id.tvDetailHostRating);
        tvVerifiedBadge = findViewById(R.id.tvDetailVerifiedBadge);
        tvBookingNotice = findViewById(R.id.tvDetailBookingNotice);
        tvPrice = findViewById(R.id.tvDetailPrice);
        tvPricePer = findViewById(R.id.tvDetailPricePer);
        layoutDetailReviews = findViewById(R.id.layoutDetailReviews);
        containerDetailReviews = findViewById(R.id.containerDetailReviews);
        btnDaily = findViewById(R.id.btnDailyDetail);
        btnHourly = findViewById(R.id.btnHourlyDetail);
        btnBookNow = findViewById(R.id.btnBookNowDetail);

        View btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        bindDetails();

        btnDaily.setOnClickListener(v -> {
            if (!PriceCalculator.isBookingTypeAllowed(allowedBookingType, true)) {
                Toast.makeText(this, "Host allows Hourly bookings only for this schedule", Toast.LENGTH_SHORT).show();
                return;
            }
            isDailyMode = true;
            UiUtils.styleSegmentButtons(this, btnDaily, btnHourly);
            updatePriceDisplay();
        });

        btnHourly.setOnClickListener(v -> {
            if (!PriceCalculator.isBookingTypeAllowed(allowedBookingType, false)) {
                Toast.makeText(this, "Host allows Daily bookings only for this schedule", Toast.LENGTH_SHORT).show();
                return;
            }
            isDailyMode = false;
            UiUtils.styleSegmentButtons(this, btnHourly, btnDaily);
            updatePriceDisplay();
        });

        btnBookNow.setOnClickListener(v -> {
            if (isOfflineDemo) {
                Toast.makeText(this, "Preview only: connect to the backend server to book live vehicles.", Toast.LENGTH_LONG).show();
                return;
            }
            if (!isAvailable) {
                Toast.makeText(this, "This vehicle is currently booked.", Toast.LENGTH_SHORT).show();
                return;
            }
            SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
            String token = prefs.getString("token", null);
            if (token == null || token.isEmpty()) {
                startActivity(new Intent(this, AuthActivity.class));
                return;
            }
            Intent intent = new Intent(this, BookingActivity.class);
            intent.putExtra("vehicleId", vehicleId);
            intent.putExtra("vehicleName", name);
            intent.putExtra("category", category);
            intent.putExtra("city", city);
            intent.putExtra("pickupAddress", pickupAddress);
            intent.putExtra("availableFrom", availableFrom);
            intent.putExtra("availableTo", availableTo);
            intent.putExtra("availableFromMs", availableFromMs);
            intent.putExtra("availableToMs", availableToMs);
            intent.putExtra("allowedBookingType", allowedBookingType);
            intent.putExtra("pricePerDay", pricePerDay);
            intent.putExtra("pricePerHour", pricePerHour);
            intent.putExtra("securityDeposit", securityDeposit);
            intent.putExtra("durationType", isDailyMode ? "daily" : "hourly");
            startActivity(intent);
        });

        if (!isOfflineDemo && vehicleId != null && !vehicleId.isEmpty()) {
            refreshFromServer();
        }
    }

    private void refreshFromServer() {
        ApiClient.getService().getVehicle(vehicleId).enqueue(new Callback<Models.VehicleResponse>() {
            @Override
            public void onResponse(Call<Models.VehicleResponse> call, Response<Models.VehicleResponse> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().vehicle != null) {
                    Models.Vehicle v = r.body().vehicle;
                    name = v.name;
                    model = v.model;
                    category = v.category;
                    fuelType = v.fuelType;
                    seats = v.seats;
                    transmission = v.transmission;
                    mileage = v.mileage;
                    year = v.year;
                    city = v.city;
                    pickupAddress = v.pickupAddress;
                    registrationNumber = v.registrationNumber;
                    availableFrom = v.availableFrom;
                    availableTo = v.availableTo;
                    availableFromMs = v.availableFromMs;
                    availableToMs = v.availableToMs;
                    allowedBookingType = v.getNormalizedBookingType();
                    rcVerified = v.rcVerified;
                    insuranceValid = v.insuranceValid;
                    description = v.description;
                    pricePerDay = v.pricePerDay;
                    pricePerHour = v.pricePerHour;
                    securityDeposit = v.securityDeposit;
                    hostName = v.hostName;
                    hostRatingAverage = v.hostRatingAverage;
                    hostRatingCount = v.hostRatingCount;
                    imageUrl = v.imageUrl;
                    isAvailable = v.isAvailable;
                    bindDetails();
                    bindReviews(r.body().reviews);
                }
            }

            @Override
            public void onFailure(Call<Models.VehicleResponse> call, Throwable t) {
            }
        });
    }

    private void bindDetails() {
        tvName.setText(name != null ? name : "Vehicle");
        tvCategory.setText(category != null ? category : "Car");
        String subtitle = (model != null && !model.isEmpty() ? model + " • " : "") + (city != null ? city : "");
        tvLocation.setText(subtitle);

        tvAvailability.setText(isAvailable ? R.string.available : R.string.booked);
        tvAvailability.setBackgroundResource(isAvailable
                ? R.drawable.bg_badge_available
                : R.drawable.bg_badge_booked);
        tvAvailability.setTextColor(ContextCompat.getColor(this,
                isAvailable ? R.color.success : R.color.error));

        tvFuel.setText(fuelType != null && !fuelType.isEmpty() ? fuelType : "Petrol");
        tvSeats.setText(seats + " Seats");
        tvTrans.setText(transmission != null && !transmission.isEmpty() ? transmission : "Manual");
        tvMileage.setText(mileage != null && !mileage.isEmpty() ? mileage : "N/A");
        tvYear.setText(String.valueOf(year));
        tvCity.setText(city != null ? city : "-");
        tvDescription.setText(description != null && !description.isEmpty()
                ? description
                : "Well-maintained vehicle ready for city and highway trips.");

        String pickupText = (pickupAddress != null && !pickupAddress.isEmpty())
                ? pickupAddress
                : (city != null ? city : "Verified Pickup Point");
        tvPickupAddress.setText("Pickup: " + pickupText);

        String windowText = (availableFrom != null && !availableFrom.isEmpty()
                && availableTo != null && !availableTo.isEmpty())
                ? availableFrom + "  →  " + availableTo
                : "Flexible Pick-up Schedule";
        tvAvailabilityWindow.setText("Schedule: " + windowText);
        tvBookingMode.setText("Booking Mode: " + UiUtils.formatBookingTypeLabel(allowedBookingType));

        if (securityDeposit > 0) {
            tvDeposit.setVisibility(View.VISIBLE);
            tvDeposit.setText("Refundable Deposit (set by host): " + UiUtils.formatInr(securityDeposit));
        } else {
            tvDeposit.setVisibility(View.GONE);
        }

        boolean allowDaily = PriceCalculator.isBookingTypeAllowed(allowedBookingType, true);
        boolean allowHourly = PriceCalculator.isBookingTypeAllowed(allowedBookingType, false);
        btnDaily.setEnabled(allowDaily);
        btnDaily.setAlpha(allowDaily ? 1.0f : 0.35f);
        btnHourly.setEnabled(allowHourly);
        btnHourly.setAlpha(allowHourly ? 1.0f : 0.35f);

        if (!allowDaily) {
            isDailyMode = false;
            UiUtils.styleSegmentButtons(this, btnHourly, btnDaily);
            tvBookingNotice.setText("Host set this vehicle for Hourly bookings only in this schedule.");
        } else if (!allowHourly) {
            isDailyMode = true;
            UiUtils.styleSegmentButtons(this, btnDaily, btnHourly);
            tvBookingNotice.setText("Host set this vehicle for Daily bookings only in this schedule.");
        } else {
            UiUtils.styleSegmentButtons(this, isDailyMode ? btnDaily : btnHourly, isDailyMode ? btnHourly : btnDaily);
            tvBookingNotice.setText("Host rates: " + UiUtils.formatInr(pricePerDay) + "/day or "
                    + UiUtils.formatInr(pricePerHour) + "/hr");
        }

        boolean scheduleExpired = availableToMs > 0L && availableToMs <= System.currentTimeMillis();
        boolean bookable = isAvailable && !scheduleExpired;

        tvRegNumber.setText(registrationNumber != null && !registrationNumber.isEmpty()
                ? "Plate / RC: " + registrationNumber
                : "Plate / RC: Verified");

        String hName = (hostName != null && !hostName.isEmpty()) ? hostName : "Velorent Host";
        String hRating = hostRatingCount > 0
                ? String.format(Locale.US, " • ★ %.1f (%d)", hostRatingAverage, hostRatingCount)
                : " • New Host";
        tvHostRating.setText("Host: " + hName + hRating);

        boolean verified = rcVerified && insuranceValid;
        tvVerifiedBadge.setText(verified ? "RC & Insured" : "Standard");
        tvVerifiedBadge.setBackgroundResource(verified ? R.drawable.bg_badge_available : R.drawable.bg_chip_active);
        tvVerifiedBadge.setTextColor(ContextCompat.getColor(this, verified ? R.color.success : R.color.neon_blue));

        btnBookNow.setEnabled(bookable);
        btnBookNow.setAlpha(bookable ? 1.0f : 0.5f);
        btnBookNow.setText(scheduleExpired ? "Schedule Ended"
                : (isAvailable ? getString(R.string.book_now) : "Currently Booked"));

        updatePriceDisplay();

        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_car_placeholder)
                    .error(R.drawable.ic_car_placeholder)
                    .centerCrop()
                    .into(ivImage);
        } else {
            ivImage.setImageResource(R.drawable.ic_car_placeholder);
        }
    }

    private void updatePriceDisplay() {
        double activeRate = isDailyMode ? pricePerDay : pricePerHour;
        tvPrice.setText(UiUtils.formatInr(activeRate));
        tvPricePer.setText(isDailyMode ? "per day" : "per hour");
    }

    private void bindReviews(List<Models.Review> reviews) {
        containerDetailReviews.removeAllViews();
        if (reviews == null || reviews.isEmpty()) {
            layoutDetailReviews.setVisibility(View.GONE);
            return;
        }
        layoutDetailReviews.setVisibility(View.VISIBLE);
        int limit = Math.min(3, reviews.size());
        for (int i = 0; i < limit; i++) {
            Models.Review rev = reviews.get(i);
            TextView tv = new TextView(this);
            String who = (rev.fromUserName != null && !rev.fromUserName.isEmpty()) ? rev.fromUserName : "Rider";
            String msg = (rev.comment != null && !rev.comment.isEmpty()) ? " — \"" + rev.comment + "\"" : "";
            tv.setText("★ " + rev.rating + " by " + who + msg);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tv.setTextSize(12f);
            tv.setPadding(0, 4, 0, 6);
            containerDetailReviews.addView(tv);
        }
    }
}
