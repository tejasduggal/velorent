package com.velorent.app;

import com.google.gson.Gson;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Retrofit singleton + REST API service.
 * Uses BuildConfig.BASE_URL (10.0.2.2:5000 in debug, HTTPS endpoint in release).
 */
public class ApiClient {

    public static final String BASE_URL = BuildConfig.BASE_URL;
    private static final Gson GSON = new Gson();
    private static Retrofit retrofit = null;

    public static ApiService getService() {
        if (retrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(BuildConfig.DEBUG
                    ? HttpLoggingInterceptor.Level.BODY
                    : HttpLoggingInterceptor.Level.NONE);

            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(20, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(45, TimeUnit.SECONDS)
                    .addInterceptor(logging)
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(ApiService.class);
    }

    /** Extracts the backend JSON { message } from Retrofit errorBody when HTTP >= 400. */
    public static String parseErrorMessage(Response<?> response, String fallback) {
        if (response == null) return fallback;
        ResponseBody errBody = response.errorBody();
        if (errBody == null) return fallback;
        try {
            String raw = errBody.string();
            Models.GenericResponse parsed = GSON.fromJson(raw, Models.GenericResponse.class);
            if (parsed != null && parsed.message != null && !parsed.message.trim().isEmpty()) {
                return parsed.message;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public interface ApiService {

        @POST("api/auth/send-otp")
        Call<Models.GenericResponse> sendOtp(@Body Map<String, String> body);

        @POST("api/auth/signup")
        Call<Models.AuthResponse> signup(@Body Map<String, String> body);

        @POST("api/auth/login")
        Call<Models.AuthResponse> login(@Body Map<String, String> body);

        @POST("api/auth/forgot-password")
        Call<Models.GenericResponse> forgotPassword(@Body Map<String, String> body);

        @GET("api/auth/me")
        Call<Models.AuthResponse> getMe(@Header("Authorization") String token);

        @PUT("api/auth/me")
        Call<Models.AuthResponse> updateMe(
                @Header("Authorization") String token,
                @Body Map<String, String> body);

        @GET("api/vehicles")
        Call<Models.VehiclesResponse> getAllVehicles(@Query("includeBooked") boolean includeBooked);

        @GET("api/vehicles/{id}")
        Call<Models.VehicleResponse> getVehicle(@Path("id") String id);

        @POST("api/vehicles")
        Call<Models.VehicleResponse> createVehicle(
                @Header("Authorization") String token,
                @Body Map<String, Object> body);

        @GET("api/vehicles/host/mine")
        Call<Models.VehiclesResponse> getMyListings(@Header("Authorization") String token);

        @PATCH("api/vehicles/{id}/toggle")
        Call<Models.VehicleResponse> toggleVehicle(
                @Header("Authorization") String token,
                @Path("id") String id);

        @DELETE("api/vehicles/{id}")
        Call<Models.GenericResponse> deleteVehicle(
                @Header("Authorization") String token,
                @Path("id") String id);

        @POST("api/payments/create-order")
        Call<Models.CreateOrderResponse> createPaymentOrder(
                @Header("Authorization") String token,
                @Body Map<String, Object> body);

        @POST("api/payments/verify-and-book")
        Call<Models.BookingResponse> verifyAndBook(
                @Header("Authorization") String token,
                @Body Map<String, Object> body);

        @POST("api/bookings")
        Call<Models.BookingResponse> createBooking(
                @Header("Authorization") String token,
                @Body Map<String, Object> body);

        @GET("api/bookings/user")
        Call<Models.BookingsResponse> getUserBookings(@Header("Authorization") String token);

        @GET("api/bookings/host")
        Call<Models.BookingsResponse> getHostBookings(@Header("Authorization") String token);

        @PATCH("api/bookings/{id}/complete")
        Call<Models.BookingResponse> completeBooking(
                @Header("Authorization") String token,
                @Path("id") String id);

        @POST("api/bookings/{id}/feedback")
        Call<Models.FeedbackResponse> submitFeedback(
                @Header("Authorization") String token,
                @Path("id") String id,
                @Body Map<String, Object> body);

        @PATCH("api/bookings/{id}/cancel")
        Call<Models.BookingResponse> cancelBooking(
                @Header("Authorization") String token,
                @Path("id") String id);
    }
}
