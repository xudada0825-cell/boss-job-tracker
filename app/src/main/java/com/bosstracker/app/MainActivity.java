package com.bosstracker.app;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bosstracker.app.adapter.JobAdapter;
import com.bosstracker.app.model.JobItem;
import com.bosstracker.app.service.FetchService;
import com.bosstracker.app.utils.CityData;
import com.bosstracker.app.utils.SessionManager;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int RC_LOGIN = 1001;

    private JobAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextView tvStatus;
    private TextView tvLoginBadge;
    private ImageView ivLoginIcon;
    private Spinner spinnerCity;
    private SessionManager sessionManager;

    private String selectedCityCode = "100010000";
    private boolean isFirstCitySelection = true;

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    onLoginSuccess();
                }
            });

    private final BroadcastReceiver dataReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String json = intent.getStringExtra(FetchService.EXTRA_JOB_LIST);
            if (json != null) {
                Type listType = new TypeToken<List<JobItem>>() {}.getType();
                List<JobItem> jobs = new Gson().fromJson(json, listType);
                updateUI(jobs);
            }
            swipeRefresh.setRefreshing(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);

        initViews();
        setupCitySpinner();
        updateLoginBadge();
        startFetchService();
        registerDataReceiver();
    }

    private void initViews() {
        swipeRefresh = findViewById(R.id.swipe_refresh);
        tvStatus = findViewById(R.id.tv_status);
        tvLoginBadge = findViewById(R.id.tv_login_badge);
        ivLoginIcon = findViewById(R.id.iv_login_icon);
        RecyclerView recyclerView = findViewById(R.id.recycler_view);
        spinnerCity = findViewById(R.id.spinner_city);

        adapter = new JobAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.accent);
        swipeRefresh.setOnRefreshListener(() -> {
            tvStatus.setText("正在抓取数据...");
            startFetchService();
        });

        // 点击登录状态区域
        View loginArea = findViewById(R.id.layout_login_area);
        loginArea.setOnClickListener(v -> {
            if (sessionManager.isLoggedIn()) {
                showLogoutDialog();
            } else {
                openLoginPage();
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_login) {
            if (sessionManager.isLoggedIn()) {
                showLogoutDialog();
            } else {
                openLoginPage();
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openLoginPage() {
        Intent intent = new Intent(this, LoginActivity.class);
        loginLauncher.launch(intent);
    }

    private void onLoginSuccess() {
        updateLoginBadge();
        Toast.makeText(this, "已登录，正在刷新数据...", Toast.LENGTH_SHORT).show();
        startFetchService();
    }

    private void showLogoutDialog() {
        String name = sessionManager.getUserName();
        String msg = name.isEmpty() ? "确定要退出登录吗？" : "当前账号：" + name + "\n确定要退出登录吗？";
        new AlertDialog.Builder(this)
                .setTitle("账号管理")
                .setMessage(msg)
                .setPositiveButton("退出登录", (d, w) -> {
                    sessionManager.logout();
                    updateLoginBadge();
                    Toast.makeText(this, "已退出登录", Toast.LENGTH_SHORT).show();
                    startFetchService();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateLoginBadge() {
        if (sessionManager.isLoggedIn()) {
            String name = sessionManager.getUserName();
            tvLoginBadge.setText(name.isEmpty() ? "已登录" : name);
            tvLoginBadge.setTextColor(getResources().getColor(R.color.login_active, null));
            ivLoginIcon.setImageResource(R.drawable.ic_person_on);
        } else {
            tvLoginBadge.setText("未登录");
            tvLoginBadge.setTextColor(getResources().getColor(R.color.login_inactive, null));
            ivLoginIcon.setImageResource(R.drawable.ic_person_off);
        }
    }

    private void setupCitySpinner() {
        String[] cityNames = CityData.getDisplayNames();
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, cityNames);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(spinnerAdapter);

        spinnerCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isFirstCitySelection) {
                    isFirstCitySelection = false;
                    return;
                }
                String cityName = cityNames[position];
                selectedCityCode = CityData.getCode(cityName);
                tvStatus.setText("切换城市: " + cityName + "，正在刷新...");
                swipeRefresh.setRefreshing(true);
                startFetchService();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void startFetchService() {
        Intent intent = new Intent(this, FetchService.class);
        intent.putExtra(FetchService.EXTRA_CITY_CODE, selectedCityCode);
        intent.putExtra(FetchService.EXTRA_COOKIE, sessionManager.getCookie());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        tvStatus.setText("正在抓取数据...");
        swipeRefresh.setRefreshing(true);
    }

    private void registerDataReceiver() {
        IntentFilter filter = new IntentFilter(FetchService.ACTION_DATA_UPDATED);
        LocalBroadcastManager.getInstance(this).registerReceiver(dataReceiver, filter);
    }

    private void updateUI(List<JobItem> jobs) {
        boolean loggedIn = sessionManager.isLoggedIn();
        if (jobs == null || jobs.isEmpty()) {
            String hint = loggedIn
                    ? "暂无5分钟内新发布的外贸岗位，5分钟后自动刷新"
                    : "暂无数据（未登录，数据可能受限）";
            tvStatus.setText(hint);
            adapter.setData(new ArrayList<>());
        } else {
            String mode = loggedIn ? "已登录" : "未登录";
            tvStatus.setText("共 " + jobs.size() + " 条外贸招聘（5分钟内）[" + mode + "]");
            adapter.setData(jobs);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LocalBroadcastManager.getInstance(this).unregisterReceiver(dataReceiver);
    }
}
