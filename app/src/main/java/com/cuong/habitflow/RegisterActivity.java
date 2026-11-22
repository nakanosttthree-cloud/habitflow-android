package com.cuong.habitflow;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class RegisterActivity extends AppCompatActivity {

    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[a-z0-9_.]{3,30}$");

    private EditText edtUsername;
    private EditText edtEmail;
    private EditText edtPassword;
    private EditText edtConfirm;
    private Button btnRegister;
    private TextView txtError;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        edtUsername = findViewById(R.id.edtUsername);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirm = findViewById(R.id.edtConfirm);
        btnRegister = findViewById(R.id.btnRegister);
        txtError = findViewById(R.id.txtError);

        btnRegister.setOnClickListener(v -> register());
        findViewById(R.id.btnGoLogin).setOnClickListener(v -> finish());
    }

    private void showError(String message) {
        txtError.setText(message);
        txtError.setVisibility(View.VISIBLE);
    }

    private void resetButton() {
        btnRegister.setEnabled(true);
        btnRegister.setText("Tạo tài khoản");
    }

    private void register() {
        final String username = edtUsername.getText().toString()
                .trim().toLowerCase(Locale.ROOT);
        final String email = edtEmail.getText().toString()
                .trim().toLowerCase(Locale.ROOT);
        final String password = edtPassword.getText().toString();
        final String confirm = edtConfirm.getText().toString();

        txtError.setVisibility(View.GONE);

        if (!USERNAME_PATTERN.matcher(username).matches()) {
            showError("Tên đăng nhập gồm 3 đến 30 ký tự: chữ thường không "
                    + "dấu, số, dấu chấm hoặc gạch dưới");
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Email không hợp lệ");
            return;
        }

        if (password.length() < 8 || password.length() > 72) {
            showError("Mật khẩu phải từ 8 đến 72 ký tự");
            return;
        }

        if (!password.equals(confirm)) {
            showError("Hai mật khẩu không giống nhau");
            return;
        }

        btnRegister.setEnabled(false);
        btnRegister.setText("Đang tạo tài khoản...");

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("username", username);
                body.put("email", email);
                body.put("password", password);

                ApiClient.Result result = ApiClient.postJson(
                        ApiClient.AUTH_URL + "/register", body);

                if (!result.isSuccess()) {
                    runOnUiThread(() -> {
                        showError(result.message(
                                "Không tạo được tài khoản"));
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

                runOnUiThread(this::openVerify);

            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Không kết nối được máy chủ: "
                            + e.getMessage());
                    resetButton();
                });
            }
        });
    }

    // Đăng ký xong thì sang màn hình nhập mã xác thực email.
    private void openVerify() {
        Intent intent = new Intent(this, VerifyEmailActivity.class);
        intent.putExtra("from_register", true);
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