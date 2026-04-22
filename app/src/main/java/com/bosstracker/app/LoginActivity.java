package com.bosstracker.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bosstracker.app.utils.QrLoginHelper;
import com.bosstracker.app.utils.SessionManager;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";
    private static final int POLL_INTERVAL_MS = 2000;  // 每2秒轮询一次
    private static final int POLL_TIMEOUT_MS = 120_000; // 二维码有效期2分钟

    private ImageView ivQrCode;
    private TextView tvStatus;
    private TextView tvHint;
    private Button btnRefresh;
    private ProgressBar progressBar;
    private LinearLayout layoutSuccess;
    private TextView tvSuccessName;
    private Button btnConfirm;

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private QrLoginHelper qrHelper;
    private SessionManager sessionManager;

    private String currentToken = "";
    private final AtomicBoolean polling = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        qrHelper = new QrLoginHelper();
        sessionManager = new SessionManager(this);

        initViews();
        loadQrCode();
    }

    private void initViews() {
        ivQrCode = findViewById(R.id.iv_qr_code);
        tvStatus = findViewById(R.id.tv_qr_status);
        tvHint = findViewById(R.id.tv_hint);
        btnRefresh = findViewById(R.id.btn_refresh_qr);
        progressBar = findViewById(R.id.progress_bar);
        layoutSuccess = findViewById(R.id.layout_success);
        tvSuccessName = findViewById(R.id.tv_success_name);
        btnConfirm = findViewById(R.id.btn_confirm);

        btnRefresh.setOnClickListener(v -> loadQrCode());
        btnConfirm.setOnClickListener(v -> {
            setResult(RESULT_OK);
            finish();
        });

        // 返回按钮
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("扫码登录 Boss 直聘");
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    private void loadQrCode() {
        polling.set(false); // 停止旧的轮询
        setUiState(UiState.LOADING);

        executor.submit(() -> qrHelper.getQrCode(new QrLoginHelper.QrCallback() {
            @Override
            public void onQrCode(String qrImageUrl, String token) {
                currentToken = token;
                loadQrImage(qrImageUrl);
            }

            @Override
            public void onError(String message) {
                mainHandler.post(() -> {
                    setUiState(UiState.ERROR);
                    tvStatus.setText("获取二维码失败：" + message);
                });
            }
        }));
    }

    private void loadQrImage(String qrImageUrl) {
        executor.submit(() -> {
            try {
                URL url = new URL(qrImageUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10_000);
                conn.setReadTimeout(10_000);
                conn.connect();
                InputStream is = conn.getInputStream();
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                is.close();
                conn.disconnect();

                mainHandler.post(() -> {
                    ivQrCode.setImageBitmap(bitmap);
                    setUiState(UiState.QR_SHOWN);
                    startPolling();
                });
            } catch (Exception e) {
                Log.e(TAG, "Load QR image failed", e);
                mainHandler.post(() -> {
                    setUiState(UiState.ERROR);
                    tvStatus.setText("二维码图片加载失败，请刷新重试");
                });
            }
        });
    }

    private void startPolling() {
        polling.set(true);
        long deadline = System.currentTimeMillis() + POLL_TIMEOUT_MS;

        Runnable pollTask = new Runnable() {
            @Override
            public void run() {
                if (!polling.get() || isFinishing()) return;

                if (System.currentTimeMillis() > deadline) {
                    mainHandler.post(() -> {
                        polling.set(false);
                        setUiState(UiState.EXPIRED);
                    });
                    return;
                }

                final String token = currentToken;
                executor.submit(() -> qrHelper.pollOnce(token, (status, cookieStr, userName) -> {
                    if (!polling.get()) return;
                    mainHandler.post(() -> handlePollResult(status, cookieStr, userName));
                }));

                // 2秒后再次轮询
                if (polling.get()) {
                    mainHandler.postDelayed(this, POLL_INTERVAL_MS);
                }
            }
        };

        mainHandler.postDelayed(pollTask, POLL_INTERVAL_MS);
    }

    private void handlePollResult(int status, String cookieStr, String userName) {
        switch (status) {
            case QrLoginHelper.STATUS_WAITING:
                tvStatus.setText("等待扫码...");
                break;

            case QrLoginHelper.STATUS_SCANNED:
                tvStatus.setText("已扫码，请在手机上确认登录");
                ivQrCode.setAlpha(0.5f);
                break;

            case QrLoginHelper.STATUS_SUCCESS:
                polling.set(false);
                sessionManager.saveCookie(cookieStr);
                sessionManager.saveUserName(userName);
                setUiState(UiState.SUCCESS);
                tvSuccessName.setText("欢迎，" + (userName.isEmpty() ? "用户" : userName));
                Toast.makeText(this, "登录成功！", Toast.LENGTH_SHORT).show();
                break;

            case QrLoginHelper.STATUS_EXPIRED:
                polling.set(false);
                setUiState(UiState.EXPIRED);
                break;

            case QrLoginHelper.STATUS_ERROR:
                // 出错不停轮询，继续等待
                tvStatus.setText("轮询异常，继续等待...");
                break;
        }
    }

    // ---- UI 状态枚举 ----

    private enum UiState { LOADING, QR_SHOWN, SUCCESS, EXPIRED, ERROR }

    private void setUiState(UiState state) {
        progressBar.setVisibility(state == UiState.LOADING ? View.VISIBLE : View.GONE);
        ivQrCode.setVisibility((state == UiState.QR_SHOWN || state == UiState.SUCCESS) ? View.VISIBLE : View.GONE);
        ivQrCode.setAlpha(1.0f);
        btnRefresh.setVisibility((state == UiState.EXPIRED || state == UiState.ERROR) ? View.VISIBLE : View.GONE);
        layoutSuccess.setVisibility(state == UiState.SUCCESS ? View.VISIBLE : View.GONE);

        switch (state) {
            case LOADING:
                tvStatus.setText("正在获取二维码...");
                tvHint.setText("");
                break;
            case QR_SHOWN:
                tvStatus.setText("等待扫码...");
                tvHint.setText("请使用 Boss 直聘 App 扫描上方二维码登录");
                break;
            case EXPIRED:
                tvStatus.setText("二维码已过期");
                tvHint.setText("点击「刷新二维码」重新获取");
                break;
            case ERROR:
                tvHint.setText("点击「刷新二维码」重试");
                break;
            case SUCCESS:
                tvStatus.setText("登录成功");
                tvHint.setText("Cookie 已保存，数据抓取将使用真实登录态");
                break;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        polling.set(false);
        mainHandler.removeCallbacksAndMessages(null);
        executor.shutdown();
    }
}
