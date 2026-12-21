package com.hyper.player.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 页面切换过渡：新页面淡入并从下方轻微上移，旧页面同时淡出。
 *
 * 只依赖 animation-core 的 [Animatable]，不引入额外依赖：
 * - routeKey 编码了当前页面及其参数（如 "tab:1"、"settings:appearance"、"playlist:123"），
 *   键变化即视为一次页面切换，自动播放进入/退出动画；
 * - 切换期间旧页面仍被组合，等动画结束后再移除，形成完整的淡入淡出而不是硬切；
 * - 底栏 tab 切换也走同一个组件，只是位移更小，保证切换观感连贯。
 */
@Composable
fun PageSwitch(
    routeKey: String,
    modifier: Modifier = Modifier,
    durationMillis: Int = 240,
    slideOffset: Dp = 16.dp,
    content: @Composable (String) -> Unit,
) {
    val offsetPx = with(LocalDensity.current) { slideOffset.toPx() }
    val progress = remember { Animatable(1f) }
    var currentKey by remember { mutableStateOf(routeKey) }
    var outgoingKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(routeKey) {
        if (routeKey != currentKey) {
            outgoingKey = currentKey
            currentKey = routeKey
            progress.snapTo(0f)
            progress.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = durationMillis))
            outgoingKey = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val previous = outgoingKey
        if (previous != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = (1f - progress.value).coerceIn(0f, 1f)
                        translationY = -offsetPx * progress.value
                    },
            ) {
                content(previous)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = progress.value.coerceIn(0f, 1f)
                    translationY = offsetPx * (1f - progress.value)
                },
            ) {
                content(currentKey)
            }
        )
    }
}
