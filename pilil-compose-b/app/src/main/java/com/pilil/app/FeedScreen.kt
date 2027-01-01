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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private const val MAX_FEED_PAGES = 10
val FeedPills = listOf("all" to "全部", "video" to "视频", "image" to "图文", "forward" to "转发")

/** 动态页状态，offset 游标与分页逻辑与 Web 版 feed.js 一致。 */
data class DynamicState(
    val login: Boolean? = null,
    val items: List<FeedPost> = emptyList(),
    val offset: String = "",
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val moreError: String? = null,
    val pages: Int = 0,
    val at: Long = 0L,
)

@Composable
fun FeedScreen(
    repo: HomeRepository,
    hazeState: HazeState,
    dark: Boolean,
    tab: String,
    state: DynamicState,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    onLoad: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onScroll: (Int, Int) -> Unit,
    onLogin: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val p = palette(dark)
    val listState = rememberLazyListState()
    val pull = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(tab) {
        listState.scrollToItem(0)
    }
    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset }
            .collect { now ->
                val dy = now - last
                last = now
                onScroll(now, dy)
            }
    }
    val readyForMore = state.login == true && state.error == null && state.hasMore &&
        state.offset.isNotEmpty() && state.pages < MAX_FEED_PAGES && !state.loading &&
        !state.loadingMore
    LaunchedEffect(readyForMore, state.offset) {
        if (!readyForMore) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { lastIndex ->
                if (lastIndex >= (state.items.size - 2).coerceAtLeast(0)) onLoadMore()
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .pointerInput(tab) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset > 0) return@awaitEachGesture
                    var pulled = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id } ?: break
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
                            if (shouldRefresh) onLoad(true)
                            pull.animateTo(0f, tween(220))
                        }
                    }
                }
            },
    ) {
        if (pull.value > 0.5f) {
            Text(
                if (pull.value >= 42f) "松开刷新" else "下拉刷新",
                color = p.inkDim,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (statusBarHeightDp + 64 + pull.value * 0.4f).dp),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(p.bg)
                .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
            contentPadding = PaddingValues(
                top = (statusBarHeightDp + 64).dp,
                bottom = (navBarHeightDp + 76).dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.login == false) {
                item {
                    GuestCard(p = p, onLogin = onLogin)
                }
            } else if (state.loading && state.items.isEmpty()) {
                items(3) { PostSkeleton(p.fill) }
            } else if (state.error != null && state.items.isEmpty()) {
                item {
                    ErrorCard(p = p, message = state.error ?: "动态加载失败", onRetry = { onLoad(true) })
                }
            } else {
                val visible = state.items.filter { tab == "all" || it.kind == tab }
                if (visible.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("这个分区还没有动态", color = p.inkDim, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(visible, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            repo = repo,
                            p = p,
                            liked = post.id in AppStore.likedPosts,
                            onLike = { AppStore.toggleLike(post.id) },
                            onOpenVideo = onOpenVideo,
                        )
                    }
                }
                item { DynamicFooter(state = state, p = p, onLoadMore = onLoadMore) }
            }
        }
    }
}

@Composable
private fun GuestCard(p: PiliPalette, onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(p.cardBg)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFB7299), Color(0xFFF29BB4)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(PiliIcons.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("登录后查看关注动态", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "关注的 UP 主更新视频、图文和转发时，都会出现在这里。",
            color = p.inkDim,
            fontSize = 12.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Pink)
                .clickable(onClick = onLogin)
                .padding(horizontal = 28.dp, vertical = 10.dp),
        ) {
            Text("扫码登录", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(12.dp))
        Text("游客也可以先逛首页和搜索", color = p.inkDim, fontSize = 11.sp)
    }
}

@Composable
private fun ErrorCard(p: PiliPalette, message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("动态加载失败", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(message, color = p.inkDim, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Text(
            "重试",
            color = Pink,
            fontSize = 14.sp,
            modifier = Modifier.clickable(onClick = onRetry).padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PostCard(
    post: FeedPost,
    repo: HomeRepository,
    p: PiliPalette,
    liked: Boolean,
    onLike: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardBg)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.face, post.ch, repo, p)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.name, color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = buildString {
                    append(post.time)
                    if (post.action.isNotEmpty()) append(" · ").append(post.action)
                }
                Text(sub, color = p.inkDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("···", color = p.inkDim, fontSize = 16.sp)
        }
        if (post.text.isNotEmpty() && post.text != post.name) {
            Spacer(Modifier.height(9.dp))
            Text(post.text, color = p.ink, fontSize = 13.sp, lineHeight = 19.sp)
        }
        val video = post.video
        if (video != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.fill)
                    .clickable { onOpenVideo(video.id) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp, 66.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(p.line),
                ) {
                    RemoteImage(video.cover, repo, Modifier.fillMaxSize())
                    if (video.dur.isNotEmpty()) {
                        Text(
                            video.dur,
                            color = Color.White,
                            fontSize = 9.sp,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        )
                    }
                    Icon(
                        PiliIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp).align(Alignment.Center),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(video.title, color = p.ink, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text(video.meta, color = p.inkDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (post.photos.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                post.photos.take(3).forEach { src ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.fill),
                    ) {
                        RemoteImage(src, repo, Modifier.fillMaxSize())
                    }
                }
            }
        }
        val quote = post.quote
        if (quote != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.fill)
                    .padding(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(quote.face, quote.name.take(1).ifEmpty { "?" }, repo, p, size = 26.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(quote.name, color = p.inkDim, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Text(quote.text, color = p.ink, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            ActionChip(PiliIcons.Share, fmtCount(post.shares), p.inkDim) {}
            ActionChip(PiliIcons.Comment, fmtCount(post.comments), p.inkDim) {}
            ActionChip(
                PiliIcons.Heart,
                fmtCount(post.likes + if (liked) 1L else 0L),
                if (liked) Pink else p.inkDim,
                onLike,
            )
        }
    }
}

@Composable
private fun Avatar(
    face: String,
    ch: String,
    repo: HomeRepository,
    p: PiliPalette,
    size: androidx.compose.ui.unit.Dp = 36.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF8E9AA6), Color(0xFF5E6A76)))),
        contentAlignment = Alignment.Center,
    ) {
        if (face.isNotEmpty()) {
            RemoteImage(face, repo, Modifier.fillMaxSize())
        } else {
            Text(ch.take(1), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = tint, fontSize = 11.sp)
    }
}

@Composable
private fun PostSkeleton(fill: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fill.copy(alpha = 0.35f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(fill))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(110.dp, 12.dp).clip(RoundedCornerShape(6.dp)).background(fill))
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(6.dp)).background(fill))
        Spacer(Modifier.height(7.dp))
        Box(Modifier.fillMaxWidth(0.65f).height(11.dp).clip(RoundedCornerShape(6.dp)).background(fill))
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp)).background(fill))
    }
}

@Composable
private fun DynamicFooter(state: DynamicState, p: PiliPalette, onLoadMore: () -> Unit) {
    val msg = when {
        state.loadingMore -> "正在加载更多动态…"
        state.moreError != null -> state.moreError ?: "加载更多失败"
        !state.hasMore || state.pages >= MAX_FEED_PAGES -> "没有更多动态了 · 下拉刷新看看"
        else -> ""
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (msg.isNotEmpty()) Text(msg, color = p.inkDim, fontSize = 12.sp)
        if (state.hasMore && state.pages < MAX_FEED_PAGES && !state.loadingMore) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.moreError != null) "重试" else "加载更多动态",
                color = p.link,
                fontSize = 12.sp,
                modifier = Modifier.clickable(onClick = onLoadMore),
            )
        }
    }
}
