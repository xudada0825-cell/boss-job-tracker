package com.bosstracker.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 持久化 Boss 直聘登录态 Cookie。
 * Cookie 写入后由 BossFetcher 每次请求时注入。
 */
public class SessionManager {

    private static final String PREF_NAME = "boss_session";
    private static final String KEY_COOKIE = "cookie";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_LOGIN_TIME = "login_time";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveCookie(String cookie) {
        prefs.edit()
                .putString(KEY_COOKIE, cookie)
                .putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
                .apply();
    }

    public void saveUserName(String name) {
        prefs.edit().putString(KEY_USER_NAME, name).apply();
    }

    public String getCookie() {
        return prefs.getString(KEY_COOKIE, "");
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "");
    }

    public boolean isLoggedIn() {
        return !getCookie().isEmpty();
    }

    /** Cookie 有效期 7 天 */
    public boolean isCookieExpired() {
        long loginTime = prefs.getLong(KEY_LOGIN_TIME, 0);
        return System.currentTimeMillis() - loginTime > 7L * 24 * 60 * 60 * 1000;
    }

    public void logout() {
        prefs.edit().clear().apply();
    }
}
