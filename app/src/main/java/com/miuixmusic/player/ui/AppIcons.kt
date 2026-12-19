package com.miuixmusic.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 内置的最小图标集合。
 *
 * 直接以 24dp 视口构造 ImageVector，不引入额外图标依赖；
 * 后续如需替换为 Miuix 可变符号图标，可改为 `miuix-icons-symbol` 提供的 Symbol。
 */
object AppIcons {

    /** 首页 */
    val Home: ImageVector by lazy {
        buildIcon(
            name = "Home",
            pathData = "M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z",
        )
    }

    /** 本地音乐 */
    val LocalMusic: ImageVector by lazy {
        buildIcon(
            name = "LocalMusic",
            pathData = "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
        )
    }

    /** 我的 */
    val Mine: ImageVector by lazy {
        buildIcon(
            name = "Mine",
            pathData = "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z",
        )
    }

    /** 音符（无封面占位） */
    val MusicNote: ImageVector by lazy {
        buildIcon(
            name = "MusicNote",
            pathData = "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
        )
    }

    /** 返回 */
    val Back: ImageVector by lazy {
        buildIcon(
            name = "Back",
            pathData = "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z",
        )
    }

    /** 账号头像占位 */
    val Account: ImageVector by lazy {
        buildIcon(
            name = "Account",
            pathData = "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z",
        )
    }

    /** 右向箭头（列表 / 卡片入口指示） */
    val ChevronRight: ImageVector by lazy {
        buildIcon(
            name = "ChevronRight",
            pathData = "M8.59,16.59L13.17,12 8.59,7.41 10,6l6,6 -6,6z",
        )
    }

    private fun buildIcon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                fill = SolidColor(Color.Black),
            )
        }.build()
}
