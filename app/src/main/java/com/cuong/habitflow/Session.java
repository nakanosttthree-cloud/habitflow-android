package com.cuong.habitflow;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

// Lưu phiên đăng nhập (mã đăng nhập) trên máy.
final class Session {

    private static final String PREFS = "habitflow_session";

    private Session() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String getToken(Context context) {
        return prefs(context).getString("token", null);
    }

    static String getUsername(Context context) {
        return prefs(context).getString("username", "");
    }

    static String getEmail(Context context) {
        return prefs(context).getString("email", "");
    }

    static boolean isEmailVerified(Context context) {
        return prefs(context).getBoolean("email_verified", false);
    }

    static void setEmailVerified(Context context, boolean verified) {
        prefs(context).edit()
                .putBoolean("email_verified", verified)
                .apply();
    }

    static void save(Context context, String token, String username,
                     String email, boolean emailVerified) {
        prefs(context).edit()
                .putString("token", token)
                .putString("username", username)
                .putString("email", email)
                .putBoolean("email_verified", emailVerified)
                .apply();
    }

    static void clear(Context context) {
        prefs(context).edit().clear().apply();
    }

    // Xóa phiên và quay về màn hình đăng nhập.
    static void logout(Activity activity) {
        clear(activity);

        Intent intent = new Intent(activity, LoginActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}