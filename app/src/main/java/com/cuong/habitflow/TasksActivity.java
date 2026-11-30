package com.cuong.habitflow;

import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TasksActivity extends AppCompatActivity {

    private TextView txtSummary;
    private TextView txtStatus;
    private TextView txtEmpty;
    private LinearLayout tasksContainer;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tasks);

        txtSummary = findViewById(R.id.txtTaskSummary);
        txtStatus = findViewById(R.id.txtTaskStatus);
        txtEmpty = findViewById(R.id.txtTaskEmpty);
        tasksContainer = findViewById(R.id.tasksContainer);

        findViewById(R.id.btnBackTasks).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddTask).setOnClickListener(v ->
                startActivity(new Intent(this, AddTaskActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasks();
    }

    private String todayString() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date());
    }

    private boolean isDone(JSONObject task) {
        return task.optInt("is_completed", 0) == 1;
    }

    // Hạn dạng yyyy-MM-dd, hoặc null nếu không có.
    private String dueOf(JSONObject task) {
        if (task.isNull("due_date")) {
            return null;
        }

        String due = task.optString("due_date", "");
        return due.length() >= 10 ? due.substring(0, 10) : null;
    }

    private void loadTasks() {
        txtStatus.setText("Đang tải công việc...");
        txtStatus.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                ApiClient.Result result = ApiClient.request(
                        this, "GET", ApiClient.TASKS_URL, null);

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                if (!result.isSuccess()) {
                    runOnUiThread(() -> txtStatus.setText(
                            "Không tải được công việc (HTTP "
                                    + result.code + ")"));
                    return;
                }

                JSONArray tasks = new JSONArray(result.body);
                runOnUiThread(() -> displayTasks(tasks));
            } catch (Exception e) {
                runOnUiThread(() -> txtStatus.setText(
                        "Không kết nối được API: " + e.getMessage()));
            }
        });
    }

    private void displayTasks(JSONArray tasks) {
        tasksContainer.removeAllViews();
        txtStatus.setVisibility(View.GONE);

        List<JSONObject> list = new ArrayList<>();

        for (int i = 0; i < tasks.length(); i++) {
            JSONObject task = tasks.optJSONObject(i);

            if (task != null) {
                list.add(task);
            }
        }

        // Chưa xong lên trên, rồi theo hạn gần nhất (không hạn xếp cuối).
        Collections.sort(list, (a, b) -> {
            int c = Boolean.compare(isDone(a), isDone(b));

            if (c != 0) {
                return c;
            }

            String da = dueOf(a) == null ? "9999-99-99" : dueOf(a);
            String db = dueOf(b) == null ? "9999-99-99" : dueOf(b);
            c = da.compareTo(db);

            return c != 0 ? c : Integer.compare(b.optInt("id"), a.optInt("id"));
        });

        int doneCount = 0;
        LayoutInflater inflater = LayoutInflater.from(this);
        String today = todayString();

        for (JSONObject task : list) {
            final int id = task.optInt("id");
            final String title = task.optString("title", "Chưa có tên");
            final boolean done = isDone(task);
            final String due = dueOf(task);
            final String priority = task.optString("priority", "medium");

            if (done) {
                doneCount++;
            }

            View card = inflater.inflate(
                    R.layout.item_task, tasksContainer, false);

            TextView txtTitle = card.findViewById(R.id.txtTaskTitle);
            TextView txtDue = card.findViewById(R.id.txtTaskDue);
            TextView txtPriority = card.findViewById(R.id.txtTaskPriority);
            CheckBox chkDone = card.findViewById(R.id.chkDone);
            Button btnDelete = card.findViewById(R.id.btnDeleteTask);

            txtTitle.setText(title);

            if (done) {
                txtTitle.setPaintFlags(
                        txtTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                txtTitle.setAlpha(0.5f);
            }

            if (due == null) {
                txtDue.setText("Không có hạn");
            } else {
                String[] p = due.split("-");
                String label = "Hạn " + p[2] + "/" + p[1] + "/" + p[0];

                if (!done && due.compareTo(today) < 0) {
                    txtDue.setText(label + " · Quá hạn");
                    txtDue.setTextColor(
                            ContextCompat.getColor(this, R.color.hf_danger));
                } else {
                    txtDue.setText(label);
                }
            }

            switch (priority) {
                case "high":
                    txtPriority.setText("Cao");
                    txtPriority.setTextColor(
                            ContextCompat.getColor(this, R.color.hf_danger));
                    break;
                case "low":
                    txtPriority.setText("Thấp");
                    txtPriority.setTextColor(ContextCompat.getColor(
                            this, R.color.hf_text_secondary));
                    break;
                default:
                    txtPriority.setText("Trung bình");
                    txtPriority.setTextColor(
                            ContextCompat.getColor(this, R.color.hf_warning));
                    break;
            }

            // Đặt trạng thái trước rồi mới gắn bộ lắng nghe.
            chkDone.setChecked(done);
            chkDone.setOnCheckedChangeListener((button, checked) ->
                    updateCompleted(task, checked));

            btnDelete.setOnClickListener(v -> confirmDelete(id, title));

            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, AddTaskActivity.class);
                intent.putExtra("task_id", id);
                intent.putExtra("title", title);
                intent.putExtra("description", task.isNull("description")
                        ? "" : task.optString("description", ""));
                intent.putExtra("due_date", due);
                intent.putExtra("priority", priority);
                intent.putExtra("completed", done);
                startActivity(intent);
            });

            tasksContainer.addView(card);
        }

        txtSummary.setText(doneCount + "/" + list.size()
                + " công việc đã xong");
        txtEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // Đánh dấu xong hoặc chưa xong: PUT gửi lại đủ các trường.
    private void updateCompleted(JSONObject task, boolean checked) {
        executor.execute(() -> {
            try {
                String due = dueOf(task);

                JSONObject body = new JSONObject();
                body.put("title", task.optString("title"));
                body.put("description", task.isNull("description")
                        ? JSONObject.NULL : task.optString("description"));
                body.put("due_date", due == null ? JSONObject.NULL : due);
                body.put("priority", task.optString("priority", "medium"));
                body.put("is_completed", checked);

                ApiClient.Result result = ApiClient.request(
                        this, "PUT",
                        ApiClient.TASKS_URL + "/" + task.optInt("id"), body);

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                runOnUiThread(() -> {
                    if (!result.isSuccess()) {
                        Toast.makeText(this,
                                "Không cập nhật được (HTTP "
                                        + result.code + ")",
                                Toast.LENGTH_LONG).show();
                    }

                    loadTasks();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(this,
                            "Lỗi kết nối: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    loadTasks();
                });
            }
        });
    }

    private void confirmDelete(int id, String title) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa công việc")
                .setMessage("Xóa \"" + title + "\"?")
                .setPositiveButton("Xóa", (dialog, which) -> deleteTask(id))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteTask(int id) {
        executor.execute(() -> {
            try {
                ApiClient.Result result = ApiClient.request(
                        this, "DELETE", ApiClient.TASKS_URL + "/" + id, null);

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                runOnUiThread(() -> {
                    if (!result.isSuccess() && result.code != 404) {
                        Toast.makeText(this,
                                "Không xóa được (HTTP " + result.code + ")",
                                Toast.LENGTH_LONG).show();
                    }

                    loadTasks();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Lỗi kết nối: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}