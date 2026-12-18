package com.velorent.app;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/** Single file holding all data models used across the app. */
public class Models {

    public static class User {
        @SerializedName("_id")   public String id;
        @SerializedName("name")  public String name;
        @SerializedName("email") public String email;
        @SerializedName("phone")         public String phone;
        @SerializedName("token")         public String token;
        @SerializedName("ratingAverage") public double ratingAverage;
        @SerializedName("ratingCount")   public int    ratingCount;
    }

    public static class Vehicle {
        @SerializedName("_id")                public String  id;
        @SerializedName("name")               public String  name;
        @SerializedName("model")              public String  model;
        @SerializedName("category")           public String  category;
        @SerializedName("fuelType")           public String  fuelType;
        @SerializedName("seats")              public int     seats;
        @SerializedName("transmission")       public String  transmission;
        @SerializedName("mileage")            public String  mileage;
        @SerializedName("year")               public int     year;
        @SerializedName("city")               public String  city;
        @SerializedName("pickupAddress")      public String  pickupAddress;
        @SerializedName("registrationNumber") public String  registrationNumber;
        @SerializedName("availableFrom")      public String  availableFrom;
        @SerializedName("availableTo")        public String  availableTo;
        @SerializedName("availableFromMs")    public long    availableFromMs;
        @SerializedName("availableToMs")      public long    availableToMs;
        @SerializedName("allowedBookingType") public String  allowedBookingType;
        @SerializedName("rcVerified")         public boolean rcVerified;
        @SerializedName("insuranceValid")     public boolean insuranceValid;
        @SerializedName("description")        public String  description;
        @SerializedName("pricePerDay")        public double  pricePerDay;
        @SerializedName("pricePerHour")       public double  pricePerHour;
        @SerializedName("securityDeposit")    public double  securityDeposit;
        @SerializedName("imageUrl")           public String  imageUrl;
        @SerializedName("isAvailable")        public boolean isAvailable;
        @SerializedName("hostId")             public String  hostId;
        @SerializedName("hostName")           public String  hostName;
        @SerializedName("hostRatingAverage")  public double  hostRatingAverage;
        @SerializedName("hostRatingCount")    public int     hostRatingCount;
        public transient boolean isOfflineDemo = false;

        public String getNormalizedBookingType() {
            if ("daily".equalsIgnoreCase(allowedBookingType)) return "daily";
            if ("hourly".equalsIgnoreCase(allowedBookingType)) return "hourly";
            return "both";
        }

        public String getBookingTypeLabel() {
            return UiUtils.formatBookingTypeLabel(allowedBookingType);
        }
    }

    public static class Booking {
        @SerializedName("_id")                public String id;
        @SerializedName("vehicleId")          public String vehicleId;
        @SerializedName("vehicleName")        public String vehicleName;
        @SerializedName("vehicleCategory")    public String vehicleCategory;
        @SerializedName("vehicleCity")        public String vehicleCity;
        @SerializedName("pickupAddress")      public String pickupAddress;
        @SerializedName("driverLicense")      public String driverLicense;
        @SerializedName("idProofType")        public String idProofType;
        @SerializedName("idProofNumber")      public String idProofNumber;
        @SerializedName("idProofMasked")      public String idProofMasked;
        @SerializedName("idProofImageUrl")    public String idProofImageUrl;
        @SerializedName("userId")             public String  userId;
        @SerializedName("hostId")             public String  hostId;
        @SerializedName("hostName")           public String  hostName;
        @SerializedName("renterName")         public String  renterName;
        @SerializedName("durationType")       public String  durationType;
        @SerializedName("pickupDate")         public String  pickupDate;
        @SerializedName("dropoffDate")        public String  dropoffDate;
        @SerializedName("pickupTimestampMs")  public long    pickupTimestampMs;
        @SerializedName("dropoffTimestampMs") public long    dropoffTimestampMs;
        @SerializedName("rentalHours")        public int     rentalHours;
        @SerializedName("securityDeposit")    public double  securityDeposit;
        @SerializedName("totalAmount")        public double  totalAmount;
        @SerializedName("paymentMethod")      public String  paymentMethod;
        @SerializedName("paymentStatus")      public String  paymentStatus;
        @SerializedName("paymentId")          public String  paymentId;
        @SerializedName("orderId")            public String  orderId;
        @SerializedName("status")             public String  status;
        @SerializedName("renterRatedHost")    public boolean renterRatedHost;
        @SerializedName("hostRatedRenter")    public boolean hostRatedRenter;
        @SerializedName("renterToHostRating") public int     renterToHostRating;
        @SerializedName("renterToHostComment") public String renterToHostComment;
        @SerializedName("hostToRenterRating") public int     hostToRenterRating;
        @SerializedName("hostToRenterComment") public String hostToRenterComment;
    }

    public static class Review {
        @SerializedName("_id")          public String id;
        @SerializedName("bookingId")    public String bookingId;
        @SerializedName("vehicleId")    public String vehicleId;
        @SerializedName("vehicleName")  public String vehicleName;
        @SerializedName("fromUserName") public String fromUserName;
        @SerializedName("toUserName")   public String toUserName;
        @SerializedName("role")         public String role;
        @SerializedName("rating")       public int    rating;
        @SerializedName("comment")      public String comment;
    }

    public static class RatingSummary {
        @SerializedName("ratingAverage") public double ratingAverage;
        @SerializedName("ratingCount")   public int    ratingCount;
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
        @SerializedName("success") public boolean      success;
        @SerializedName("message") public String       message;
        @SerializedName("vehicle") public Vehicle      vehicle;
        @SerializedName("reviews") public List<Review> reviews;
    }

    public static class FeedbackResponse {
        @SerializedName("success")      public boolean       success;
        @SerializedName("message")      public String        message;
        @SerializedName("booking")      public Booking       booking;
        @SerializedName("review")       public Review        review;
        @SerializedName("targetRating") public RatingSummary targetRating;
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

    public static class CreateOrderResponse {
        @SerializedName("success")       public boolean success;
        @SerializedName("message")       public String  message;
        @SerializedName("gateway")       public String  gateway;
        @SerializedName("keyId")         public String  keyId;
        @SerializedName("orderId")       public String  orderId;
        @SerializedName("amountPaise")   public long    amountPaise;
        @SerializedName("currency")      public String  currency;
        @SerializedName("merchantUpiId") public String  merchantUpiId;
    }
}
