package com.cuong.habitflow;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;


import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StatsActivity extends AppCompatActivity {

    // Dùng chung địa chỉ máy chủ với MainActivity.
    private static final String STATS_URL =
            MainActivity.API_URL.replace("/api/habits", "/api/stats");

    private static final String[] DAY_LABELS =
            {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    private TextView txtWeekDone;
    private TextView txtBestStreak;
    private TextView txtStatsStatus;
    private LinearProgressIndicator progressWeek;
    private LinearLayout statsContainer;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);

        txtWeekDone = findViewById(R.id.txtWeekDone);
        txtBestStreak = findViewById(R.id.txtBestStreak);
        txtStatsStatus = findViewById(R.id.txtStatsStatus);
        progressWeek = findViewById(R.id.progressWeek);
        statsContainer = findViewById(R.id.statsContainer);

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        loadStats();
    }

    private int dp(int value) {
        return Math.round(
                value * getResources().getDisplayMetrics().density);
    }

    private String todayString() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date());
    }

    private void loadStats() {
        txtStatsStatus.setText("Đang tải thống kê...");
        txtStatsStatus.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(STATS_URL + "?date=" + todayString());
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

                JSONObject data = new JSONObject(result.toString());

                runOnUiThread(() -> displayStats(data));

            } catch (Exception e) {
                runOnUiThread(() -> txtStatsStatus.setText(
                        "Không tải được thống kê: " + e.getMessage()));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void displayStats(JSONObject data) {
        JSONObject summary = data.optJSONObject("summary");
        JSONArray habits = data.optJSONArray("habits");

        if (habits == null) {
            habits = new JSONArray();
        }

        int weekDone = summary == null ? 0 : summary.optInt("week_done");
        int weekTarget = summary == null ? 0 : summary.optInt("week_target");
        int bestStreak = summary == null ? 0 : summary.optInt("best_streak");

        txtWeekDone.setText(
                weekDone + "/" + weekTarget + " lượt đã hoàn thành");
        progressWeek.setMax(Math.max(weekTarget, 1));
        progressWeek.setProgressCompat(weekDone, true);
        txtBestStreak.setText(
                "🔥 Chuỗi hiện tại dài nhất: " + bestStreak + " ngày");

        statsContainer.removeAllViews();

        if (habits.length() == 0) {
            txtStatsStatus.setText("Chưa có thói quen nào để thống kê.");
            txtStatsStatus.setVisibility(View.VISIBLE);
            return;
        }

        txtStatsStatus.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < habits.length(); i++) {
            JSONObject habit = habits.optJSONObject(i);

            if (habit == null) {
                continue;
            }

            int target = habit.optInt("target_per_week", 7);
            int weekCount = habit.optInt("week_count", 0);
            int streak = habit.optInt("streak", 0);

            View card = inflater.inflate(
                    R.layout.item_stat, statsContainer, false);

            TextView txtName = card.findViewById(R.id.txtStatName);
            TextView txtStreak = card.findViewById(R.id.txtStatStreak);
            TextView txtCount = card.findViewById(R.id.txtStatCount);
            LinearProgressIndicator progress =
                    card.findViewById(R.id.progressHabit);
            LinearLayout weekRow = card.findViewById(R.id.weekRow);

            txtName.setText(habit.optString("name", "Chưa có tên"));

            txtStreak.setText(streak > 0
                    ? "🔥 " + streak + " ngày liên tiếp"
                    : "Chưa có chuỗi, hoàn thành hôm nay để bắt đầu");

            txtCount.setText(weekCount + "/" + target + " tuần này");
            progress.setMax(Math.max(target, 1));
            progress.setProgressCompat(Math.min(weekCount, target), true);

            addWeekChips(weekRow, habit.optJSONArray("week"));

            statsContainer.addView(card);
        }
    }

    // 7 ô T2 đến CN: xanh là đã hoàn thành, xám là chưa.
    private void addWeekChips(LinearLayout weekRow, JSONArray week) {
        if (week == null) {
            return;
        }

        for (int i = 0; i < Math.min(7, week.length()); i++) {
            JSONObject day = week.optJSONObject(i);

            if (day == null) {
                continue;
            }

            boolean done = day.optBoolean("done");
            boolean future = day.optBoolean("future");

            TextView chip = new TextView(this);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(0, dp(36), 1f);
            params.setMargins(dp(2), 0, dp(2), 0);
            chip.setLayoutParams(params);
            chip.setGravity(Gravity.CENTER);
            chip.setText(DAY_LABELS[i]);
            chip.setTextSize(12);

            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dp(10));

            if (done) {
                background.setColor(
                        ContextCompat.getColor(this, R.color.hf_success));
                chip.setTextColor(
                        ContextCompat.getColor(this, R.color.hf_on_success));
            } else {
                background.setColor(
                        ContextCompat.getColor(this, R.color.hf_track));
                chip.setTextColor(ContextCompat.getColor(this, future
                        ? R.color.hf_chip_future
                        : R.color.hf_text_secondary));
            }

            chip.setBackground(background);
            weekRow.addView(chip);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}