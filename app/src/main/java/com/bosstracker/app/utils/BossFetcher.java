package com.bosstracker.app.utils;

import android.util.Log;

import com.bosstracker.app.model.JobItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 抓取 Boss 直聘外贸相关岗位数据。
 * 支持未登录（匿名）和已登录（携带 Cookie）两种模式。
 */
public class BossFetcher {

    private static final String TAG = "BossFetcher";

    private static final String[] TRADE_KEYWORDS = {
            "外贸", "跟单", "外贸业务员", "国际贸易", "外贸跟单", "进出口", "外贸助理",
            "外贸经理", "外贸主管", "外贸专员", "外贸业务"
    };

    private static final String BASE_URL =
            "https://www.zhipin.com/wapi/zpgeek/search/joblist.json";

    private final OkHttpClient client;
    /** 登录态 Cookie，空字符串表示未登录 */
    private String cookie = "";

    public BossFetcher() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    public void setCookie(String cookie) {
        this.cookie = cookie != null ? cookie : "";
    }

    public boolean isLoggedIn() {
        return !cookie.isEmpty();
    }

    /**
     * 抓取指定城市的外贸招聘数据，返回过去5分钟内发布的条目。
     *
     * @param cityCode Boss直聘城市代码，空字符串或"101"表示全国
     * @return JobItem 列表
     */
    public List<JobItem> fetchJobs(String cityCode) {
        List<JobItem> results = new ArrayList<>();
        for (String keyword : TRADE_KEYWORDS) {
            try {
                List<JobItem> items = fetchByKeyword(keyword, cityCode);
                // 去重：按公司名+职位标题
                for (JobItem item : items) {
                    if (!isDuplicate(results, item)) {
                        results.add(item);
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Fetch failed for keyword: " + keyword, e);
            }
        }
        return results;
    }

    private List<JobItem> fetchByKeyword(String keyword, String cityCode) throws IOException {
        List<JobItem> items = new ArrayList<>();

        // 构造请求 URL
        String city = (cityCode == null || cityCode.isEmpty()) ? "100010000" : cityCode;
        String url = BASE_URL
                + "?scene=1&query=" + java.net.URLEncoder.encode(keyword, "UTF-8")
                + "&city=" + city
                + "&industry=&salary=&experience=&degree=&page=1&pageSize=20&multiSubIndustryCode=";

        Request.Builder builder = new Request.Builder()
                .url(url)
                .addHeader("User-Agent", BossHeaders.UA_PC)
                .addHeader("Accept", "application/json, text/plain, */*")
                .addHeader("Accept-Language", "zh-CN,zh;q=0.9")
                .addHeader("Referer", "https://www.zhipin.com/web/geek/job?query=" + keyword);

        // 携带登录 Cookie 以获取真实完整数据
        if (!cookie.isEmpty()) {
            builder.addHeader("Cookie", cookie);
        }

        Request request = builder.build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                Log.w(TAG, "HTTP " + response.code() + " for keyword: " + keyword);
                return items;
            }
            String body = response.body() != null ? response.body().string() : "";
            items = parseJsonResponse(body, keyword);
        }
        return items;
    }

    private List<JobItem> parseJsonResponse(String json, String keyword) {
        List<JobItem> items = new ArrayList<>();
        try {
            org.json.JSONObject root = new org.json.JSONObject(json);
            int code = root.optInt("code", -1);
            if (code != 0) {
                Log.w(TAG, "API code=" + code + " message=" + root.optString("message"));
                return items;
            }
            org.json.JSONObject zpData = root.optJSONObject("zpData");
            if (zpData == null) return items;

            org.json.JSONArray jobList = zpData.optJSONArray("jobList");
            if (jobList == null) return items;

            long now = System.currentTimeMillis();
            long fiveMinMs = 5 * 60 * 1000L;

            for (int i = 0; i < jobList.length(); i++) {
                org.json.JSONObject job = jobList.getJSONObject(i);
                String publishTimeStr = job.optString("lastModifyTime", "");
                // Boss 返回时间戳（毫秒）
                long publishTs = job.optLong("lastModifyTime", 0);
                if (publishTs == 0) {
                    // 部分版本为字符串格式"刚刚"/"1分钟前"
                    publishTs = parseRelativeTime(publishTimeStr, now);
                }

                // 只保留5分钟内发布
                if (now - publishTs > fiveMinMs) continue;

                String companyName = job.optString("brandName", "");
                String jobTitle = job.optString("jobName", "");
                String city = job.optString("cityName", "");
                String areaDistrict = job.optString("areaDistrict", "");
                String businessDistrict = job.optString("businessDistrict", "");
                String address = buildAddress(city, areaDistrict, businessDistrict);
                String encryptJobId = job.optString("encryptJobId", "");
                String detailUrl = "https://www.zhipin.com/job_detail/" + encryptJobId + ".html";

                if (!companyName.isEmpty()) {
                    JobItem item = new JobItem(
                            companyName, address, jobTitle,
                            formatPublishTime(publishTs, now), city, detailUrl
                    );
                    items.add(item);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "JSON parse error", e);
        }
        return items;
    }

    private String buildAddress(String city, String area, String business) {
        StringBuilder sb = new StringBuilder();
        if (!city.isEmpty()) sb.append(city);
        if (!area.isEmpty()) { if (sb.length() > 0) sb.append(" "); sb.append(area); }
        if (!business.isEmpty()) { if (sb.length() > 0) sb.append(" "); sb.append(business); }
        return sb.length() > 0 ? sb.toString() : "地址未知";
    }

    /**
     * 解析相对时间字符串（"刚刚"、"N分钟前"）为毫秒时间戳。
     */
    private long parseRelativeTime(String text, long now) {
        if (text == null || text.isEmpty()) return 0;
        if (text.contains("刚刚")) return now;
        if (text.contains("分钟前")) {
            try {
                int mins = Integer.parseInt(text.replaceAll("[^0-9]", ""));
                return now - mins * 60 * 1000L;
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    private String formatPublishTime(long ts, long now) {
        long diff = now - ts;
        long secs = diff / 1000;
        if (secs < 60) return "刚刚";
        long mins = secs / 60;
        if (mins < 60) return mins + "分钟前";
        return "较早";
    }

    private boolean isDuplicate(List<JobItem> list, JobItem item) {
        for (JobItem existing : list) {
            if (existing.getCompanyName().equals(item.getCompanyName())
                    && existing.getJobTitle().equals(item.getJobTitle())) {
                return true;
            }
        }
        return false;
    }
}
