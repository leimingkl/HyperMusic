package com.hyper.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.ui.theme.HyperOs4

/**
 * 下拉刷新连接器：挂在列表的 nestedScroll 上，只依赖 foundation / ui，不额外引入第三方刷新库。
 *
 * 交互：列表已到顶部后继续下拉累积位移，超过 [THRESHOLD] 视为“已就绪”，松手（preFling）触发一次刷新。
 */
class PullRefreshConnection internal constructor(onRefresh: () -> Unit) : NestedScrollConnection {

    private val refreshCallback = onRefresh

    /** 当前下拉位移（px），用于指示条高度 */
    var pull by mutableStateOf(0f)
        private set

    /** 位移是否已达到触发阈值 */
    var armed by mutableStateOf(false)
        private set

    /** 单次下拉只触发一次刷新，回弹时复位 */
    private var triggered = false

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        // 列表已到顶时，剩余位移会以正值出现在 available.y 中
        if (available.y > 0f) {
            triggered = false
            pull = (pull + available.y * DRAG_RATIO).coerceIn(0f, MAX_PULL)
            armed = pull >= THRESHOLD
        }
        return Offset.Zero
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // 上滑时先把手势还给列表，同时回收指示条
        if (available.y < 0f && pull > 0f) {
            val used = available.y.coerceAtLeast(-pull)
            pull += used
            armed = pull >= THRESHOLD
            return Offset(0f, used)
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val shouldRefresh = pull >= THRESHOLD && !triggered
        pull = 0f
        armed = false
        if (shouldRefresh) {
            triggered = true
            refreshCallback()
        }
        return Velocity.Zero
    }

    /** 清掉残留位移（刷新结束或数据加载完成时调用） */
    fun reset() {
        pull = 0f
        armed = false
        triggered = false
    }

    companion object {
        /** 触发刷新的位移阈值（px） */
        const val THRESHOLD = 150f

        /** 位移上限，避免长按拖出过大空白 */
        const val MAX_PULL = 260f

        /** 手指位移折算到指示条的比例 */
        private const val DRAG_RATIO = 0.5f
    }
}

/** 记住一个下拉刷新连接器，回调始终取最新闭包 */
@Composable
fun rememberPullRefresh(onRefresh: () -> Unit): PullRefreshConnection {
    val latest = rememberUpdatedState(onRefresh)
    return remember { PullRefreshConnection { latest.value() } }
}

/** 下拉刷新指示条：下拉中提示“下拉刷新”，到阈值提示“松开立即刷新”，刷新中提示“正在刷新…” */
@Composable
fun PullRefreshIndicator(
    pull: Float,
    refreshing: Boolean,
    armed: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val targetPull = if (refreshing) PullRefreshConnection.THRESHOLD else pull
    val indicatorHeight = with(density) { targetPull.coerceIn(0f, PullRefreshConnection.MAX_PULL).toDp() }
    if (indicatorHeight <= 0.5.dp) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(indicatorHeight),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = when {
                refreshing -> "正在刷新…"
                armed -> "松开立即刷新"
                else -> "下拉刷新"
            },
            style = TextStyle(
                fontSize = 12.sp,
                color = if (refreshing || armed) HyperOs4.accentBlue(dark) else HyperOs4.hint(dark),
            ),
        )
    }
}
