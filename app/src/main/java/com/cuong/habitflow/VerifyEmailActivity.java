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

public class VerifyEmailActivity extends AppCompatActivity {

    private EditText edtCode;
    private Button btnVerify;
    private Button btnResend;
    private TextView txtInfo;
    private TextView txtError;

    // true khi vừa đăng ký xong (server đã tự gửi mã).
    private boolean fromRegister;
    private CountDownTimer resendTimer;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verify_email);

        edtCode = findViewById(R.id.edtCode);
        btnVerify = findViewById(R.id.btnVerify);
        btnResend = findViewById(R.id.btnResend);
        txtInfo = findViewById(R.id.txtInfo);
        txtError = findViewById(R.id.txtError);
        Button btnLater = findViewById(R.id.btnLater);

        fromRegister = getIntent().getBooleanExtra("from_register", false);

        txtInfo.setText("Chúng tôi gửi mã gồm 6 số tới "
                + Session.getEmail(this)
                + ". Nhập mã để xác thực email, nhờ đó bạn có thể lấy lại "
                + "mật khẩu khi quên.");

        btnVerify.setOnClickListener(v -> verify());
        btnResend.setOnClickListener(v -> sendCode());
        btnLater.setOnClickListener(v -> finishFlow());

        if (fromRegister) {
            // Server vừa gửi mã lúc đăng ký, chờ 60 giây mới gửi lại được.
            startCooldown(60);
        } else {
            sendCode();
        }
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

    // Xin server gửi mã xác thực mới.
    private void sendCode() {
        txtError.setVisibility(View.GONE);
        btnResend.setEnabled(false);

        executor.execute(() -> {
            try {
                ApiClient.Result result = ApiClient.postJson(
                        this,
                        ApiClient.AUTH_URL + "/send-verification",
                        new JSONObject());

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        Toast.makeText(this,
                                result.message("Đã gửi mã"),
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

    private void verify() {
        final String code = edtCode.getText().toString().trim();

        txtError.setVisibility(View.GONE);

        if (!code.matches("\\d{6}")) {
            showError("Mã gồm 6 chữ số");
            return;
        }

        btnVerify.setEnabled(false);
        btnVerify.setText("Đang xác thực...");

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("code", code);

                ApiClient.Result result = ApiClient.postJson(
                        this,
                        ApiClient.AUTH_URL + "/verify-email",
                        body);

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        Session.setEmailVerified(this, true);
                        Toast.makeText(this, "Đã xác thực email",
                                Toast.LENGTH_SHORT).show();
                        finishFlow();
                    } else {
                        showError(result.message(
                                "Không xác thực được email"));
                        resetVerifyButton();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    showError("Không kết nối được máy chủ: "
                            + e.getMessage());
                    resetVerifyButton();
                });
            }
        });
    }

    private void resetVerifyButton() {
        btnVerify.setEnabled(true);
        btnVerify.setText("Xác thực");
    }

    // Vừa đăng ký thì đi tiếp vào màn hình chính, còn lại thì quay lại.
    private void finishFlow() {
        if (fromRegister) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        }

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