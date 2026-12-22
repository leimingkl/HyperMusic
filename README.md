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

> **项目状态：暂时搁置（2026-12-22）。** 现有自建框架与 Miuix 组件库冲突较多，后续计划重写 Miuix 框架作为基础，再逐步补齐音乐功能；仓库代码与 Actions 构建链路保持可用，暂不继续提交功能更新。

一款 Android 音乐播放器：界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix)（Compose Multiplatform 的 Android 构件），播放内核为 AndroidX Media3 / ExoPlayer，账号体系仅接入**酷狗概念版扫码登录**（含每日自动签到），并支持云端搜索、云端推荐、云端歌单与收藏浏览、云端歌曲播放及本地音频缓存。构建走 GitHub Actions 云端完成。

## 基本信息

| 项 | 值 |
| --- | --- |
| 项目名 | HyperMusic-基于miuix的音乐播放器 |
| 应用名（桌面显示） | HyperMusic |
| 包名 / namespace / applicationId | `com.hyper.player` |
| 仓库 | `leimingkl/HyperMusic` |
| minSdk / targetSdk / compileSdk | 30 / 37 / 37.2（`release(37)` + `minorApiLevel = 2`） |
| AGP / Kotlin / Gradle | 9.5.3 / 2.5.0 / 9.9.4 |
| UI 框架 | `top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06`<br>`miuix-preference-android:0.9.5-rc06`（设置行/菜单）<br>`miuix-icons-symbol-android:0.9.5-rc06`（符号图标） |
| 播放内核 | `androidx.media3:media3-exoplayer:1.5.1`、`media3-common:1.5.1`；媒体通知 `androidx.media:media:1.7.0` |
| JDK | 源码与字节码目标 Java 17（Actions 使用 JDK 21 编译） |
| 版本 | versionCode 1 / versionName 0.1.0 |
| 许可证 | AGPL-3.0（见 [LICENSE](LICENSE)） |

## 已实现功能（当前进度）

### 1. 主框架与导航
- 底部为 **Miuix 官方底栏**（封装于 `ui/components/MiuixBottomBar.kt`），三 tab：**发现 / 本地音乐 / 我的**，图标复用 `AppIcons`。
- 底栏支持**悬浮式 `FloatingNavigationBar`** 与**常规式 `NavigationBar`** 两种样式，由「我的 - 设置 - 外观 - 底栏」切换；样式、显示模式、背景配色、圆角、水平外边距、阴影高度、分隔线、窗口内边距、选中图标颜色全部可在设置页调整，写入 `AppSettings` 后由 `MainApp` 读取并即时作用到真实底栏组件。
- 选中 tab 用 `rememberSaveable` 保存，旋转与进程重建不丢失。
- 二级页面（账号、设置、外观、播放设置、网络与缓存、播放详情、发现页搜索、歌单详情）统一由 `BackHandler` 接管返回；二级页自行处理状态栏 / 导航栏避让。
- 迷你播放条 `MiniPlayer` 常驻底栏上方，二级页同样可见。
- 内置 `ImageVector` 图标（首页、本地音乐、我的、音符、返回、账号、箭头、搜索），不依赖额外图标库。

### 2. 发现页（首页）
- 时段问候（早上好 / 下午好 / 晚上好）+ 昵称与登录状态（未登录时提示「未登录 · 点击我的完成登录」）。
- 顶部**搜索入口**（柔光玻璃胶囊，占位「搜索歌曲、歌手」）：点击整页切换到云端搜索结果页 `CloudSearchScreen`，返回后回到发现页原内容，搜索词与结果不跨页泄漏，与本地音乐页的本地搜索状态完全独立。
- 双推荐卡（数据来自云端 `CloudDiscoveryRepository`）：
  - **每日推荐**：`POST https://gateway.kugou.com/everyday_song_recommend`（`x-router: everydayrec.service.kugou.com`），点击即按返回曲目起播；
  - **私人雷达**：`POST https://gateway.kugou.com/v2/personal_recommend`（`x-router: persnfm.service.kugou.com`），**需登录**后才可播放，未登录给出提示；播放时先打乱再作为队列。
- 推荐卡片族：`/youth/v1/song/single_card_recommend`，按 `card.module` 作为分区标题横滑展示。
- **为你推荐**列表：`/homediscoverrec/v1/client/home_discover_rec`；该路为空时用**新歌**数据（`/musicadservice/container/v1/newsong_publish`）兜底。
- 下拉刷新：`PullToRefresh` + `PullRefreshIndicator`，刷新时同步重拉上述各路云端数据。
- 失败与空态：任一接口失败只让该路为空，不影响其它分区；云端整体不可用时页面提示「云端推荐加载失败，当前展示本地内容」并提供「重试」，列表回退为本地扫描结果（最多 30 首）；成功结果会缓存，失败不缓存以便下次进入仍重试。
- **发现页不含排行榜入口**：榜单 API（`rankList` / `rankSongs`、`CloudRank`）仍在接口层保留，但发现页已撤除卡片与跳转，不再出现任何排行榜分区。

### 3. 云端搜索（搜索页）
- 主通道：`GET https://gateway.kugou.com/song_search_v2`，请求头 `x-router: songsearch.kugou.com`，采用 `encrypt_type=android` 的签名参数；业务参数含 `keyword`、`page`、`pagesize=30`、`platform=WebFilter`、`iscorrection=1`、`albumhide=0`、`nocollect=0`。
- 结果解析兼容 `lists` / `songs` / `info`（数组或对象两种形态）；空关键词不发请求。
- **失败语义严格区分**：接口返回 `null` 只代表请求失败（网络异常 / 上游风控），与「有响应但零命中」不同——前者展示「网络异常，搜索失败 / 未能连上云端搜索服务，请检查网络后重试」，后者展示无结果空态。
- 分页：滚动到底自动加载下一页，到底后给出结束提示；加载中与加载更多状态分别展示。
- 兜底通道：主通道不可用时回退 `https://mobilecdn.kugou.com/api/v3/search/song`。
- 结果项点击即把整份搜索结果作为云端队列播放，当前播放项高亮；封面走 `KugouImageUrls` 统一做尺寸替换。

### 4. 本地音乐
- `LocalAudioScanner`：通过 MediaStore 扫描设备音频，产出 `LocalAudio(id, title, artist, album, durationMs, uri, path, isCloud, hash, albumAudioId, albumId, coverUrl)`；云端歌曲复用同一模型，以 `isCloud = true` 标记。
- 权限：Android 13+ 申请 `READ_MEDIA_AUDIO`。
- `LocalAudioStore`：扫描结果以 SharedPreferences + JSON 持久化，进入页面即恢复上次结果。
- 当前播放项高亮；点击任一首即以整份列表为队列起播。
- **页内独立搜索**：本地音乐页自带搜索框（占位「搜索本地歌曲、歌手」），只按歌名 / 歌手 / 专辑过滤本机曲库，不发网络请求，与发现页云端搜索互不影响。

### 5. 我的页
- 顶部账号信息项（`AccountEntryRow`）：主标题固定「酷狗概念版账号」，副标题区分未登录 / 已连接状态；左侧头像 `AvatarArt` 支持云端头像地址（并订阅头像状态更新），右侧展示酷狗昵称或「未登录」。
- 收藏入口：进入云端收藏列表页。
- **我的歌单**：独立卡片分组，标题行可点击折叠 / 展开，**进入页面默认展开**；歌单行副标题为「N 首 · 点击进入歌单」。
- 点击歌单**进入独立二级页**（不再在列表内原地展开曲目），详见下一节。
- 设置入口：进入设置二级页。

### 6. 歌单详情二级页
- `MyPlaylistDetailScreen` 接收歌单 id / 标题 / 封面 / 曲目数，进入时按 `listid + userid + token` 拉取曲目**一次**，失败展示「曲目加载失败，点击重试」。
- **本地排序**：顺序（接口原始顺序）/ 歌名 / 歌手 / 时长，纯本地重排、不重新请求网络；歌名与歌手用 `Collator`（`Locale.CHINA`）做中文排序，时长按升序，默认保持接口顺序。
- 点击任意曲目即从该曲开始，以重排后的歌单为云端队列播放；当前播放曲目高亮。
- 曲目名兜底：形如「歌手1、歌手2-歌曲名字」的整串标题会拆成歌手与歌名分别展示。

### 7. 账号页（酷狗概念版）
- 登录方式**仅保留酷狗概念版扫码**一种：`KugouScanDialog` 申请二维码 → 展示 → 轮询扫码结果（未扫描 / 已扫描待确认 / 已过期 / 成功 / 被拒绝 / 异常）。
- 登录成功后写入 token / userid，刷新账号信息，并在后台安排当日签到。
- 登录态展示：昵称、用户 ID、VIP 到期时间、今日签到状态，提供「立即签到」「退出登录」。
- API 层保留的其它登录实现（手机号验证码、微信扫码、QQ 扫码）在 UI 层已无入口，当前不会被调用。
- 顶栏 `statusBarsPadding()` 避让状态栏，返回按钮不与状态栏重叠。

### 8. 云端歌单与收藏
- `KugouApi.userPlaylists()`：`POST https://gateway.kugou.com/v7/get_all_list`（`x-router: cloudlist.service.kugou.com`），返回收藏集合与自建歌单。
- `KugouApi.playlistSongs()`：`POST https://gateway.kugou.com/v4/get_list_all_file`，分页拉取歌单内歌曲。
- `MyPlaylistStore`：歌单结果按 userid 持久化，接口失败时回退本地缓存，无网也有内容可看。

### 9. 云端歌曲播放
- 主通道 `KugouApi.v5Url()`：`GET https://tracker.kugou.com/v5/url`（`x-router: trackercdn.kugou.com`），`key = md5(hash + SIGN_KEY_STR + APPID + mid + userid)`，并携带 `album_audio_id`、`album_id`、`area_code`、`behavior=play`、`quality`、`ppage_id`、`cdnBackup=1` 等参数。
- **设备注册兜底**：接口返回 `20028`（设备需注册）时，自动调用 `POST https://userservice.kugou.com/risk/v2/r_register_dev`（AES 加密设备信息）换取真实 `dfid`，写入 `KugouDeviceStore` 后**重试一次**；注册失败按错误码上报，不再反复重试。
- **高音质 VIP 通道**：已登录且档位为 `flac` 及以上（>320）时，追加 `POST https://tracker.kugou.com/v6/priv_url`（`vip=6`，携带 `resource` / `tracker_param`）；该路成功则优先使用，失败则回退到 `/v5/url` 已取得的结果。
- 音质档位顺序表：`128` / `320` / `flac` / `high` / `multitrack` / `viper_atmos` / `viper_tape` / `viper_clear` / `super`。响应 `url` 可能为数组（与档位同序）或单个字符串：按当前档位下标取地址，缺失向前回退；命中档位与实际码率不一致时用 `fileSize × 8 / timeLength` 反算真实音质。
- `CloudPlayback`：把 `KugouSong` 转成 `LocalAudio` 队列，维护当前音质档位（`setQuality` / `quality`），`resolve()` 在 IO 线程取地址；未注册时先补设备注册再取址。任何失败（缺 hash / 无版权 / 网络 / 无可用地址）返回失败码，由 `PlaybackController` 给出可见错误提示与重试入口。
- 快速切歌用 `resolveSeq` 自增序号丢弃过期结果，避免旧地址盖掉新歌。
- 封面与歌手信息：`KugouApi.parseSong` 会从 `filename` 等字段反推歌手，`coverUrl` 兼容网络封面（`CoverArt`）。

### 10. 本地音频缓存（缓存天数可配置）
- `AudioCacheManager`：云端歌曲播放过的音频落盘到应用私有目录 `cacheDir/audio_cache/`，不被媒体库扫描。
- 文件名用「音质档位 + `sha1(hash|音质档位)` 摘要」，同曲不同档位互不覆盖；扩展名从地址后缀推导。
- 元数据索引 `index.json` 记录文件、大小、最近使用时间、音质档位、歌名、歌手；索引读写加 `Mutex`，先写临时文件再原子重命名。
- 下载先写 `.part`，非空后才重命名，避免半截文件被当成命中；失败返回 null，播放回退直连，不崩溃、不阻塞主线程。
- 播放顺序：清理 → 命中缓存直接播本地文件 → 未命中取地址 → 下载入缓存 → 播放缓存；下载失败回退网络直连。
- 缓存天数可选 **1 / 3 / 7 / 15 / 30 天**与**永久保留**，默认 7 天，`SharedPreferences`（`hyper_music_cache`）持久化；总容量上限 **1GB**，超出按最近使用时间淘汰。
- 清理时机：应用启动与开始播放前各触发一次，全部在 IO 线程执行。

### 11. 设置页
- 标题「设置」，副标题「外观、播放与本地缓存」；整体基于 `miuix-preference` 实现：分组标题用 `SmallTitle`，卡片用 Miuix `Card`，条目用 `ArrowPreference`、开关用 `SwitchPreference`、下拉选择用 `OverlayDropdownPreference`。**原自写控件 `ui/components/SettingsControls.kt`（分段选择、自绘开关、开关行）已整体移除**，仅保留同类说明文案组件。
- 分组结构：**外观与播放**（外观 / 播放 / 歌词）、**网络与缓存**（单条入口，右侧展示缓存天数与占用摘要）、**隐私与手势**、**关于 HyperMusic**。
- 二级页（可交互）：
  - **外观**（`AppearanceSettingsScreen`）：
    - 深浅色：`SwitchPreference` 跟随系统 + `OverlayDropdownPreference` 手动选择浅色 / 深色，写入 `AppSettings`（键 `theme_mode`、`follow_system_dark`）。
    - **底栏**（完整覆盖 Miuix `NavigationBar` / `FloatingNavigationBar` 可配参数）：底栏样式（悬浮式 / 常规式）、显示模式（图标+文字 / 仅图标 / 图标+选中文字，仅常规式启用）、背景配色（跟随主题 / 主题容器色 / 自定义预设色）、自定义底色（5 组预设，浅深双色）、圆角（0 / 16 / 24 / 28 / 36 dp，仅悬浮式启用）、水平外边距（0 / 8 / 12 / 20 / 36 dp，仅悬浮式启用）、阴影高度（无 / 1 / 4 / 8 / 12 dp，仅悬浮式启用）、显示分隔线开关、自动避让窗口内边距开关、选中图标颜色（跟随主题 / 自定义选中色，5 组预设）、自定义选中色。全部持久化到 `AppSettings`（`bar_*` 键），`MainApp` 收集后注入 `MiuixBottomBar`，即时生效。
  - **播放**（`PlaybackSettingsScreen`）：音质档位选择 **标准 / 较高 / 无损 / Hi-Res**（`128` / `320` / `flac` / `high`），选择后写入 `AppSettings`（键 `play_quality`）并同步 `CloudPlayback.setQuality`，下一首起生效；账号无对应权限时由接口自动回落到较低档位，缓存按档位区分，切换档位不会复用旧档位缓存。
  - **网络与缓存**（`NetworkCacheScreen`）：缓存天数选择（`OverlayDropdownPreference`）、当前缓存占用统计、立即清理缓存；说明文案明确「只缓存最近播放过的云端音频临时文件，超保留天数或 1GB 上限自动清理，不影响本地音乐」。
- 「歌词」「隐私与手势」「关于」三个入口当前仍为「暂未接入」提示占位，尚未实现具体功能。
- **已移除项**：设置页已彻底删除「备用音源」与「屏幕-背屏」两个入口，对应的三级页（`BackupSourceSettingsScreen` / `BackScreenSettingsScreen`）与持久化键（`KEY_BACKUP_SOURCE` / `KEY_BACK_SCREEN`）一并删除，代码中不再存在相关引用。

### 12. 播放内核与后台播放
- `PlaybackController`（单例，基于 Media3 `ExoPlayer`）：本地队列与云端队列共用一套状态，向上层暴露 `PlaybackState`（当前曲目、播放状态、播放队列、错误提示）；支持播放 / 暂停、上一首 / 下一首、进度跳转（`seekTo`）、失败重试与错误清理。
- 云端队列单条解析播放，结束后自动推进下一首；快速切歌与自动推进共用同一套过期结果丢弃逻辑。
- **前台播放服务**：`PlaybackService`（`foregroundServiceType="mediaPlayback"`）在播放时进入前台，保证后台与熄屏继续播放。
- **媒体通知**：`PlaybackNotificationManager` 基于 `MediaSessionCompat` + `MediaStyle` 构建通知与媒体会话，支持通知栏 / 锁屏播控；播放状态变化时同步刷新通知。
- 相关权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`READ_MEDIA_AUDIO`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS`、`WAKE_LOCK`。

### 13. 界面风格与主题
- `ui/theme/HyperOs4.kt` 提供统一设计令牌：卡片圆角 20dp、内层圆角 12dp、列表项 16dp、胶囊形、页边距 16dp / 顶部 12dp、分组间距 18dp、行高 52dp，以及标题 / 正文 / 弱提示 / 分隔线 / 强调色等深浅色双套取值。
- 柔光玻璃视觉：搜索胶囊入口、工具栏等仍使用线性渐变玻璃底色（`glassBar`）、顶部高光（`glassGlow`）、1dp 描边（`glassBorder`）、选中态（`glassSelected`）与柔和阴影（`glassShadow`），配合工具栏 `ambientColor` / `spotColor` 阴影；**底栏已改用 Miuix `NavigationBar` / `FloatingNavigationBar`**，不再自绘玻璃底栏。
- 过渡动画组件：`ui/components/PageTransition.kt` 的 `PageSwitch(routeKey, durationMillis = 240, slideOffset = 16.dp)` 实现新页面淡入 + 自下方上移、旧页面淡出，仅依赖 Compose animation-core；目前已在组件层提供、尚未在全部页面路由上铺开。
- 深浅色：`MainActivity` 的 `ThemeController` 已与偏好联动——`followSystemDark` 为真时用 `ColorSchemeMode.System` 跟随系统，否则按 `AppSettings.isDark(...)` 结果锁定 `ColorSchemeMode.Dark` / `Light`；主色为 HyperOS 绿 `#26A98B` 系（`ui/theme/MiuixColorSchemes.kt` 覆盖 `lightColorScheme` / `darkColorScheme` 的 primary 系令牌），设置类页面读取同一偏好，即时换肤。

### 14. 自动签到
- `CheckinManager.autoCheckinIfNeeded(context)`：登录且当天未签到才执行，由 `MainActivity` 的 `LaunchedEffect` 在启动时触发。
- 流程：听歌签到上报 → 循环领取 VIP 奖励（最多 8 次，每次间隔 30 秒）。
- 错误码处理：`30002` 今日次数用完、`20018` 凭据失效、`20006` 触发风控。
- 签到结果（日期、摘要、VIP 到期）由 `KugouAccountStore` 持久化。

### 15. 酷狗接口封装
- `data/KugouApi.kt`：设备指纹（guid / mid / dfid / dev）首次生成后由 `KugouDeviceStore` 持久化；签名算法与概念版一致。
  - 扫码二维码：`GET https://login-user.kugou.com/v2/qrcode`
  - 扫码轮询：`GET https://login-user.kugou.com/v2/get_userinfo_qrcode`
  - 用户信息：`GET https://gateway.kugou.com/v3/get_my_info`（昵称）、`userDetail` / `serverNow` 等账号辅助接口
  - 听歌签到：`POST https://gateway.kugou.com/youth/v2/report/listen_song`
  - VIP 领取：`POST https://gateway.kugou.com/youth/v1/ad/play_report`
  - VIP 到期：`GET https://kugouvip.kugou.com/v1/get_union_vip?busi_type=concept`
  - 云端歌单：`POST https://gateway.kugou.com/v7/get_all_list`
  - 歌单歌曲：`POST https://gateway.kugou.com/v4/get_list_all_file`
  - 云端搜索：`GET https://gateway.kugou.com/song_search_v2`（兜底 `https://mobilecdn.kugou.com/api/v3/search/song`）
  - 发现推荐：`/everyday_song_recommend`、`/v2/personal_recommend`、`/homediscoverrec/v1/client/home_discover_rec`、`/musicadservice/container/v1/newsong_publish`、`/youth/v1/song/single_card_recommend`
  - 播放地址：`GET https://tracker.kugou.com/v5/url`（主通道）、`POST https://tracker.kugou.com/v6/priv_url`（高音质 VIP 通道）
  - 设备注册：`POST https://userservice.kugou.com/risk/v2/r_register_dev`
- `data/KugouAccountStore.kt`：设备信息、token、userid、VIP 到期、昵称、头像、签到记录持久化；`KugouAccountSync.kt` 负责账号信息同步，`KugouImageUrls.kt` 统一处理封面地址的尺寸参数。

## 目录结构

```
HyperMusic/
├─ LICENSE                           # GNU AGPL-3.0 全文
├─ README.md
├─ settings.gradle.kts               # rootProject.name = "HyperMusic"
├─ build.gradle.kts
├─ gradle.properties
├─ gradle/wrapper/                   # gradle-wrapper.jar / gradle-wrapper.properties（Gradle 9.9.4）
├─ gradlew / gradlew.bat
├─ .github/workflows/build-apk.yml   # Actions：JDK 21 + Android SDK，assembleDebug，上传 artifact
└─ app/
   ├─ build.gradle.kts               # namespace / applicationId = com.hyper.player
   └─ src/main/
      ├─ AndroidManifest.xml         # 网络、媒体读取、前台服务与通知权限；声明 PlaybackService
      ├─ res/values/{strings,themes}.xml   # app_name = HyperMusic；tab_home / tab_local_music / tab_mine
      ├─ res/mipmap-*/               # 应用图标（自适应图标 + 各密度 PNG）
      └─ java/com/hyper/player/
         ├─ MainActivity.kt               # 入口：MiuixTheme + ThemeController + 启动清理缓存 + 自动签到
         ├─ data/
         │  ├─ AppSettings.kt            # 外观深浅色 / 跟随系统 / 播放音质 / 底栏外观偏好（SharedPreferences）
         │  ├─ LocalAudioScanner.kt      # MediaStore 扫描
         │  ├─ LocalAudioStore.kt        # 扫描结果持久化
         │  ├─ KugouApi.kt               # 酷狗概念版接口与签名（登录/签到/歌单/搜索/推荐/播放地址/设备注册）
         │  ├─ KugouAccountStore.kt      # 设备/账号/签到/头像持久化
         │  ├─ KugouAccountSync.kt       # 账号信息同步
         │  ├─ KugouDeviceStore.kt       # 设备指纹与 dfid 注册结果持久化
         │  ├─ KugouImageUrls.kt         # 封面地址尺寸处理
         │  ├─ CloudDiscoveryRepository.kt # 发现页云端聚合（每日推荐/私人雷达/为你推荐/新歌/卡片族）
         │  ├─ CheckinManager.kt         # 每日自动签到
         │  ├─ MyPlaylistStore.kt        # 云端歌单缓存
         │  └─ AudioCacheManager.kt      # 云端音频缓存（命名/索引/天数与容量清理）
         ├─ player/
         │  ├─ CloudPlayback.kt          # 云端歌曲 → 队列、音质档位、取地址（v5/url + priv_url）
         │  ├─ PlaybackController.kt     # Media3 ExoPlayer 播放控制（本地 + 云端 + 缓存）
         │  ├─ PlaybackService.kt        # 前台播放服务（mediaPlayback）
         │  └─ PlaybackNotificationManager.kt # MediaSessionCompat + MediaStyle 通知
         └─ ui/
            ├─ MainApp.kt                # Scaffold + Miuix 悬浮底栏 + 迷你播放条 + 二级页面路由
            ├─ AppIcons.kt               # 内置 ImageVector 图标
            ├─ theme/HyperOs4.kt         # HyperOS4 设计令牌与玻璃/渐变配色
            ├─ theme/MiuixColorSchemes.kt # Miuix 色板（HyperOS 绿主色，浅/深两套）
            ├─ components/
            │  ├─ CoverArt.kt            # 内嵌封面 / 网络封面 + 占位图
            │  ├─ MiniPlayer.kt          # 底部迷你播放条（含进度与错误提示）
            │  ├─ MiuixBottomBar.kt      # 底栏封装：悬浮式 / 常规式 + 全部外观参数与预设色
            │  ├─ PageTransition.kt      # PageSwitch 页面切换过渡（淡入 + 上移）
            │  └─ PullToRefresh.kt       # 下拉刷新容器与指示器
            └─ screens/
               ├─ HomeScreen.kt          # 发现：问候 + 搜索入口 + 双推荐卡 + 卡片族 + 为你推荐
               ├─ CloudSearchScreen.kt   # 云端搜索结果页：分页、失败/空态区分
               ├─ LocalMusicScreen.kt    # 本地音乐：扫描 + 持久化 + 页内独立搜索
               ├─ MineScreen.kt          # 我的：账号信息项 + 收藏 / 我的歌单 + 设置
               ├─ MyCollectionScreen.kt  # 云端收藏与歌单列表
               ├─ MyPlaylistDetailScreen.kt # 歌单二级页：曲目 + 顺序/歌名/歌手/时长排序
               ├─ AccountScreen.kt       # 账号二级页：扫码登录 / VIP / 签到
               ├─ SettingsScreen.kt      # 设置二级页：外观与播放 / 网络与缓存 / 隐私与手势 / 关于
               ├─ SettingsSubScreens.kt  # 设置三级页：外观、播放音质、网络与缓存
               └─ PlayerDetailScreen.kt  # 播放详情页：大封面 + 控制 + 进度 + 队列
```

## 构建与安装

本机未安装 JDK / Android SDK / Android Studio，工程编译在 GitHub Actions 完成：

1. 推送代码到 `main` 分支（或手动触发 `workflow_dispatch`）。
2. `Build Debug APK` 流程自动执行：Checkout → JDK 21 → Android SDK（`platforms;android-37.1`、`build-tools;37.0.0`、`platform-tools`）→ `./gradlew :app:assembleDebug` → 上传 artifact `app-debug-apk`。
3. 下载 artifact 中的 `app-debug.apk` 后，用本机 adb 安装：

```powershell
adb -s <设备ID> install -r "<apk 路径>"
```

完整源码工程仍需 Android Studio 才能本地同步与调试（安装 JDK 21 + `Android SDK Platform 37.1` + `Build-Tools 37.0.0`，根目录 `local.properties` 写 `sdk.dir=...`）。

## 包名与数据迁移说明

- 当前 `namespace`、`applicationId`、源码目录（`app/src/main/java/com/hyper/player/`）与 `package` / `import` 声明已全部统一为 **`com.hyper.player`**，迁移本身已完成，无遗留旧包名。
- `AndroidManifest.xml` 中 `.MainActivity` 与 `.player.PlaybackService` 均为相对类名，跟随 namespace 自动生效。
- **迁移影响**：由于 `applicationId` 变化，新包名视为全新应用，**覆盖安装不会继承旧版本数据**（账号 token、设备指纹、已扫描的本地音乐库、云端歌单缓存、音频缓存、外观与音质偏好均在旧包名沙盒内）。升级到新包名版本后需：
  1. 重新**扫码登录**酷狗概念版账号（登录态、签到记录从零开始）；
  2. 重新扫描本地音乐；
  3. 按需重新设置外观与播放音质。
- 如需保留旧数据，可在旧包名版本中导出偏好与曲库，或临时追加 SharedPreferences 迁移逻辑。

## 许可证

本项目以 **GNU Affero General Public License v3.0（AGPL-3.0）** 发布，完整英文条款见根目录 [LICENSE](LICENSE) 文件（取自 <https://www.gnu.org/licenses/agpl-3.0.txt>，条款完整、未做截断）。

要点提示：

- 你可以自由使用、修改、再分发本项目，但分发（含通过网络提供服务）时必须以同一许可证公开完整对应源码，并保留版权与许可证声明。
- AGPL-3.0 第 13 条要求：若修改后的程序通过网络与用户交互，须向这些用户提供获取完整对应源码的机会。
- 本项目按「现状」提供，不附带任何明示或暗示担保。
- 第三方依赖（Miuix、AndroidX / Media3、Kotlin 等）遵循其各自的许可证，与本项目的 AGPL-3.0 并行适用。
- 仓库中的 `gradlew` / `gradlew.bat` 为 Gradle 官方分发的构建脚本，文件头保留其 Apache-2.0 声明，属构建工具本身，不改变本项目的 AGPL-3.0 授权；工程源码与资源中不存在与 AGPL-3.0 冲突的其它许可声明。

## 致谢与来源声明

- **酷狗接口方案、播放地址获取与音频缓存策略参照 [zzyoxml/md3Music](https://github.com/zzyoxml/md3Music)**（该项目以 AGPL-3.0 发布）。参照的具体部分包括：概念版请求签名与设备指纹思路、登录 / 签到链路、搜索与推荐接口的 `x-router` 用法、`/v5/url` + `/v6/priv_url` 多档位播放地址解析与降档回退、以及缓存目录划分、按「hash + 档位」哈希命名、按最近使用时间与容量上限淘汰的清理策略。
- 本项目相对 md3Music 的实现差异：
  - 以 **Kotlin + Jetpack Compose（Miuix）** 全量重写，不使用 Flutter / Dart，也不包含 Rust 内嵌 HTTP 服务；
  - 登录方式**仅保留酷狗概念版扫码**一种，未保留手机号验证码、微信扫码、QQ 扫码等入口；
  - 新增云端搜索、云端推荐聚合、云端歌单与收藏浏览、云端歌曲播放、云端音频本地缓存与可配置缓存天数、前台播放服务与媒体通知；
  - 未实现 md3Music 的逐字歌词 / 翻译歌词、多平台（Windows、桌面）能力与更完整的本地曲库管理。
- **源码获取**：按 AGPL-3.0 要求，本项目修改后的完整对应源码以本仓库形式公开，地址 <https://github.com/leimingkl/HyperMusic>。分发或通过网络提供本应用时，对应的源码即该仓库相应提交，任何人可自由克隆、下载并按「构建与安装」自行编译。
- 上游接口与内容版权归酷狗音乐及相应权利人所有；本项目仅为个人学习与技术研究用途，不提供任何音频内容的分发。

## 后续规划

- 页面过渡动画全量接入（把 `PageSwitch` 铺到所有 tab 与二级页路由）。
- 歌词能力：逐字歌词 / 翻译歌词，并接入设置页「歌词」入口。
- 设置项补全：「隐私与手势」「关于」页面落地（当前为占位）。
- 缓存增强：缓存明细查看、单曲缓存删除、缓存音质策略细化。
- 播放增强：播放模式（单曲 / 列表 / 随机）、播放队列手动排序。
- 外观偏好全量生效：让「浅色 / 深色 / 跟随系统」覆盖全部页面（目前设置类页面已接入）。

*（内容由 AI 生成，仅供参考）*
