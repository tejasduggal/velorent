package com.velorent.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeActivity extends AppCompatActivity {

    private RecyclerView rvVehicles;
    private TextView tvEmptyVehicles, tvGreeting, tvAvatarInitial;
    private LinearLayout offlineBanner;
    private SwipeRefreshLayout swipeRefresh;
    private BottomNavigationView bottomNav;
    private VehicleAdapter adapter;
    private List<Models.Vehicle> allVehicles = new ArrayList<>();
    private String activeCategory = "All";

    private TextView chipAll, chipSedan, chipSuv, chipLuxury, chipCompact, chipEV;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        rvVehicles = findViewById(R.id.rvVehicles);
        tvEmptyVehicles = findViewById(R.id.tvEmptyVehicles);
        tvGreeting = findViewById(R.id.tvGreeting);
        tvAvatarInitial = findViewById(R.id.tvAvatarInitial);
        offlineBanner = findViewById(R.id.offlineBanner);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        bottomNav = findViewById(R.id.bottomNav);

        chipAll = findViewById(R.id.chipAll);
        chipSedan = findViewById(R.id.chipSedan);
        chipSuv = findViewById(R.id.chipSuv);
        chipLuxury = findViewById(R.id.chipLuxury);
        chipCompact = findViewById(R.id.chipCompact);
        chipEV = findViewById(R.id.chipEV);

        swipeRefresh.setColorSchemeResources(R.color.neon_blue, R.color.neon_purple);
        swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.bg_card);
        swipeRefresh.setOnRefreshListener(this::fetchVehicles);

        findViewById(R.id.btnRetryServer).setOnClickListener(v -> {
            swipeRefresh.setRefreshing(true);
            fetchVehicles();
        });

        tvAvatarInitial.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProfileActivity.class);
            intent.putExtra("tab", "profile");
            startActivity(intent);
        });

        adapter = new VehicleAdapter(this, new ArrayList<>());
        rvVehicles.setLayoutManager(new GridLayoutManager(this, 2));
        rvVehicles.setAdapter(adapter);

        setupChipListeners();

        EditText etSearch = findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { filterVehicles(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) return true;
            Intent intent = new Intent(this, ProfileActivity.class);
            if (id == R.id.nav_bookings) intent.putExtra("tab", "bookings");
            else if (id == R.id.nav_host) intent.putExtra("tab", "host");
            else if (id == R.id.nav_profile) intent.putExtra("tab", "profile");
            startActivity(intent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            return false;
        });

        refreshHeaderUser();
        fetchVehicles();
    }

    @Override
    protected void onResume() {
        super.onResume();
        bottomNav.setSelectedItemId(R.id.nav_home);
        refreshHeaderUser();
        fetchVehicles();
    }

    private void refreshHeaderUser() {
        SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
        String name = prefs.getString("userName", "Traveller");
        tvGreeting.setText("Hello, " + UiUtils.firstName(name));
        tvAvatarInitial.setText(UiUtils.safeInitial(name));
    }

    private void fetchVehicles() {
        ApiClient.getService().getAllVehicles(true).enqueue(new Callback<Models.VehiclesResponse>() {
            @Override
            public void onResponse(Call<Models.VehiclesResponse> call, Response<Models.VehiclesResponse> r) {
                swipeRefresh.setRefreshing(false);
                if (r.isSuccessful() && r.body() != null && r.body().success && r.body().vehicles != null) {
                    offlineBanner.setVisibility(View.GONE);
                    allVehicles = r.body().vehicles;
                    applyFilter();
                } else {
                    showOfflinePreview();
                }
            }

            @Override
            public void onFailure(Call<Models.VehiclesResponse> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                showOfflinePreview();
            }
        });
    }

    private void showOfflinePreview() {
        offlineBanner.setVisibility(View.VISIBLE);
        allVehicles = new ArrayList<>();
        allVehicles.add(makeDemoVehicle("preview-1", "Maruti Swift", "Swift VXI 2023", "Compact", "Petrol", 5, "Manual", "22 km/l", 2023, "Mumbai", 900, 150));
        allVehicles.add(makeDemoVehicle("preview-2", "Hyundai Creta", "Creta SX 2022", "SUV", "Diesel", 5, "Automatic", "17 km/l", 2022, "Delhi", 1800, 300));
        allVehicles.add(makeDemoVehicle("preview-3", "Honda City", "City ZX 2023", "Sedan", "Petrol", 5, "Automatic", "18 km/l", 2023, "Bangalore", 1400, 220));
        allVehicles.add(makeDemoVehicle("preview-4", "Tata Nexon EV", "Nexon EV Prime", "Electric", "Electric", 5, "Automatic", "312 km range", 2023, "Pune", 1600, 260));
        allVehicles.add(makeDemoVehicle("preview-5", "Mercedes C-Class", "C 200 2022", "Luxury", "Petrol", 5, "Automatic", "14 km/l", 2022, "Mumbai", 7000, 1200));
        allVehicles.add(makeDemoVehicle("preview-6", "Toyota Fortuner", "Fortuner Legender", "SUV", "Diesel", 7, "Automatic", "12 km/l", 2022, "Hyderabad", 3500, 600));
        applyFilter();
    }

    private Models.Vehicle makeDemoVehicle(String id, String name, String model, String cat,
                                           String fuel, int seats, String trans, String mil,
                                           int year, String city, double day, double hour) {
        Models.Vehicle v = new Models.Vehicle();
        v.id = id;
        v.name = name;
        v.model = model;
        v.category = cat;
        v.fuelType = fuel;
        v.seats = seats;
        v.transmission = trans;
        v.mileage = mil;
        v.year = year;
        v.city = city;
        v.pricePerDay = day;
        v.pricePerHour = hour;
        v.allowedBookingType = "both";
        v.isAvailable = true;
        v.isOfflineDemo = true;
        v.description = "Preview vehicle in " + city + ". Connect to the server to book live fleet vehicles.";
        return v;
    }

    private void setupChipListeners() {
        chipAll.setOnClickListener(v -> { activeCategory = "All"; applyFilter(); updateChipUI(chipAll); });
        chipSedan.setOnClickListener(v -> { activeCategory = "Sedan"; applyFilter(); updateChipUI(chipSedan); });
        chipSuv.setOnClickListener(v -> { activeCategory = "SUV"; applyFilter(); updateChipUI(chipSuv); });
        chipLuxury.setOnClickListener(v -> { activeCategory = "Luxury"; applyFilter(); updateChipUI(chipLuxury); });
        chipCompact.setOnClickListener(v -> { activeCategory = "Compact"; applyFilter(); updateChipUI(chipCompact); });
        chipEV.setOnClickListener(v -> { activeCategory = "Electric"; applyFilter(); updateChipUI(chipEV); });
    }

    private void updateChipUI(TextView selected) {
        TextView[] all = {chipAll, chipSedan, chipSuv, chipLuxury, chipCompact, chipEV};
        for (TextView chip : all) {
            chip.setBackgroundResource(R.drawable.bg_card);
            chip.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
        selected.setBackgroundResource(R.drawable.bg_chip_active);
        selected.setTextColor(ContextCompat.getColor(this, R.color.neon_blue));
    }

    private void filterVehicles(String query) {
        if (allVehicles == null) return;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Models.Vehicle> filtered = new ArrayList<>();
        for (Models.Vehicle v : allVehicles) {
            boolean catMatch = activeCategory.equals("All") ||
                    (v.category != null && v.category.equalsIgnoreCase(activeCategory));
            boolean qMatch = q.isEmpty() ||
                    (v.name != null && v.name.toLowerCase(Locale.ROOT).contains(q)) ||
                    (v.city != null && v.city.toLowerCase(Locale.ROOT).contains(q)) ||
                    (v.model != null && v.model.toLowerCase(Locale.ROOT).contains(q)) ||
                    v.getBookingTypeLabel().toLowerCase(Locale.ROOT).contains(q);
            if (catMatch && qMatch) filtered.add(v);
        }
        adapter.setData(filtered);
        tvEmptyVehicles.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void applyFilter() {
        EditText etSearch = findViewById(R.id.etSearch);
        filterVehicles(etSearch.getText().toString());
    }

    static class VehicleAdapter extends RecyclerView.Adapter<VehicleAdapter.VH> {

        private final Context context;
        private List<Models.Vehicle> data;

        VehicleAdapter(Context context, List<Models.Vehicle> data) {
            this.context = context;
            this.data = data;
        }

        void setData(List<Models.Vehicle> newData) {
            this.data = newData;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(context).inflate(R.layout.item_vehicle_card, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Models.Vehicle v = data.get(pos);
            h.tvName.setText(v.name);
            h.tvCategory.setText(v.category);
            h.tvCity.setText(v.city != null ? v.city : "");
            h.tvFuel.setText(v.fuelType != null ? v.fuelType : "Petrol");
            h.tvSeats.setText(v.seats + " Seats");
            h.tvTransmission.setText("Automatic".equalsIgnoreCase(v.transmission) ? "Auto" : "Manual");

            String mode = v.getNormalizedBookingType();
            if ("hourly".equals(mode)) {
                h.tvPrice.setText(UiUtils.formatInr(v.pricePerHour));
                h.tvPriceUnit.setText("/ hour");
            } else if ("daily".equals(mode)) {
                h.tvPrice.setText(UiUtils.formatInr(v.pricePerDay));
                h.tvPriceUnit.setText("/ day");
            } else {
                h.tvPrice.setText(UiUtils.formatInr(v.pricePerDay));
                h.tvPriceUnit.setText("/ day • " + UiUtils.formatInr(v.pricePerHour) + "/hr");
            }
            String schedHint = (v.availableFromMs > 0 && v.availableFrom != null && !v.availableFrom.isEmpty())
                    ? " • " + v.availableFrom
                    : "";
            String ratingHint = v.hostRatingCount > 0
                    ? String.format(Locale.US, " • ★%.1f", v.hostRatingAverage)
                    : "";
            h.tvBookingMode.setText(v.getBookingTypeLabel() + schedHint + ratingHint);

            h.tvAvailability.setText(v.isAvailable ? R.string.available : R.string.booked);
            h.tvAvailability.setBackgroundResource(v.isAvailable
                    ? R.drawable.bg_badge_available
                    : R.drawable.bg_badge_booked);
            h.tvAvailability.setTextColor(ContextCompat.getColor(context,
                    v.isAvailable ? R.color.success : R.color.error));

            if (v.imageUrl != null && !v.imageUrl.trim().isEmpty()) {
                Glide.with(context)
                        .load(v.imageUrl)
                        .placeholder(R.drawable.ic_car_placeholder)
                        .error(R.drawable.ic_car_placeholder)
                        .centerCrop()
                        .into(h.ivVehicle);
            } else {
                Glide.with(context).clear(h.ivVehicle);
                h.ivVehicle.setImageResource(R.drawable.ic_car_placeholder);
            }

            View.OnClickListener openDetail = vw -> {
                Intent intent = new Intent(context, VehicleDetailActivity.class);
                intent.putExtra("vehicleId", v.id);
                intent.putExtra("vehicleName", v.name);
                intent.putExtra("model", v.model);
                intent.putExtra("category", v.category);
                intent.putExtra("fuelType", v.fuelType);
                intent.putExtra("seats", v.seats);
                intent.putExtra("transmission", v.transmission);
                intent.putExtra("mileage", v.mileage);
                intent.putExtra("year", v.year);
                intent.putExtra("city", v.city);
                intent.putExtra("pickupAddress", v.pickupAddress);
                intent.putExtra("registrationNumber", v.registrationNumber);
                intent.putExtra("availableFrom", v.availableFrom);
                intent.putExtra("availableTo", v.availableTo);
                intent.putExtra("availableFromMs", v.availableFromMs);
                intent.putExtra("availableToMs", v.availableToMs);
                intent.putExtra("allowedBookingType", v.getNormalizedBookingType());
                intent.putExtra("rcVerified", v.rcVerified);
                intent.putExtra("insuranceValid", v.insuranceValid);
                intent.putExtra("description", v.description);
                intent.putExtra("pricePerDay", v.pricePerDay);
                intent.putExtra("pricePerHour", v.pricePerHour);
                intent.putExtra("securityDeposit", v.securityDeposit);
                intent.putExtra("hostName", v.hostName);
                intent.putExtra("hostRatingAverage", v.hostRatingAverage);
                intent.putExtra("hostRatingCount", v.hostRatingCount);
                intent.putExtra("imageUrl", v.imageUrl);
                intent.putExtra("isAvailable", v.isAvailable);
                intent.putExtra("isOfflineDemo", v.isOfflineDemo);
                context.startActivity(intent);
            };

            h.itemView.setOnClickListener(openDetail);
            h.btnBookNow.setOnClickListener(openDetail);
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            ImageView ivVehicle;
            TextView tvName, tvCategory, tvCity, tvFuel, tvSeats, tvTransmission, tvPrice, tvPriceUnit, tvBookingMode, tvAvailability;
            Button btnBookNow;

            VH(View v) {
                super(v);
                ivVehicle = v.findViewById(R.id.ivVehicle);
                tvName = v.findViewById(R.id.tvVehicleName);
                tvCategory = v.findViewById(R.id.tvCategory);
                tvCity = v.findViewById(R.id.tvCity);
                tvFuel = v.findViewById(R.id.tvFuel);
                tvSeats = v.findViewById(R.id.tvSeats);
                tvTransmission = v.findViewById(R.id.tvTransmission);
                tvPrice = v.findViewById(R.id.tvPrice);
                tvPriceUnit = v.findViewById(R.id.tvPriceUnit);
                tvBookingMode = v.findViewById(R.id.tvCardBookingMode);
                tvAvailability = v.findViewById(R.id.tvAvailability);
                btnBookNow = v.findViewById(R.id.btnBookNow);
            }
        }
    }
}
