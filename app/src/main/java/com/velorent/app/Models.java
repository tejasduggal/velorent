package com.velorent.app;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/** Single file holding all data models used across the app. */
public class Models {

    public static class User {
        @SerializedName("_id")   public String id;
        @SerializedName("name")  public String name;
        @SerializedName("email") public String email;
        @SerializedName("phone") public String phone;
        @SerializedName("token") public String token;
    }

    public static class Vehicle {
        @SerializedName("_id")          public String id;
        @SerializedName("name")         public String name;
        @SerializedName("model")        public String model;
        @SerializedName("category")     public String category;
        @SerializedName("fuelType")     public String fuelType;
        @SerializedName("seats")        public int    seats;
        @SerializedName("transmission") public String transmission;
        @SerializedName("mileage")      public String mileage;
        @SerializedName("year")         public int    year;
        @SerializedName("city")         public String city;
        @SerializedName("description")  public String description;
        @SerializedName("pricePerDay")  public double pricePerDay;
        @SerializedName("pricePerHour") public double pricePerHour;
        @SerializedName("imageUrl")     public String imageUrl;
        @SerializedName("isAvailable")  public boolean isAvailable;
        @SerializedName("hostId")       public String hostId;
        public transient boolean isOfflineDemo = false;
    }

    public static class Booking {
        @SerializedName("_id")             public String id;
        @SerializedName("vehicleId")       public String vehicleId;
        @SerializedName("vehicleName")     public String vehicleName;
        @SerializedName("vehicleCategory") public String vehicleCategory;
        @SerializedName("vehicleCity")     public String vehicleCity;
        @SerializedName("userId")          public String userId;
        @SerializedName("durationType")    public String durationType;
        @SerializedName("pickupDate")      public String pickupDate;
        @SerializedName("dropoffDate")     public String dropoffDate;
        @SerializedName("totalAmount")     public double totalAmount;
        @SerializedName("paymentMethod")   public String paymentMethod;
        @SerializedName("status")          public String status;
    }

    public static class GenericResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("message") public String  message;
    }

    public static class AuthResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("message") public String  message;
        @SerializedName("user")    public User    user;
    }

    public static class VehiclesResponse {
        @SerializedName("success")  public boolean       success;
        @SerializedName("message")  public String        message;
        @SerializedName("vehicles") public List<Vehicle> vehicles;
    }

    public static class VehicleResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("message") public String  message;
        @SerializedName("vehicle") public Vehicle vehicle;
    }

    public static class BookingsResponse {
        @SerializedName("success")  public boolean       success;
        @SerializedName("message")  public String        message;
        @SerializedName("bookings") public List<Booking> bookings;
    }

    public static class BookingResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("message") public String  message;
        @SerializedName("booking") public Booking booking;
    }
}
