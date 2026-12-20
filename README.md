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

一款 Android 音乐播放器：界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 的 Android 构件），播放内核为 AndroidX Media3 / ExoPlayer，账号体系仅接入**酷狗概念版扫码登录**（含每日自动签到），并支持云端歌单与收藏浏览、云端歌曲播放及本地音频缓存。构建走 GitHub Actions 云端完成。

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
| 许可证 | AGPL-3.0（见 [LICENSE](LICENSE)） |

## 已实现功能（当前进度）

### 1. 主框架
- Miuix `Scaffold` + `NavigationBar`，底部三个 tab：**发现 / 本地音乐 / 我的**。
- 选中项用 `rememberSaveable` 保存，旋转与重建不丢失。
- 二级页面（账号、设置、播放详情、收藏、歌单）统一由 `BackHandler` 接管返回；二级页自行处理状态栏 / 导航栏避让。
- 内置 `ImageVector` 图标（首页、本地音乐、我的、音符、返回、账号、箭头），不依赖额外图标库。

### 2. 发现页（首页）
- 时段问候（早上好 / 下午好 / 晚上好）+ 昵称、账号登录状态。
- 双推荐卡：**每日推荐**、**私人雷达**，各带渐变底色，点击即起播或随机播放。
- 推荐歌曲列表：取自本地扫描结果（最多 30 首），点击以整份列表为队列播放。
- 顶栏与内容区均做状态栏避让。

### 3. 本地音乐
- `LocalAudioScanner`：通过 MediaStore 扫描设备音频，产出 `LocalAudio(id, title, artist, album, durationMs, uri, path, isCloud, hash, albumAudioId, albumId, coverUrl)`；云端歌曲复用同一模型，以 `isCloud = true` 标记。
- 权限：Android 13+ 申请 `READ_MEDIA_AUDIO`，Android 12 及以下回落到 `READ_EXTERNAL_STORAGE`。
- `LocalAudioStore`：扫描结果以 SharedPreferences + JSON 持久化，进入页面即恢复上次结果。
- 当前播放项高亮；点击任一首即以整份列表为队列起播。

### 4. 我的页
- 顶部账户信息项按 HyperOS4 设置页样式重做（`AccountEntryRow`）：主标题固定「酷狗概念版账号」，副标题区分未登录 / 已连接状态，右侧展示酷狗昵称或「未登录」。
- 收藏、我的歌单入口均接入云端数据，点击进入对应列表页。

### 5. 账号页（酷狗概念版）
- 登录方式**仅保留酷狗概念版扫码**一种：`KugouScanDialog` 申请二维码 → 展示 → 轮询扫码结果（未扫描 / 已扫描待确认 / 已过期 / 成功 / 被拒绝 / 异常）。
- 登录成功后写入 token / userid，刷新账号信息，并在后台安排当日签到。
- 登录态展示：昵称、用户 ID、VIP 到期时间、今日签到状态，提供「立即签到」「退出登录」。
- API 层保留的其它登录实现（手机号验证码、微信扫码、QQ 扫码）在 UI 层已无入口，当前不会被调用。
- 顶栏 `statusBarsPadding()` 避让状态栏，返回按钮不与状态栏重叠。

### 6. 云端歌单与收藏
- `KugouApi.userPlaylists()`：`POST https://gateway.kugou.com/v7/get_all_list`（`x-router: cloudlist.service.kugou.com`），返回收藏集合与自建歌单。
- `KugouApi.playlistSongs()`：`POST https://gateway.kugou.com/v4/get_list_all_file`，分页拉取歌单内歌曲。
- `MyPlaylistStore`：歌单结果按 userid 持久化，接口失败时回退本地缓存，无网也有内容可看。
- `MyCollectionScreen`：收藏 / 歌单列表，点击歌单进入详情歌曲列表，点击歌曲即以该歌单为队列播放，当前播放项高亮。

### 7. 云端歌曲播放
- `KugouApi.songPlayUrl()`：`POST /v6/priv_url` 取播放地址。请求携带 `area_code`、`behavior=play`、九档 `qualities` 顺序表（`128` / `320` / `flac` / `high` / `multitrack` / `viper_atmos` / `viper_tape` / `viper_clear` / `super`）、`resource` 与 `tracker_param`（`md5(hash + SIGN_KEY_STR + APP_ID + mid + userid)`）。
- 响应 `url` 可能为数组（与档位同序）或单个字符串：按当前档位下标取地址，缺失向前回退；命中档位与实际码率不一致时用 `fileSize × 8 / timeLength` 反算真实音质。
- `CloudPlayback`：把 `KugouSong` 转成 `LocalAudio` 队列，维护当前音质档位，`resolveUrl()` 在 IO 线程取地址，任何失败（未登录 / 缺 hash / 无版权 / 网络）返回 null，由 `PlaybackController` 给出可见错误提示。
- 快速切歌用 `resolveSeq` 自增序号丢弃过期结果，避免旧地址盖掉新歌。
- 封面支持网络地址（`CoverArt` 兼容 `coverUrl`）。

### 8. 本地音频缓存（缓存天数可配置）
- `AudioCacheManager`：云端歌曲播放过的音频落盘到应用私有目录 `cacheDir/audio_cache/`，不被媒体库扫描。
- 文件名用「音质档位 + `sha1(hash|音质档位)` 摘要」，同曲不同档位互不覆盖；扩展名从地址后缀推导。
- 元数据索引 `index.json` 记录文件、大小、最近使用时间、音质档位、歌名、歌手；索引读写加 `Mutex`，先写 `.tmp` 再原子重命名。
- 下载先写 `.part`，非空后才重命名，避免半截文件被当成命中；失败返回 null，播放回退直连，不崩溃、不阻塞主线程。
- 播放顺序：清理 → 命中缓存直接播本地文件 → 未命中取地址 → 下载入缓存 → 播放缓存；下载失败回退网络直连。
- 缓存天数可选 **1 / 3 / 7 / 15 / 30 天**与**永久保留**，默认 7 天，`SharedPreferences`（`hyper_music_cache`）持久化；总容量上限 **1GB**，超出按最近使用时间淘汰。
- 清理时机：应用启动与开始播放前各触发一次，全部在 IO 线程执行。

### 9. 设置页
- 标题「设置」，副标题「个性化你的 HyperMusic」，圆角卡片分组，深浅色分别取值。
- 分组：外观 / 播放 / 歌词；**网络与缓存**（可交互）；隐私与手势 / 备用音源；背屏；关于。
- 「网络与缓存」分组提供：缓存天数选择（弹窗勾选，选中即生效并按新策略清理）、当前缓存占用大小（点击刷新）、立即清理缓存。
- 其余条目暂以「暂未接入」提示占位。

### 10. 自动签到
- `CheckinManager.autoCheckinIfNeeded(context)`：登录且当天未签到才执行，由 `MainActivity` 的 `LaunchedEffect` 在启动时触发。
- 流程：听歌签到上报 → 循环领取 VIP 奖励（最多 8 次，每次间隔 30 秒）。
- 错误码处理：`30002` 今日次数用完、`20018` 凭据失效、`20006` 触发风控。
- 签到结果（日期、摘要、VIP 到期）由 `KugouAccountStore` 持久化。

### 11. 酷狗接口封装
- `data/KugouApi.kt`：设备指纹（guid / mid / dfid / dev）首次生成后持久化；签名算法与概念版一致。
  - 扫码二维码：`GET https://login-user.kugou.com/v2/qrcode`
  - 扫码轮询：`GET https://login-user.kugou.com/v2/get_userinfo_qrcode`
  - 用户信息：`GET https://gateway.kugou.com/v3/get_my_info`（昵称）
  - 听歌签到：`POST https://gateway.kugou.com/youth/v2/report/listen_song`
  - VIP 领取：`POST https://gateway.kugou.com/youth/v1/ad/play_report`
  - VIP 到期：`GET https://kugouvip.kugou.com/v1/get_union_vip?busi_type=concept`
  - 云端歌单：`POST https://gateway.kugou.com/v7/get_all_list`
  - 歌单歌曲：`POST https://gateway.kugou.com/v4/get_list_all_file`
  - 播放地址：`POST https://tracker.kugou.com/v6/priv_url`
- `data/KugouAccountStore.kt`：设备信息、token、userid、VIP 到期、昵称、签到记录持久化。

### 12. 播放内核
- `PlaybackController`（单例，基于 Media3 `ExoPlayer`）：本地队列与云端队列共用一套状态，向上层暴露 `PlaybackState`（当前曲目、播放状态、播放队列、错误提示）。
- 云端队列单条播放，结束后自动推进下一首；支持上一首 / 下一首 / 播放暂停、失败重试。

### 13. 迷你播放条与详情页
- 迷你条常驻底部导航栏上方：封面 + 曲名 + 播放控制，并展示播放错误提示。
- 详情页：大封面、曲名、艺术家、专辑、进度、上一首 / 播放暂停 / 下一首，以及当前播放队列（云端曲目点击同样可切歌）。

### 14. 主题
- `ThemeController(ColorSchemeMode.System)` 跟随系统深浅色；页面卡片、文字、强调色均按深浅色分别取值。

## 目录结构

```
HyperMusic/
├─ LICENSE                           # GNU AGPL-3.0 全文
├─ README.md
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
         ├─ MainActivity.kt               # 入口：MiuixTheme + ThemeController + 启动清理缓存 + 自动签到
         ├─ data/
         │  ├─ LocalAudioScanner.kt      # MediaStore 扫描
         │  ├─ LocalAudioStore.kt        # 扫描结果持久化
         │  ├─ KugouApi.kt               # 酷狗概念版接口与签名（登录/签到/歌单/播放地址）
         │  ├─ KugouAccountStore.kt      # 设备/账号/签到持久化
         │  ├─ CheckinManager.kt         # 每日自动签到
         │  ├─ MyPlaylistStore.kt        # 云端歌单缓存
         │  └─ AudioCacheManager.kt      # 云端音频缓存（命名/索引/天数与容量清理）
         ├─ player/
         │  ├─ CloudPlayback.kt          # 云端歌曲 → 队列、音质档位、取地址
         │  └─ PlaybackController.kt     # Media3 ExoPlayer 播放控制（本地 + 云端 + 缓存）
         └─ ui/
            ├─ MainApp.kt                # Scaffold + 底部导航 + 二级页面路由
            ├─ AppIcons.kt               # 内置 ImageVector 图标
            ├─ components/
            │  ├─ CoverArt.kt            # 内嵌封面 / 网络封面 + 占位图
            │  └─ MiniPlayer.kt          # 底部迷你播放条
            └─ screens/
               ├─ HomeScreen.kt          # 发现：问候 + 双推荐卡 + 推荐列表
               ├─ LocalMusicScreen.kt    # 本地音乐：扫描 + 持久化 + 列表播放
               ├─ MineScreen.kt          # 我的：账户信息项 + 收藏 / 歌单 / 设置
               ├─ MyCollectionScreen.kt  # 云端收藏与歌单、歌单详情
               ├─ AccountScreen.kt       # 账号二级页：扫码登录 / VIP / 签到
               ├─ SettingsScreen.kt      # 设置二级页：分组卡片 + 网络与缓存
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

## 许可证

本项目以 **GNU Affero General Public License v3.0（AGPL-3.0）** 发布，完整英文条款见根目录 [LICENSE](LICENSE) 文件（取自 <https://www.gnu.org/licenses/agpl-3.0.txt>，条款完整、未做截断）。

要点提示：

- 你可以自由使用、修改、再分发本项目，但分发（含通过网络提供服务）时必须以同一许可证公开完整对应源码，并保留版权与许可证声明。
- AGPL-3.0 第 13 条要求：若修改后的程序通过网络与用户交互，须向这些用户提供获取完整对应源码的机会。
- 本项目按「现状」提供，不附带任何明示或暗示担保。
- 第三方依赖（Miuix、AndroidX / Media3、Kotlin 等）遵循其各自的许可证，与本项目的 AGPL-3.0 并行适用。
- 仓库中的 `gradlew` / `gradlew.bat` 为 Gradle 官方分发的构建脚本，文件头保留其 Apache-2.0 声明，属构建工具本身，不改变本项目的 AGPL-3.0 授权；工程源码与资源中不存在与 AGPL-3.0 冲突的其它许可声明。

## 致谢与来源声明

- **酷狗接口方案、播放地址获取与音频缓存策略参照 [zzyoxml/md3Music](https://github.com/zzyoxml/md3Music)**（该项目以 AGPL-3.0 发布）。参照的具体部分包括：概念版请求签名与设备指纹思路、登录 / 签到链路、`/v6/priv_url` 多档位播放地址解析与降档回退、以及缓存目录划分、按「hash + 档位」哈希命名、按最近使用时间与容量上限淘汰的清理策略。
- 本项目相对 md3Music 的实现差异：
  - 以 **Kotlin + Jetpack Compose（Miuix）** 全量重写，不使用 Flutter / Dart，也不包含 Rust 内嵌 HTTP 服务；
  - 登录方式**仅保留酷狗概念版扫码**一种，未保留手机号验证码、微信扫码、QQ 扫码等入口；
  - 新增云端歌单与收藏浏览、云端歌曲播放、云端音频本地缓存与可配置缓存天数；
  - 未实现 md3Music 的逐字歌词 / 翻译歌词、多平台（Windows、桌面）能力与更完整的本地曲库管理。
- **源码获取**：按 AGPL-3.0 要求，本项目修改后的完整对应源码以本仓库形式公开，地址 <https://github.com/leimingkl/HyperMusic>。分发或通过网络提供本应用时，对应的源码即该仓库相应提交，任何人可自由克隆、下载并按「构建与安装」自行编译。
- 上游接口与内容版权归酷狗音乐及相应权利人所有；本项目仅为个人学习与技术研究用途，不提供任何音频内容的分发。

## 后续规划

- 播放能力补强：进度拖动、播放模式（单曲 / 列表 / 随机）、通知栏与锁屏媒体控制、后台播放 Service。
- 在线音源：搜索、歌词（逐字歌词 / 翻译）。
- 缓存增强：缓存明细查看、单曲缓存删除、缓存音质策略细化。
- 完成包名迁移并同步仓库与应用名。

*（内容由 AI 生成，仅供参考）*
