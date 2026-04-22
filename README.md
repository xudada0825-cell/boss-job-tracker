# Boss直聘外贸招聘追踪 APK

## 功能特性
- 实时抓取 Boss 直聘平台**最新5分钟**发布的外贸类招聘
- 列表显示**公司名称、公司地址、岗位名称、发布时间**
- 支持**29个城市**地区筛选（全国/北京/上海/广州/深圳/义乌/宁波等外贸重点城市）
- **每5分钟自动刷新**（后台 ForegroundService）
- 下拉手动刷新
- 点击条目跳转 Boss 直聘详情页

---

## 项目结构

```
BossJobTracker/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/bosstracker/app/
│       │   ├── MainActivity.java          # 主界面
│       │   ├── adapter/JobAdapter.java    # RecyclerView 适配器
│       │   ├── model/JobItem.java         # 数据模型
│       │   ├── service/
│       │   │   ├── FetchService.java      # 后台抓取 Service
│       │   │   └── BootReceiver.java      # 开机自启
│       │   └── utils/
│       │       ├── BossFetcher.java       # HTTP 抓取+解析逻辑
│       │       └── CityData.java          # 城市代码映射
│       └── res/
│           ├── layout/
│           │   ├── activity_main.xml
│           │   └── item_job.xml
│           ├── values/{colors,strings,themes}.xml
│           ├── drawable/{bg_time_tag,ic_notification}.xml
│           └── xml/network_security_config.xml
├── build.gradle
├── settings.gradle
└── gradle.properties
```

---

## 构建 APK 步骤

### 方法一：Android Studio（推荐）

1. 安装 [Android Studio](https://developer.android.com/studio)（Hedgehog 或更新版本）
2. 打开项目：`File → Open → 选择 BossJobTracker 目录`
3. 等待 Gradle 同步完成
4. 菜单：`Build → Build Bundle(s) / APK(s) → Build APK(s)`
5. APK 输出路径：`app/build/outputs/apk/debug/app-debug.apk`

### 方法二：命令行 Gradle

```bash
cd BossJobTracker
chmod +x gradlew
./gradlew assembleDebug
# APK 在：app/build/outputs/apk/debug/app-debug.apk
```

生成 Release 签名包：
```bash
./gradlew assembleRelease
```

---

## 安装到设备

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## 重要说明

### 关于 Boss 直聘反爬策略
Boss 直聘对未登录请求有频率限制，API 在以下情况可能返回空结果：
- 短时间内请求频率过高
- IP 被临时封锁
- 平台更新了接口参数

**建议**：若遇到持续获取不到数据，可在应用内手动切换城市触发新请求，或等待几分钟后重试。

### 外贸关键词覆盖
当前搜索关键词：外贸、跟单、外贸业务员、国际贸易、外贸跟单、进出口、外贸助理、外贸经理、外贸主管、外贸专员、外贸业务

### 权限说明
- `INTERNET`：网络请求
- `FOREGROUND_SERVICE`：后台持续运行
- `RECEIVE_BOOT_COMPLETED`：开机自启
- `POST_NOTIFICATIONS`：Android 13+ 通知权限

---

## 依赖版本
| 库 | 版本 |
|---|---|
| OkHttp | 4.12.0 |
| Jsoup | 1.17.2 |
| Gson | 2.10.1 |
| Material Components | 1.12.0 |
| WorkManager | 2.9.0 |
| compileSdk | 34 |
| minSdk | 24 (Android 7.0+) |
