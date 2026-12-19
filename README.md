---
AIGC:
    Label: "1"
    ContentProducer: 001191440300708461136T1XGW3
    ProduceID: 0a9cdaac69a871d0d87d782288629842_c92d7edcfba811f19b6352540072b1e8
    ReservedCode1: m5iHbqFMWXn3bjOLKPxBmuHW57shdX/9DokrCNuRo7a0+NXPGYLG37yfrYkj7Tpgzu6fxxCYn7Nk7zCODRnLlQvFFK9pWXOBuQ1jgdGfDPqRxjXn8q/WmEJKYRHWeQHTFNvKh0pWjlPAiBMdC+jjeoMh56M/ViSGqMLPw41WDH2LM/RxpPuPSRCWCUE=
    ContentPropagator: 001191440300708461136T1XGW3
    PropagateID: 0a9cdaac69a871d0d87d782288629842_c92d7edcfba811f19b6352540072b1e8
    ReservedCode2: m5iHbqFMWXn3bjOLKPxBmuHW57shdX/9DokrCNuRo7a0+NXPGYLG37yfrYkj7Tpgzu6fxxCYn7Nk7zCODRnLlQvFFK9pWXOBuQ1jgdGfDPqRxjXn8q/WmEJKYRHWeQHTFNvKh0pWjlPAiBMdC+jjeoMh56M/ViSGqMLPw41WDH2LM/RxpPuPSRCWCUE=
---

# HyperMusic —— 基于 Miuix 的音乐播放器

一款 Android 音乐播放器：界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 的 Android 构件），播放内核为 AndroidX Media3 / ExoPlayer，账号体系接入酷狗概念版（扫码登录 + 每日自动签到），构建走 GitHub Actions 云端完成。

## 基本信息

| 项 | 值 |
| --- | --- |
| 项目名 | HyperMusic-基于miuix的音乐播放器 |
| 应用名（桌面显示） | HyperMusic |
| 当前包名 / applicationId | `com.miuixmusic.player` |
| 规划包名 | `com.hyper.player`（见「包名迁移计划」） |
| 仓库 | `leimingkl/HyperMusic` |
| minSdk / targetSdk / compileSdk | 30 / 37 / 37.1 |
| AGP / Kotlin / Gradle | 9.5.3 / 2.5.0 / 9.9.4 |
| UI 框架 | `top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06` |
| 播放内核 | `androidx.media3:media3-exoplayer:1.5.1`、`media3-common:1.5.1` |
| JDK | 17+（Actions 使用 JDK 21） |
| 版本 | versionCode 1 / versionName 0.1.0 |

## 已实现功能（当前进度）

### 1. 主框架
- Miuix `Scaffold` + `NavigationBar`，底部三个 tab：**发现 / 本地音乐 / 我的**。
- 选中项用 `rememberSaveable` 保存，旋转与重建不丢失。
- 二级页面（账号、设置、播放详情）统一由 `BackHandler` 接管返回。
- 内置 `ImageVector` 图标（首页、本地音乐、我的、音符、返回、箭头），不依赖额外图标库。

### 2. 发现页（首页）
- 深色首页布局：顶部时段问候（早上好 / 下午好 / 晚上好）+ 昵称、账号登录状态。
- 双推荐卡：**每日推荐**、**私人雷达**，各带渐变底色，点击即起播或随机播放。
- 推荐歌曲列表：取自本地扫描结果（最多 30 首），展示序号、曲名、艺术家、时长，点击以整份列表为队列播放。
- 顶栏与内容区均做状态栏避让。

### 3. 本地音乐
- `LocalAudioScanner`：通过 MediaStore 扫描设备音频，产出 `LocalAudio(id, title, artist, album, durationMs, uri, path)`。
- 权限：Android 13+ 申请 `READ_MEDIA_AUDIO`，Android 12 及以下回落到 `READ_EXTERNAL_STORAGE`；无权限时先申请、授权后自动扫描。
- `LocalAudioStore`：扫描结果以 SharedPreferences + JSON 持久化，进入页面即恢复上次结果，无需每次重扫。
- 列表展示曲名、艺术家、时长，当前播放项高亮；点击任一首即以整份列表为队列起播。

### 4. 我的页
- 顶部登录卡片：未登录显示「点击登录」，已登录显示酷狗昵称，点击进入账号二级页。
- 功能入口：收藏、歌单（占位提示）、设置（已接入设置二级页），条目带右箭头与分组圆角卡片。

### 5. 账号页（酷狗概念版）
- 顶栏 `statusBarsPadding()` 避让状态栏，返回按钮不与状态栏重叠。
- 渐变登录卡片：头像占位、昵称 / 用户 ID、登录入口与箭头。
- 扫码登录：`KugouApi` 申请二维码 → 展示二维码 → 轮询扫码结果，成功后落库 token / userid。
- 登录态展示：VIP 到期时间、今日签到状态，提供「立即签到」「退出登录」操作。

### 6. 设置页
- 标题「设置」，副标题「个性化你的 HyperMusic」，四组圆角卡片式布局。
- 分组：外观 / 播放 / 歌词；隐私与手势 / 网络与缓存 / 备用音源；背屏；关于。
- 顶栏状态栏避让、底部导航栏避让，条目点击暂以提示占位。

### 7. 自动签到
- `CheckinManager.autoCheckinIfNeeded(context)`：登录且当天未签到才执行，由 `MainActivity` 的 `LaunchedEffect` 在启动时触发。
- 流程：听歌签到上报 → 循环领取 VIP 奖励（最多 8 次，每次间隔 30 秒）。
- 错误码处理：`30002` 今日次数用完、`20018` 凭据失效、`20006` 触发风控。
- 签到结果（日期、摘要、VIP 到期）由 `KugouAccountStore` 持久化。

### 8. 酷狗接口封装
- `data/KugouApi.kt`：设备指纹（guid / mid / dfid / dev）首次生成后持久化；签名算法与概念版一致。
  - 扫码二维码：`GET https://login-user.kugou.com/v2/qrcode`
  - 扫码轮询：`GET https://login-user.kugou.com/v2/get_userinfo_qrcode`
  - 听歌签到：`POST https://gateway.kugou.com/youth/v2/report/listen_song`
  - VIP 领取：`POST https://gateway.kugou.com/youth/v1/ad/play_report`
  - VIP 到期：`GET https://kugouvip.kugou.com/v1/get_union_vip?busi_type=concept`
- `data/KugouAccountStore.kt`：设备信息、token、userid、VIP 到期、签到记录持久化。

### 9. 播放内核
- `PlaybackController`（单例，基于 Media3 `ExoPlayer`）：`playAll(queue, index)` 整队列播放，向上层暴露 `PlaybackState`（当前曲目、播放状态、播放队列）。
- 支持上一首 / 下一首 / 播放暂停切换。

### 10. 迷你播放条与详情页
- 常驻底部导航栏上方，左侧封面 + 曲名 + 播放控制；`CoverArt` 读取内嵌封面，失败时显示占位。
- 详情页：大封面、曲名、艺术家、专辑、进度、上一首 / 播放暂停 / 下一首，以及当前播放队列。

### 11. 主题
- `ThemeController(ColorSchemeMode.System)` 跟随系统深浅色；页面卡片、文字、强调色均按深浅色分别取值。

## 目录结构

```
HyperMusic/
├─ settings.gradle.kts               # rootProject.name = "HyperMusic"
├─ build.gradle.kts
├─ gradle.properties
├─ gradle/wrapper/                   # gradle-wrapper.jar / gradle-wrapper.properties
├─ gradlew / gradlew.bat
├─ .github/workflows/build-apk.yml   # Actions：JDK 21 + Android SDK，assembleDebug，上传 artifact
└─ app/
   ├─ build.gradle.kts
   └─ src/main/
      ├─ AndroidManifest.xml         # INTERNET / ACCESS_NETWORK_STATE / 媒体读取权限
      ├─ res/values/{strings,themes}.xml
      ├─ res/mipmap-*/               # 应用图标（自适应图标 + 各密度 PNG）
      └─ java/com/miuixmusic/player/
         ├─ MainActivity.kt               # 入口：MiuixTheme + ThemeController + 自动签到
         ├─ data/
         │  ├─ LocalAudioScanner.kt      # MediaStore 扫描
         │  ├─ LocalAudioStore.kt        # 扫描结果持久化
         │  ├─ KugouApi.kt               # 酷狗概念版接口与签名
         │  ├─ KugouAccountStore.kt      # 设备/账号/签到持久化
         │  └─ CheckinManager.kt         # 每日自动签到
         ├─ player/
         │  └─ PlaybackController.kt     # Media3 ExoPlayer 播放控制
         └─ ui/
            ├─ MainApp.kt                # Scaffold + 底部导航 + 二级页面路由
            ├─ AppIcons.kt               # 内置 ImageVector 图标
            ├─ components/
            │  ├─ CoverArt.kt            # 内嵌封面读取 + 占位图
            │  └─ MiniPlayer.kt          # 底部迷你播放条
            └─ screens/
               ├─ HomeScreen.kt          # 发现：问候 + 双推荐卡 + 推荐列表
               ├─ LocalMusicScreen.kt    # 本地音乐：扫描 + 持久化 + 列表播放
               ├─ MineScreen.kt          # 我的：登录卡片 + 收藏/歌单/设置
               ├─ AccountScreen.kt       # 账号二级页：扫码登录 / VIP / 签到
               ├─ SettingsScreen.kt      # 设置二级页：分组卡片
               └─ PlayerDetailScreen.kt  # 播放详情页：大封面 + 控制 + 队列
```

## 构建与安装

本机未安装 JDK / Android SDK / Android Studio，工程编译在 GitHub Actions 完成：

1. 推送代码到 `main` 分支（或手动触发 `workflow_dispatch`）。
2. `Build Debug APK` 流程自动执行：Checkout → JDK 21 → Android SDK（`platforms;android-37.1`、`build-tools;37.0.0`）→ `./gradlew :app:assembleDebug` → 上传 artifact `app-debug-apk`。
3. 下载 artifact 中的 `app-debug.apk` 后，用本机 adb 安装：

```powershell
adb -s <设备ID> install -r "<apk 路径>"
```

完整源码工程仍需 Android Studio 才能本地同步与调试（安装 JDK 21 + `Android SDK Platform 37.1` + `Build-Tools 37.0.0`，根目录 `local.properties` 写 `sdk.dir=...`）。

## 包名迁移计划（`com.miuixmusic.player` → `com.hyper.player`）

当前代码仍使用 `com.miuixmusic.player`，规划在后续版本统一切到 `com.hyper.player`，需改动：

1. `app/build.gradle.kts` 的 `namespace` 与 `defaultConfig.applicationId`。
2. 源码目录 `app/src/main/java/com/miuixmusic/player/` 整体迁移为 `app/src/main/java/com/hyper/player/`，并同步所有 `package` / `import` 声明。
3. `AndroidManifest.xml` 中 `.MainActivity` 为相对类名，跟随 namespace 自动生效，无需修改。
4. 注意：`applicationId` 变更后属于全新应用，旧版已扫描的本地音乐库（SharedPreferences）不会继承，安装后需重新扫描；如需保留数据可临时加 `SharedPreferences` 迁移逻辑。

## 后续规划

- 收藏、歌单真实页面填充。
- 播放能力补强：进度拖动、播放模式（单曲 / 列表 / 随机）、通知栏与锁屏媒体控制、后台播放 Service。
- 在线音源：搜索、在线播放与歌词（逐字歌词 / 翻译）。
- 封面缓存、扫码登录二维码状态细化（过期刷新）。
- 完成包名迁移并同步仓库与应用名。

*（内容由 AI 生成，仅供参考）*
