package com.pilil.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import org.json.JSONArray
import org.json.JSONObject

internal val Pink = Color(0xFFFB7299)

/** 深色/浅色统一色板，与 Web 版 tokens.css 对齐。 */
data class PiliPalette(
    val bg: Color,
    val cardBg: Color,
    val ink: Color,
    val inkDim: Color,
    val fill: Color,
    val line: Color,
    val accent: Color = Color(0xFFFB7299),
    val link: Color,
)

fun palette(dark: Boolean): PiliPalette = if (dark) {
    PiliPalette(
        bg = Color(0xFF101218),
        cardBg = Color(0xFF1B1E28),
        ink = Color(0xFFF2F3F7),
        inkDim = Color(0xFF9AA2B1),
        fill = Color(0xFF252A36),
        line = Color(0xFF2C3140),
        link = Color(0xFF8AC7FF),
    )
} else {
    PiliPalette(
        bg = Color(0xFFF6F7F9),
        cardBg = Color(0xFFFFFFFF),
        ink = Color(0xFF1B1F26),
        inkDim = Color(0xFF7A828F),
        fill = Color(0xFFDCE1E7),
        line = Color(0xFFE8EBF0),
        link = Color(0xFF2B7FD4),
    )
}

data class RecentVideo(
    val id: String,
    val title: String,
    val cover: String,
    val up: String,
    val dur: String,
    val pos: Int,
    val at: Long,
)

/**
 * 路线 B 的本地状态（SharedPreferences + Compose 快照），
 * key 与 Web 版 pili.state.v1 同源，保证设置、历史、点赞语义一致。
 */
object AppStore {
    private const val KEY = "pili.state.v1"
    private const val DEFAULT_DARK = false
    private const val DEFAULT_QUALITY = "1080P 高码率"
    private const val DEFAULT_DANMAKU_LEVEL = "Lv.4 以上"
    private val DEFAULT_HISTORY = listOf("机械臂", "关东煮", "芙莉莲", "城市夜行", "海钓", "义乌 七天", "手搓咖啡机", "秦岭 纪录片")

    private lateinit var prefs: SharedPreferences
    private var raw = JSONObject()

    var dark by mutableStateOf(DEFAULT_DARK)
        private set
    var followSystem by mutableStateOf(false)
        private set
    var quality by mutableStateOf(DEFAULT_QUALITY)
        private set
    var autoplay by mutableStateOf(true)
        private set
    var wifiOnly by mutableStateOf(true)
        private set
    var danmaku by mutableStateOf(true)
        private set
    var danmakuLevel by mutableStateOf(DEFAULT_DANMAKU_LEVEL)
        private set
    var doubleTap by mutableStateOf(true)
        private set
    var boost by mutableStateOf(true)
        private set
    var boostSpeed by mutableStateOf(3.0)
        private set
    var gestures by mutableStateOf(true)
        private set
    var swipePages by mutableStateOf(true)
        private set
    var tabClickRefresh by mutableStateOf(true)
        private set
    var searchHistory by mutableStateOf(DEFAULT_HISTORY)
        private set
    var likedPosts by mutableStateOf(emptySet<String>())
        private set
    var recent by mutableStateOf(emptyList<RecentVideo>())
        private set
    var cacheMB by mutableIntStateOf(328)
        private set
    var speed by mutableStateOf(1.0)
        private set
    var likedVideos by mutableStateOf(emptySet<String>())
        private set
    var dislikedVideos by mutableStateOf(emptySet<String>())
        private set
    var coinedVideos by mutableStateOf(emptySet<String>())
        private set
    var favedVideos by mutableStateOf(emptySet<String>())
        private set
    var followedUps by mutableStateOf(emptySet<String>())
        private set
    var cmtLikes by mutableStateOf(emptySet<String>())
        private set
    var positions by mutableStateOf(emptyMap<String, Int>())
        private set

    fun init(context: Context) {
        prefs = context.getSharedPreferences(KEY, Context.MODE_PRIVATE)
        val text = prefs.getString("json", null)
        raw = try { if (text != null) JSONObject(text) else JSONObject() } catch (_: Throwable) { JSONObject() }
        if (!raw.has("settings") && context.getSharedPreferences("pili", Context.MODE_PRIVATE).getBoolean("dark", false)) {
            raw.put("settings", JSONObject().put("dark", true))
        }
        reload()
    }

    private fun reload() {
        val s = raw.optJSONObject("settings") ?: JSONObject()
        dark = s.optBoolean("dark", DEFAULT_DARK)
        followSystem = s.optBoolean("followSystem", false)
        quality = s.optString("quality", DEFAULT_QUALITY)
        autoplay = s.optBoolean("autoplay", true)
        wifiOnly = s.optBoolean("wifiOnly", true)
        danmaku = s.optBoolean("danmaku", true)
        danmakuLevel = s.optString("danmakuLevel", DEFAULT_DANMAKU_LEVEL)
        doubleTap = s.optBoolean("doubleTap", true)
        boost = s.optBoolean("boost", true)
        boostSpeed = s.optDouble("boostSpeed", 3.0)
        gestures = s.optBoolean("gestures", true)
        swipePages = s.optBoolean("swipePages", true)
        tabClickRefresh = s.optBoolean("tabClickRefresh", true)

        val ha = raw.optJSONArray("searchHistory")
        searchHistory = if (ha == null) DEFAULT_HISTORY else (0 until ha.length()).map { ha.optString(it) }

        val likes = mutableSetOf<String>()
        val la = raw.optJSONArray("likedPosts")
        if (la != null) for (i in 0 until la.length()) likes.add(la.optString(i))
        likedPosts = likes

        val rec = ArrayList<RecentVideo>()
        val ra = raw.optJSONArray("recent")
        if (ra != null) for (i in 0 until ra.length()) {
            val o = ra.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isNotEmpty()) {
                rec.add(
                    RecentVideo(
                        id = id,
                        title = o.optString("title"),
                        cover = o.optString("cover"),
                        up = o.optString("up"),
                        dur = o.optString("dur"),
                        pos = o.optInt("pos"),
                        at = o.optLong("at"),
                    )
                )
            }
        }
        recent = rec
        cacheMB = raw.optInt("cacheMB", 328)
        speed = s.optDouble("speed", 1.0).takeIf { it in 0.5..5.0 } ?: 1.0

        fun strSet(key: String): Set<String> {
            val a = raw.optJSONArray(key) ?: return emptySet()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() }.toSet()
        }
        likedVideos = strSet("liked")
        dislikedVideos = strSet("disliked")
        coinedVideos = strSet("coined")
        favedVideos = strSet("faved")
        followedUps = strSet("followed")
        cmtLikes = strSet("cmtLikes")
        val pos = HashMap<String, Int>()
        val po = raw.optJSONObject("positions")
        if (po != null) for (k in po.keys()) pos[k] = po.optInt(k)
        positions = pos
    }

    private fun commit() {
        prefs.edit().putString("json", raw.toString()).apply()
        reload()
    }

    private fun settings(): JSONObject {
        val s = raw.optJSONObject("settings") ?: JSONObject().also { raw.put("settings", it) }
        return s
    }

    private fun currentSetting(key: String): Boolean = when (key) {
        "dark" -> dark
        "followSystem" -> followSystem
        "autoplay" -> autoplay
        "wifiOnly" -> wifiOnly
        "danmaku" -> danmaku
        "doubleTap" -> doubleTap
        "boost" -> boost
        "gestures" -> gestures
        "swipePages" -> swipePages
        "tabClickRefresh" -> tabClickRefresh
        else -> settings().optBoolean(key, true)
    }

    fun toggleSetting(key: String) {
        val next = !currentSetting(key)
        val s = settings()
        s.put(key, next)
        if (key == "dark" && next && followSystem) s.put("followSystem", false)
        commit()
    }

    fun setSettingValue(key: String, value: Any) {
        settings().put(key, value)
        commit()
    }

    fun rememberSearch(q: String) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        val arr = JSONArray()
        arr.put(trimmed)
        for (h in searchHistory) if (h != trimmed) arr.put(h)
        raw.put("searchHistory", arr)
        commit()
    }

    fun clearSearch() {
        raw.put("searchHistory", JSONArray())
        commit()
    }

    fun toggleLike(id: String): Boolean {
        val next = id !in likedPosts
        val arr = JSONArray()
        val set = likedPosts.toMutableSet()
        if (next) set.add(id) else set.remove(id)
        for (v in set) arr.put(v)
        raw.put("likedPosts", arr)
        commit()
        return next
    }

    fun clearRecent() {
        raw.put("recent", JSONArray())
        commit()
    }

    fun clearCache() {
        CoverLoader.clear()
        raw.put("cacheMB", 0)
        commit()
    }

    fun setPlaybackSpeed(v: Double) {
        settings().put("speed", v)
        commit()
    }

    fun isCollected(key: String, id: String): Boolean = when (key) {
        "liked" -> id in likedVideos
        "disliked" -> id in dislikedVideos
        "coined" -> id in coinedVideos
        "faved" -> id in favedVideos
        "followed" -> id in followedUps
        "cmtLikes" -> id in cmtLikes
        else -> false
    }

    /** 三连/关注/评论点赞互斥语义与 Web 版一致：点赞与点踩互斥。 */
    fun toggleCollection(key: String, id: String): Boolean {
        val current = isCollected(key, id)
        val next = !current
        fun write(arrKey: String, set: Set<String>) {
            val a = JSONArray()
            for (v in set) a.put(v)
            raw.put(arrKey, a)
        }
        when (key) {
            "liked" -> {
                val s = likedVideos.toMutableSet()
                if (next) {
                    s.add(id)
                    write("disliked", dislikedVideos - id)
                } else s.remove(id)
                write("liked", s)
            }
            "disliked" -> {
                val s = dislikedVideos.toMutableSet()
                if (next) {
                    s.add(id)
                    write("liked", likedVideos - id)
                } else s.remove(id)
                write("disliked", s)
            }
            "coined" -> write("coined", if (next) coinedVideos + id else coinedVideos - id)
            "faved" -> write("faved", if (next) favedVideos + id else favedVideos - id)
            "followed" -> write("followed", if (next) followedUps + id else followedUps - id)
            "cmtLikes" -> write("cmtLikes", if (next) cmtLikes + id else cmtLikes - id)
            else -> return false
        }
        commit()
        return next
    }

    fun position(id: String): Int = positions[id] ?: 0

    fun setPosition(id: String, sec: Int) {
        if (id.isEmpty()) return
        val po = raw.optJSONObject("positions") ?: JSONObject().also { raw.put("positions", it) }
        po.put(id, sec.coerceAtLeast(0))
        commit()
    }

    fun rememberVideo(v: RecentVideo) {
        if (v.id.isEmpty()) return
        val arr = JSONArray()
        val list = (listOf(v) + recent.filter { it.id != v.id }).take(20)
        for (item in list) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("cover", item.cover)
                    .put("up", item.up)
                    .put("dur", item.dur)
                    .put("pos", item.pos)
                    .put("at", item.at)
            )
        }
        raw.put("recent", arr)
        raw.put("lastVideo", v.id)
        commit()
    }
}

/** 远程图片统一入口：走 /api/img 代理与 CoverLoader 内存缓存。 */
@Composable
fun RemoteImage(
    url: String,
    repo: HomeRepository,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, url) {
        if (url.isNotEmpty()) CoverLoader.load(url, repo) { value = it }
    }
    val painter = androidx.compose.runtime.remember(bitmap) { bitmap?.let { BitmapPainter(it) } }
    if (painter != null) {
        Image(painter = painter, contentDescription = null, contentScale = contentScale, modifier = modifier)
    }
}

fun fmtCount(n: Long): String = when {
    n >= 100_000_000 -> trimZero(n / 100_000_000.0) + "亿"
    n >= 10_000 -> trimZero(n / 10_000.0) + "万"
    else -> n.toString()
}

private fun trimZero(v: Double): String {
    val s = String.format(java.util.Locale.US, "%.1f", v)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

fun fmtClock(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val ss = s % 60
    val p = { v: Int -> v.toString().padStart(2, '0') }
    return if (h > 0) "$h:${p(m)}:${p(ss)}" else "${p(m)}:${p(ss)}"
}
