package com.cuong.habitflow;

import com.google.android.material.progressindicator.LinearProgressIndicator;//add
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent; //add
import androidx.appcompat.app.AlertDialog;//add
import android.view.LayoutInflater;//add
import android.view.View;//add
import android.view.HapticFeedbackConstants;//add
import com.google.android.material.snackbar.Snackbar;//add
import android.content.pm.PackageManager;//add
import android.os.Build;//add
import androidx.core.app.ActivityCompat;//add
import androidx.core.content.ContextCompat;//add

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView txtStatus;
    private LinearLayout habitsContainer;
    private TextView txtDate;
    private TextView txtSummaryCount;
    private TextView txtEmpty;
    private LinearProgressIndicator progressToday;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // Đổi địa chỉ API ở một chỗ này khi cần.
    // localhost chạy được khi đã chạy: adb reverse tcp:3000 tcp:3000
    static final String API_URL =
            "http://10.0.2.2:3000/api/habits";
    // Android 17 trở lên: kết nối tới 10.0.2.2 cần quyền mạng cục bộ.
    private static final String LOCAL_NETWORK_PERMISSION =
            "android.permission.ACCESS_LOCAL_NETWORK";
    private static final int REQUEST_LOCAL_NETWORK = 100;
    private boolean askedLocalNetwork = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Chưa đăng nhập thì chuyển sang màn hình đăng nhập.
        if (Session.getToken(this) == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        txtStatus = findViewById(R.id.txtStatus);
        habitsContainer = findViewById(R.id.habitsContainer);
        txtDate = findViewById(R.id.txtDate);
        txtSummaryCount = findViewById(R.id.txtSummaryCount);
        progressToday = findViewById(R.id.progressToday);
        txtEmpty = findViewById(R.id.txtEmpty);

        txtDate.setText(todayLabel() + " · " + Session.getUsername(this));

        View btnAdd = findViewById(R.id.btnAdd);
        btnAdd.setOnClickListener(v ->
                startActivity(new Intent(this, AddHabitActivity.class)));

        View btnStats = findViewById(R.id.btnStats);
        btnStats.setOnClickListener(v ->
                startActivity(new Intent(this, StatsActivity.class)));

        View btnLogout = findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> confirmLogout());
        View btnVerify = findViewById(R.id.btnVerify);
        btnVerify.setOnClickListener(v ->
                startActivity(new Intent(this, VerifyEmailActivity.class)));
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Đăng xuất")
                .setMessage("Đăng xuất khỏi tài khoản này?")
                .setPositiveButton("Đăng xuất",
                        (dialog, which) -> Session.logout(this))
                .setNegativeButton("Hủy", null)
                .show();
    }

    // Nhãn ngày ở đầu trang, ví dụ "Thứ Hai, 09/11".
    private String todayLabel() {
        String text = new SimpleDateFormat(
                "EEEE, dd/MM", Locale.forLanguageTag("vi-VN"))
                .format(new Date());
        return text.substring(0, 1).toUpperCase() + text.substring(1);
    }

    private boolean hasLocalNetworkAccess() {
        return Build.VERSION.SDK_INT < 37
                || ContextCompat.checkSelfPermission(
                this, LOCAL_NETWORK_PERMISSION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    protected void onResume() {
        super.onResume();
        findViewById(R.id.cardVerify).setVisibility(
                Session.isEmailVerified(this) ? View.GONE : View.VISIBLE);

        if (hasLocalNetworkAccess()) {
            loadHabits();
        } else if (!askedLocalNetwork) {
            askedLocalNetwork = true;
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{LOCAL_NETWORK_PERMISSION},
                    REQUEST_LOCAL_NETWORK);
        } else {
            txtStatus.setVisibility(View.VISIBLE);
            txtStatus.setText("Cần cấp quyền \"Thiết bị ở gần\" cho app: "
                    + "Cài đặt > Ứng dụng > HabitFlow > Quyền.");
        }
    }
    // Thanh thông báo nhỏ, nằm ngay trên nút "+ Thêm thói quen".
    private void showMessage(String message) {
        Snackbar snackbar = Snackbar.make(
                habitsContainer, message, Snackbar.LENGTH_SHORT);
        snackbar.setAnchorView(R.id.btnAdd);
        snackbar.show();
    }
    // Ngày hôm nay theo đồng hồ và múi giờ của điện thoại, dạng YYYY-MM-DD.
    private String todayString() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date());
    }

    private void loadHabits() {
        txtStatus.setText("Đang tải thói quen...");
        txtStatus.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(API_URL + "?date=" + todayString());
                connection = ApiClient.open(this, url.toString());
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                int statusCode = connection.getResponseCode();
                if (statusCode == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                InputStream stream = statusCode >= 200
                        && statusCode < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();

                StringBuilder result = new StringBuilder();

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                stream, StandardCharsets.UTF_8))) {
                    String line;

                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                    }
                }

                if (statusCode < 200 || statusCode >= 300) {
                    throw new Exception(
                            "HTTP " + statusCode + ": " + result);
                }

                JSONArray habits = new JSONArray(result.toString());

                runOnUiThread(() -> displayHabits(habits));

            } catch (Exception e) {
                runOnUiThread(() -> {
                    txtStatus.setText(
                            "Không kết nối được API: "
                                    + e.getMessage());
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    // Gửi yêu cầu ghi nhận hoàn thành hôm nay cho một thói quen.
    // Gửi yêu cầu ghi nhận hoàn thành hôm nay cho một thói quen.
    private void markCompleted(int habitId, String name) {
        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(API_URL + "/" + habitId + "/logs");
                connection = ApiClient.open(this, url.toString());
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8");
                connection.setDoOutput(true);

                String body = "{\"completed_date\":\""
                        + todayString() + "\"}";

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }

                int statusCode = connection.getResponseCode();

                if (statusCode == 201) {
                    runOnUiThread(() -> {
                        loadHabits();
                        showMessage("Đã hoàn thành “" + name + "” 🎉");
                    });
                } else if (statusCode == 409) {
                    // Hôm nay đã ghi nhận rồi: chỉ cần tải lại.
                    runOnUiThread(this::loadHabits);
                } else {
                    runOnUiThread(() -> {
                        Toast.makeText(
                                this,
                                "Không ghi nhận được (HTTP "
                                        + statusCode + ")",
                                Toast.LENGTH_LONG).show();
                        loadHabits();
                    });
                }

            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(
                            this,
                            "Lỗi kết nối: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    loadHabits();
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }
    // Xóa một thói quen (lịch sử hoàn thành của nó cũng bị xóa theo).// add2
    private void deleteHabit(int habitId) {
        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(API_URL + "/" + habitId);
                connection = ApiClient.open(this, url.toString());
                connection.setRequestMethod("DELETE");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                int statusCode = connection.getResponseCode();

                // 200: đã xóa. 404: thói quen đã không còn.
                if (statusCode == 200) {
                    runOnUiThread(() -> {
                        loadHabits();
                        showMessage("Đã xóa thói quen");
                    });
                } else if (statusCode == 404) {
                    runOnUiThread(this::loadHabits);
                } else {
                    runOnUiThread(() -> Toast.makeText(
                            this,
                            "Không xóa được (HTTP " + statusCode + ")",
                            Toast.LENGTH_LONG).show());
                }

            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(
                        this,
                        "Lỗi kết nối: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }
    private void confirmDelete(int habitId, String name) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa thói quen")
                .setMessage("Xóa \"" + name
                        + "\" và toàn bộ lịch sử hoàn thành?")
                .setPositiveButton("Xóa",
                        (dialog, which) -> deleteHabit(habitId))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void displayHabits(JSONArray habits) {
        habitsContainer.removeAllViews();
        txtStatus.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        int total = 0;
        int doneCount = 0;

        for (int i = 0; i < habits.length(); i++) {
            JSONObject habit = habits.optJSONObject(i);

            if (habit == null) {
                continue;
            }

            final int habitId = habit.optInt("id");
            final String name = habit.optString("name", "Chưa có tên");
            final String description = habit.isNull("description")
                    ? "Không có mô tả"
                    : habit.optString("description", "Không có mô tả");
            final String rawDescription = habit.isNull("description")
                    ? ""
                    : habit.optString("description", "");
            final int target = habit.optInt("target_per_week", 7);
            int completedDays = habit.optInt("completed_days", 0);
            boolean doneToday = habit.optInt("completed_today", 0) > 0;

            total++;
            if (doneToday) {
                doneCount++;
            }

            View card = inflater.inflate(
                    R.layout.item_habit, habitsContainer, false);

            TextView txtName = card.findViewById(R.id.txtName);
            TextView txtDescription = card.findViewById(R.id.txtDescription);
            TextView txtProgress = card.findViewById(R.id.txtProgress);
            Button btnDone = card.findViewById(R.id.btnDone);
            Button btnDelete = card.findViewById(R.id.btnDelete);

            txtName.setText(name);
            txtDescription.setText(description);
            txtProgress.setText("Hoàn thành: " + completedDays + " ngày");

            if (doneToday) {
                btnDone.setText("Đã hoàn thành hôm nay ✓");
                btnDone.setEnabled(false);
            } else {
                btnDone.setOnClickListener(v -> {
                    v.performHapticFeedback(
                            HapticFeedbackConstants.VIRTUAL_KEY);
                    v.setEnabled(false);
                    markCompleted(habitId, name);
                });
            }

            btnDelete.setOnClickListener(v -> confirmDelete(habitId, name));

            // Chạm thẻ để sửa, nhấn giữ để xóa.
            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, AddHabitActivity.class);
                intent.putExtra("habit_id", habitId);
                intent.putExtra("name", name);
                intent.putExtra("description", rawDescription);
                intent.putExtra("target_per_week", target);
                startActivity(intent);
            });

            card.setOnLongClickListener(v -> {
                confirmDelete(habitId, name);
                return true;
            });

            // Thẻ trượt nhẹ từ dưới lên và hiện dần, lần lượt từng thẻ.
            card.setAlpha(0f);
            card.setTranslationY(40f);
            habitsContainer.addView(card);
            card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300)
                    .setStartDelay(i * 60L)
                    .start();
        }

        // Thẻ tóm tắt hôm nay.
        txtSummaryCount.setText(doneCount + "/" + total + " thói quen đã xong");
        progressToday.setMax(Math.max(total, 1));
        progressToday.setProgressCompat(doneCount, true);

        txtEmpty.setVisibility(total == 0 ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}