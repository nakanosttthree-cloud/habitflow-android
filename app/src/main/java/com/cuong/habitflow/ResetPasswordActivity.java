package com.cuong.habitflow;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ResetPasswordActivity extends AppCompatActivity {

    private EditText edtCode;
    private EditText edtPassword;
    private EditText edtConfirm;
    private Button btnReset;
    private Button btnResend;
    private TextView txtError;

    private String identifier;
    private CountDownTimer resendTimer;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        edtCode = findViewById(R.id.edtCode);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirm = findViewById(R.id.edtConfirm);
        btnReset = findViewById(R.id.btnReset);
        btnResend = findViewById(R.id.btnResend);
        txtError = findViewById(R.id.txtError);
        TextView txtInfo = findViewById(R.id.txtInfo);

        identifier = getIntent().getStringExtra("identifier");

        if (identifier == null) {
            finish();
            return;
        }

        txtInfo.setText("Nếu tài khoản \"" + identifier
                + "\" đã xác thực email, mã gồm 6 số đã được gửi tới "
                + "email đó. Mã có hiệu lực 15 phút.");

        btnReset.setOnClickListener(v -> resetPassword());
        btnResend.setOnClickListener(v -> resendCode());

        // Mã vừa được gửi ở màn hình trước.
        startCooldown(60);
    }

    private void showError(String message) {
        txtError.setText(message);
        txtError.setVisibility(View.VISIBLE);
    }

    private void startCooldown(int seconds) {
        if (resendTimer != null) {
            resendTimer.cancel();
        }

        btnResend.setEnabled(false);

        resendTimer = new CountDownTimer(seconds * 1000L, 1000) {
            @Override
            public void onTick(long millisLeft) {
                btnResend.setText("Gửi lại mã ("
                        + ((millisLeft + 999) / 1000) + "s)");
            }

            @Override
            public void onFinish() {
                btnResend.setEnabled(true);
                btnResend.setText("Gửi lại mã");
            }
        }.start();
    }

    private void resendCode() {
        txtError.setVisibility(View.GONE);
        btnResend.setEnabled(false);

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("identifier", identifier);

                ApiClient.Result result = ApiClient.postJson(
                        ApiClient.AUTH_URL + "/forgot-password", body);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        Toast.makeText(this, "Đã gửi lại mã",
                                Toast.LENGTH_SHORT).show();
                    } else {
                        showError(result.message("Không gửi được mã"));
                    }

                    startCooldown(60);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Không kết nối được máy chủ: "
                            + e.getMessage());
                    btnResend.setEnabled(true);
                });
            }
        });
    }

    private void resetPassword() {
        final String code = edtCode.getText().toString().trim();
        final String password = edtPassword.getText().toString();
        final String confirm = edtConfirm.getText().toString();

        txtError.setVisibility(View.GONE);

        if (!code.matches("\\d{6}")) {
            showError("Mã gồm 6 chữ số");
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

        btnReset.setEnabled(false);
        btnReset.setText("Đang đổi mật khẩu...");

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("identifier", identifier);
                body.put("code", code);
                body.put("new_password", password);

                ApiClient.Result result = ApiClient.postJson(
                        ApiClient.AUTH_URL + "/reset-password", body);

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        Toast.makeText(
                                this,
                                result.message("Đã đổi mật khẩu"),
                                Toast.LENGTH_LONG).show();
                        openLogin();
                    } else {
                        showError(result.message(
                                "Không đổi được mật khẩu"));
                        resetButton();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Không kết nối được máy chủ: "
                            + e.getMessage());
                    resetButton();
                });
            }
        });
    }

    private void resetButton() {
        btnReset.setEnabled(true);
        btnReset.setText("Đổi mật khẩu");
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (resendTimer != null) {
            resendTimer.cancel();
        }

        executor.shutdownNow();
    }
}