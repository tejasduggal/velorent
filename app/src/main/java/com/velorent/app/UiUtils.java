package com.velorent.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Patterns;
import android.widget.Button;
import androidx.core.content.ContextCompat;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Shared UI, formatting, and session helpers to keep activity code concise.
 */
public final class UiUtils {

    private UiUtils() {}

    /** Styles a two-option pill toggle without MaterialButton backgroundTint overrides. */
    public static void styleSegmentButtons(Context ctx, Button activeBtn, Button inactiveBtn) {
        activeBtn.setBackgroundTintList(null);
        activeBtn.setBackgroundResource(R.drawable.bg_button_neon);
        activeBtn.setTextColor(ContextCompat.getColor(ctx, R.color.white));

        inactiveBtn.setBackgroundTintList(null);
        inactiveBtn.setBackgroundColor(ContextCompat.getColor(ctx, R.color.transparent));
        inactiveBtn.setTextColor(ContextCompat.getColor(ctx, R.color.text_hint));
    }

    /** Formats a rupee amount cleanly with Indian grouping (e.g. ₹1,200). */
    public static String formatInr(double amount) {
        NumberFormat nf = NumberFormat.getIntegerInstance(new Locale("en", "IN"));
        return "₹" + nf.format(Math.round(amount));
    }

    public static boolean isValidEmail(String email) {
        return email != null && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static String safeInitial(String name) {
        if (name == null) return "U";
        String trimmed = name.trim();
        return trimmed.isEmpty() ? "U" : String.valueOf(trimmed.charAt(0)).toUpperCase(Locale.ROOT);
    }

    public static String firstName(String name) {
        if (name == null || name.trim().isEmpty()) return "Traveller";
        return name.trim().split("\\s+")[0];
    }

    public static void clearSessionAndGoAuth(Activity activity) {
        activity.getSharedPreferences("velorent", Context.MODE_PRIVATE).edit().clear().apply();
        Intent intent = new Intent(activity, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
