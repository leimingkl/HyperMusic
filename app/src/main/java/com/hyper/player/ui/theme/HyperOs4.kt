package com.hyper.player.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * HyperOS 4 视觉规范统一出口。
 *
 * 全 App（发现 / 本地音乐 / 我的 / 账号 / 设置 / 网络与缓存 / 歌单 / 收藏 / 播放页 / 迷你播放条）
 * 的配色、圆角、间距、字号层级都从这里取，避免各页面各写一套字面量导致风格漂移：
 * - 页面底色：深 #121212 / 浅 #F7F7F8
 * - 内容卡片：深 #1E1E1E / 浅 #FFFFFF；设置样式分组卡片：深 #242424 / 浅 #F3F5F7
 * - 字色层级：标题 #EDEDED | #1A1A1A，正文 #9A9A9A | #7C7C7C，强调正文 #B8B8B8 | #444444，弱提示 #8A8A8A | #8C8C8C
 * - 分隔线：深 #2B2B2B / 浅 #EEEEEE；次级分隔线：深 12% 白 / 浅 7% 黑
 * - 圆角：分组卡片与外层卡片统一 20dp，卡片内次级块 16dp
 * - 间距：页面左右 16dp，分组之间 18dp，分组内条目高度 52dp
 * - 字号：页面大标题 26sp SemiBold，分组标题 13sp Medium，条目主文本 15sp，正文 13sp，辅助 12sp，角标 11sp
 */
object HyperOs4 {

    // ---------------------------------------------------------------- 圆角

    /** 卡片 / 分组统一圆角 */
    val CardCorner = 20.dp
    val CardShape = RoundedCornerShape(CardCorner)

    /** 卡片内的次级块（输入框、图标底、子条目）圆角 */
    val InnerCorner = 12.dp
    val InnerShape = RoundedCornerShape(InnerCorner)

    /** 分组内子条目圆角（展开列表项） */
    val ItemShape = RoundedCornerShape(16.dp)

    // ---------------------------------------------------------------- 间距

    val ScreenPaddingH = 16.dp
    val ScreenPaddingTop = 12.dp
    val GroupSpacing = 18.dp
    val CardPaddingH = 16.dp
    val RowHeight = 52.dp

    // ---------------------------------------------------------------- 配色

    fun background(dark: Boolean): Color =
        if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)

    fun card(dark: Boolean): Color =
        if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)

    /** 设置样式分组卡片底色（比内容卡片略浅/略深一档） */
    fun cardSubtle(dark: Boolean): Color =
        if (dark) Color(0xFF242424) else Color(0xFFF3F5F7)

    fun title(dark: Boolean): Color =
        if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)

    fun body(dark: Boolean): Color =
        if (dark) Color(0xFF9A9A9A) else Color(0xFF7C7C7C)

    /** 与标题同组但次要的正文（歌单名等） */
    fun bodyStrong(dark: Boolean): Color =
        if (dark) Color(0xFFB8B8B8) else Color(0xFF444444)

    fun hint(dark: Boolean): Color =
        if (dark) Color(0xFF8A8A8A) else Color(0xFF8C8C8C)

    fun divider(dark: Boolean): Color =
        if (dark) Color(0xFF2B2B2B) else Color(0xFFEEEEEE)

    fun dividerSubtle(dark: Boolean): Color =
        if (dark) Color(0x1FFFFFFF) else Color(0x12000000)

    fun arrow(dark: Boolean): Color =
        if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)

    /** 主强调色（播放态、进行中进度） */
    fun accent(dark: Boolean): Color =
        if (dark) Color(0xFF3ED0AB) else Color(0xFF26A98B)

    /** 次级强调色（链接、按钮文本） */
    fun accentBlue(dark: Boolean): Color =
        if (dark) Color(0xFF5B9BFF) else Color(0xFF2F6BFF)

    fun track(dark: Boolean): Color =
        if (dark) Color(0x33FFFFFF) else Color(0x1F000000)

    fun danger(dark: Boolean): Color =
        if (dark) Color(0xFFFF8A80) else Color(0xFFD93636)

    /** 图片占位底色 */
    fun placeholder(dark: Boolean): Color =
        if (dark) Color(0xFF2A2A2A) else Color(0xFFE4E7EB)

    fun placeholderIcon(dark: Boolean): Color =
        if (dark) Color(0xFF6E6E6E) else Color(0xFFA3A9B3)

    // ---------------------------------------------------------------- 字号层级

    /** 页面大标题 */
    fun pageTitle(dark: Boolean): TextStyle = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = title(dark),
    )

    /** 页面副标题（大标题下方说明） */
    fun pageSubtitle(dark: Boolean): TextStyle = TextStyle(
        fontSize = 13.sp,
        color = body(dark),
    )

    /** 分组标题 */
    fun groupTitle(dark: Boolean): TextStyle = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = hint(dark),
    )

    /** 条目主文本 */
    fun itemTitle(dark: Boolean): TextStyle = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        color = title(dark),
    )

    /** 条目副文本 */
    fun itemSubtitle(dark: Boolean): TextStyle = TextStyle(
        fontSize = 12.sp,
        color = body(dark),
    )

    /** 条目右侧数值 / 状态 */
    fun itemValue(dark: Boolean): TextStyle = TextStyle(
        fontSize = 13.sp,
        color = hint(dark),
    )

    /** 角标 / 计数 */
    fun caption(dark: Boolean): TextStyle = TextStyle(
        fontSize = 11.sp,
        color = hint(dark),
    )

    /** 胶囊形状（按钮、筛选 Chip），高度自适应 */
    val PillShape = RoundedCornerShape(percent = 50)

    /** 登录卡片渐变底（深浅色各一套） */
    fun loginBrush(dark: Boolean): Brush =
        if (dark) {
            Brush.linearGradient(listOf(Color(0xFF2C2C2F), Color(0xFF3E3E43)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFE6EBF2), Color(0xFFF8FAFC)))
        }

    /** 账号页登录卡片的头像占位底色 */
    fun avatarBg(dark: Boolean): Color =
        if (dark) Color(0x26FFFFFF) else Color(0x14000000)

    /** 账号页登录卡片的头像图标色 */
    fun avatarTint(dark: Boolean): Color =
        if (dark) Color(0xFFE8E8E8) else Color(0xFF5F6368)

    /** 首页双卡的渐变（推荐 / 雷达） */
    fun recommendBrush(): Brush =
        Brush.linearGradient(listOf(Color(0xFF2B2B31), Color(0xFF15151A)))

    fun radarBrush(): Brush =
        Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFF2542D)))

    /** 渐变卡上的主文本 / 次文本（深浅两色通用） */
    val onBrushTitle: Color = Color(0xFFFFFFFF)
    val onBrushBody: Color = Color(0xCCFFFFFF)
    val onBrushHint: Color = Color(0x99FFFFFF)

    // ---------------------------------------------------------------- 悬浮柔光玻璃底栏

    /** 悬浮底栏圆角：比卡片更圆，接近胶囊但保留方形手感 */
    val GlassBarCorner = 26.dp
    val GlassBarShape = RoundedCornerShape(GlassBarCorner)

    /** 悬浮底栏自身高度 */
    val GlassBarHeight = 62.dp

    /** 底栏与迷你播放条之间的间距 */
    val GlassBarGap = 10.dp

    /** 底栏左右内缩，形成「脱离屏幕底边」的悬浮感 */
    val GlassBarMarginH = 12.dp

    /** 半透明柔光玻璃底：上浅下深的两段线性渐变，保证底部内容仍可透出 */
    fun glassBar(dark: Boolean): Brush =
        if (dark) {
            Brush.linearGradient(
                listOf(
                    Color(0xF22A2A2F),
                    Color(0xE61A1A1E),
                ),
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color(0xF9FFFFFF),
                    Color(0xE8EEF1F6),
                ),
            )
        }

    /** 玻璃上沿的弱高光，叠在 [glassBar] 之上模拟柔光反射 */
    fun glassGlow(dark: Boolean): Brush =
        if (dark) {
            Brush.verticalGradient(listOf(Color(0x1FFFFFFF), Color(0x00FFFFFF)))
        } else {
            Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x00FFFFFF)))
        }

    /** 玻璃边缘描边（高光边） */
    fun glassBorder(dark: Boolean): Color =
        if (dark) Color(0x33FFFFFF) else Color(0xB3FFFFFF)

    /** 选中态高亮胶囊底色 */
    fun glassSelected(dark: Boolean): Color =
        if (dark) Color(0x2E3ED0AB) else Color(0x1F26A98B)

    /** 悬浮底栏投影色：让玻璃块与背后内容分层 */
    fun glassShadow(dark: Boolean): Color =
        if (dark) Color(0x99000000) else Color(0x33000000)

    /** 搜索栏 / 输入框的半透明底 */
    fun glassField(dark: Boolean): Color =
        if (dark) Color(0x1FFFFFFF) else Color(0x0F000000)
}
