package com.pilil.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 复用 Web 版 icons.js 的线条图标（24×24，stroke 1.7，round）。
 * 线稿与实心版本与 Web 原版一致，选中态用实心。
 */
private class IconPath(val d: String, val filled: Boolean = false)

private fun buildIcon(name: String, vararg paths: IconPath): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { p ->
            addPath(
                pathData = addPathNodes(p.d),
                fill = if (p.filled) SolidColor(Color.Black) else null,
                stroke = if (p.filled) null else SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object PiliIcons {
    val Search: ImageVector = buildIcon(
        "search",
        IconPath("M4.5 10.6a6.1 6.1 0 1 0 12.2 0a6.1 6.1 0 1 0 -12.2 0"),
        IconPath("M15.1 15.1 20 20"),
    )

    val Bell: ImageVector = buildIcon(
        "bell",
        IconPath("M18 9.2a6 6 0 1 0-12 0c0 4.6-1.9 6-1.9 6h15.8s-1.9-1.4-1.9-6z"),
        IconPath("M10.2 19a2.1 2.1 0 0 0 3.6 0"),
    )

    val Back: ImageVector = buildIcon(
        "back",
        IconPath("M15 5 8 12l7 7"),
    )

    val Close: ImageVector = buildIcon(
        "close",
        IconPath("M6.5 6.5 17.5 17.5"),
        IconPath("M17.5 6.5 6.5 17.5"),
    )

    val Pencil: ImageVector = buildIcon(
        "pencil",
        IconPath("M4 20h4.2L20 8.2 15.8 4 4 15.8z"),
        IconPath("M13.6 6.2 17.8 10.4"),
    )

    val Gear: ImageVector = buildIcon(
        "gear",
        IconPath("M19.3 13.1a7.5 7.5 0 0 0 0-2.2l1.9-1.4-1.9-3.2-2.2 1a7.3 7.3 0 0 0-1.6-.9L15.1 4h-3.7l-.4 2.4a7.3 7.3 0 0 0-1.6.9l-2.2-1-1.9 3.2 1.9 1.4a7.5 7.5 0 0 0 0 2.2l-1.9 1.4 1.9 3.2 2.2-1c.5.4 1 .7 1.6.9l.4 2.4h3.7l.4-2.4c.6-.2 1.1-.5 1.6-.9l2.2 1 1.9-3.2z"),
        IconPath("M12 8.9a3.1 3.1 0 1 0 0 6.2 3.1 3.1 0 0 0 0-6.2z"),
    )

    val Home: ImageVector = buildIcon(
        "home",
        IconPath("M4 10.3 12 4l8 6.3V19a1 1 0 0 1-1 1h-4.4v-5.2H9.4V20H5a1 1 0 0 1-1-1z"),
    )

    val HomeFill: ImageVector = buildIcon(
        "homeFill",
        IconPath("M4 10.3 12 4l8 6.3V19a1 1 0 0 1-1 1h-4.4v-5.2H9.4V20H5a1 1 0 0 1-1-1z", filled = true),
    )

    val Bolt: ImageVector = buildIcon(
        "bolt",
        IconPath("M13.4 3 5.8 13.3h5.1L10.7 21l7.6-10.3h-5.1z"),
    )

    val BoltFill: ImageVector = buildIcon(
        "boltFill",
        IconPath("M13.4 3 5.8 13.3h5.1L10.7 21l7.6-10.3h-5.1z", filled = true),
    )

    val User: ImageVector = buildIcon(
        "user",
        IconPath("M8.4 8.3a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0"),
        IconPath("M5.2 20c0-3.6 3-6.1 6.8-6.1s6.8 2.5 6.8 6.1"),
    )

    val UserFill: ImageVector = buildIcon(
        "userFill",
        IconPath("M8.2 8.3a3.8 3.8 0 1 0 7.6 0a3.8 3.8 0 1 0 -7.6 0", filled = true),
        IconPath("M4.8 20.4c0-3.8 3.2-6.4 7.2-6.4s7.2 2.6 7.2 6.4", filled = true),
    )
}
