package com.pilil.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PlayerUiState(
    val info: VideoInfo? = null,
    val stream: StreamInfo? = null,
    val related: List<RelatedItem> = emptyList(),
    val danmaku: List<DanmakuItem> = emptyList(),
    val stageState: String? = "load",
    val error: String? = null,
)

/** 路线 B 播放页：Media3 ExoPlayer 真流 + 纯 Compose 弹幕/控制/评论，零 WebView。 */
@Composable
fun PlayerScreen(
    repo: HomeRepository,
    bvid: String,
    dark: Boolean,
    hazeState: HazeState,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onRequireLogin: () -> Unit,
    onToast: (String) -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val p = palette(dark)
    var info by remember(bvid) { mutableStateOf<VideoInfo?>(null) }
    var related by remember(bvid) { mutableStateOf(emptyList<RelatedItem>()) }
    var danmaku by remember(bvid) { mutableStateOf(emptyList<DanmakuItem>()) }
    var stageState by remember(bvid) { mutableStateOf<String?>("load") }
    val scope = rememberCoroutineScope()
    var infoError by remember(bvid) { mutableStateOf<String?>(null) }
    var tab by remember(bvid) { mutableIntStateOf(0) }
    var full by remember(bvid) { mutableStateOf(false) }
    var sheet by remember(bvid) { mutableStateOf<String?>(null) }

    val exo = remember(bvid) { ExoPlayer.Builder(context.applicationContext).build() }
    val relatedNow = rememberUpdatedState(related)
    val openVideoNow = rememberUpdatedState(onOpenVideo)
    val toastNow = rememberUpdatedState(onToast)
    val controller = remember(bvid, exo) {
        PlayerController(
            repo = repo,
            player = exo,
            onStageState = { stageState = it },
            onToast = { toastNow.value(it) },
            onEnded = {
                if (AppStore.autoplay) {
                    relatedNow.value.firstOrNull()?.let { next ->
                        toastNow.value("自动连播下一篇")
                        openVideoNow.value(next.bvid)
                    }
                }
            },
        )
    }

    DisposableEffect(bvid) {
        onDispose {
            controller.dispose()
            onFullscreenChange(false)
        }
    }

    fun copyLink() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("PiliL 链接", "https://www.bilibili.com/video/$bvid"))
        onToast("链接已复制")
    }

    LaunchedEffect(bvid) {
        info = null
        related = emptyList()
        danmaku = emptyList()
        stageState = "load"
        infoError = null
        val v = repo.viewAwait(bvid)
        v.onSuccess { video ->
            info = video
            AppStore.rememberVideo(
                RecentVideo(
                    id = video.bvid,
                    title = video.title,
                    cover = video.cover,
                    up = video.upName,
                    dur = fmtClock(video.duration),
                    pos = AppStore.position(video.bvid),
                    at = System.currentTimeMillis(),
                )
            )
            launch { repo.relatedAwait(bvid).onSuccess { related = it } }
            launch { repo.danmakuAwait(video.cid).onSuccess { danmaku = it } }
            val stream = repo.playurlAwait(video.bvid, video.cid, preferredQn())
            stream.onSuccess { controller.start(it, AppStore.position(video.bvid)) }
                .onFailure { e ->
                    stageState = "err"
                    onToast("播放地址获取失败：${e.message ?: "稍后再试"}")
                }
        }.onFailure { e ->
            infoError = e.message ?: "视频加载失败"
            stageState = "err"
            onToast("加载失败：${infoError}")
        }
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize()) {
            PlayerStage(
                controller = controller,
                info = info,
                statusBarHeightDp = statusBarHeightDp,
                full = full,
                stageState = stageState,
                danmaku = danmaku,
                onBack = {
                    if (full) {
                        full = false
                        onFullscreenChange(false)
                    } else onBack()
                },
                onRetry = {
                    if (info == null) {
                        stageState = "load"
                        infoError = null
                        // 重新拉整页数据
                        scope.launch {
                            val v = repo.viewAwait(bvid)
                            v.onSuccess { video ->
                                info = video
                                val s = repo.playurlAwait(video.bvid, video.cid, preferredQn())
                                s.onSuccess { controller.start(it, AppStore.position(bvid)) }
                                    .onFailure { stageState = "err" }
                            }.onFailure { stageState = "err" }
                        }
                    } else {
                        controller.retry()
                    }
                },
                onFullscreen = {
                    full = !full
                    onFullscreenChange(full)
                },
                onQuality = { sheet = "quality" },
                onMore = { sheet = "more" },
                onSendDanmaku = { sheet = "danmaku" },
                onToast = onToast,
                modifier = if (full) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                },
            )

            if (full) return@Box

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.cardBg)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(0 to "简介", 1 to "评论 ${fmtCount(info?.replies ?: 0)}").forEach { (i, label) ->
                    Text(
                        label,
                        color = if (tab == i) Pink else p.inkDim,
                        fontSize = 14.sp,
                        fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .clickable { tab = i },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "点我发弹幕",
                    color = Pink,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pink.copy(alpha = 0.12f))
                        .clickable { sheet = "danmaku" }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        if (!AppStore.swipePages) return@pointerInput
                        detectHorizontalDragGestures { _, dragAmount ->
                            if (dragAmount < -18f && tab == 0) tab = 1
                            else if (dragAmount > 18f && tab == 1) tab = 0
                        }
                    },
            ) {
                if (tab == 0) {
                    IntroSection(
                        repo = repo,
                        info = info,
                        error = infoError,
                        related = related,
                        dark = dark,
                        hazeState = hazeState,
                        navBarHeightDp = navBarHeightDp,
                        onOpenVideo = onOpenVideo,
                        onToast = onToast,
                        onCopyLink = ::copyLink,
                    )
                } else {
                    CommentSection(
                        repo = repo,
                        bvid = bvid,
                        upName = info?.upName ?: "",
                        dark = dark,
                        hazeState = hazeState,
                        navBarHeightDp = navBarHeightDp,
                        onRequireLogin = onRequireLogin,
                        onToast = onToast,
                    )
                }
            }
        }
    }

    when (sheet) {
        "quality" -> {
            val pairs = qualityPairs(controller.stream)
            ChoiceSheet(
                data = ChoiceSheetData(
                    title = "清晰度",
                    note = null,
                    items = pairs.map { (_, label) -> label to (qualityLabel(controller.stream) == label) },
                    onPick = { label ->
                        val qn = pairs.firstOrNull { it.second == label }?.first ?: return@ChoiceSheetData
                        val v = info
                        if (v == null) {
                            AppStore.setSettingValue("quality", label)
                            onToast("清晰度：$label")
                        } else {
                            onToast("正在切换 $label…")
                            repo.playurl(v.bvid, v.cid, qn) { r ->
                                r.onSuccess { s ->
                                    controller.switchStream(s)
                                    onToast("已切换到 ${qualityLabel(s)}")
                                }.onFailure { e -> onToast("切换失败：${e.message ?: "稍后再试"}") }
                            }
                        }
                    },
                ),
                dark = dark,
                onDismiss = { sheet = null },
            )
        }
        "more" -> ChoiceSheet(
            data = ChoiceSheetData(
                title = "更多",
                note = null,
                items = listOf("复制链接" to false, "不感兴趣" to false, "举报" to false),
                onPick = { label ->
                    if (label == "复制链接") copyLink()
                    else onToast("$label（本地记录）")
                },
            ),
            dark = dark,
            onDismiss = { sheet = null },
        )
        "danmaku" -> InputSheet(
            title = "发一条弹幕",
            placeholder = "发个友善的弹幕见证当下",
            dark = dark,
            onCancel = { sheet = null },
            onSend = { text ->
                val sec = (controller.player.currentPosition / 1000.0).coerceAtLeast(0.0)
                danmaku = danmaku + DanmakuItem(sec, 1, 0, text)
                sheet = null
                onToast("弹幕已发送（仅本机可见）")
            },
        )
    }
}

@Composable
private fun IntroSection(
    repo: HomeRepository,
    info: VideoInfo?,
    error: String?,
    related: List<RelatedItem>,
    dark: Boolean,
    hazeState: HazeState,
    navBarHeightDp: Int,
    onOpenVideo: (String) -> Unit,
    onToast: (String) -> Unit,
    onCopyLink: () -> Unit,
) {
    val p = palette(dark)
    val v = info
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = (navBarHeightDp + 28).dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (v == null) {
            item {
                Text(error ?: "正在载入…", color = p.inkDim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 24.dp))
            }
        } else {
            item {
                AuthorRow(repo, v, p, onToast)
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.cardBg)
                        .padding(14.dp),
                ) {
                    Text(v.title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("▶ ${fmtCount(v.views)}", color = p.inkDim, fontSize = 11.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("弹幕 ${fmtCount(v.danmaku)}", color = p.inkDim, fontSize = 11.sp)
                        Spacer(Modifier.width(12.dp))
                        val date = try {
                            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(v.pubdate * 1000L))
                        } catch (_: Throwable) {
                            ""
                        }
                        Text(date, color = p.inkDim, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    ActionRow(v, p, onToast, onCopyLink)
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.cardBg)
                        .padding(14.dp),
                ) {
                    Text(
                        if (v.desc.isBlank()) "这个 UP 主很懒，还没有填写简介。" else v.desc,
                        color = p.ink,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
            item {
                Text("相关推荐", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            }
            if (related.isEmpty()) {
                item { Text("暂时没有相关推荐", color = p.inkDim, fontSize = 12.sp) }
            }
            items(related, key = { it.bvid }) { item ->
                RelatedRow(repo, item, p, onOpenVideo)
            }
        }
    }
}

@Composable
private fun AuthorRow(repo: HomeRepository, v: VideoInfo, p: PiliPalette, onToast: (String) -> Unit) {
    val followed = AppStore.isCollected("followed", v.upName)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardBg)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF7DE3C3), Color(0xFF3FBF9C)))),
            contentAlignment = Alignment.Center,
        ) {
            if (v.upFace.isNotEmpty()) RemoteImage(v.upFace, repo, Modifier.fillMaxSize())
            else Text((v.upName.firstOrNull() ?: '?').toString(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(v.upName.ifEmpty { "佚名 UP 主" }, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(if (v.upMid > 0L) "UID ${v.upMid}" else "", color = p.inkDim, fontSize = 10.sp)
        }
        Text(
            if (followed) "已关注" else "+ 关注",
            color = if (followed) p.inkDim else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (followed) p.fill else Pink)
                .clickable {
                    val on = AppStore.toggleCollection("followed", v.upName)
                    onToast(if (on) "已关注 ${v.upName}（本地记录）" else "已取消关注")
                }
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun ActionRow(v: VideoInfo, p: PiliPalette, onToast: (String) -> Unit, onCopyLink: () -> Unit) {
    val liked = AppStore.isCollected("liked", v.bvid)
    val disliked = AppStore.isCollected("disliked", v.bvid)
    val coined = AppStore.isCollected("coined", v.bvid)
    val faved = AppStore.isCollected("faved", v.bvid)
    val actions = listOf(
        Action("赞 ${fmtCount(v.likes + if (liked) 1 else 0)}", liked) {
            val on = AppStore.toggleCollection("liked", v.bvid)
            onToast(if (on) "已点赞（本地记录）" else "已取消点赞")
        },
        Action("踩", disliked) {
            val on = AppStore.toggleCollection("disliked", v.bvid)
            onToast(if (on) "收到，将减少类似推荐" else "已取消")
        },
        Action("币 ${fmtCount(v.coins + if (coined) 1 else 0)}", coined) {
            val on = AppStore.toggleCollection("coined", v.bvid)
            onToast(if (on) "已投币（本地记录）" else "已取消投币")
        },
        Action("藏 ${fmtCount(v.favs + if (faved) 1 else 0)}", faved) {
            val on = AppStore.toggleCollection("faved", v.bvid)
            onToast(if (on) "已收藏（本地记录）" else "已取消收藏")
        },
        Action("缓存", false) { onToast("已加入缓存队列（Wi-Fi 下自动开始）") },
        Action("再看", false) { onToast("已添加到稍后再看") },
        Action("分享 ${fmtCount(v.shares)}", false) { onCopyLink() },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        actions.forEach { a ->
            Text(
                a.label,
                color = if (a.active) Pink else p.ink,
                fontSize = 10.sp,
                fontWeight = if (a.active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (a.active) Pink.copy(alpha = 0.12f) else p.fill)
                    .clickable(onClick = a.onClick)
                    .padding(horizontal = 7.dp, vertical = 7.dp),
            )
        }
    }
}

private data class Action(val label: String, val active: Boolean, val onClick: () -> Unit)

@Composable
private fun RelatedRow(repo: HomeRepository, item: RelatedItem, p: PiliPalette, onOpenVideo: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardBg)
            .clickable { onOpenVideo(item.bvid) }
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 118.dp, height = 70.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(p.fill),
        ) {
            val bitmap by produceState<ImageBitmap?>(initialValue = null, item.cover) {
                if (item.cover.isNotEmpty()) CoverLoader.load(item.cover, repo) { value = it }
            }
            val painter = remember(bitmap) { bitmap?.let { BitmapPainter(it) } }
            if (painter != null) {
                androidx.compose.foundation.Image(painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (item.dur.isNotEmpty()) {
                Text(
                    item.dur,
                    color = Color.White,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = p.ink, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            Spacer(Modifier.height(4.dp))
            Text(listOf(item.up, item.date).filter { it.isNotEmpty() }.joinToString(" · "), color = p.inkDim, fontSize = 10.sp, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(listOf(item.views, item.danmaku).filter { it.isNotEmpty() }.joinToString(" · "), color = p.inkDim, fontSize = 10.sp, maxLines = 1)
        }
        Icon(PiliIcons.Vmore, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(16.dp).align(Alignment.CenterVertically))
    }
}
