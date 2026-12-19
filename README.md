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

一款 Android 本地音乐播放器：界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 的 Android 构件），播放内核为 AndroidX Media3 / ExoPlayer，构建走 GitHub Actions 云端完成。

## 基本信息

| 项 | 值 |
| --- | --- |
| 项目名 | HyperMusic-基于miuix的音乐播放器 |
| 应用名（桌面显示） | HyperMusic |
| 当前包名 / applicationId | `com.miuixmusic.player` |
| 规划包名 | `com.hyper.player`（见「包名迁移计划」） |
| 仓库 | `leimingkl/MiuixMusic` |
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
- 内置 `ImageVector` 图标（首页、本地音乐、我的、音符、返回），不依赖额外图标库。

### 2. 本地音乐
- `LocalAudioScanner`：通过 MediaStore 扫描设备音频，产出 `LocalAudio(id, title, artist, album, durationMs, uri, path)`。
- 权限：Android 13+ 申请 `READ_MEDIA_AUDIO`，Android 12 及以下回落到 `READ_EXTERNAL_STORAGE`；无权限时先申请、授权后自动扫描。
- `LocalAudioStore`：扫描结果以 SharedPreferences + JSON 持久化，进入页面即恢复上次结果，无需每次重扫。
- 列表展示曲名、艺术家、时长，当前播放项高亮；点击任一首即以整份列表为队列起播。

### 3. 播放内核
- `PlaybackController`（单例，基于 Media3 `ExoPlayer`）：`playAll(queue, index)` 整队列播放，向上层暴露 `PlaybackState`（当前曲目、播放状态、播放队列）。
- 支持上一首 / 下一首 / 播放暂停切换。

### 4. 迷你播放条
- 常驻底部导航栏上方，左侧封面 + 曲名 + 播放控制。
- `CoverArt`：读取音频文件内嵌封面，读取失败或无封面时显示深灰底 + 浅灰音符占位。
- 整条可点击，进入播放详情页。

### 5. 播放详情页
- 二级页面大封面、曲名、艺术家、专辑、播放进度，上一首 / 播放暂停 / 下一首控制，以及当前播放队列。
- 系统返回键与页面返回按钮均可回到主界面。

### 6. 我的页
- 账号信息占位区 + 功能入口：收藏、歌单、设置（入口已就位，具体页面待填充）。

### 7. 主题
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
      ├─ AndroidManifest.xml         # 权限声明 + MainActivity + 主题
      ├─ res/values/{strings,themes}.xml
      ├─ res/mipmap-*/               # 应用图标（自适应图标 + 各密度 PNG）
      └─ java/com/miuixmusic/player/
         ├─ MainActivity.kt               # 入口，套 MiuixTheme + ThemeController
         ├─ data/
         │  ├─ LocalAudioScanner.kt      # MediaStore 扫描
         │  └─ LocalAudioStore.kt        # 扫描结果持久化
         ├─ player/
         │  └─ PlaybackController.kt     # Media3 ExoPlayer 播放控制
         └─ ui/
            ├─ MainApp.kt                # Scaffold + 底部导航 + 迷你播放条 + 详情页切换
            ├─ AppIcons.kt               # 内置 ImageVector 图标
            ├─ components/
            │  ├─ CoverArt.kt            # 内嵌封面读取 + 占位图
            │  └─ MiniPlayer.kt          # 底部迷你播放条
            └─ screens/
               ├─ HomeScreen.kt          # 发现（占位）
               ├─ LocalMusicScreen.kt    # 本地音乐：扫描 + 持久化 + 列表播放
               ├─ MineScreen.kt          # 我的：账号占位 + 收藏/歌单/设置入口
               └─ PlayerDetailScreen.kt  # 播放详情页：大封面 + 控制 + 队列
```

## 构建与安装

本机未安装 JDK / Android SDK / Android Studio，工程编译在 GitHub Actions 完成：

1. 推送代码到 `main` 分支（或手动触发 `workflow_dispatch`）。
2. `Build Debug APK` 流程自动执行：Checkout → JDK 21 → Android SDK（`platforms;android-37.1`、`build-tools;37.0.0`）→ `./gradlew :app:assembleDebug` → 上传 artifact `app-debug-apk`。
3. 下载 artifact 中的 `app-debug.apk` 后，用本机 adb 安装：

```powershell
& "C:\Users\18509\Desktop\platform-tools\adb.exe" -s <设备ID> install -r "<apk 路径>"
```

完整源码工程仍需 Android Studio 才能本地同步与调试（安装 JDK 21 + `Android SDK Platform 37.1` + `Build-Tools 37.0.0`，根目录 `local.properties` 写 `sdk.dir=...`）。

## 包名迁移计划（`com.miuixmusic.player` → `com.hyper.player`）

当前代码仍使用 `com.miuixmusic.player`，规划在后续版本统一切到 `com.hyper.player`，需改动：

1. `app/build.gradle.kts` 的 `namespace` 与 `defaultConfig.applicationId`。
2. 源码目录 `app/src/main/java/com/miuixmusic/player/` 整体迁移为 `app/src/main/java/com/hyper/player/`，并同步所有 `package` / `import` 声明。
3. `AndroidManifest.xml` 中 `.MainActivity` 为相对类名，跟随 namespace 自动生效，无需修改。
4. 注意：`applicationId` 变更后属于全新应用，旧版已扫描的本地音乐库（SharedPreferences）不会继承，安装后需重新扫描；如需保留数据可临时加 `SharedPreferences` 迁移逻辑。

## 后续规划

- 发现页、我的页（收藏 / 歌单 / 设置）真实页面填充。
- 播放能力补强：进度拖动、播放模式（单曲 / 列表 / 随机）、通知栏与锁屏媒体控制、后台播放 Service。
- 歌词、搜索、封面缓存。
- 完成包名迁移并同步仓库与应用名。

*（内容由 AI 生成，仅供参考）*
*（内容由AI生成，仅供参考）*
