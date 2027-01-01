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

    val Vmore: ImageVector = buildIcon(
        "vmore",
        IconPath("M12 4.2a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6", filled = true),
        IconPath("M12 10.7a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6", filled = true),
        IconPath("M12 17.2a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6", filled = true),
    )

    val Play: ImageVector = buildIcon(
        "play",
        IconPath("M8 5.6v12.8L19 12z", filled = true),
    )

    val Pause: ImageVector = buildIcon(
        "pause",
        IconPath("M7.5 5.2h3.4v13.6H7.5z", filled = true),
        IconPath("M13.1 5.2h3.4v13.6h-3.4z", filled = true),
    )

    val Share: ImageVector = buildIcon(
        "share",
        IconPath("M4.4 19.4c.6-5.2 4.2-8.2 9.4-8.4V6.6L20 12l-6.2 5.4v-4.2c-4.4-.1-7.2 1.4-9.4 6.2z"),
    )

    val Comment: ImageVector = buildIcon(
        "comment",
        IconPath("M20.4 11.2a7.9 7.9 0 0 1-11.7 7L4 20l1.6-4.6a7.9 7.9 0 1 1 14.8-4.2z"),
    )

    val Heart: ImageVector = buildIcon(
        "heart",
        IconPath("M12 20s-7.6-4.6-7.6-9.5A4.15 4.15 0 0 1 12 7.8a4.15 4.15 0 0 1 7.6 2.7C19.6 15.4 12 20 12 20z"),
    )

    val History: ImageVector = buildIcon(
        "history",
        IconPath("M4.6 12a7.6 7.6 0 1 0 2.3-5.5"),
        IconPath("M4.2 4.8v4.4h4.4"),
        IconPath("M12 8.4V12l2.8 1.7"),
    )

    val Star: ImageVector = buildIcon(
        "star",
        IconPath("m12 4.2 2.4 4.9 5.4.8-3.9 3.8.9 5.4-4.8-2.5-4.8 2.5.9-5.4-3.9-3.8 5.4-.8z"),
    )

    val Download: ImageVector = buildIcon(
        "download",
        IconPath("M12 4.2v10.4"),
        IconPath("m8 10.8 4 4 4-4"),
        IconPath("M5 19.6h14"),
    )

    val Bookmark: ImageVector = buildIcon(
        "bookmark",
        IconPath("M6.8 5.4h10.4v15L12 16.3l-5.2 4.1z"),
    )

    val Folder: ImageVector = buildIcon(
        "folder",
        IconPath("M3.8 7.6A2 2 0 0 1 5.8 5.6h3.1l2 2.2h7.3a2 2 0 0 1 2 2v7.6a2 2 0 0 1-2 2H5.8a2 2 0 0 1-2-2z"),
    )

    val Chev: ImageVector = buildIcon(
        "chev",
        IconPath("M10 6.5 15.5 12 10 17.5"),
    )

    val Trash: ImageVector = buildIcon(
        "trash",
        IconPath("M5 7h14"),
        IconPath("M9.4 7V5.2A1.2 1.2 0 0 1 10.6 4h2.8a1.2 1.2 0 0 1 1.2 1.2V7"),
        IconPath("M6.6 7l.9 12a1.5 1.5 0 0 0 1.5 1.4h6a1.5 1.5 0 0 0 1.5-1.4l.9-12"),
    )

    val Tune: ImageVector = buildIcon(
        "tune",
        IconPath("M4 7.2h9"),
        IconPath("M17.6 7.2H20"),
        IconPath("M13.4 7.2a2 2 0 1 0 4 0a2 2 0 1 0-4 0"),
        IconPath("M4 12h4.4"),
        IconPath("M13 12h7"),
        IconPath("M8.8 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0"),
        IconPath("M4 16.8h8"),
        IconPath("M16.6 16.8H20"),
        IconPath("M12.4 16.8a2 2 0 1 0 4 0a2 2 0 1 0-4 0"),
    )

    val Moon: ImageVector = buildIcon(
        "moon",
        IconPath("M19.8 14.6A8.4 8.4 0 0 1 9.4 4.2a8.4 8.4 0 1 0 10.4 10.4z"),
    )

    val Clock: ImageVector = buildIcon(
        "clock",
        IconPath("M20.1 12a8.1 8.1 0 1 0-16.2 0a8.1 8.1 0 1 0 16.2 0"),
        IconPath("M12 7.6V12l3 1.8"),
    )

    val Monitor: ImageVector = buildIcon(
        "monitor",
        IconPath("M5.3 5h13a1.7 1.7 0 0 1 1.7 1.7v7.6a1.7 1.7 0 0 1-1.7 1.7h-13A1.7 1.7 0 0 1 3.6 14.3V6.7A1.7 1.7 0 0 1 5.3 5z"),
        IconPath("M9 19.6h6"),
    )

    val Autoplay: ImageVector = buildIcon(
        "autoplay",
        IconPath("M20.2 12a8.2 8.2 0 1 0-16.4 0a8.2 8.2 0 1 0 16.4 0"),
        IconPath("M10.2 8.8v6.4l5.2-3.2z", filled = true),
    )

    val Info: ImageVector = buildIcon(
        "info",
        IconPath("M20.1 12a8.1 8.1 0 1 0-16.2 0a8.1 8.1 0 1 0 16.2 0"),
        IconPath("M12 11v5.2"),
        IconPath("M12 7a.95.95 0 1 0 0 1.9A.95.95 0 1 0 12 7", filled = true),
    )

    val Check: ImageVector = buildIcon(
        "check",
        IconPath("m5 12.6 4.6 4.6L19 7.4"),
    )
}
