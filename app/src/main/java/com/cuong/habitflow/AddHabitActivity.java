package com.cuong.habitflow;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Màn hình dùng chung cho THÊM và SỬA thói quen.
// Nếu Intent có "habit_id" thì là chế độ sửa.
public class AddHabitActivity extends AppCompatActivity {

    private TextInputLayout tilName;
    private EditText edtName;
    private EditText edtDescription;
    private Slider sliderTarget;
    private TextView txtTargetValue;
    private Button btnSave;

    private int habitId = -1; // -1 nghĩa là đang thêm mới

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_habit);

        TextView txtTitle = findViewById(R.id.txtTitle);
        tilName = findViewById(R.id.tilName);
        edtName = findViewById(R.id.edtName);
        edtDescription = findViewById(R.id.edtDescription);
        sliderTarget = findViewById(R.id.sliderTarget);
        txtTargetValue = findViewById(R.id.txtTargetValue);
        btnSave = findViewById(R.id.btnSave);
        Button btnCancel = findViewById(R.id.btnCancel);

        sliderTarget.addOnChangeListener((slider, value, fromUser) ->
                updateTargetLabel((int) value));

        habitId = getIntent().getIntExtra("habit_id", -1);

        if (habitId != -1) {
            txtTitle.setText("Sửa thói quen");
            edtName.setText(getIntent().getStringExtra("name"));
            edtDescription.setText(
                    getIntent().getStringExtra("description"));

            int target = getIntent().getIntExtra("target_per_week", 7);
            sliderTarget.setValue(Math.max(1, Math.min(7, target)));
        }

        updateTargetLabel((int) sliderTarget.getValue());

        btnCancel.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> saveHabit());
    }

    private void updateTargetLabel(int days) {
        txtTargetValue.setText(
                days == 7 ? "Mỗi ngày" : days + " ngày mỗi tuần");
    }

    private String textOf(EditText editText) {
        return editText.getText() == null
                ? ""
                : editText.getText().toString().trim();
    }

    private void saveHabit() {
        final String name = textOf(edtName);
        final String description = textOf(edtDescription);
        final int target = (int) sliderTarget.getValue();
        final boolean isEdit = habitId != -1;

        tilName.setError(null);

        if (name.isEmpty()) {
            tilName.setError("Vui lòng nhập tên thói quen");
            return;
        }

        btnSave.setEnabled(false);

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                JSONObject body = new JSONObject();
                body.put("name", name);
                body.put("description",
                        description.isEmpty()
                                ? JSONObject.NULL
                                : description);

                // 7 ngày/tuần là hằng ngày, còn lại là hằng tuần.
                body.put("frequency_type",
                        target == 7 ? "daily" : "weekly");
                body.put("target_per_week", target);

                String address = isEdit
                        ? MainActivity.API_URL + "/" + habitId
                        : MainActivity.API_URL;

                URL url = new URL(address);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8");

                if (isEdit) {
                    // Server đổi POST này thành PATCH.
                    connection.setRequestProperty(
                            "X-HTTP-Method-Override", "PATCH");
                }

                connection.setDoOutput(true);

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(body.toString()
                            .getBytes(StandardCharsets.UTF_8));
                }

                int statusCode = connection.getResponseCode();
                int successCode = isEdit ? 200 : 201;

                if (statusCode == successCode) {
                    runOnUiThread(() -> {
                        Toast.makeText(
                                this,
                                isEdit ? "Đã lưu thay đổi"
                                        : "Đã thêm thói quen",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    });
                } else {
                    runOnUiThread(() -> {
                        Toast.makeText(
                                this,
                                "Không lưu được (HTTP " + statusCode + ")",
                                Toast.LENGTH_LONG).show();
                        btnSave.setEnabled(true);
                    });
                }

            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(
                            this,
                            "Lỗi kết nối: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    btnSave.setEnabled(true);
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}