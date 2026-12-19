---
AIGC:
    Label: "1"
    ContentProducer: 001191440300708461136T1XGW3
    ProduceID: 0a9cdaac69a871d0d87d782288629842_0a1e70edfb8d11f1a15652540072b1e8
    ReservedCode1: AFnVTkUuCIRSXF6rZLxf2j2T0bLyam6li4bov80SXFDuO/pBYyTGUBETmKeprZxVU+MrIfFVsHZBLCmmUFQNecs50rmoSV6nEVVyC2T5OCuWh91PQq9F+pDcW08Nt7pUoD06kLCsomoMJx2raMPveiVplLBUgEdphWscGuHhVBzk/mgS44vEbMVqUWI=
    ContentPropagator: 001191440300708461136T1XGW3
    PropagateID: 0a9cdaac69a871d0d87d782288629842_0a1e70edfb8d11f1a15652540072b1e8
    ReservedCode2: AFnVTkUuCIRSXF6rZLxf2j2T0bLyam6li4bov80SXFDuO/pBYyTGUBETmKeprZxVU+MrIfFVsHZBLCmmUFQNecs50rmoSV6nEVVyC2T5OCuWh91PQq9F+pDcW08Nt7pUoD06kLCsomoMJx2raMPveiVplLBUgEdphWscGuHhVBzk/mgS44vEbMVqUWI=
---

# MiuixMusic（Miuix 底栏骨架）

使用 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 的 Android 构件）搭建的最小 Android App 骨架：
**只有底部导航栏 + 三个占位页面**，不含任何业务功能。

## 基本信息

| 项 | 值 |
| --- | --- |
| 应用名 | MiuixMusic |
| 包名 / applicationId | `com.miuixmusic.player` |
| minSdk | 30 |
| targetSdk / compileSdk | 37 / 37.1 |
| AGP / Kotlin | 9.5.3 / 2.5.0 |
| Gradle | 9.9.4 |
| Miuix | `top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06` |
| JDK | 17+ |

## 目录结构

```
MiuixMusic/
├─ settings.gradle.kts
├─ build.gradle.kts
├─ gradle.properties
├─ gradle/wrapper/            # gradle-wrapper.jar / gradle-wrapper.properties
├─ gradlew / gradlew.bat
└─ app/
   ├─ build.gradle.kts
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ res/values/{strings,themes}.xml
      └─ java/com/miuixmusic/player/
         ├─ MainActivity.kt               # 入口，套 MiuixTheme + ThemeController
         └─ ui/
            ├─ MainApp.kt                 # Miuix Scaffold + NavigationBar（首页/本地音乐/我的）
            ├─ AppIcons.kt                # 三个内置 ImageVector 图标
            └─ screens/
               ├─ HomeScreen.kt           # 首页占位
               ├─ LocalMusicScreen.kt     # 本地音乐占位
               └─ MineScreen.kt           # 我的占位
```

## 底栏实现要点

- `Scaffold(bottomBar = { NavigationBar { ... } })`，`NavigationBar` 内放 3 个 `NavigationBarItem`。
- 选中态用 `rememberSaveable { mutableIntStateOf(0) }` 保存，旋转/重建不丢。
- `NavigationBarItem` 的 `icon` 参数类型是 `androidx.compose.ui.graphics.vector.ImageVector`，
  因此 `AppIcons` 里用 `ImageVector.Builder + PathParser` 直接构造三个图标，零额外图标依赖。
- 主题用 `ThemeController(ColorSchemeMode.System)`，跟随系统深浅色，无需额外配置。

## 本机运行前提

本机目前**未安装 JDK / Android SDK / Android Studio**（已核对：`java`、`gradle`、`studio64.exe` 均不存在，
`JAVA_HOME`、`ANDROID_HOME`、`ANDROID_SDK_ROOT` 均为空；仅 `C:\Users\18509\Desktop\platform-tools\adb.exe` 存在）。
因此本工程在此环境下**未执行编译验证**，需要先补齐环境：

1. 安装 Android Studio（自带 JDK 21，满足 AGP 9 要求的 17+）。
2. 在 SDK Manager 中安装：`Android SDK Platform 37.1`、`Build-Tools 38.0.0`、`Platform-Tools`。
3. 用 Android Studio 打开本目录（根目录即可），等待 Gradle 同步。
4. 在根目录创建 `local.properties`，写入 SDK 路径：

```properties
sdk.dir=C\:\\Users\\<用户名>\\AppData\\Local\\Android\\Sdk
```

5. 同步后运行 `app` 配置，或命令行：

```bash
./gradlew :app:assembleDebug      # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug        # 已连接设备时直接安装
```

本机已有 `adb`（`C:\Users\18509\Desktop\platform-tools\adb.exe`），装好 SDK 构建出 APK 后可直接 `adb install -r <apk>`。

## 更换包名

如需改成其它包名（例如后续与 `md3Music` 链路统一的命名），改这几处：

1. `app/build.gradle.kts`：`namespace` 与 `defaultConfig.applicationId`
2. `app/src/main/java/com/miuixmusic/player/` 目录路径与所有 `package` 声明
3. `AndroidManifest.xml` 中的 `.MainActivity` 相对类名无需改（跟随 namespace）

## 后续扩展建议

- 页面：把 `screens/*.kt` 换成真实内容，或引入 `Navigation3`（Miuix 提供 `miuix-navigation3-ui`）做多级页面。
- 图标：需要更完整的 Miuix 风格图标时，加 `top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc06`，
  用 `MiuixIcons.Symbol.*` + `rememberSymbolPainter/toImageVector` 转成 `ImageVector` 替换 `AppIcons`。
- 播放能力：接 AndroidX Media3；若要复用 `md3Music` 的 Rust API 服务，通过 JNI 启动本地服务后走 localhost HTTP。
*（内容由AI生成，仅供参考）*
