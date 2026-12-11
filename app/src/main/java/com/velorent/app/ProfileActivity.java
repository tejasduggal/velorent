package com.velorent.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileActivity extends AppCompatActivity {

    private LinearLayout renterSection, hostSection;
    private Button btnRenterMode, btnHostMode, btnSubmitListing;
    private RecyclerView rvBookings, rvMyListings;
    private TextView tvNoBookings, tvNoListings, tvProfileName, tvProfileEmail, tvProfilePhone, tvProfileInitial;
    private ProgressBar bookingsProgress, hostProgress;

    private EditText etHostVehicleName, etHostModel, etHostCity, etPriceDay, etPriceHour;
    private EditText etHostSeats, etHostYear, etHostMileage, etHostImageUrl, etHostDescription;
    private Spinner spinnerCategory, spinnerFuelType, spinnerTransmission;

    private SharedPreferences prefs;
    private String token;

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
        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        renterSection = findViewById(R.id.renterSection);
        hostSection = findViewById(R.id.hostSection);
        btnRenterMode = findViewById(R.id.btnRenterMode);
        btnHostMode = findViewById(R.id.btnHostMode);
        rvBookings = findViewById(R.id.rvBookings);
        rvMyListings = findViewById(R.id.rvMyListings);
        tvNoBookings = findViewById(R.id.tvNoBookings);
        tvNoListings = findViewById(R.id.tvNoListings);
        bookingsProgress = findViewById(R.id.bookingsProgress);
        hostProgress = findViewById(R.id.hostProgress);

        etHostVehicleName = findViewById(R.id.etHostVehicleName);
        etHostModel = findViewById(R.id.etHostModel);
        etHostCity = findViewById(R.id.etHostCity);
        etPriceDay = findViewById(R.id.etPriceDay);
        etPriceHour = findViewById(R.id.etPriceHour);
        etHostSeats = findViewById(R.id.etHostSeats);
        etHostYear = findViewById(R.id.etHostYear);
        etHostMileage = findViewById(R.id.etHostMileage);
        etHostImageUrl = findViewById(R.id.etHostImageUrl);
        etHostDescription = findViewById(R.id.etHostDescription);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        spinnerFuelType = findViewById(R.id.spinnerFuelType);
        spinnerTransmission = findViewById(R.id.spinnerTransmission);
        btnSubmitListing = findViewById(R.id.btnSubmitListing);

        bindProfileHeader();

        setupDarkSpinner(spinnerCategory, new String[]{"Sedan", "SUV", "Luxury", "Compact", "Electric"});
        setupDarkSpinner(spinnerFuelType, new String[]{"Petrol", "Diesel", "Electric", "CNG", "Hybrid"});
        setupDarkSpinner(spinnerTransmission, new String[]{"Manual", "Automatic"});

        rvBookings.setLayoutManager(new LinearLayoutManager(this));
        rvMyListings.setLayoutManager(new LinearLayoutManager(this));

        btnRenterMode.setOnClickListener(v -> switchMode(false));
        btnHostMode.setOnClickListener(v -> switchMode(true));
        findViewById(R.id.btnProfileBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEditProfile).setOnClickListener(v -> showEditProfileDialog());
        findViewById(R.id.btnLogout).setOnClickListener(v -> UiUtils.clearSessionAndGoAuth(this));
        findViewById(R.id.btnPrivacyPolicy).setOnClickListener(v -> showPrivacyDialog());
        btnSubmitListing.setOnClickListener(v -> submitListing());

        String tab = getIntent().getStringExtra("tab");
        switchMode("host".equals(tab));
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
        tvProfileName.setText(name);
        tvProfileEmail.setText(email);
        tvProfilePhone.setText(phone);
        tvProfileInitial.setText(UiUtils.safeInitial(name));
    }

    private void switchMode(boolean host) {
        renterSection.setVisibility(host ? View.GONE : View.VISIBLE);
        hostSection.setVisibility(host ? View.VISIBLE : View.GONE);

        if (host) {
            UiUtils.styleSegmentButtons(this, btnHostMode, btnRenterMode);
            loadMyListings();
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
                        + "• We store your name, email, phone number, and booking history solely to operate vehicle rentals and host listings.\n"
                        + "• Passwords are encrypted with bcrypt and sessions use JWT over HTTPS.\n"
                        + "• Payment details entered at checkout are used only to record your booking payment method.\n"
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
                    rvBookings.setAdapter(new BookingAdapter(ProfileActivity.this, list, ProfileActivity.this::confirmCancelBooking));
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
        String vName = etHostVehicleName.getText().toString().trim();
        String model = etHostModel.getText().toString().trim();
        String city = etHostCity.getText().toString().trim();
        String pDay = etPriceDay.getText().toString().trim();
        String pHour = etPriceHour.getText().toString().trim();
        String seatsStr = etHostSeats.getText().toString().trim();
        String yearStr = etHostYear.getText().toString().trim();
        String mileage = etHostMileage.getText().toString().trim();
        String imageUrl = etHostImageUrl.getText().toString().trim();
        String desc = etHostDescription.getText().toString().trim();
        String cat = spinnerCategory.getSelectedItem().toString();
        String fuel = spinnerFuelType.getSelectedItem().toString();
        String trans = spinnerTransmission.getSelectedItem().toString();

        if (vName.isEmpty() || model.isEmpty() || city.isEmpty() || pDay.isEmpty()) {
            Toast.makeText(this, "Please fill in vehicle name, model, city, and daily price", Toast.LENGTH_SHORT).show();
            return;
        }

        double priceDay;
        double priceHour;
        int seats = 5;
        int year = 2024;
        try {
            priceDay = Double.parseDouble(pDay);
            priceHour = pHour.isEmpty() ? Math.round(priceDay / 6.0) : Double.parseDouble(pHour);
            if (!seatsStr.isEmpty()) seats = Integer.parseInt(seatsStr);
            if (!yearStr.isEmpty()) year = Integer.parseInt(yearStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Enter valid numeric values for price, seats, and year", Toast.LENGTH_SHORT).show();
            return;
        }

        if (priceDay <= 0) {
            etPriceDay.setError("Price must be > 0");
            return;
        }

        hostProgress.setVisibility(View.VISIBLE);
        btnSubmitListing.setEnabled(false);

        Map<String, Object> body = new HashMap<>();
        body.put("name", vName);
        body.put("model", model);
        body.put("category", cat);
        body.put("fuelType", fuel);
        body.put("transmission", trans);
        body.put("seats", seats);
        body.put("year", year);
        body.put("mileage", mileage.isEmpty() ? "N/A" : mileage);
        body.put("city", city);
        body.put("pricePerDay", priceDay);
        body.put("pricePerHour", priceHour);
        body.put("imageUrl", imageUrl);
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
        etHostVehicleName.setText("");
        etHostModel.setText("");
        etHostCity.setText("");
        etPriceDay.setText("");
        etPriceHour.setText("");
        etHostMileage.setText("");
        etHostImageUrl.setText("");
        etHostDescription.setText("");
    }

    interface BookingCancelListener {
        void onCancel(Models.Booking booking);
    }

    interface HostActionListener {
        void onAction(Models.Vehicle vehicle);
    }

    static class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.VH> {

        private final Context context;
        private final List<Models.Booking> data;
        private final BookingCancelListener cancelListener;

        BookingAdapter(Context ctx, List<Models.Booking> data, BookingCancelListener cancelListener) {
            this.context = ctx;
            this.data = data;
            this.cancelListener = cancelListener;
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
            h.tvTotal.setText(UiUtils.formatInr(b.totalAmount));

            boolean confirmed = "confirmed".equalsIgnoreCase(b.status);
            h.tvStatus.setText(confirmed ? "Confirmed" : "Cancelled");
            h.tvStatus.setBackgroundResource(confirmed
                    ? R.drawable.bg_badge_available
                    : R.drawable.bg_badge_booked);
            h.tvStatus.setTextColor(ContextCompat.getColor(context,
                    confirmed ? R.color.success : R.color.error));

            h.btnCancel.setVisibility(confirmed ? View.VISIBLE : View.GONE);
            h.btnCancel.setOnClickListener(v -> cancelListener.onCancel(b));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvId, tvVehicle, tvDates, tvTotal, tvStatus;
            Button btnCancel;

            VH(View v) {
                super(v);
                tvId = v.findViewById(R.id.tvBookingId);
                tvVehicle = v.findViewById(R.id.tvBookingVehicle);
                tvDates = v.findViewById(R.id.tvBookingDates);
                tvTotal = v.findViewById(R.id.tvBookingTotal);
                tvStatus = v.findViewById(R.id.tvBookingStatus);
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
            h.tvMeta.setText(v.category + " • " + v.city + " • " + UiUtils.formatInr(v.pricePerDay) + "/day");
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
