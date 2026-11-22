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

public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText edtIdentifier;
    private Button btnSend;
    private TextView txtError;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        edtIdentifier = findViewById(R.id.edtIdentifier);
        btnSend = findViewById(R.id.btnSend);
        txtError = findViewById(R.id.txtError);

        btnSend.setOnClickListener(v -> send());
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void showError(String message) {
        txtError.setText(message);
        txtError.setVisibility(View.VISIBLE);
    }

    private void resetButton() {
        btnSend.setEnabled(true);
        btnSend.setText("Gửi mã");
    }

    private void send() {
        final String identifier = edtIdentifier.getText().toString()
                .trim().toLowerCase(Locale.ROOT);

        txtError.setVisibility(View.GONE);

        if (identifier.isEmpty()) {
            showError("Vui lòng nhập tên đăng nhập hoặc email");
            return;
        }

        btnSend.setEnabled(false);
        btnSend.setText("Đang gửi...");

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("identifier", identifier);

                ApiClient.Result result = ApiClient.postJson(
                        ApiClient.AUTH_URL + "/forgot-password", body);

                runOnUiThread(() -> {
                    resetButton();

                    if (result.isSuccess()) {
                        Intent intent = new Intent(
                                this, ResetPasswordActivity.class);
                        intent.putExtra("identifier", identifier);
                        startActivity(intent);
                    } else {
                        showError(result.message(
                                "Không gửi được yêu cầu"));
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}