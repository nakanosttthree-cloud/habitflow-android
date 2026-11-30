package com.cuong.habitflow;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

// Các hàm dùng chung để gọi API.
final class ApiClient {

    // Địa chỉ API xác thực, suy ra từ API_URL trong MainActivity.
    static final String AUTH_URL =
            MainActivity.API_URL.replace("/api/habits", "/api/auth");
    // Địa chỉ API công việc.
    static final String TASKS_URL =
            MainActivity.API_URL.replace("/api/habits", "/api/tasks");

    private ApiClient() {
    }

    static final class Result {
        final int code;
        final String body;

        Result(int code, String body) {
            this.code = code;
            this.body = body;
        }

        boolean isSuccess() {
            return code >= 200 && code < 300;
        }

        // Lấy câu thông báo do server trả về (trường "message").
        String message(String fallback) {
            try {
                return new JSONObject(body).optString("message", fallback);
            } catch (Exception e) {
                return fallback;
            }
        }
    }

    // Mở kết nối và tự gắn mã đăng nhập nếu có.
    static HttpURLConnection open(Context context, String address)
            throws IOException {
        HttpURLConnection connection =
                (HttpURLConnection) new URL(address).openConnection();

        String token = Session.getToken(context);

        if (token != null) {
            connection.setRequestProperty(
                    "Authorization", "Bearer " + token);
        }

        return connection;
    }

    // Gửi JSON bằng POST, không cần mã đăng nhập.
    static Result postJson(String address, JSONObject body)
            throws Exception {
        return postJson(null, address, body);
    }

    // Gửi JSON bằng POST. Nếu có context thì gắn kèm mã đăng nhập.
    static Result postJson(Context context, String address,
                           JSONObject body) throws Exception {
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(address).openConnection();
            connection.setRequestMethod("POST");
            // Thời gian chờ dài hơn để chịu được lần khởi động chậm trên cloud.
            connection.setConnectTimeout(60000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty(
                    "Content-Type", "application/json; charset=UTF-8");

            if (context != null) {
                String token = Session.getToken(context);

                if (token != null) {
                    connection.setRequestProperty(
                            "Authorization", "Bearer " + token);
                }
            }

            connection.setDoOutput(true);

            try (OutputStream os = connection.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = connection.getResponseCode();

            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            return new Result(code, readAll(stream));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
    // Gửi yêu cầu với phương thức bất kỳ, tự gắn mã đăng nhập.
    static Result request(Context context, String method, String address,
                          JSONObject body) throws Exception {
        HttpURLConnection connection = null;

        try {
            connection = open(context, address);
            connection.setRequestMethod(method);
            connection.setConnectTimeout(60000);
            connection.setReadTimeout(60000);

            if (body != null) {
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8");
                connection.setDoOutput(true);

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(body.toString()
                            .getBytes(StandardCharsets.UTF_8));
                }
            }

            int code = connection.getResponseCode();

            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            return new Result(code, readAll(stream));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;

            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }

        return result.toString();
    }
}