package com.miuixmusic.player.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.miuixmusic.player.data.CheckinManager
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.data.KugouApi
import com.miuixmusic.player.ui.AppIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 账号二级页。
 *
 * 顶栏做状态栏避让（statusBarsPadding），避免返回按钮与时间/电量重叠。
 * 登录态：扫码登录酷狗概念版，登录后展示账号信息、VIP 到期与每日签到状态。
 */
@Composable
fun AccountScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFFB8B8B8) else Color(0xFF6B6B6B)
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val accentColor = if (dark) Color(0xFF5B9BFF) else Color(0xFF2F6BFF)

    var loggedIn by remember { mutableStateOf(KugouAccountStore.isLoggedIn(context)) }
    var userid by remember { mutableStateOf(KugouAccountStore.userid(context).orEmpty()) }
    var vipEnd by remember { mutableStateOf(KugouAccountStore.vipEnd(context).orEmpty()) }
    var checkinSummary by remember { mutableStateOf(KugouAccountStore.lastCheckinSummary(context).orEmpty()) }
    var qrCode by remember { mutableStateOf<KugouApi.QrCode?>(null) }
    var checking by remember { mutableStateOf(false) }
    var checkinTip by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val nickname = if (loggedIn) "酷狗用户 ${userid.takeLast(4)}" else null

    fun refreshFromStore() {
        loggedIn = KugouAccountStore.isLoggedIn(context)
        userid = KugouAccountStore.userid(context).orEmpty()
        vipEnd = KugouAccountStore.vipEnd(context).orEmpty()
        checkinSummary = KugouAccountStore.lastCheckinSummary(context).orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = rememberVectorPainter(AppIcons.Back),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(titleColor),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                BasicText(
                    text = "返回",
                    style = TextStyle(fontSize = 13.sp, color = titleColor),
                )
            }
            Spacer(Modifier.weight(1f))
            BasicText(
                text = "账号",
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = titleColor),
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(58.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            LoginCard(
                dark = dark,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                nickname = nickname,
                onClick = {
                    if (!loggedIn) {
                        scope.launch {
                            val device = KugouAccountStore.device(context)
                            val created = KugouApi.createQrCode(device)
                            if (created == null) {
                                Toast.makeText(context, "二维码获取失败，请检查网络", Toast.LENGTH_SHORT).show()
                            } else {
                                qrCode = created
                            }
                        }
                    }
                },
            )

            if (loggedIn) {
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = "概念版账号",
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = titleColor),
                    modifier = Modifier.padding(start = 22.dp, top = 10.dp, bottom = 8.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor),
                ) {
                    InfoRow("用户 ID", userid.ifBlank { "-" }, dark, titleColor, bodyColor)
                    InfoDivider(dark)
                    InfoRow(
                        label = "VIP 到期",
                        value = vipEnd.ifBlank { "未获取到，签到后自动刷新" },
                        dark = dark,
                        titleColor = titleColor,
                        bodyColor = bodyColor,
                    )
                    InfoDivider(dark)
                    InfoRow(
                        label = "今日签到",
                        value = when {
                            CheckinManager.checkedInToday(context) -> checkinSummary.ifBlank { "已完成" }
                            checking -> checkinTip.ifBlank { "签到中…" }
                            else -> "未签到，可手动签到"
                        },
                        dark = dark,
                        titleColor = titleColor,
                        bodyColor = bodyColor,
                    )
                }

                Spacer(Modifier.height(18.dp))
                ActionButton(
                    text = if (checking) "签到中…" else "立即签到",
                    enabled = !checking,
                    filled = true,
                    accentColor = accentColor,
                    dark = dark,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = {
                        checking = true
                        checkinTip = ""
                        scope.launch {
                            val result = CheckinManager.run(context) { tip -> checkinTip = tip }
                            checking = false
                            checkinSummary = KugouAccountStore.lastCheckinSummary(context).orEmpty()
                            vipEnd = result.vipEnd ?: vipEnd
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                ActionButton(
                    text = "退出登录",
                    enabled = !checking,
                    filled = false,
                    accentColor = accentColor,
                    dark = dark,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = {
                        KugouAccountStore.logout(context)
                        refreshFromStore()
                        checkinTip = ""
                    },
                )
            } else {
                Spacer(Modifier.height(6.dp))
                BasicText(
                    text = "扫码登录后可在 App 内自动完成概念版每日听歌签到与 VIP 领取。",
                    style = TextStyle(fontSize = 12.sp, color = bodyColor, lineHeight = 18.sp),
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    val currentQr = qrCode
    if (currentQr != null) {
        QrLoginDialog(
            qrCode = currentQr,
            dark = dark,
            onDismiss = { qrCode = null },
            onSuccess = { token, uid ->
                KugouAccountStore.saveLogin(context, token, uid)
                qrCode = null
                refreshFromStore()
                Toast.makeText(context, "登录成功", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

/** 扫码登录弹窗：展示二维码并轮询状态，status=4 时回传 token */
@Composable
private fun QrLoginDialog(
    qrCode: KugouApi.QrCode,
    dark: Boolean,
    onDismiss: () -> Unit,
    onSuccess: (String, String) -> Unit,
) {
    val context = LocalContext.current
    var tip by remember { mutableStateOf("请使用酷狗概念版 App 扫码登录") }
    val bitmap = remember(qrCode.key) {
        val raw = qrCode.imageDataUrl?.substringAfter("base64,", "") ?: ""
        if (raw.isBlank()) {
            null
        } else {
            runCatching {
                val bytes = Base64.decode(raw, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    LaunchedEffect(qrCode.key) {
        repeat(90) {
            delay(2_000L)
            val device = KugouAccountStore.device(context)
            val status = KugouApi.checkQrCode(device, qrCode.key) ?: return@repeat
            when (status.status) {
                4 -> {
                    val token = status.token
                    val uid = status.userid
                    if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
                        onSuccess(token, uid)
                    } else {
                        tip = "登录信息解析失败，请重试"
                    }
                    return@LaunchedEffect
                }
                2 -> tip = "已扫码，请在手机上确认"
                0 -> {
                    tip = "二维码已过期，请关闭后重试"
                    return@LaunchedEffect
                }
                else -> Unit
            }
        }
        tip = "二维码已过期，请关闭后重试"
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(if (dark) Color(0xFF1E1E1E) else Color.White)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = "扫码登录",
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (dark) Color(0xFFEFEFEF) else Color(0xFF1A1A1A),
                ),
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(184.dp),
                    )
                } else {
                    BasicText(
                        text = "二维码加载失败",
                        style = TextStyle(fontSize = 13.sp, color = Color(0xFF8A8A8A)),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            BasicText(
                text = tip,
                style = TextStyle(
                    fontSize = 12.sp,
                    color = if (dark) Color(0xFFA8A8A8) else Color(0xFF7A7A7A),
                ),
            )
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (dark) Color(0xFF2C2C2C) else Color(0xFFF1F2F4))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "关闭",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (dark) Color(0xFFE5E5E5) else Color(0xFF333333),
                    ),
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    dark: Boolean,
    titleColor: Color,
    bodyColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(fontSize = 14.sp, color = titleColor),
        )
        Spacer(Modifier.weight(1f))
        BasicText(
            text = value,
            style = TextStyle(fontSize = 13.sp, color = bodyColor),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
private fun InfoDivider(dark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.6.dp)
            .background(if (dark) Color(0xFF2E2E2E) else Color(0xFFEDEDED)),
    )
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    filled: Boolean,
    accentColor: Color,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        filled && enabled -> accentColor
        filled -> accentColor.copy(alpha = 0.5f)
        else -> if (dark) Color(0xFF2A2A2A) else Color(0xFFF0F1F3)
    }
    val fg = when {
        filled -> Color.White
        else -> if (dark) Color(0xFFE5E5E5) else Color(0xFF333333)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(bg)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = fg),
        )
    }
}

/**
 * 登录卡片：大圆角渐变底 + 圆形头像占位 + “点击登录” + 右侧箭头。
 * 未登录态与登录后态共用同一张卡片的尺寸与圆角。
 */
@Composable
fun LoginCard(
    dark: Boolean,
    modifier: Modifier = Modifier,
    nickname: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val brush = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF2C2C2F), Color(0xFF3E3E43)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFE6EBF2), Color(0xFFF8FAFC)))
    }
    val titleColor = if (dark) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)
    val subColor = if (dark) Color(0xFFA6A6A6) else Color(0xFF7C7C7C)
    val avatarBg = if (dark) Color(0x26FFFFFF) else Color(0x14000000)
    val avatarTint = if (dark) Color(0xFFE8E8E8) else Color(0xFF5F6368)
    val loggedIn = !nickname.isNullOrBlank()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(shape)
            .background(brush)
            .clickable { onClick() }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Account),
                contentDescription = null,
                colorFilter = ColorFilter.tint(avatarTint),
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = if (loggedIn) nickname.orEmpty() else "点击登录",
                style = TextStyle(
                    fontSize = if (loggedIn) 17.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                ),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (loggedIn) "酷狗概念版账号 · 已连接" else "登录后同步收藏、歌单与云端记录",
                style = TextStyle(fontSize = 12.sp, color = subColor),
            )
        }
        Spacer(Modifier.width(10.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(subColor),
            modifier = Modifier.size(18.dp),
        )
    }
}
