package com.pilil.app

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private val SPEEDS = listOf(1.0, 1.25, 1.5, 2.0, 0.75)
private val QN_DEFAULT = listOf(80, 64, 32, 16)

/** 播放线路、备线回退与 15s 首帧超时保护；对应 Web 版 player.js 的 setStreamSources / advanceBackup。 */
class PlayerController(
    private val repo: HomeRepository,
    val player: ExoPlayer,
    private val onStageState: (String?) -> Unit,
    private val onToast: (String) -> Unit,
    private val onEnded: () -> Unit,
) : Player.Listener {
    var stream: StreamInfo? = null
        private set
    private var backupIdx = -1
    private var expectedUri = ""
    private var pendingSeekMs = -1L
    private var pendingSpeed = 1f
    private var guardPosted = false
    private val main = Handler(Looper.getMainLooper())
    private val guard = Runnable {
        guardPosted = false
        if (player.playbackState != Player.STATE_READY && expectedUri.isNotEmpty()) {
            if (!advanceBackup()) onStageState("err")
        }
    }

    init {
        player.addListener(this)
    }

    fun start(info: StreamInfo, restoreSec: Int) {
        stream = info
        backupIdx = -1
        expectedUri = repo.imageUrl(info.url)
        pendingSeekMs = restoreSec * 1000L
        pendingSpeed = AppStore.speed.toFloat()
        load(expectedUri, autoPlay = true)
        if (info.backups.isNotEmpty()) armGuard()
    }

    fun reloadCurrent(autoPlay: Boolean = true) {
        val s = stream ?: return
        backupIdx = -1
        expectedUri = repo.imageUrl(s.url)
        pendingSeekMs = player.currentPosition.coerceAtLeast(0L)
        pendingSpeed = player.playbackParameters.speed
        load(expectedUri, autoPlay = autoPlay)
        if (s.backups.isNotEmpty()) armGuard()
    }

    private fun load(uri: String, autoPlay: Boolean) {
        clearGuard()
        player.playWhenReady = false
        player.setMediaItem(MediaItem.fromUri(uri))
        player.playbackParameters = PlaybackParameters(pendingSpeed)
        player.prepare()
        player.playWhenReady = autoPlay
        onStageState("load")
    }

    private fun armGuard() {
        clearGuard()
        guardPosted = true
        main.postDelayed(guard, 15_000L)
    }

    private fun clearGuard() {
        if (guardPosted) main.removeCallbacks(guard)
        guardPosted = false
    }

    private fun advanceBackup(): Boolean {
        val s = stream ?: return false
        val backups = s.backups
        while (backupIdx + 1 < backups.size) {
            backupIdx++
            val uri = repo.imageUrl(backups[backupIdx])
            if (uri.isEmpty() || uri == expectedUri) continue
            pendingSeekMs = player.currentPosition.coerceAtLeast(0L)
            pendingSpeed = player.playbackParameters.speed
            expectedUri = uri
            load(uri, autoPlay = true)
            onToast("线路较慢，已切换备用线路")
            if (backupIdx + 1 < backups.size) armGuard()
            return true
        }
        return false
    }

    fun switchStream(info: StreamInfo) {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.isPlaying
        stream = info
        backupIdx = -1
        expectedUri = repo.imageUrl(info.url)
        pendingSeekMs = pos
        pendingSpeed = player.playbackParameters.speed
        load(expectedUri, autoPlay = wasPlaying)
        if (info.backups.isNotEmpty()) armGuard()
    }

    fun retry() = reloadCurrent(autoPlay = true)

    override fun onPlaybackStateChanged(state: Int) {
        if (expectedUri.isEmpty()) return
        when (state) {
            Player.STATE_READY -> {
                clearGuard()
                val t = pendingSeekMs
                if (t > 150L && (player.duration == C.TIME_UNSET || t < player.duration - 2000L)) player.seekTo(t)
                pendingSeekMs = -1L
                player.playbackParameters = PlaybackParameters(pendingSpeed)
                onStageState(null)
            }
            Player.STATE_BUFFERING -> if (player.currentPosition > 150L) onStageState("load")
            Player.STATE_ENDED -> onEnded()
            else -> Unit
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        clearGuard()
        if (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
        ) {
            if (advanceBackup()) return
        }
        onStageState("err")
    }

    fun dispose() {
        clearGuard()
        player.removeListener(this)
        player.setVideoSurfaceView(null)
        player.release()
    }
}

/** 播放舞台：SurfaceView + ExoPlayer + 真弹幕 Canvas + 玻璃控制条 + 手势。 */
@Composable
fun PlayerStage(
    controller: PlayerController,
    info: VideoInfo?,
    statusBarHeightDp: Int,
    full: Boolean,
    stageState: String?,
    danmaku: List<DanmakuItem>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onFullscreen: () -> Unit,
    onQuality: () -> Unit,
    onMore: () -> Unit,
    onSendDanmaku: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = controller.player
    val controlsVisible = remember { mutableStateOf(true) }
    var posMs by remember { mutableLongStateOf(0L) }
    var durMs by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var speedText by remember { mutableStateOf(formatSpeed(AppStore.speed.toFloat())) }
    var tick by remember { mutableIntStateOf(0) }
    var hud by remember { mutableStateOf<String?>(null) }
    var activeDm by remember { mutableStateOf(listOf<ActiveDm>()) }
    var dmCursor by remember { mutableIntStateOf(0) }
    var dmSeq by remember { mutableIntStateOf(0) }
    var brightness by remember { mutableFloatStateOf(1f) }
    val lastTap = remember { mutableLongStateOf(0L) }
    val danmakuNow = rememberUpdatedState(danmaku)

    val ink = Color.White
    val scrim = Color.Black.copy(alpha = 0.42f)
    val glass = Color.Black.copy(alpha = 0.38f)
    val glassEdge = Color.White.copy(alpha = 0.22f)

    LaunchedEffect(Unit) {
        while (true) {
            posMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            durMs = if (d == C.TIME_UNSET || d <= 0L) 0L else d
            playing = player.isPlaying
            speedText = formatSpeed(player.playbackParameters.speed)
            val now = posMs / 1000.0
            val list = danmakuNow.value
            if (AppStore.danmaku) {
                val spawned = ArrayList<ActiveDm>()
                while (dmCursor < list.size && list[dmCursor].time <= now + 0.5) {
                    val item = list[dmCursor++]
                    if (item.text.isNotEmpty() && item.time >= now - 8.0) {
                        spawned += ActiveDm(item.text, dmColor(item.color), (item.time * 1000).toLong(), dmSeq++ % 3, 7200L)
                    }
                }
                val t = player.currentPosition
                val alive = activeDm.filter { t - it.startMs in 0L..it.durMs } + spawned
                if (alive.isNotEmpty() || activeDm.isNotEmpty()) activeDm = alive
            } else if (activeDm.isNotEmpty()) {
                activeDm = emptyList()
            }
            tick++
            delay(120L)
        }
    }

    LaunchedEffect(info?.bvid, danmaku.isEmpty()) {
        dmCursor = 0
        dmSeq = 0
        activeDm = emptyList()
    }

    LaunchedEffect(AppStore.danmaku) {
        if (!AppStore.danmaku) activeDm = emptyList()
    }

    LaunchedEffect(playing, controlsVisible.value) {
        if (playing && controlsVisible.value) {
            delay(3200L)
            if (playing) controlsVisible.value = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                val act = context as? android.app.Activity
                val lp = act?.window?.attributes
                if (lp != null && brightness < 0.99f) {
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    act.window.attributes = lp
                }
            } catch (_: Throwable) {
            }
        }
    }

    Box(modifier.background(Color.Black)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    var mode: String? = null
                    var dx = 0f
                    var dy = 0f
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    var basePos = player.currentPosition
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    val side = if (down.position.x < w * 0.34f) "left" else if (down.position.x > w * 0.66f) "right" else "center"
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        dx = ch.position.x - down.position.x
                        dy = ch.position.y - down.position.y
                        if (mode == null && hypot(dx, dy) > 12f) {
                            mode = if (abs(dx) >= abs(dy)) "seek" else "vert"
                            basePos = player.currentPosition
                        }
                        if (mode != null) ch.consume()
                        when (mode) {
                            "seek" -> if (player.duration > 0L) {
                                val target = (basePos + (dx / w) * player.duration * 0.2f).toLong().coerceIn(0L, player.duration)
                                hud = "进度 ${fmtClock((target / 1000).toInt())} (${fmtDelta(target - basePos)})"
                            }
                            "vert" -> when (side) {
                                "left" -> {
                                    brightness = (brightness - dy / (h * 1.4f)).coerceIn(0.15f, 1f)
                                    try {
                                        val act = context as? android.app.Activity
                                        val lp = act?.window?.attributes
                                        if (lp != null) {
                                            lp.screenBrightness = brightness
                                            act.window.attributes = lp
                                        }
                                    } catch (_: Throwable) {
                                    }
                                    hud = "亮度 ${(brightness * 100).roundToInt()}%"
                                }
                                "right" -> if (audio != null) {
                                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val next = (cur - (dy / (h * 1.4f) * max)).roundToInt().coerceIn(0, max)
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    hud = "音量 ${(next * 100 / max.coerceAtLeast(1))}%"
                                }
                                else -> if (abs(dy) > 60f) hud = "上下滑动切换全屏"
                            }
                            else -> Unit
                        }
                        if (!ch.pressed) break
                    }
                    when (mode) {
                        "seek" -> if (player.duration > 0L) {
                            val target = (basePos + (dx / w) * player.duration * 0.2f).toLong().coerceIn(0L, player.duration)
                            player.seekTo(target)
                        }
                        "vert" -> if (side == "center" && abs(dy) > 60f) onFullscreen()
                        else -> {
                            val now = System.currentTimeMillis()
                            if (AppStore.doubleTap && lastTap.longValue > 0L && now - lastTap.longValue < 320L) {
                                lastTap.longValue = 0L
                                player.playWhenReady = !player.isPlaying
                                controlsVisible.value = player.isPlaying
                            } else {
                                lastTap.longValue = now
                                controlsVisible.value = if (player.isPlaying) !controlsVisible.value else true
                            }
                        }
                    }
                    hud = null
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply { controller.player.setVideoSurfaceView(this) }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (AppStore.danmaku) {
            val measurer = rememberTextMeasurer()
            Canvas(Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE") val t = tick
                val now = player.currentPosition
                val fontSize = 15.sp.toPx()
                for (dm in activeDm) {
                    val elapsed = now - dm.startMs
                    if (elapsed < 0L || elapsed > dm.durMs) continue
                    val layout = measurer.measure(dm.text, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                    val tw = layout.size.width.toFloat()
                    val x = size.width - (elapsed.toFloat() / dm.durMs) * (size.width + tw + 40f) - 12f
                    val y = dm.lane * 34.dp.toPx() + 10.dp.toPx()
                    drawIntoCanvas { c ->
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(
                                230,
                                (dm.color.red * 255).toInt(),
                                (dm.color.green * 255).toInt(),
                                (dm.color.blue * 255).toInt(),
                            )
                            textSize = fontSize
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                        }
                        c.nativeCanvas.drawText(dm.text, x, y + fontSize, paint)
                    }
                }
            }
        }
        }

        val h = hud
        if (h != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(h, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }

        val st = stageState
        if (st != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (st == "load") {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Pink)
                        Spacer(Modifier.height(8.dp))
                        Text("正在缓冲…", color = ink, fontSize = 13.sp)
                    } else {
                        Text("视频加载失败，换个网络试试", color = ink, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "重试",
                            color = Pink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 20.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        if (!controlsVisible.value && st == null) return@Box

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = if (full) 0.dp else statusBarHeightDp.dp)
                .background(scrim)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                PiliIcons.Back,
                contentDescription = "返回",
                tint = ink,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(glass)
                    .clickable(onClick = onBack)
                    .padding(8.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                info?.title ?: "正在载入…",
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                qualityLabel(controller.stream),
                color = ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(glass)
                    .clickable(onClick = onQuality)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                PiliIcons.Vmore,
                contentDescription = "更多",
                tint = ink,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(glass)
                    .clickable(onClick = onMore)
                    .padding(7.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(scrim)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            ProgressLine(
                posMs = posMs,
                durMs = durMs,
                onSeek = { player.seekTo(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (playing) PiliIcons.Pause else PiliIcons.Play,
                    contentDescription = if (playing) "暂停" else "播放",
                    tint = ink,
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { player.playWhenReady = !player.isPlaying }
                        .padding(3.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${fmtClock((posMs / 1000).toInt())} / ${fmtClock((durMs / 1000).toInt())}",
                    color = ink,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    speedText,
                    color = ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(glass)
                        .clickable {
                            val i = SPEEDS.indexOf(AppStore.speed)
                            val next = SPEEDS[(i + 1) % SPEEDS.size]
                            AppStore.setPlaybackSpeed(next)
                            player.playbackParameters = PlaybackParameters(next.toFloat())
                            speedText = formatSpeed(next.toFloat())
                            onToast("倍速 ${next}x")
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(glass)
                        .border(1.dp, glassEdge, CircleShape)
                        .clickable { AppStore.toggleSetting("danmaku") },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "弹",
                        color = if (AppStore.danmaku) ink else ink.copy(alpha = 0.45f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "发弹幕",
                    color = ink,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(glass)
                        .clickable(onClick = onSendDanmaku)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (full) PiliIcons.Close else PiliIcons.Monitor,
                    contentDescription = if (full) "退出全屏" else "全屏",
                    tint = ink,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(glass)
                        .clickable(onClick = onFullscreen)
                        .padding(6.dp),
                )
            }
        }
    }
}

@Composable
private fun ProgressLine(posMs: Long, durMs: Long, onSeek: (Long) -> Unit, modifier: Modifier) {
    val ratio = if (durMs > 0L) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else 0f
    Box(
        modifier = modifier.pointerInput(durMs) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                if (durMs <= 0L) return@awaitEachGesture
                down.consume()
                onSeek(((down.position.x / size.width.toFloat()).coerceIn(0f, 1f) * durMs).toLong())
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    onSeek(((ch.position.x / size.width.toFloat()).coerceIn(0f, 1f) * durMs).toLong())
                    if (!ch.pressed) break
                }
            }
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.32f)),
        )
        Box(
            Modifier
                .fillMaxWidth(ratio)
                .height(3.dp)
                .clip(CircleShape)
                .background(Pink),
        )
        Box(
            Modifier
                .fillMaxWidth(ratio),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .offset(x = 5.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

private data class ActiveDm(val text: String, val color: Color, val startMs: Long, val lane: Int, val durMs: Long)

private fun dmColor(rgb: Int): Color {
    if (rgb == 0 || rgb == 0xFFFFFF) return Color.White
    val r = (rgb shr 16) and 0xFF
    val g = (rgb shr 8) and 0xFF
    val b = rgb and 0xFF
    return Color(r, g, b)
}

private fun formatSpeed(v: Float): String = fmtSpeed(v.toDouble())
private fun fmtSpeed(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)

private fun fmtDelta(ms: Long): String {
    val sec = (ms / 1000).toInt()
    return if (sec >= 0) "+${fmtClock(sec)}" else "-${fmtClock(-sec)}"
}

internal fun qualityLabel(stream: StreamInfo?): String {
    if (stream == null) return "清晰度"
    val idx = stream.acceptQn.indexOf(stream.quality)
    return if (idx >= 0 && idx < stream.accept.size) stream.accept[idx] else "${stream.quality}P"
}

internal fun preferredQn(): Int = when {
    AppStore.quality.startsWith("1080P") -> 80
    AppStore.quality.startsWith("720P") -> 64
    AppStore.quality.startsWith("480P") -> 32
    AppStore.quality.startsWith("360P") -> 16
    else -> 0
}

internal fun qualityPairs(stream: StreamInfo?): List<Pair<Int, String>> {
    if (stream != null && stream.accept.isNotEmpty() && stream.accept.size == stream.acceptQn.size) {
        return stream.accept.mapIndexed { i, label -> stream.acceptQn[i] to label }
    }
    return QN_DEFAULT.map { it to when (it) { 80 -> "1080P 高画质"; 64 -> "720P 高清"; 32 -> "480P 清晰"; else -> "360P 流畅" } }
}
