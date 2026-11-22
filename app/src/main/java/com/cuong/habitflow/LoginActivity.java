package com.cuong.habitflow;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {

    private EditText edtUsername;
    private EditText edtPassword;
    private Button btnLogin;
    private TextView txtError;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        edtUsername = findViewById(R.id.edtUsername);
        edtPassword = findViewById(R.id.edtPassword);
        btnLogin = findViewById(R.id.btnLogin);
        txtError = findViewById(R.id.txtError);

        btnLogin.setOnClickListener(v -> login());
        findViewById(R.id.btnGoRegister).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
        findViewById(R.id.btnForgot).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
    }

    private void showError(String message) {
        txtError.setText(message);
        txtError.setVisibility(View.VISIBLE);
    }

    private void resetButton() {
        btnLogin.setEnabled(true);
        btnLogin.setText("Đăng nhập");
    }

    private void login() {
        final String username = edtUsername.getText().toString()
                .trim().toLowerCase(Locale.ROOT);
        final String password = edtPassword.getText().toString();

        txtError.setVisibility(View.GONE);

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập tên đăng nhập và mật khẩu");
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText("Đang đăng nhập...");

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("username", username);
                body.put("password", password);

                ApiClient.Result result = ApiClient.postJson(
                        ApiClient.AUTH_URL + "/login", body);

                if (!result.isSuccess()) {
                    runOnUiThread(() -> {
                        showError(result.message("Không đăng nhập được"));
                        resetButton();
                    });
                    return;
                }

                JSONObject json = new JSONObject(result.body);
                JSONObject user = json.getJSONObject("user");

                Session.save(
                        this,
                        json.getString("token"),
                        user.getString("username"),
                        user.optString("email"),
                        user.optBoolean("email_verified"));

                runOnUiThread(this::openMain);

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Không kết nối được máy chủ: "
                            + e.getMessage());
                    resetButton();
                });
            }
        });
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}