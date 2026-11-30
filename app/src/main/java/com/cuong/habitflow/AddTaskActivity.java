package com.cuong.habitflow;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Màn hình dùng chung cho THÊM và SỬA công việc.
// Nếu Intent có "task_id" thì là chế độ sửa.
public class AddTaskActivity extends AppCompatActivity {

    private TextInputLayout tilTitle;
    private EditText edtTitle;
    private EditText edtDescription;
    private Button btnPickDate;
    private Button btnSave;
    private MaterialButtonToggleGroup togglePriority;

    private int taskId = -1;          // -1 nghĩa là đang thêm mới
    private boolean taskCompleted;    // giữ nguyên trạng thái khi sửa
    private String dueDate = null;    // dạng yyyy-MM-dd hoặc null

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_task);

        TextView txtFormTitle = findViewById(R.id.txtTaskFormTitle);
        tilTitle = findViewById(R.id.tilTaskTitle);
        edtTitle = findViewById(R.id.edtTaskTitle);
        edtDescription = findViewById(R.id.edtTaskDescription);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnSave = findViewById(R.id.btnSaveTask);
        togglePriority = findViewById(R.id.togglePriority);

        togglePriority.check(R.id.btnMedium);

        taskId = getIntent().getIntExtra("task_id", -1);

        if (taskId != -1) {
            txtFormTitle.setText("Sửa công việc");
            edtTitle.setText(getIntent().getStringExtra("title"));
            edtDescription.setText(getIntent().getStringExtra("description"));
            taskCompleted = getIntent().getBooleanExtra("completed", false);
            dueDate = getIntent().getStringExtra("due_date");

            String priority = getIntent().getStringExtra("priority");
            if ("low".equals(priority)) {
                togglePriority.check(R.id.btnLow);
            } else if ("high".equals(priority)) {
                togglePriority.check(R.id.btnHigh);
            }
        }

        showDueDate();

        btnPickDate.setOnClickListener(v -> pickDate());
        findViewById(R.id.btnClearDate).setOnClickListener(v -> {
            dueDate = null;
            showDueDate();
        });
        findViewById(R.id.btnCancelTask).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> save());
    }

    private void showDueDate() {
        if (dueDate == null || dueDate.length() < 10) {
            btnPickDate.setText("Chọn ngày");
            return;
        }

        String[] p = dueDate.substring(0, 10).split("-");
        btnPickDate.setText(p[2] + "/" + p[1] + "/" + p[0]);
    }

    private void pickDate() {
        Calendar cal = Calendar.getInstance();

        if (dueDate != null && dueDate.length() >= 10) {
            String[] p = dueDate.substring(0, 10).split("-");
            cal.set(Integer.parseInt(p[0]),
                    Integer.parseInt(p[1]) - 1,
                    Integer.parseInt(p[2]));
        }

        new DatePickerDialog(this, (view, year, month, day) -> {
            dueDate = String.format(
                    Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            showDueDate();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private String selectedPriority() {
        int id = togglePriority.getCheckedButtonId();

        if (id == R.id.btnLow) {
            return "low";
        }

        return id == R.id.btnHigh ? "high" : "medium";
    }

    private void save() {
        final String title = edtTitle.getText() == null
                ? "" : edtTitle.getText().toString().trim();
        final String description = edtDescription.getText() == null
                ? "" : edtDescription.getText().toString().trim();
        final boolean isEdit = taskId != -1;
        final String priority = selectedPriority();
        final String due = dueDate;

        tilTitle.setError(null);

        if (title.isEmpty()) {
            tilTitle.setError("Vui lòng nhập tên công việc");
            return;
        }

        btnSave.setEnabled(false);

        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("title", title);
                body.put("description",
                        description.isEmpty() ? JSONObject.NULL : description);
                body.put("due_date", due == null ? JSONObject.NULL : due);
                body.put("priority", priority);

                if (isEdit) {
                    // PUT ghi đè mọi trường nên phải gửi lại trạng thái.
                    body.put("is_completed", taskCompleted);
                }

                ApiClient.Result result = ApiClient.request(
                        this,
                        isEdit ? "PUT" : "POST",
                        isEdit ? ApiClient.TASKS_URL + "/" + taskId
                                : ApiClient.TASKS_URL,
                        body);

                if (result.code == 401) {
                    runOnUiThread(() -> Session.logout(this));
                    return;
                }

                runOnUiThread(() -> {
                    if (result.isSuccess()) {
                        Toast.makeText(this,
                                isEdit ? "Đã lưu thay đổi"
                                        : "Đã thêm công việc",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this,
                                "Không lưu được (HTTP " + result.code + ")",
                                Toast.LENGTH_LONG).show();
                        btnSave.setEnabled(true);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(this,
                            "Lỗi kết nối: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    btnSave.setEnabled(true);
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