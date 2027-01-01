package com.pilil.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val TabRids = listOf<String?>(null, "0", "181", "36")
private const val MAX_PAGES = 10

/** 首页负载状态；分区切换时整体重置，与 Web 版 home.js 行为一致。 */
data class FeedState(
    val tab: Int = 0,
    val items: List<HomeItem> = emptyList(),
    val idx: Int = 0,
    val pages: Int = 0,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val moreError: String? = null,
    val at: Long = 0L,
)

@Composable
fun HomeScreen(
    repo: HomeRepository,
    hazeState: HazeState,
    dark: Boolean,
    tab: Int,
    state: FeedState,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    onLoad: (tab: Int, refresh: Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onScroll: (topPx: Int, dyPx: Int) -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val bg = if (dark) Color(0xFF101218) else Color(0xFFF6F7F9)
    val cardBg = if (dark) Color(0xFF1B1E28) else Color(0xFFFFFFFF)
    val ink = if (dark) Color(0xFFF2F3F7) else Color(0xFF1B1F26)
    val inkDim = if (dark) Color(0xFF9AA2B1) else Color(0xFF7A828F)
    val fill = if (dark) Color(0xFF252A36) else Color(0xFFDCE1E7)
    val listState = rememberLazyListState()
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // 滚动位置与增量上报，驱动顶栏色散、渐进材质和底栏收起
    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset }
            .collect { now ->
                val dy = now - last
                last = now
                onScroll(now, dy)
            }
    }

    // 触底预加载：lastIndex 是「行数」而非卡片数，距底部 3 行提前拉下一页（约 800px）
    val rows = (state.items.size + 1) / 2
    val readyForMore = state.hasMore && !state.loading && !state.loadingMore && state.error == null
    LaunchedEffect(rows, readyForMore, tab) {
        if (!readyForMore) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { lastIndex ->
                if (lastIndex >= rows - 3) onLoadMore()
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(tab) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset > 0) return@awaitEachGesture
                    var pulled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val dy = change.position.y - down.position.y
                        if (dy <= 0f) break
                        if (dy > 12f) {
                            pulled = true
                            change.consume()
                            scope.launch { pull.snapTo((dy * 0.5f).coerceAtMost(64f)) }
                        }
                        if (!change.pressed) break
                    }
                    if (pulled) {
                        val shouldRefresh = pull.value >= 42f
                        scope.launch {
                            if (shouldRefresh) onLoad(tab, true)
                            pull.animateTo(0f, tween(220))
                        }
                    }
                }
            },
    ) {
        if (pull.value > 0.5f) {
            Text(
                if (pull.value >= 42f) "松开刷新" else "下拉刷新",
                color = inkDim,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (statusBarHeightDp + 64 + pull.value * 0.4f).dp),
            )
        }

        // 路线 B 核心：LazyColumn 自身作为 hazeSource 提供 WebView 之外的 Compose 采样源
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
            contentPadding = PaddingValues(
                top = (statusBarHeightDp + 64).dp,
                bottom = (navBarHeightDp + 76).dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.loading && state.items.isEmpty()) {
                items(4) { SkeletonRow(fill = fill) }
            } else if (state.error != null && state.items.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error ?: "加载失败", color = inkDim, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "点击重试",
                            color = Pink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { onLoad(tab, false) },
                        )
                    }
                }
            } else {
                items(state.items.chunked(2), key = { row -> row.first().bvid }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item ->
                            Box(Modifier.weight(1f)) {
                                VideoCard(item, repo, dark, cardBg, ink, inkDim, fill, onOpenVideo)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    Footer(
                        state = state,
                        dark = dark,
                        inkDim = inkDim,
                        onRetry = { onLoadMore() },
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoCard(
    item: HomeItem,
    repo: HomeRepository,
    dark: Boolean,
    cardBg: Color,
    ink: Color,
    inkDim: Color,
    fill: Color,
    onOpenVideo: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .clickable { onOpenVideo(item.bvid) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(10.dp))
                .background(fill),
        ) {
            val bitmap by produceState<ImageBitmap?>(initialValue = null, item.cover) {
                if (item.cover.isNotEmpty()) {
                    CoverLoader.load(item.cover, repo) { value = it }
                }
            }
            val painter = remember(bitmap) { bitmap?.let { BitmapPainter(it) } }
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (item.views.isNotEmpty()) {
                Text(
                    item.views,
                    color = Color.White,
                    fontSize = 10.sp,
                    style = TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.5f), androidx.compose.ui.geometry.Offset(0f, 1f), 2f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 7.dp, bottom = 6.dp),
                )
            }
            if (item.dur.isNotEmpty()) {
                Text(
                    item.dur,
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 7.dp, bottom = 6.dp),
                )
            }
        }
        Text(
            item.title,
            color = ink,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 8.dp),
        )
        Row(
            modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 5.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp, 12.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (dark) Color(0xFF3A3F4D) else Color(0xFFE8EBF0)),
                contentAlignment = Alignment.Center,
            ) {
                Text("UP", color = inkDim, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.size(4.dp))
            Text(
                item.up,
                color = inkDim,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SkeletonRow(fill: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(2) {
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fill),
                )
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(fill))
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth(0.55f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(fill))
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun Footer(
    state: FeedState,
    dark: Boolean,
    inkDim: Color,
    onRetry: () -> Unit,
) {
    val msg = when {
        state.loadingMore -> "正在加载更多…"
        state.moreError != null -> state.moreError ?: "加载更多失败"
        !state.hasMore -> if (TabRids[state.tab] != null) "已展示全部榜单 · 去推荐流看更多" else "已经到底了 · 下拉刷新换一批"
        else -> "加载更多"
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(msg, color = inkDim, fontSize = 12.sp)
        if (state.hasMore && !state.loadingMore) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.moreError != null) "重试" else "点击加载更多",
                color = if (dark) Color(0xFF8AC7FF) else Color(0xFF2B7FD4),
                fontSize = 12.sp,
                modifier = Modifier.clickable { onRetry() },
            )
        }
    }
}

/** 本地服务未启动时的兜底页，仍作为 hazeSource 保持玻璃顶栏折射一致。 */
@Composable
fun PlaceholderScreen(label: String, dark: Boolean, statusBarHeightDp: Int, hazeState: HazeState) {
    val p = palette(dark)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto)
            .padding(top = (statusBarHeightDp + 64).dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            "$label · 本地服务未启动，请重启应用",
            color = p.inkDim,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 64.dp),
        )
    }
}
