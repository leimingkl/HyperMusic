package com.hyper.player.ui.theme

import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * HyperOS 绿主题色板（#26A98B 系）。
 *
 * Miuix 默认色板主色是蓝色（浅色 0xFF3482FF / 深色 0xFF277AF7），
 * 这里在官方 [lightColorScheme] / [darkColorScheme] 的基础上只替换
 * 绿色系（primary 系 + 对应 disabled 态），其余令牌沿用官方默认值，
 * 避免破坏 Miuix 组件内部的对比度假设。
 */
private val HyperGreen = Color(0xFF26A98B)
private val HyperGreenVariant = Color(0xFF1F8F76)
private val HyperGreenBright = Color(0xFF5DC3A8)

/** 浅色模式：主色 HyperOS 绿 */
val HyperMiuixLightColors: Colors = lightColorScheme(
    primary = HyperGreen,
    onPrimary = Color.White,
    primaryVariant = HyperGreenVariant,
    onPrimaryVariant = Color(0xFFB7EBDD),
    primaryContainer = HyperGreenBright,
    onPrimaryContainer = Color.White,
    disabledPrimary = Color(0xFFBCE4D8),
    disabledPrimaryButton = Color(0xFFBCE4D8),
    disabledPrimarySlider = Color(0xFFACDACD),
)

/** 深色模式：主色在深色底上略微提亮，保持可见性 */
val HyperMiuixDarkColors: Colors = darkColorScheme(
    primary = Color(0xFF2FB79A),
    onPrimary = Color.White,
    primaryVariant = HyperGreen,
    onPrimaryVariant = Color(0xFF8FDCC7),
    primaryContainer = Color(0xFF35B79B),
    onPrimaryContainer = Color.White,
    disabledPrimary = Color(0xFF1F4A40),
    disabledOnPrimary = Color(0xFF6E8E85),
    disabledPrimaryButton = Color(0xFF1F4A40),
    disabledOnPrimaryButton = Color(0xFF6E8E85),
    disabledPrimarySlider = Color(0xFF3A6B5F),
)
