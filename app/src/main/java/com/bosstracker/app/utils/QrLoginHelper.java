package com.bosstracker.app.utils;

import android.util.Log;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Boss 直聘扫码登录流程：
 * 1. getQrCode()  -- 获取二维码 token 及图片 URL
 * 2. pollLoginStatus(token, callback) -- 轮询扫码结果，成功后回调返回 Cookie 字符串
 */
public class QrLoginHelper {

    private static final String TAG = "QrLoginHelper";

    // 获取二维码
    private static final String URL_QR_GET =
            "https://www.zhipin.com/wapi/zppassport/qrcode/loginQrCode";
    // 轮询扫码状态
    private static final String URL_QR_SCAN =
            "https://www.zhipin.com/wapi/zppassport/qrcode/scanResult";

    public static final int STATUS_WAITING = 0;   // 等待扫码
    public static final int STATUS_SCANNED = 1;   // 已扫码待确认
    public static final int STATUS_SUCCESS = 2;   // 登录成功
    public static final int STATUS_EXPIRED = 3;   // 二维码过期
    public static final int STATUS_ERROR = -1;    // 请求出错

    private final OkHttpClient client;
    /** 用于捕获登录成功后服务端 Set-Cookie */
    private final List<Cookie> capturedCookies = new ArrayList<>();

    public QrLoginHelper() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .cookieJar(new CookieJar() {
                    @Override
                    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
                        capturedCookies.addAll(cookies);
                    }

                    @Override
                    public List<Cookie> loadForRequest(HttpUrl url) {
                        return capturedCookies;
                    }
                })
                .build();
    }

    public interface QrCallback {
        void onQrCode(String qrImageUrl, String token);
        void onError(String message);
    }

    public interface PollCallback {
        /** @param status  STATUS_* 常量 */
        void onStatus(int status, String cookieStr, String userName);
    }

    /**
     * 步骤1：请求二维码。
     * 结果通过 callback 返回（运行在调用线程，请在子线程调用）。
     */
    public void getQrCode(QrCallback callback) {
        Request request = new Request.Builder()
                .url(URL_QR_GET)
                .addHeader("User-Agent", BossHeaders.UA_PC)
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.9")
                .addHeader("Referer", "https://www.zhipin.com/")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            Log.d(TAG, "QR response: " + body);

            JSONObject root = new JSONObject(body);
            int code = root.optInt("code", -1);
            if (code != 0) {
                callback.onError("获取二维码失败: " + root.optString("message", "未知错误"));
                return;
            }
            JSONObject data = root.optJSONObject("zpData");
            if (data == null) {
                callback.onError("二维码数据为空");
                return;
            }
            String token = data.optString("qrToken", "");
            String qrUrl = data.optString("qrUrl", "");
            if (token.isEmpty() || qrUrl.isEmpty()) {
                callback.onError("二维码参数缺失");
                return;
            }
            callback.onQrCode(qrUrl, token);
        } catch (Exception e) {
            Log.e(TAG, "getQrCode error", e);
            callback.onError("网络错误: " + e.getMessage());
        }
    }

    /**
     * 步骤2：轮询扫码结果（在子线程中循环调用，直到成功/超时/出错）。
     * 每次调用只做一次请求并通过 callback 返回状态。
     */
    public void pollOnce(String token, PollCallback callback) {
        String url = URL_QR_SCAN + "?qrToken=" + token;
        Request request = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", BossHeaders.UA_PC)
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Referer", "https://www.zhipin.com/")
                .build();

        try (Response response = client.newCall(request).execute()) {
            // 捕获 Set-Cookie（CookieJar 已处理）
            String body = response.body() != null ? response.body().string() : "";
            Log.d(TAG, "Poll response: " + body);

            JSONObject root = new JSONObject(body);
            int code = root.optInt("code", -1);

            // Boss 直聘约定状态码
            // code=0 且 loginStatus=1 -> 成功
            // code=0 且 loginStatus=0 -> 已扫码等待确认
            // code=40013 或特定 msg -> 过期
            // code=0 且无 loginStatus -> 等待扫码
            JSONObject zpData = root.optJSONObject("zpData");

            if (code == 40013 || "二维码已过期".equals(root.optString("message"))) {
                callback.onStatus(STATUS_EXPIRED, "", "");
                return;
            }

            if (code != 0) {
                callback.onStatus(STATUS_ERROR, "", root.optString("message", "请求失败"));
                return;
            }

            if (zpData == null) {
                callback.onStatus(STATUS_WAITING, "", "");
                return;
            }

            int loginStatus = zpData.optInt("loginStatus", -1);
            if (loginStatus == 1) {
                // 登录成功，组装 Cookie 字符串
                String cookieStr = buildCookieString();
                String userName = zpData.optString("userName", "");
                callback.onStatus(STATUS_SUCCESS, cookieStr, userName);
            } else if (loginStatus == 0) {
                callback.onStatus(STATUS_SCANNED, "", "");
            } else {
                callback.onStatus(STATUS_WAITING, "", "");
            }
        } catch (Exception e) {
            Log.e(TAG, "pollOnce error", e);
            callback.onStatus(STATUS_ERROR, "", e.getMessage());
        }
    }

    /** 将 CookieJar 中捕获的 Cookie 序列化为请求头字符串 */
    public String buildCookieString() {
        StringBuilder sb = new StringBuilder();
        for (Cookie c : capturedCookies) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(c.name()).append("=").append(c.value());
        }
        return sb.toString();
    }
}
