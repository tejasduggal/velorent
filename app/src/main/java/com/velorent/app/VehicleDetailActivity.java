package com.velorent.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VehicleDetailActivity extends AppCompatActivity {

    private boolean isDailyMode = true;
    private boolean isAvailable = true;
    private boolean isOfflineDemo = false;
    private double pricePerDay, pricePerHour;
    private String vehicleId, name, model, category, fuelType, transmission, mileage, city, description, imageUrl;
    private int seats, year;

    private ImageView ivImage;
    private TextView tvName, tvCategory, tvLocation, tvAvailability;
    private TextView tvFuel, tvSeats, tvTrans, tvMileage, tvYear, tvCity, tvDescription;
    private TextView tvPrice, tvPricePer;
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
        description = in.getStringExtra("description");
        pricePerDay = in.getDoubleExtra("pricePerDay", 0);
        pricePerHour = in.getDoubleExtra("pricePerHour", 0);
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
        tvPrice = findViewById(R.id.tvDetailPrice);
        tvPricePer = findViewById(R.id.tvDetailPricePer);
        btnDaily = findViewById(R.id.btnDailyDetail);
        btnHourly = findViewById(R.id.btnHourlyDetail);
        btnBookNow = findViewById(R.id.btnBookNowDetail);

        // btnBack is a TextView in layout – bind as View to avoid ClassCastException
        View btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        bindDetails();

        btnDaily.setOnClickListener(v -> {
            isDailyMode = true;
            UiUtils.styleSegmentButtons(this, btnDaily, btnHourly);
            updatePriceDisplay();
        });

        btnHourly.setOnClickListener(v -> {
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
            intent.putExtra("pricePerDay", pricePerDay);
            intent.putExtra("pricePerHour", pricePerHour > 0 ? pricePerHour : Math.round(pricePerDay / 6.0));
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
                    description = v.description;
                    pricePerDay = v.pricePerDay;
                    pricePerHour = v.pricePerHour;
                    imageUrl = v.imageUrl;
                    isAvailable = v.isAvailable;
                    bindDetails();
                }
            }

            @Override
            public void onFailure(Call<Models.VehicleResponse> call, Throwable t) {
                // Keep intent data if offline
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

        btnBookNow.setEnabled(isAvailable);
        btnBookNow.setAlpha(isAvailable ? 1.0f : 0.5f);
        btnBookNow.setText(isAvailable ? getString(R.string.book_now) : "Currently Booked");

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
        double activeRate = isDailyMode
                ? pricePerDay
                : (pricePerHour > 0 ? pricePerHour : Math.round(pricePerDay / 6.0));
        tvPrice.setText(UiUtils.formatInr(activeRate));
        tvPricePer.setText(isDailyMode ? "per day" : "per hour");
    }
}
