# Android 16 Live Updates 接入说明

> 适用版本：Android 16（API 36）及以上；低版本自动退回普通通知。
> 相关代码：`data/reminder/`、`data/aprs/AprsService.kt`、`permission/PermissionManager.kt`、`AndroidManifest.xml`。

## 一、能力概览

Live Updates 是 Android 16 的「实时动态通知」：符合条件的 `ongoing` 通知会被系统提升为
锁屏顶部卡片 / 通知栏置顶卡片 / 状态栏 chip，用户可在系统设置中按应用整体开关
（Android 16 QPR2 起开放给第三方应用）。

| 能力 | 代码 | 说明 |
|---|---|---|
| 过境提醒 → 实时动态 | `ReminderReceiver` → `SatellitePassLiveUpdateService` | 提醒触发后启动前台服务，`ProgressStyle` 进度条持续推进至 LOS |
| 状态栏芯片（Status Chip） | `setShortCriticalText` | 展示 `10m` / `余5m` / `余45s`（≤6 字符，完整显示） |
| 进度条阶段与打点 | `NotificationCompat.ProgressStyle` | 即将入境（蓝）→ 在境攀升段（青绿）/ 下降段（琥珀），TCA 最大仰角处打点 |
| 权限引导 | `PermissionManager` / `PermissionScreen` | Android 16+ 增加「实时动态通知」状态行，跳转 `ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`（无该 Activity 时退回通知设置） |
| APRS 前台服务 | `AprsService` | 连接期间 `setRequestPromotedOngoing(true)`（既有能力） |

## 二、官方准入条件对照

| 条件 | 本项目的满足方式 |
|---|---|
| 样式为 Standard / BigText / Call / `ProgressStyle` / MetricStyle 之一 | 过境实时动态使用 `ProgressStyle`；静态兜底使用 `BigTextStyle` |
| Manifest 声明 `POST_PROMOTED_NOTIFICATIONS` | 已声明（非运行时权限） |
| `setRequestPromotedOngoing(true)` | Live Update / APRS 通知均调用 |
| 必须 `ongoing` | `setOngoing(true)` |
| 必须设置 `contentTitle` | 是（`<卫星名> 即将过境` / `正在过境`） |
| 不得设置 `customContentView` | 未使用 RemoteViews |
| 不得为 group summary / `setColorized(true)` | 未使用 |
| 渠道重要性不得为 `IMPORTANCE_MIN` | `satellite_pass_reminder` 为 HIGH / DEFAULT / LOW；`aprs_service` 为 LOW |

## 三、卫星过境 Live Update 设计

### 3.1 生命周期

```
AlarmManager(AOS - leadMinutes)
        │  ReminderReceiver 触发（精确闹钟，属后台启动 FGS 官方豁免）
        ▼
SatellitePassLiveUpdateService.startForeground()  ← API 36+ 且权限齐备
        │
        ├─ now < AOS     「即将入境」阶段：整条进度条 = 准备倒计时（提醒触发 → AOS）
        │                 文案「距入境 9 分 30 秒 · AOS 14:32:05 · 最大仰角 42°」
        │                 chip：10m / 45s
        ├─ AOS ≤ now < LOS「正在过境」阶段：整条进度条 = AOS → LOS 在境进度（0..1000）
        │                 TCA 有效时拆为「上升段 AOS→TCA / 下降段 TCA→LOS」并在 TCA 打点
        │                 文案「距出境 4 分 12 秒 · 最大仰角 42°（14:37:05 峰值）」
        │                 chip：余4m / 余18s
        └─ now ≥ LOS     cancel 通知 + stopForeground(REMOVE) + stopSelf()
```

- **自适应刷新节拍**（`SatellitePassLiveUpdateCalculator.nextRefreshDelayMs`）：
  即将入境阶段 15s/次（最后 60s 加密到 2s）；在境阶段 5s/次（最后 60s 加密到 2s）；
  且永不跨过 AOS / LOS 边界（避免漏掉阶段切换）。
- **进度条坐标**：`PROGRESS_MAX = 1000`，各段长度之和恒等于最大值；TCA 坐标钳制在
  `[1, 999]` 保证两段长度均为正整数（`ProgressStyle.Segment` 要求 > 0）。
- **旧数据兼容**：`ReminderItem.maxElevationTimeMillis` 为 0（旧版本写入的提醒项）时不绘制
  TCA 打点，进度条退化为单段。
- **不打扰用户**：首次发布 `setOnlyAlertOnce(false)`（沿用渠道声音/振动设置），后续进度刷新
  `setOnlyAlertOnce(true)` 静默更新；`setDeleteIntent` 捕获用户手动划掉，同一轮过境
  （按 `catalogNumber + losTimeMillis` 识别）不再推回。
- **异常与降级**：
  - 非 Android 16 或缺少 `FOREGROUND_SERVICE_SPECIAL_USE` / `POST_NOTIFICATIONS` → 静态通知兜底；
  - 精确闹钟不可用回退到 `setAndAllowWhileIdle` 时，后台启动 FGS 可能被系统拒绝
    （`ForegroundServiceStartNotAllowedException`），`tryStart` 捕获后同样退回静态通知；
  - `startForeground` 被厂商 ROM 拒绝时按 `SstvCaptureService` 相同策略用 type 0 补登记消除
    5 秒超时异常，再退回静态通知；
  - `setTimeoutAfter(LOS - now + 3s)` 兜底：即便服务进程被强杀，通知也会在过境结束后自动消失。
- **前台服务类型**：`specialUse`（`android.permission.FOREGROUND_SERVICE_SPECIAL_USE` +
  `PROPERTY_SPECIAL_USE_FGS_SUBTYPE = satellite_pass_live_update`），不占用 `dataSync`
  每日 6 小时配额。单次运行仅覆盖一次过境窗口（一般 < 40 分钟）。

### 3.2 关键文件

| 文件 | 职责 |
|---|---|
| `data/reminder/SatellitePassLiveUpdateCalculator.kt` | 纯逻辑：阶段/进度分段/TCA 打点/chip 文案/刷新节拍 |
| `data/reminder/SatellitePassLiveUpdateService.kt` | 前台服务：启动/更新/收尾、用户划掉处理、多星并发 |
| `data/reminder/ReminderNotificationHelper.kt` | `buildPassLiveUpdateNotification()` 与静态兜底通知 |
| `data/reminder/ReminderReceiver.kt` | 手机通道触发时优先 `tryStart`，失败回退静态通知 |
| `data/reminder/ReminderScheduler.kt` | Intent 传递 TCA；`cancel()` 同步收起 Live Update |
| `permission/PermissionManager.kt` | `canPostPromotedNotifications()` 状态与设置页跳转 |
| `ui/MainViewModel.kt` | `sendTestPassNotification()` 走真实链路；补齐 TCA 字段 |
| `res/drawable/ic_satellite_live.xml` | 通知小图标与 ProgressStyle tracker 图标 |

### 3.3 本机验证

1. Android 16（QPR1+）设备安装 debug APK；
2. 实验性功能页点击「发送测试过境通知」：15 秒后进入在境，3 分钟后经过 TCA 打点，10 分钟后自动消失；
3. 观察锁屏顶部卡片、通知栏置顶、状态栏 chip（`15s` → `余9m`）与进度条推进；
4. 过境中手动划掉通知：本轮不再弹回；
5. 关闭系统设置里本应用的「实时动态通知」（权限页 → 实时动态通知）：通知降级为普通样式，
   进度仍正常更新；关闭通知权限：不再弹出且不崩溃。

## 四、遗留与注意

- `docs/XIAOMI_HYPERISLAND_INTEGRATION.md` 中的超级岛 extras 方案已弃用，仅保留研究记录。
- 若上架 Google Play，需在 Play Console 声明 `specialUse` 前台服务类型并填写
  `satellite_pass_live_update` 用途说明。
- 用户手动「暂停/忽略」Live Update 后系统可能降级展示，属系统行为，应用不做对抗。
