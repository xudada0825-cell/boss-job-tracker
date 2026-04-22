package com.bosstracker.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.bosstracker.app.R;
import com.bosstracker.app.model.JobItem;
import com.bosstracker.app.utils.BossFetcher;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FetchService extends Service {

    public static final String ACTION_DATA_UPDATED = "com.bosstracker.DATA_UPDATED";
    public static final String EXTRA_JOB_LIST = "job_list";
    public static final String EXTRA_CITY_CODE = "city_code";
    public static final String EXTRA_COOKIE = "cookie";

    private static final String CHANNEL_ID = "boss_tracker_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final long INTERVAL_MS = 5 * 60 * 1000L; // 5分钟

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final BossFetcher fetcher = new BossFetcher();
    private String currentCityCode = "100010000";

    private final Runnable fetchTask = new Runnable() {
        @Override
        public void run() {
            fetchAndBroadcast();
            handler.postDelayed(this, INTERVAL_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification("正在监控外贸招聘..."));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            if (intent.hasExtra(EXTRA_CITY_CODE)) {
                currentCityCode = intent.getStringExtra(EXTRA_CITY_CODE);
            }
            if (intent.hasExtra(EXTRA_COOKIE)) {
                String cookie = intent.getStringExtra(EXTRA_COOKIE);
                fetcher.setCookie(cookie != null ? cookie : "");
            }
        }
        handler.removeCallbacks(fetchTask);
        handler.post(fetchTask);
        return START_STICKY;
    }

    private void fetchAndBroadcast() {
        final String code = currentCityCode;
        executor.submit(() -> {
            List<JobItem> jobs = fetcher.fetchJobs(code);
            String json = new Gson().toJson(jobs);

            Intent broadcast = new Intent(ACTION_DATA_UPDATED);
            broadcast.putExtra(EXTRA_JOB_LIST, json);

            String loginTag = fetcher.isLoggedIn() ? "[已登录]" : "[未登录]";
            String msg = jobs.isEmpty()
                    ? "暂无5分钟内新发布的外贸岗位 " + loginTag
                    : "已找到 " + jobs.size() + " 条外贸招聘 " + loginTag;
            updateNotification(msg);

            // 通过 LocalBroadcast 通知 Activity
            LocalBroadcastManager.getInstance(FetchService.this)
                    .sendBroadcast(broadcast);
        });
    }

    public void updateCityCode(String cityCode) {
        this.currentCityCode = cityCode;
        handler.removeCallbacks(fetchTask);
        handler.post(fetchTask);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Boss直聘外贸监控",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("实时监控外贸类岗位发布");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Boss直聘外贸追踪")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_notification)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification(text));
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(fetchTask);
        executor.shutdown();
    }
}
