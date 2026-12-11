package com.velorent.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthActivity extends AppCompatActivity {

    private EditText loginEmail, loginPassword;
    private Button btnLogin;
    private EditText signupName, signupEmail, signupPhone, signupPassword, signupConfirmPass;
    private Button btnSignup;
    private Button btnTabLogin, btnTabSignup;
    private LinearLayout loginForm, signupForm;
    private ProgressBar authProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        btnTabLogin = findViewById(R.id.btnTabLogin);
        btnTabSignup = findViewById(R.id.btnTabSignup);
        loginForm = findViewById(R.id.loginForm);
        signupForm = findViewById(R.id.signupForm);
        authProgress = findViewById(R.id.authProgress);

        loginEmail = findViewById(R.id.loginEmail);
        loginPassword = findViewById(R.id.loginPassword);
        btnLogin = findViewById(R.id.btnLogin);
        TextView tvForgot = findViewById(R.id.tvForgotPassword);

        signupName = findViewById(R.id.signupName);
        signupEmail = findViewById(R.id.signupEmail);
        signupPhone = findViewById(R.id.signupPhone);
        signupPassword = findViewById(R.id.signupPassword);
        signupConfirmPass = findViewById(R.id.signupConfirmPassword);
        btnSignup = findViewById(R.id.btnSignup);

        btnTabLogin.setOnClickListener(v -> switchToLogin());
        btnTabSignup.setOnClickListener(v -> switchToSignup());
        btnLogin.setOnClickListener(v -> attemptLogin());
        btnSignup.setOnClickListener(v -> attemptSignup());
        tvForgot.setOnClickListener(v -> showForgotPasswordDialog());
    }

    private void switchToLogin() {
        loginForm.setVisibility(View.VISIBLE);
        signupForm.setVisibility(View.GONE);
        UiUtils.styleSegmentButtons(this, btnTabLogin, btnTabSignup);
    }

    private void switchToSignup() {
        loginForm.setVisibility(View.GONE);
        signupForm.setVisibility(View.VISIBLE);
        UiUtils.styleSegmentButtons(this, btnTabSignup, btnTabLogin);
    }

    private void attemptLogin() {
        String email = loginEmail.getText().toString().trim();
        String pass = loginPassword.getText().toString().trim();

        if (!UiUtils.isValidEmail(email)) {
            loginEmail.setError("Enter a valid email address");
            loginEmail.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(pass)) {
            loginPassword.setError("Enter your password");
            loginPassword.requestFocus();
            return;
        }

        setLoading(true);
        Map<String, String> body = new HashMap<>();
        body.put("email", email);
        body.put("password", pass);

        ApiClient.getService().login(body).enqueue(new Callback<Models.AuthResponse>() {
            @Override
            public void onResponse(Call<Models.AuthResponse> call, Response<Models.AuthResponse> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null && response.body().success && response.body().user != null) {
                    saveSession(response.body().user);
                    goHome();
                } else {
                    String msg = ApiClient.parseErrorMessage(response, "Login failed. Check your credentials.");
                    Toast.makeText(AuthActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Models.AuthResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(AuthActivity.this, getString(R.string.network_error), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void attemptSignup() {
        String name = signupName.getText().toString().trim();
        String email = signupEmail.getText().toString().trim();
        String phone = signupPhone.getText().toString().trim();
        String pass = signupPassword.getText().toString().trim();
        String conf = signupConfirmPass.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            signupName.setError("Full name is required");
            signupName.requestFocus();
            return;
        }
        if (!UiUtils.isValidEmail(email)) {
            signupEmail.setError("Enter a valid email address");
            signupEmail.requestFocus();
            return;
        }
        if (phone.length() < 8) {
            signupPhone.setError("Enter a valid phone number");
            signupPhone.requestFocus();
            return;
        }
        if (pass.length() < 6) {
            signupPassword.setError("Password must be at least 6 characters");
            signupPassword.requestFocus();
            return;
        }
        if (!pass.equals(conf)) {
            signupConfirmPass.setError("Passwords do not match");
            signupConfirmPass.requestFocus();
            return;
        }

        setLoading(true);
        Map<String, String> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("phone", phone);
        body.put("password", pass);

        ApiClient.getService().signup(body).enqueue(new Callback<Models.AuthResponse>() {
            @Override
            public void onResponse(Call<Models.AuthResponse> call, Response<Models.AuthResponse> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null && response.body().success && response.body().user != null) {
                    saveSession(response.body().user);
                    goHome();
                } else {
                    String msg = ApiClient.parseErrorMessage(response, "Signup failed.");
                    Toast.makeText(AuthActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<Models.AuthResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(AuthActivity.this, getString(R.string.network_error), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showForgotPasswordDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etEmail = buildDarkInput("Registered Email", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText etPhone = buildDarkInput("Registered Phone Number", InputType.TYPE_CLASS_PHONE);
        EditText etNewPass = buildDarkInput("New Password (min 6 chars)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        container.addView(etEmail);
        container.addView(etPhone);
        container.addView(etNewPass);

        new AlertDialog.Builder(this, R.style.Theme_Velorent_Dialog)
                .setTitle("Reset Password")
                .setMessage("Verify your registered email and phone number to set a new password.")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (d, w) -> {
                    String email = etEmail.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();
                    String newPass = etNewPass.getText().toString().trim();
                    if (!UiUtils.isValidEmail(email) || phone.isEmpty() || newPass.length() < 6) {
                        Toast.makeText(this, "Enter valid email, phone, and password (6+ chars)", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Map<String, String> body = new HashMap<>();
                    body.put("email", email);
                    body.put("phone", phone);
                    body.put("newPassword", newPass);

                    setLoading(true);
                    ApiClient.getService().forgotPassword(body).enqueue(new Callback<Models.GenericResponse>() {
                        @Override
                        public void onResponse(Call<Models.GenericResponse> call, Response<Models.GenericResponse> r) {
                            setLoading(false);
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                loginEmail.setText(email);
                                loginPassword.setText("");
                                Toast.makeText(AuthActivity.this, r.body().message, Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(AuthActivity.this,
                                        ApiClient.parseErrorMessage(r, "Could not reset password"),
                                        Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<Models.GenericResponse> call, Throwable t) {
                            setLoading(false);
                            Toast.makeText(AuthActivity.this, getString(R.string.network_error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private EditText buildDarkInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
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

    private void saveSession(Models.User user) {
        SharedPreferences.Editor ed = getSharedPreferences("velorent", MODE_PRIVATE).edit();
        ed.putString("token", "Bearer " + user.token);
        ed.putString("userId", user.id);
        ed.putString("userName", user.name);
        ed.putString("userEmail", user.email);
        ed.putString("userPhone", user.phone);
        ed.apply();
    }

    private void goHome() {
        startActivity(new Intent(this, HomeActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private void setLoading(boolean loading) {
        authProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnSignup.setEnabled(!loading);
    }
}
