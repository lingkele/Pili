package com.pilil.app

import android.content.res.Configuration
import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.ChromaticAberrationMode
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

private val Pink = Color(0xFFFB7299)
private val HomeTabs = listOf("推荐", "热门", "影视", "知识")
private val FeedPills = listOf("all" to "全部", "video" to "视频", "image" to "图文", "forward" to "转发")

private val BottomTabs: List<Triple<String, String, Pair<ImageVector, ImageVector>>> = listOf(
    Triple("home", "首页", PiliIcons.Home to PiliIcons.HomeFill),
    Triple("feed", "动态", PiliIcons.Bolt to PiliIcons.BoltFill),
    Triple("me", "我的", PiliIcons.User to PiliIcons.UserFill),
)

/**
 * 路线 A：WebView 只负责滚动内容，顶栏/底栏前景与玻璃均由 Compose 绘制。
 * hazeSource 挂在包裹 WebView 的外层容器上；inputSharing = Auto 在有两块及以上
 * 玻璃共同采样时让 WebView 只渲染一次到共享离屏层，避免每帧重放导致的掉帧与闪烁；
 * 播放页等无玻璃/单玻璃场景自动释放离屏层，省去常驻的 25–33 MiB 峰值显存。
 */
@Composable
fun PiliLGlassScreen(
    hazeState: HazeState,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    topGlassVisible: Boolean,
    bottomGlassVisible: Boolean,
    dark: Boolean,
    chromeScreen: String,
    chromeHomeTab: String,
    chromeFeedTab: String,
    searchQuery: String,
    searchFocused: Boolean,
    onSearchQuery: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    bottomCollapsed: Boolean,
    pageScrollTop: State<Int>,
    scrollEnergy: State<Float>,
    onAction: (String) -> Unit,
    onCreateContainer: () -> ViewGroup,
) {
    // 半透明底色：比首版更实一些，压住下方花哨封面，保证文字可读
    val tint = if (dark) Color(0x59161822) else Color(0x66FFFFFF)
    // 顶部渐进材质染色：满宽整条，比胶囊略实以保证滚动时文字可读
    val bandTint = if (dark) Color(0x66161822) else Color(0x73FFFFFF)
    val ink = if (dark) Color(0xFFF2F3F7) else Color(0xFF1B1F26)
    val inkDim = if (dark) Color(0xFFC3C8D2) else Color(0xFF454C57)
    val chipBg = if (dark) Color(0x3DFFFFFF) else Color(0xB8FFFFFF)
    // 搜索钮独立玻璃的染色：比顶栏圆钮略实，保留白底圆的辨识度又不挡住折射
    val searchTint = if (dark) Color(0x45161822) else Color(0x8CFFFFFF)
    val edge = Color.White.copy(alpha = if (dark) 0.22f else 0.72f)
    val textShadow = if (dark) {
        Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), 2f)
    } else {
        Shadow(Color.Black.copy(alpha = 0.10f), Offset(0f, 1f), 2f)
    }
    val topStyle = GlassStyle.regular.then {
        shape(ContinuousRoundedCornerShape(22.dp))
        backgroundColor(tint)
    }
    // 仅覆盖玻璃节点自身的 uiMode，避免配置变化触发整个子树（含 WebView）重组
    val configuration = LocalConfiguration.current
    val themed = remember(configuration, dark) {
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        }
    }
    // bdFun 指示器弹簧：stiffness 340 + 临界阻尼（无回弹、跟手利落）。
    // 注意 bdFun 文档的 "damping 25" 不是 Compose 的 dampingRatio：照抄 25f 会变成
    // ζ=25 的极度过阻尼（慢根时间常数 ~2.7s，镜片要 5s 以上才到位）。
    val lensSpring = remember { spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 340f) }
    // bdFun 底栏：展开 52dp / 收起 40dp
    val barHeight by animateDpAsState(
        targetValue = if (bottomCollapsed) 40.dp else 52.dp,
        animationSpec = remember { spring<Dp>(dampingRatio = 0.8f, stiffness = 420f) },
        label = "barHeight",
    )

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
        ) {
            AndroidView(
                factory = { onCreateContainer() },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (topGlassVisible) {
            CompositionLocalProvider(LocalConfiguration provides themed) {
                when (chromeScreen) {
                    "search" -> SearchTopBar(
                        hazeState = hazeState,
                        statusBarHeightDp = statusBarHeightDp,
                        dark = dark,
                        ink = ink,
                        inkDim = inkDim,
                        edge = edge,
                        query = searchQuery,
                        focused = searchFocused,
                        onQueryChange = onSearchQuery,
                        onSubmit = onSearchSubmit,
                        onAction = onAction,
                    )
                    "settings" -> SettingsTopBar(
                        hazeState = hazeState,
                        statusBarHeightDp = statusBarHeightDp,
                        scrollTop = pageScrollTop,
                        dark = dark,
                        ink = ink,
                        inkDim = inkDim,
                        chipBg = chipBg,
                        edge = edge,
                        textShadow = textShadow,
                        topStyle = topStyle,
                        onAction = onAction,
                    )
                    "feed" -> {
                        ProgressiveTopBand(
                            hazeState = hazeState,
                            scrollTop = pageScrollTop,
                            energy = scrollEnergy,
                            statusBarHeightDp = statusBarHeightDp,
                            tint = bandTint,
                        )
                        PrismDispersionEdge(
                            energy = scrollEnergy,
                            scrollTop = pageScrollTop,
                            topOffsetDp = statusBarHeightDp + 64 - 5,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = statusBarHeightDp.dp)
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            GlassSegmented(
                                labels = FeedPills.map { it.second },
                                selectedIndex = FeedPills.indexOfFirst { it.first == chromeFeedTab }.coerceAtLeast(0),
                                inkDim = inkDim,
                                chipBg = chipBg,
                                edge = edge,
                                textShadow = textShadow,
                                lensSpring = lensSpring,
                                hazeState = hazeState,
                                dark = dark,
                                onSelect = { index ->
                                    val key = FeedPills[index].first
                                    onAction("document.querySelector('#feedPills .pill[data-feed=\\\"$key\\\"]')?.click()")
                                },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .width(192.dp),
                            )
                            GlassCircleButton(
                                icon = PiliIcons.Pencil,
                                description = "发布动态",
                                ink = ink,
                                edge = edge,
                                hazeState = hazeState,
                                dark = dark,
                                onClick = { onAction("document.querySelector('[data-act=\\\"compose\\\"]')?.click()") },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                    "me" -> {
                        ProgressiveTopBand(
                            hazeState = hazeState,
                            scrollTop = pageScrollTop,
                            energy = scrollEnergy,
                            statusBarHeightDp = statusBarHeightDp,
                            tint = bandTint,
                        )
                        PrismDispersionEdge(
                            energy = scrollEnergy,
                            scrollTop = pageScrollTop,
                            topOffsetDp = statusBarHeightDp + 64 - 5,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = statusBarHeightDp.dp)
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            GlassCircleButton(
                                icon = PiliIcons.Gear,
                                description = "设置",
                                ink = ink,
                                edge = edge,
                                hazeState = hazeState,
                                dark = dark,
                                onClick = { onAction("document.querySelector('#s-me .me-bar [data-act=\\\"settings\\\"]')?.click()") },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                    else -> {
                        ProgressiveTopBand(
                            hazeState = hazeState,
                            scrollTop = pageScrollTop,
                            energy = scrollEnergy,
                            statusBarHeightDp = statusBarHeightDp,
                            tint = bandTint,
                        )
                        PrismDispersionEdge(
                            energy = scrollEnergy,
                            scrollTop = pageScrollTop,
                            topOffsetDp = statusBarHeightDp + 64 - 5,
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = statusBarHeightDp.dp)
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFF7DE3C3), Color(0xFF3FBF9C))))
                                    .pressFeedback(scaleDown = 0.92f, glow = true, glowTint = ink) { onAction("document.querySelector('.home-head .avatar')?.click()") },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "柴",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(shadow = textShadow),
                                )
                            }
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                GlassSegmented(
                                    labels = HomeTabs,
                                    selectedIndex = HomeTabs.indexOf(chromeHomeTab).coerceAtLeast(0),
                                    inkDim = inkDim,
                                    chipBg = chipBg,
                                    edge = edge,
                                    textShadow = textShadow,
                                    lensSpring = lensSpring,
                                    hazeState = hazeState,
                                    dark = dark,
                                    onSelect = { index ->
                                        val tab = HomeTabs[index]
                                        onAction("document.querySelector('#homeTabs .htab[data-tab=\\\"$tab\\\"]')?.click()")
                                    },
                                    modifier = Modifier.width(192.dp),
                                )
                            }
                            GlassCircleButton(
                                icon = PiliIcons.Bell,
                                description = "消息",
                                ink = ink,
                                edge = edge,
                                hazeState = hazeState,
                                dark = dark,
                                onClick = { onAction("document.querySelector('#bellBtn')?.click()") },
                            )
                        }
                    }
                }
            }
        }

        if (bottomGlassVisible) {
            CompositionLocalProvider(LocalConfiguration provides themed) {
                val barInteraction = remember { MutableInteractionSource() }
                val barStyle = remember(dark, tint) {
                    GlassStyle.regular.then {
                        shape(ContinuousRoundedCornerShape(32.dp))
                        backgroundColor(tint)
                        interactionLightRadiusFraction(0.8f)
                        pressed {
                            refractionMultiplier(2f)
                            lightingIntensity(0.7f)
                            whitePointDelta(0.055f)
                        }
                    }
                }
                val barPressed = remember { mutableStateOf(false) }
                val barDimplePos = remember { mutableStateOf(Offset.Unspecified) }
                val barScope = rememberCoroutineScope()
                val barScale by animateFloatAsState(
                    targetValue = if (barPressed.value) 0.982f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
                    label = "barScale",
                )
                val barDimpleAlpha by animateFloatAsState(
                    targetValue = if (barPressed.value) 1f else 0f,
                    animationSpec = if (barPressed.value) tween(110) else tween(260),
                    label = "barDimple",
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (navBarHeightDp + 12).dp, start = 14.dp, end = 14.dp)
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .height(barHeight)
                        .graphicsLayer {
                            scaleX = barScale
                            scaleY = barScale
                        }
                        .clip(ContinuousRoundedCornerShape(32.dp))
                        .hazeGlass(
                            input = HazeInput.Sources(state = hazeState),
                            style = barStyle,
                            performanceMode = HazePerformanceMode.Performance,
                            interactionSource = barInteraction,
                        )
                        .pointerInput(bottomCollapsed) {
                            // 仅观察按压（不消费事件），驱动按压折射与凹坑；点击仍由子项处理。
                            // 右侧搜索钮是独立玻璃节点，落在它上面的按下不再触发整条底栏的按压反馈，
                            // 避免"按一个圆钮、整条底栏一起缩"的过度反馈。收起态搜索钮缩到 34dp，
                            // 因此以 bottomCollapsed 为 key 让排除区随尺寸刷新。
                            val searchRight = size.width - 6.dp.toPx()
                            val searchLeft = searchRight - (if (bottomCollapsed) 34.dp else 42.dp).toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.position.x in searchLeft..searchRight) {
                                    // 交给 awaitEachGesture 末尾的 awaitAllPointersUp 收尾
                                    return@awaitEachGesture
                                }
                                val press = PressInteraction.Press(down.position)
                                barPressed.value = true
                                barDimplePos.value = down.position
                                barScope.launch { barInteraction.emit(press) }
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    barDimplePos.value = ch.position
                                    if (!ch.pressed) break
                                }
                                barPressed.value = false
                                barScope.launch { barInteraction.emit(PressInteraction.Release(press)) }
                            }
                        },
                ) {
                    val searchW = 42.dp
                    val gapStart = 3.dp
                    val gapEnd = 6.dp
                    val tabW = (maxWidth - searchW - gapStart - gapEnd) / BottomTabs.size
                    val idx = BottomTabs.indexOfFirst { it.first == chromeScreen }.coerceAtLeast(0)
                    val lensX by animateDpAsState(
                        targetValue = tabW * idx,
                        animationSpec = lensSpring,
                        label = "tabLens",
                    )
                    // 粉色镜片：选中项下方滑动，半透明渐变 + 高光边，与玻璃胶囊融为一体
                    Box(
                        modifier = Modifier
                            .offset(x = lensX + 3.dp, y = 3.dp)
                            .width(tabW - 6.dp)
                            .height(barHeight - 6.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Pink.copy(alpha = 0.30f), Pink.copy(alpha = 0.13f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = if (dark) 0.42f else 0.88f), RoundedCornerShape(18.dp)),
                    )
                    // 底栏按压凹坑（指示器之上、图标与文字之下）
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawBehind {
                                val p = barDimpleAlpha
                                if (p > 0.01f) {
                                    val c = if (barDimplePos.value.isSpecified) {
                                        barDimplePos.value
                                    } else {
                                        Offset(size.width / 2f, size.height / 2f)
                                    }
                                    drawPressDimple(
                                        center = c,
                                        radius = size.height * 1.35f,
                                        progress = p,
                                        lightSurface = inkDim.luminance() <= 0.5f,
                                    )
                                }
                            },
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomTabs.forEach { (key, label, icons) ->
                            val selected = key == chromeScreen
                            val (outline, filled) = icons
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressFeedback(scaleDown = 0.92f) {
                                        onAction("document.querySelector('[data-tabbar] .tab[data-tab=\\\"$key\\\"]')?.click()")
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = if (selected) filled else outline,
                                    contentDescription = label,
                                    tint = if (selected) Pink else ink,
                                    modifier = Modifier.size(if (bottomCollapsed) 22.dp else 26.dp),
                                )
                                if (!bottomCollapsed) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        label,
                                        color = if (selected) Pink else inkDim,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        style = TextStyle(shadow = textShadow),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(gapStart))
                        // 独立真玻璃节点：与顶栏圆钮一致，按下时折射增强 + 触摸点凹坑 + 微缩
                        val searchSize = if (bottomCollapsed) 34.dp else searchW
                        val searchInteraction = remember { MutableInteractionSource() }
                        val searchShape = remember(bottomCollapsed) {
                            ContinuousRoundedCornerShape(searchSize / 2)
                        }
                        val searchStyle = remember(dark, bottomCollapsed) {
                            GlassStyle.regular.then {
                                shape(searchShape)
                                backgroundColor(searchTint)
                                interactionLightRadiusFraction(0.9f)
                                pressed {
                                    refractionMultiplier(2f)
                                    lightingIntensity(0.7f)
                                    whitePointDelta(0.055f)
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(searchSize)
                                .pressFeedback(
                                    scaleDown = 0.93f,
                                    glow = true,
                                    glowTint = ink,
                                    interaction = searchInteraction,
                                ) { onAction("document.querySelector('[data-tabbar] .tab-search')?.click()") }
                                .clip(searchShape)
                                .hazeGlass(
                                    input = HazeInput.Sources(state = hazeState),
                                    style = searchStyle,
                                    performanceMode = HazePerformanceMode.Performance,
                                    interactionSource = searchInteraction,
                                )
                                .border(1.dp, edge, searchShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                PiliIcons.Search,
                                contentDescription = "搜索",
                                tint = ink,
                                modifier = Modifier.size(if (bottomCollapsed) 18.dp else 22.dp),
                            )
                        }
                        Spacer(Modifier.width(gapEnd))
                    }
                }
            }
        }
    }
}



/**
 * ProgressiveTopBand（bdFun ProgressiveTopBarMaterial）：
 * 顶部满宽渐进材质，滚动 4dp 内完全透明，4→28dp 渐显；
 * 材质高 = 占用高 / 0.75，下方 25% 用竖向渐变遮罩让模糊平滑收尾。
 */
@Composable
private fun BoxScope.ProgressiveTopBand(
    hazeState: HazeState,
    scrollTop: State<Int>,
    energy: State<Float>,
    statusBarHeightDp: Int,
    tint: Color,
) {
    // 速度色散棱镜：滚动能量驱动玻璃色散与高光（量化到 1/8，避免每帧重建 Style）
    val e = (energy.value * 8f).toInt() / 8f
    val bandStyle = remember(tint, e) {
        GlassStyle.regular.then {
            shape(ContinuousRoundedCornerShape(0.dp))
            backgroundColor(tint)
            chromaticAberrationMode(ChromaticAberrationMode.Full)
            chromaticAberrationStrength(0.12f + 0.85f * e)
            specularIntensity(0.48f + 0.35f * e)
        }
    }
    val bandHeight = (statusBarHeightDp + 64).dp * (4f / 3f)
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(bandHeight)
            .graphicsLayer {
                alpha = ((scrollTop.value - 4f) / 24f).coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White,
                        0.75f to Color.White,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeGlass(
                    input = HazeInput.Sources(state = hazeState),
                    style = bandStyle,
                    performanceMode = HazePerformanceMode.Performance,
                ),
        )
    }
}

/**
 * 速度色散棱镜：快速滚动时在顶栏底缘划出 RGB 分光细线与随滚动移动的高光扫光；
 * 滚动能量归零后整段不绘制（静止零开销）。
 */
@Composable
private fun BoxScope.PrismDispersionEdge(
    energy: State<Float>,
    scrollTop: State<Int>,
    topOffsetDp: Int,
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = topOffsetDp.dp)
            .fillMaxWidth()
            .height(10.dp)
            .drawWithContent {
                val e = energy.value
                if (e <= 0.02f) return@drawWithContent
                val cy = size.height / 2f
                val split = 1.7.dp.toPx() * e
                val stroke = 1.7.dp.toPx()
                fun prismBrush(c: Color, peak: Float) = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.10f to c.copy(alpha = peak * e),
                        0.50f to c.copy(alpha = peak * e * 1.25f),
                        0.90f to c.copy(alpha = peak * e),
                        1f to Color.Transparent,
                    ),
                )
                // 红 / 绿 / 蓝分光细线，间距随速度拉开；软辉光打底
                drawLine(prismBrush(Color(0xFFFF5C9A), 0.30f), Offset(0f, cy - split), Offset(size.width, cy - split), stroke * 2.4f)
                drawLine(prismBrush(Color(0xFF54C8FF), 0.30f), Offset(0f, cy + split), Offset(size.width, cy + split), stroke * 2.4f)
                drawLine(prismBrush(Color(0xFFFF5C9A), 0.72f), Offset(0f, cy - split), Offset(size.width, cy - split), stroke)
                drawLine(prismBrush(Color(0xFF54E0B0), 0.42f), Offset(0f, cy), Offset(size.width, cy), stroke * 0.7f)
                drawLine(prismBrush(Color(0xFF54C8FF), 0.72f), Offset(0f, cy + split), Offset(size.width, cy + split), stroke)
                // 中心白色高光芯
                drawLine(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.62f * e), Color.Transparent),
                    ),
                    Offset(0f, cy), Offset(size.width, cy),
                    stroke * 0.45f,
                )
                // 随滚动位置扫过的高光
                val phase = ((scrollTop.value % 1800) / 1800f)
                val sweepW = size.width * 0.45f
                val centerX = phase * (size.width + sweepW * 2f) - sweepW
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFFB3D1).copy(alpha = 0.42f * e),
                            Color.White.copy(alpha = 0.68f * e),
                            Color(0xFFB5ECFF).copy(alpha = 0.42f * e),
                            Color.Transparent,
                        ),
                        startX = centerX - sweepW,
                        endX = centerX + sweepW,
                    ),
                    topLeft = Offset(0f, cy - 2.2.dp.toPx()),
                    size = Size(size.width, 4.4.dp.toPx()),
                )
            },
    )
}

/** 搜索页顶栏：返回 + 真实玻璃搜索框 + 取消，输入与提交经 JsBridge 同步 Web 搜索逻辑。 */
@Composable
private fun BoxScope.SearchTopBar(
    hazeState: HazeState,
    statusBarHeightDp: Int,
    dark: Boolean,
    ink: Color,
    inkDim: Color,
    edge: Color,
    query: String,
    focused: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onAction: (String) -> Unit,
) {
    val fieldShape = remember { ContinuousRoundedCornerShape(21.dp) }
    val fieldStyle = remember(dark) {
        GlassStyle.regular.then {
            shape(fieldShape)
            backgroundColor(if (dark) Color(0x45161822) else Color(0x8CFFFFFF))
            interactionLightRadiusFraction(0.8f)
            pressed {
                refractionMultiplier(2f)
                lightingIntensity(0.7f)
                whitePointDelta(0.06f)
            }
        }
    }
    val fieldInteraction = remember { MutableInteractionSource() }
    // TextFieldState 为唯一文本源：外部（热词/历史/取消）变化单向回灌，用户输入变化再回传 Web
    val fieldState = rememberTextFieldState(query)
    val latestQuery by rememberUpdatedState(query)
    LaunchedEffect(query) {
        if (fieldState.text.toString() != query) fieldState.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect { text ->
            if (text != latestQuery) onQueryChange(text)
        }
    }
    val fieldDecorator = remember(fieldState, inkDim) {
        object : TextFieldDecorator {
            @Composable
            override fun Decoration(innerTextField: @Composable () -> Unit) {
                if (fieldState.text.isEmpty()) Text("机械臂", fontSize = 15.sp, color = inkDim)
                innerTextField()
            }
        }
    }
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = statusBarHeightDp.dp)
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(
            icon = PiliIcons.Back,
            description = "返回",
            ink = ink,
            edge = edge,
            hazeState = hazeState,
            dark = dark,
            onClick = { onAction("document.querySelector('#s-search [data-back]')?.click()") },
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(fieldShape)
                .hazeGlass(
                    input = HazeInput.Sources(state = hazeState),
                    style = fieldStyle,
                    performanceMode = HazePerformanceMode.Performance,
                    interactionSource = fieldInteraction,
                )
                .border(1.dp, if (focused) Pink.copy(alpha = 0.65f) else edge, fieldShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(PiliIcons.Search, contentDescription = null, tint = inkDim, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                BasicTextField(
                    state = fieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(fontSize = 15.sp, color = ink),
                    cursorBrush = SolidColor(Pink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = KeyboardActionHandler { performDefaultAction ->
                        onSubmit(fieldState.text.toString())
                        performDefaultAction()
                    },
                    decorator = fieldDecorator,
                )
            }
            if (fieldState.text.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .pressFeedback(scaleDown = 0.9f) { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PiliIcons.Close, contentDescription = "清空", tint = inkDim, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .height(42.dp)
                .pressFeedback(scaleDown = 0.92f, glow = true, glowTint = ink) {
                    onAction("document.querySelector('#searchCancel')?.click()")
                }
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("取消", fontSize = 15.sp, color = ink, fontWeight = FontWeight.Medium)
        }
    }
}

/** 设置页 ProgressiveTopBar：大标题随内容滚动淡出模糊，顶栏玻璃与小标题随折叠进度淡入。 */
@Composable
private fun BoxScope.SettingsTopBar(
    hazeState: HazeState,
    statusBarHeightDp: Int,
    scrollTop: State<Int>,
    dark: Boolean,
    ink: Color,
    inkDim: Color,
    chipBg: Color,
    edge: Color,
    textShadow: Shadow,
    topStyle: GlassStyle,
    onAction: (String) -> Unit,
) {
    val pageScrollTop = scrollTop.value
    val progress = (pageScrollTop / 72f).coerceIn(0f, 1f)
    val barAlpha = (progress * 1.35f).coerceIn(0f, 1f)
    val smallAlpha = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
    val smallRise = (1f - smallAlpha) * 7f
    val largeAlpha = (1f - progress / 0.72f).coerceIn(0f, 1f)
    val blurDp = ((progress / 0.72f).coerceIn(0f, 1f)) * 10f

    // 顶栏玻璃底：折叠后才出现，顶部不留空胶囊
    if (barAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = statusBarHeightDp.dp, start = 8.dp, end = 8.dp)
                .fillMaxWidth()
                .height(56.dp)
                .graphicsLayer { alpha = barAlpha }
                .hazeGlass(
                    input = HazeInput.Sources(state = hazeState),
                    style = topStyle,
                    performanceMode = HazePerformanceMode.Performance,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(54.dp))
                Text(
                    "设置",
                    color = ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(shadow = textShadow),
                    modifier = Modifier.graphicsLayer {
                        alpha = smallAlpha
                        translationY = (-3.dp + smallRise.dp).toPx()
                    },
                )
            }
        }
    }

    // 大标题：内容水平留白 16dp + 标题 10dp；顶部距内容 52dp；随 scrollTop 上移
    if (largeAlpha > 0.01f) {
        val titleModifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = 26.dp)
            .graphicsLayer {
                translationY = (statusBarHeightDp + 8 + 52 - pageScrollTop).dp.toPx()
                alpha = largeAlpha
            }
        Text(
            "设置",
            color = ink,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(shadow = textShadow),
            modifier = if (blurDp > 0.2f) {
                titleModifier.blur(blurDp.dp, BlurredEdgeTreatment.Unbounded)
            } else {
                titleModifier
            },
        )
    }

    // 返回键：独立玻璃圆钮，始终可见（bdFun 顶栏 overlay 内边距 12dp / 8dp）
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(top = (statusBarHeightDp + 8).dp, start = 12.dp),
    ) {
        GlassCircleButton(
            icon = PiliIcons.Back,
            description = "返回",
            ink = ink,
            edge = edge,
            hazeState = hazeState,
            dark = dark,
            onClick = { onAction("document.querySelector('#settingsBack')?.click()") },
        )
    }
}

@Composable
private fun GlassSegmented(
    labels: List<String>,
    selectedIndex: Int,
    inkDim: Color,
    chipBg: Color,
    edge: Color,
    textShadow: Shadow,
    lensSpring: AnimationSpec<Dp>,
    hazeState: HazeState,
    dark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.size <= 3) {
        SimpleSegmented(labels, selectedIndex, inkDim, chipBg, edge, textShadow, lensSpring, onSelect, modifier)
        return
    }
    // AdaptiveScrollableTabs（bdFun 规范）：固定显示 3 个主槽位（合计占可见宽度 94%），
    // 两端 3% 为露字区；拖动预览选择、松手按最近项吸附并派发 onSelect，快划最多额外推进一项。
    val n = labels.size
    val maxOffset = (n - 3).coerceAtLeast(0)
    val snapSpring = remember { spring<Float>(dampingRatio = 0.7f, stiffness = 340f) }
    val offset = remember {
        Animatable((selectedIndex.coerceIn(0, n - 1) - 1).coerceIn(0, maxOffset).toFloat())
    }
    val dragging = remember { mutableStateOf(false) }
    val pressing = remember { mutableStateOf(false) }
    val stretch = remember { mutableFloatStateOf(0f) }
    // 按压缩镜：胶囊是真实 Haze 玻璃节点，按压时折射率骤增形成光学凹坑
    val segInteraction = remember { MutableInteractionSource() }
    val capsuleShape = remember { ContinuousRoundedCornerShape(19.dp) }
    val capsuleStyle = remember(dark) {
        GlassStyle.regular.then {
            shape(capsuleShape)
            backgroundColor(if (dark) Color(0x3D161822) else Color(0x66FFFFFF))
            interactionLightRadiusFraction(0.75f)
            pressed {
                refractionMultiplier(2f)
                lightingIntensity(0.7f)
                whitePointDelta(0.055f)
            }
        }
    }
    val scope = rememberCoroutineScope()
    // pointerInput 以 n 为 key，不会随组合重建；必须用 rememberUpdatedState 读最新值
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex, n) {
        if (dragging.value) return@LaunchedEffect
        val target = (selectedIndex.coerceIn(0, n - 1) - 1).coerceIn(0, maxOffset).toFloat()
        if (offset.targetValue != target) offset.animateTo(target, snapSpring)
    }

    val curOffset = offset.value
    val previewIndex = if (dragging.value) {
        (round(curOffset).toInt() + 1).coerceIn(0, n - 1)
    } else {
        selectedIndex.coerceIn(0, n - 1)
    }
    val indAnim by animateFloatAsState(
        targetValue = previewIndex.toFloat(),
        animationSpec = snapSpring,
        label = "segInd",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressing.value) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "segPress",
    )
    // 按压缩镜：胶囊整体轻微下压 + 触摸点凹坑（高光/暗环跟随手指）
    val capsuleScale by animateFloatAsState(
        targetValue = if (pressing.value) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "capsuleScale",
    )
    val dimplePos = remember { mutableStateOf(Offset.Unspecified) }
    val dimplePress = remember { mutableStateOf(false) }
    val dimpleAlpha by animateFloatAsState(
        targetValue = if (dimplePress.value) 1f else 0f,
        animationSpec = if (dimplePress.value) tween(110) else tween(260),
        label = "segDimple",
    )
    val segLightSurface = inkDim.luminance() <= 0.5f

    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = capsuleScale
                scaleY = capsuleScale
            }
            .clip(capsuleShape)
            .hazeGlass(
                input = HazeInput.Sources(state = hazeState),
                style = capsuleStyle,
                performanceMode = HazePerformanceMode.Performance,
                interactionSource = segInteraction,
            )
            .border(1.dp, edge, capsuleShape)
            .pointerInput(n) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val widthPx = size.width.toFloat()
                    val insetPx = widthPx * 0.03f
                    val slotPx = widthPx * 0.94f / 3f
                    val maxOff = (n - 3).coerceAtLeast(0).toFloat()
                    pressing.value = true
                    dimplePress.value = true
                    dimplePos.value = down.position
                    val press = PressInteraction.Press(down.position)
                    scope.launch { segInteraction.emit(press) }
                    var draggingNow = false
                    var lastX = down.position.x
                    var lastT = down.uptimeMillis
                    var velPx = 0f
                    var canceled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) { canceled = true; break }
                        if (!change.pressed) break
                        dimplePos.value = change.position
                        val now = change.uptimeMillis
                        val dx = change.position.x - lastX
                        val dt = (now - lastT).coerceAtLeast(1L)
                        lastX = change.position.x
                        lastT = now
                        if (!draggingNow) {
                            if (abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                draggingNow = true
                                dragging.value = true
                            } else continue
                        }
                        val instV = dx / dt * 1000f
                        velPx = velPx * 0.35f + instV * 0.65f
                        // 选中框随拖动速度横向拉伸（上限 8 槽/秒）
                        val vSlots = (-instV / slotPx)
                        stretch.floatValue = (abs(vSlots) / 8f * 0.12f).coerceIn(0f, 0.12f)
                        val next = (offset.value - dx / slotPx).coerceIn(0f, maxOff)
                        scope.launch { offset.snapTo(next) }
                        change.consume()
                    }
                    pressing.value = false
                    dimplePress.value = false
                    scope.launch { segInteraction.emit(PressInteraction.Release(press)) }
                    if (draggingNow) {
                        dragging.value = false
                        stretch.floatValue = 0f
                        val vSlots = (-velPx / slotPx).coerceIn(-8f, 8f)
                        val cur = offset.value
                        var target = round(cur)
                        if (vSlots > 3f) target = floor(cur) + 1f
                        else if (vSlots < -3f) target = ceil(cur) - 1f
                        target = target.coerceIn(0f, maxOff)
                        scope.launch { offset.animateTo(target, snapSpring) }
                        val current = currentSelected.coerceIn(0, n - 1)
                        var newSel = (target.toInt() + 1).coerceIn(0, n - 1)
                        // 已到两端边界后再快划：允许再前进/后退一项到达边缘项（如 转发 / 推荐）
                        if (target == maxOff && vSlots > 3f && newSel <= current && current < n - 1) {
                            newSel = (current + 1).coerceAtMost(n - 1)
                        } else if (target == 0f && vSlots < -3f && newSel >= current && current > 0) {
                            newSel = (current - 1).coerceAtLeast(0)
                        }
                        if (newSel != current) currentOnSelect(newSel)
                    } else if (!canceled) {
                        val idx = floor((down.position.x - insetPx + offset.value * slotPx) / slotPx)
                            .toInt().coerceIn(0, n - 1)
                        if (idx != currentSelected) currentOnSelect(idx)
                    }
                }
            },
    ) {
        val w = maxWidth
        val inset = w * 0.03f
        val slotW = w * 0.94f / 3f
        val indSlot = indAnim - curOffset
        // 粉色镜片：附着在选中项上随内容滑动；按压缩放 + 拖动速度拉伸
        Box(
            modifier = Modifier
                .offset(x = inset + slotW * indSlot + 3.dp, y = 3.dp)
                .width(slotW - 6.dp)
                .height(32.dp)
                .graphicsLayer {
                    scaleX = pressScale * (1f + stretch.floatValue)
                    scaleY = pressScale * (1f - stretch.floatValue * 0.35f)
                }
                .clip(RoundedCornerShape(16.dp))
                .background(Pink),
        )
        // 按压凹坑（画在指示器之上、文字之下，文字保持清晰）
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val p = dimpleAlpha
                    if (p > 0.01f) {
                        val c = if (dimplePos.value.isSpecified) {
                            dimplePos.value
                        } else {
                            Offset(size.width / 2f, size.height / 2f)
                        }
                        drawPressDimple(
                            center = c,
                            radius = size.height * 1.25f,
                            progress = p,
                            lightSurface = segLightSurface,
                        )
                    }
                },
        )
        // 主选项文字：随 offset 滚动，选中项为白字
        labels.forEachIndexed { index, label ->
            val selected = index == previewIndex
            Box(
                modifier = Modifier
                    .offset(x = inset + slotW * (index - curOffset))
                    .width(slotW)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) Color.White else inkDim,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    style = TextStyle(shadow = textShadow),
                )
            }
        }
        // 两端露字：主窗口外的相邻项缩至 82%、内收并模糊淡入；仅在有更多内容的一侧显示
        val mainStart = round(curOffset).toInt().coerceIn(0, maxOffset)
        val frac = curOffset - round(curOffset)
        val hintAlpha = (1f - abs(frac) * 2f).coerceIn(0f, 1f)
        if (hintAlpha > 0.02f) {
            val leftHint = mainStart - 1
            val rightHint = mainStart + 3
            if (leftHint >= 0) {
                HintText(
                    text = labels[leftHint],
                    alpha = hintAlpha,
                    color = inkDim,
                    shadow = textShadow,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 4.dp),
                )
            }
            if (rightHint <= n - 1) {
                HintText(
                    text = labels[rightHint],
                    alpha = hintAlpha,
                    color = inkDim,
                    shadow = textShadow,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun HintText(
    text: String,
    alpha: Float,
    color: Color,
    shadow: Shadow,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        color = color.copy(alpha = 0.55f),
        fontSize = 12.sp,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(shadow = shadow),
        modifier = modifier
            .graphicsLayer {
                scaleX = 0.82f
                scaleY = 0.82f
                this.alpha = alpha
            }
            .blur(1.5.dp),
    )
}

@Composable
private fun SimpleSegmented(
    labels: List<String>,
    selectedIndex: Int,
    inkDim: Color,
    chipBg: Color,
    edge: Color,
    textShadow: Shadow,
    lensSpring: AnimationSpec<Dp>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(chipBg)
            .border(1.dp, edge, RoundedCornerShape(19.dp)),
    ) {
        val tabW = maxWidth / labels.size
        val idx = selectedIndex.coerceIn(0, labels.lastIndex)
        val lensX by animateDpAsState(
            targetValue = tabW * idx,
            animationSpec = lensSpring,
            label = "segLens",
        )
        Box(
            modifier = Modifier
                .offset(x = lensX + 3.dp, y = 3.dp)
                .width(tabW - 6.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Pink),
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                val selected = index == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (selected) Color.White else inkDim,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        style = TextStyle(shadow = textShadow),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassCircleButton(
    icon: ImageVector,
    description: String,
    ink: Color,
    edge: Color,
    hazeState: HazeState,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { ContinuousRoundedCornerShape(21.dp) }
    // 真实 Haze 玻璃节点：按压时折射率骤增形成"光学凹坑"（按压缩镜）
    val glassStyle = remember(dark) {
        GlassStyle.regular.then {
            shape(shape)
            backgroundColor(if (dark) Color(0x45161822) else Color(0x66FFFFFF))
            interactionLightRadiusFraction(0.9f)
            pressed {
                refractionMultiplier(2f)
                lightingIntensity(0.7f)
                whitePointDelta(0.06f)
            }
        }
    }
    Box(
        modifier = modifier
            .size(42.dp)
            .pressFeedback(scaleDown = 0.93f, glow = true, glowTint = ink, interaction = interaction) { onClick() }
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(state = hazeState),
                style = glassStyle,
                performanceMode = HazePerformanceMode.Performance,
                interactionSource = interaction,
            )
            .border(1.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = ink, modifier = Modifier.size(22.dp))
    }
}

/**
 * 按压缩镜的"凹坑"视觉：中心镜面高光 + 外圈柔和暗环（压下去的光学凹陷感）。
 * 与 Haze 按压折射增强叠加使用；浅色玻璃上暗环可视，深色玻璃上高光可视。
 */
private fun DrawScope.drawPressDimple(
    center: Offset,
    radius: Float,
    progress: Float,
    lightSurface: Boolean,
) {
    if (progress <= 0.01f) return
    // 外圈暗环：模拟按压凹陷边缘的阴影
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.50f to Color.Transparent,
                0.72f to Color(0xFF0C1016).copy(alpha = (if (lightSurface) 0.15f else 0.10f) * progress),
                0.88f to Color(0xFF0C1016).copy(alpha = 0.045f * progress),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    // 内芯镜面高光
    val coreR = radius * 0.58f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (if (lightSurface) 0.36f else 0.42f) * progress),
                0.42f to Color.White.copy(alpha = 0.12f * progress),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = coreR,
        ),
        radius = coreR,
        center = center,
    )
}

/**
 * bdFun 风格的按压反馈：按下轻微形变（0.92）、松手回弹，无 ripple；
 * glow = true 时在触摸点叠加随手指移动的径向光斑（按下扩散、松开淡出）。
 */
@Composable
private fun Modifier.pressFeedback(
    scaleDown: Float = 0.94f,
    glow: Boolean = false,
    glowTint: Color = Color.White,
    interaction: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier {
    val source = interaction ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "pressScale",
    )
    if (!glow) {
        return this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    }
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) tween(110) else tween(280),
        label = "pressGlow",
    )
    val glowPos = remember { mutableStateOf(Offset.Unspecified) }
    return this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                glowPos.value = down.position
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    glowPos.value = ch.position
                    if (!ch.pressed) break
                }
            }
        }
        .drawWithContent {
            drawContent()
            val p = glowAlpha
            if (p > 0.01f) {
                val c = if (glowPos.value.isSpecified) glowPos.value else Offset(size.width / 2f, size.height / 2f)
                // 光斑限制在圆形控件内，避免暗环溢出到背景上
                val circle = Path().apply {
                    addOval(Rect(0f, 0f, size.width, size.height))
                }
                clipPath(circle) {
                    drawPressDimple(
                        center = c,
                        radius = size.minDimension * (0.52f + 0.26f * p),
                        progress = p,
                        lightSurface = glowTint.luminance() <= 0.5f,
                    )
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}
