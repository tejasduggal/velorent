package com.velorent.app;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DELAY_MS = 1800;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        TextView tvLogo = findViewById(R.id.tvSplashLogo);
        SpannableString styledLogo = new SpannableString("VELORENT");
        styledLogo.setSpan(
                new ForegroundColorSpan(ContextCompat.getColor(this, R.color.white)),
                0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styledLogo.setSpan(
                new ForegroundColorSpan(ContextCompat.getColor(this, R.color.neon_blue)),
                4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvLogo.setText(styledLogo);

        View logo = findViewById(R.id.logoContainer);
        View progress = findViewById(R.id.splashProgress);

        ObjectAnimator fadeInLogo = ObjectAnimator.ofFloat(logo, "alpha", 0f, 1f);
        ObjectAnimator slideUpLogo = ObjectAnimator.ofFloat(logo, "translationY", 80f, 0f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(fadeInLogo, slideUpLogo);
        set.setDuration(800);
        set.start();

        handler.postDelayed(() ->
                ObjectAnimator.ofFloat(progress, "alpha", 0f, 1f).setDuration(400).start(), 500);
        handler.postDelayed(this::navigateNext, SPLASH_DELAY_MS);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    private void navigateNext() {
        if (isFinishing() || isDestroyed()) return;
        SharedPreferences prefs = getSharedPreferences("velorent", MODE_PRIVATE);
        String token = prefs.getString("token", null);

        Intent intent = (token != null && !token.isEmpty())
                ? new Intent(this, HomeActivity.class)
                : new Intent(this, AuthActivity.class);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
