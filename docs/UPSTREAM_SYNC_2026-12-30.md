# 上游同步（2026-12-30）：`upstream/miuix` @ v4.2.0（`06b477d4`）→ `ios` 分支

> 上游仓库：`fuxue-linkong/HamKit`，`miuix` 分支，HEAD `06b477d4`（release: v4.2.0，2026-12-26）
> 本地分支：`ios`（工作分支 `feat/ios-sync-miuix-20261230`，合并提交 `2879de43`）
> 合并基线：`76505426`（2026-11-01）。基线以来上游共 **257 个提交**、271 个文件变化（+28674 / −4058）。

## 0. 总体结论

| 层 | 本轮处理方式 | 状态 |
|---|---|---|
| `app/`（Android Compose / 平台层） | **直接 `git merge upstream/miuix`**，把上游 257 个提交的代码完整合进 `ios` 分支的 Android 工程，冲突逐个按语义解决 | ✅ 已合入并编译、单测通过 |
| `:shared`（跨平台内核） | 上游没有 `shared/`。核查了被 ios 下沉到 `:shared` 的全部 27 个同名文件：**上游自基线以来未再改动它们**，因此内核无需回填 | ✅ 无差异 |
| `iosApp/`（SwiftUI 客户端） | 对上游新功能按 iOS 平台能力逐项移植（下表 §2） | ✅ 已移植主要功能（未在本机编译，靠 CI `iOS Build` 验证） |

## 1. Android 侧合并与冲突处理（`app/` 已完整同步上游 v4.2.0）

合并后 `app/` 相对 `upstream/miuix` 的**唯一差异**：
- 27 个已迁入 `:shared` 的文件不在 `app/` 重复存在（避免双份实现漂移；package 名一致，调用方无感）；
- `app/build.gradle.kts` 多 `implementation(project(":shared"))`，`settings.gradle.kts` 多 `include(":shared")`；
- `MarkdownSanitizer` 保留 ios 版本（commonmark-java 中 `Image` 不继承 `Link`，必须单独匹配；上游注释有误），并保留 `MarkdownSanitizerTest`；
- `SatellitePredictor` 保留委托内核 `PassFinder.nextPass`（唯一实现），并把上游新增的 `maxElevationTime` 映射到 `SatellitePassWindow.maxElevationMs`；
- `HamKitApiTest` / `TleFeedTest` / `TleParserActiveTest` 为 ios 独有测试，保留。

冲突明细：

| 冲突文件 | 解决方式 |
|---|---|
| `SatellitePredictor.kt` | 保留 ios 的 PassFinder 委托（去掉上游带回的私有重复实现），补 `maxElevationTime` |
| `AiHttp.kt` | 取上游完整版（自签 HTTPS `trustAll` 客户端 + 私网强制校验 + `cancelActive` 覆盖全部客户端） |
| `LocationHelper.kt` / `LocationHelperTest.kt` / `MainViewModel.kt` | 取上游（ios 原有改动本就是移植上游 bd937ef，上游已含并叠加了链路追踪诊断） |
| `MarkdownSanitizer.kt` / `GithubMarkdown.kt` / `network_security_config.xml` / `libs.versions.toml` / `website/server/config.mjs` / `app.mjs` | 保留 ios 已有的安全加固（与上游等价），仅注释来源字样差异 |
| `AiAssistantViewModel.kt` | 采用上游（含 `stop()` 取消请求），另在合并后清理一条重复 import |
| `.github/workflows/ci.yml` / `test.yml` | 触发分支保持 `ios`（避免 iOS 分支提交跑 miuix 发布流程）；其余采纳上游：node24 actions（checkout v7 / setup-java v6 / setup-gradle v6 / upload-artifact v7）、构建号递增 + APK 内版本校验、构建版 prerelease 发布（仅 `refs/heads/miuix` 触发，在 ios 分支不会发布 APK） |

### 验证（Windows 本机）

| 检查 | 结果 |
|---|---|
| `:app:compileDebugKotlin` | ✅ BUILD SUCCESSFUL |
| `:app:compileDebugUnitTestKotlin` / `:shared:compileKotlinJvm` | ✅ BUILD SUCCESSFUL |
| `:shared:jvmTest` | ✅ BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` 全量 | ✅ **969 个用例，0 失败**（103 个测试类）。注：本机沙箱内 JaCoCo 的 `-javaagent` 挂载会触发 JVM instrument 断言（环境问题），验证时用临时 init 脚本关闭 JaCoCo agent 并单 fork 执行；CI 环境正常带 JaCoCo 跑 |

## 2. iOS（SwiftUI）侧移植落点

> 11-15 / 11-16 的 ios 提交已经移植过上游到 `98b9b67a`（AI 识图、定位缓存秒回、停止生成、MCP Token 确认、推理等级、自签 HTTPS、输出上限 65536、工具优化、用户协议 v2 等）。本节只列**那之后的新增量**。

### 导航 / 首页 / 设置 / 关于 / 实验页

| 上游提交 | 内容 | iOS 落点 | 状态 |
|---|---|---|---|
| `2590c604` | 卫星独立一级页；AI 助手开关（默认关闭），关闭时隐藏导航页与设置入口，切换后落回设置页 | `AppRootView`（新增「卫星」Tab 复用 `SatelliteManagementView(isTopLevelTab: true)`，标题「卫星」且无返回键；「AI」Tab 按 `FeatureFlagsStore` 条件显示；Tab 选中态绑定 `selectedTab`）；`FeatureFlags.swift`（`ai_assistant_enabled` 持久化，默认 false）；`SettingsView` AI 分区（开关 + 开启才显示的「AI 助手设置」入口）；首页 AI 入口卡同样受开关控制 | ✅ |
| `0701faa2` | 移除首页「附近过境卫星」卡片 | `ContentView` 移除 `NearbyPassesCard`（及其死代码结构体） | ✅ |
| `6cd512b9` | 定位入口标题改「双区定位」 | `ContentView` 入口卡改为「双区定位 · 查看定位状态与位置地图」 | ✅ |
| `aa1dbc54` | 新增「实验性功能」页，含「发送测试过境通知」 | 新增 `LabView.swift`、`Route.lab`；`NotificationManager.sendTestPassNotification`（同链路本地通知，假 ISS、5 秒后触发） | ✅（手环/超级岛为 Android 专属，页内明示不放假开关） |
| `80526ee1` | 设置页七分区重排 + 分区标题 + 统一行首图标/行尾箭头 | `SettingsView` 重排为 更新 / 外观 / 日程提醒 / 实验性功能 / 数据管理 / AI 助手 / 关于与帮助 七区，均带 `SettingsSectionTitle` | ✅（iOS「更新」区放 TLE/转发器刷新，APK 自更新检查不适用） |
| `2090e9a2` | 关于页头像兜底、统一卡片与正文字号 | `SettingsView.AboutView` 头像改 `AsyncImage` phase 处理：加载失败也显示兜底人像（原 placeholder 只在加载期显示） | ✅ |
| `a7ce891f` | 时间数字等宽字形 | 首页时间卡此前已有 `.monospacedDigit()`，本轮无新增 | ✅ 已具备 |

### QSO 日志（`475e47bc` + `bdc215fc`）

| 能力 | iOS 落点 | 状态 |
|---|---|---|
| 呼号（必填/≤12/仅字母数字）+ 频率（1–10000MHz）硬校验；改频段自动联动拨号频率；频段偏差 >±20% 软提示；保存守卫 | `QsoLogSupport.swift` 的 `QsoValidation` + `QsoEditView`（错误文案按字段就近显示、输入自动大写限长） | ✅ |
| 呼号 前缀/精确 匹配、自定义日期区间、时间四档预设；筛选条件与条数可见 | `QsoFilter`（`QsoCallsignMatchMode` / `QsoTimeRange` 含 `.custom`）+ 列表顶部 `DisclosureGroup` 筛选区（多选时隐藏） | ✅ |
| 删除一步完成 + 10 秒撤销 | `DeletedRecordBuffer`（10s Timer 批量缓冲，到期才落库删除；撤销只解除隐藏）+ 底部「已删除 … / 撤销」胶囊浮条 | ✅ |
| 长按多选、点按切换、全选/取消全选、底部「导出所选 / 删除所选」 | `QsoLogListView` 多选模式（另提供导航栏「选择」入口，兼容不擅长长按的用户） | ✅ |
| 导出范围确认：显示筛选条件与「筛选 N / 全部 M」条数对比；导出所选 | 导出前 `confirmationDialog`（筛选结果 ADIF/ADX、全部 ADIF/ADX；多选时导出所选）；`QsoStore.export(format:entries:)` | ✅ |
| `QsoLogEventTracker` 21 个埋点（Logcat + SharedPreferences） | **未移植**：平台专用日志埋点，iOS 无对应需求 | ⚠️ 不移植 |

### 卫星（在境实时更新 / 卡片动效 / 水波背景 / 状态色）

| 上游提交 | 内容 | iOS 落点 | 状态 |
|---|---|---|---|
| `967a2b7f` | 在境状态自动切换 + 本次结束后自动补算下一次 | ① `SatellitePassClock.swift` 的 `satellitePassClockState` / `satellitePassIsActive` 按当前时刻实时推导，卡片倒计时与在境筛选（`SatelliteListItem.isVisible`）不再依赖预测快照；② `TrackerModel.refreshEndedLivePasses` 每 5 秒扫描已过 LOS 的缓存条目（GEO 24h 窗口排除，留 15s `passEndGuard` 防尾差，单星后台补算、防重入、不覆盖更新结果）替换 `nearbyPasses` | ✅ |
| `25221d6e` / `09f05ce3` / `cd01e424` | 在境倒计时水波背景与渐隐边框；仅出境前 3 秒渐隐；卡片圆角与进度容器一致 | 新增 `SatellitePassCardContainer`（Canvas 双层水波 + 从右收缩填充 + `strokeBorder` 同圆角边框 + `TimelineView` 仅在在境时运行；非在境立即清零）；`satellitePassBorderAlpha` 实现最后 3 秒线性渐隐 | ✅ |
| `e3520364` | 卡片展开/收起过渡动画 | 展开按钮 `withAnimation` + 进度/在境变化 `.animation` 过渡 | ✅（用系统过渡替代逐项高度插值） |
| `4b71a87c` | 横屏雷达图按可用高度缩放 | `SatellitePages.SatelliteRadarView` 改 `GeometryReader` 按可用高度计算边长，竖屏限宽 360，外层 `ScrollView` 防裁切 | ✅ |
| `6ede6bcc` / `97ea3eb6` | 状态色令牌化、去掉硬编码状态色 | 新增 `MiuixTheme.statusColors(_ tone)`（success/error/info/warning 三件套）与 `StatusNoticeBar`；卫星管理/详情页 AMSAT「HEARD」、电台激活状态、错误文案等硬编码 `.green`/`.red` 替换为 `MiuixTheme` token | ✅（只替换卫星链路主要点，其余页面后续按需） |
| `99d8f98c` | 统一数字组件 `StatCell` | 新增 `DesignTokens.swift` 的 `StatCell`（hero 30 / primary 22 / inline 15 + 等宽数字）并在卫星管理页统计项落地 | ✅（其余页面未逐处替换） |
| `3b8b7e3f` | 分类管理与归类弹窗布局文案重做 | iOS 分类页为独立 SwiftUI 列表结构，与上游 Compose 弹窗不同源 | ⚠️ 未逐项复刻 |

### AI 设置与加载指示

| 上游提交 | 内容 | iOS 落点 | 状态 |
|---|---|---|---|
| `fe64c338` / `4d16052f` / `c6a7b0ed` | 拆连接卡 / 模型卡、测试连接按钮入连接卡、探针结果就近状态色条、Key 密码框、清除历史确认、单一保存入口 | `AiSettingsView` 拆成 `connectionSection`（连接）与 `modelSection`（模型）；连接卡内新增「测试连接」按钮（内嵌 ProgressView，用 `AiModelCatalog.fetch` 拉模型目录验证 Base URL + Key）与 `StatusNoticeBar` 状态色结果条（就近显示，Base URL 变化即清除）；Key 密码框 + 眼睛切换、清除历史确认、底部统一保存为 iOS 此前已具备 | ✅（测试连接探测 /models，未像 Android 另发非流式 chat probe） |
| `2a396d8a` / `cf97328d` / `1771fe98` | 提供商编辑重构为「列表页 + 双 tab 表单」、卡片层次与弹效 | 提供商弹窗（`AiProfilePickerView`）改为卡片式列表：圆角卡片底、阴影、当前项主色描边与「当前」胶囊、弹簧动画选中；编辑表单已拆「连接 / 模型」两张卡 | ⚠️ **部分移植**：未把编辑表单改成「双 tab 表单」分页结构（iOS 表单分组卡已覆盖同等信息，避免一次性重写千行 Swift 无编译验证） |
| `b0ebfd94` | 补齐加载场景转圈指示 | 首页时间卡天气加载中转圈；卫星管理页「获取定位」（新增 `LocationProvider.isLocating`）、「更新卫星源」按钮与列表加载空态加 ProgressView；雷达页「等待位置解算」加 ProgressView；AI 设置「测试连接」/「获取模型列表」自带转圈/进度 | ✅ |

### 定位诊断（`6c4b97a4` / `d5be3956`）

- `LocationProvider` 新增：每次发起定位生成 8 位 `traceId`，统一输出结构化日志
  `[定位链路:<traceId>] result=OK/FAIL/FALLBACK/TIMEOUT reason=... totalMs=... slow=... slowReason=...`
  覆盖缓存秒回、GPS、缓存兜底、无权限、定位总开关关闭、超时、未知错误各出口；`slow` 按缓存路径 800ms / GPS 4000ms 判定；
  同一 traceId 终态去重只输出一条。
- 与 Android 的差异：Android 的 `LocationMetricRecorder` 会落盘持久化指标（供设置页查看历史统计），iOS 侧本轮只输出到系统控制台日志（Xcode / `simctl spawn ... log show` 可查），未做持久化统计页。⚠️ 部分移植。

## 3. 明确不移植（平台专属 / 上游已自抵消）

| 上游提交 | 内容 | 不移植理由 / 处置 |
|---|---|---|
| `1725d5c0` / `d57dba7a` / `efdb83d5` | Android 16 Live Updates、小米超级岛 extras（后又被移除） | Android 通知栏/HyperOS 专属。iOS 对应能力是 Live Activities，需单独立项（本轮未做）。注：本地工作区有一份未提交的 `ReminderNotificationHelper` Live Updates 实验改动，已原样保留未提交 |
| `0ffbe078` | AlarmManager 闹钟自接力、系统闹钟唤醒、电池白名单引导、AOS 前重排 Worker 等 | Android 无后台运行 / 精确闹钟权限体系专属。iOS 由 UNUserNotificationCenter 预排通知 + 前台重建（`AppRootView` 每次 `.active` 调 `applyReminderSettings()`）+ BGAppRefresh 兜底，已在代码注释说明 |
| `5522905d` / `dbb3dc0e` / `f8f21b36` / `32c67f71` | 支持接收自动构建版（build-* prerelease）、版本号解析、更新弹窗 Retry、CI 构建号 | Android APK 自更新链专属。iOS 以未签名 IPA 分发、用户自行重签，App 内不做 APK 更新检查（若以后 iOS 接 TestFlight/OTA 再单做） |
| `475e47bc` 内 IME 相关 / `66a13c48` / `e9b01fe8` / `e652245c` / `e9b01fe8` | QSO 列表 `imeNestedScroll`、IME 生命周期收拢、呼号筛选弹窗防唤起键盘 | Android Compose `WindowInsets.ime` 专属问题；iOS 键盘由 UITextField 焦点自然控制，无此问题 |
| `285437ea` + `f48065d5` | 大屏适配宽度断点导航三态 → Revert | 上游自身先加后撤，净效果为 0，无需移植 |
| `3b8b7e3f` 的像素级布局 / `10f54b75` / `77b02b8a` / `86f445f4` 的 Compose 动效曲线与 PressableBox | `DesignTokens.kt` 圆角/动效 token、`LinkedCardGroup`、`PressableBox` | iOS 使用 SwiftUI 原生弹簧/过渡动画与 `MiuixGroupCard` 分组卡（视觉上同为连体卡），不移植 Android 专用按压指示器实现 |

## 4. 构建 / CI 注意事项

- 新增 Swift 文件位于 `iosApp/HamKit/` 下，`project.yml` 用目录声明 `sources`，自动入工程；
  改了 `Route` 枚举（新增 `case lab`）由 `RouteDestination` 的穷尽 `switch` 覆盖（已同步加 case）。
- 冒烟脚本：`-smokeManage` 仍会往首页导航栈 push `satelliteManagement` 路由（该路由保留），截图流程不受影响；
  `-smokeAI*` 系列直接 push `.aiAssistant` 路由，不受「AI Tab 默认关闭」影响。
- Swift 代码在 Windows 上**未经本地编译**，需以 CI `iOS Build`（macOS + Xcode + xcodebuild + 模拟器冒烟截图）为准。
