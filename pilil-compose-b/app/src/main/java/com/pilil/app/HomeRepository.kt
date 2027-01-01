package com.pilil.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** 首页卡片数据，字段与 LocalServer 的 /api/home、/api/rank、/api/search 返回一致。 */
data class HomeItem(
    val bvid: String,
    val title: String,
    val cover: String,
    val dur: String,
    val up: String,
    val views: String,
)

data class HomePage(val items: List<HomeItem>, val nextIdx: Int)

data class SearchPage(
    val items: List<HomeItem>,
    val numPages: Int,
    val numResults: Long,
)

data class FeedVideo(
    val id: String,
    val title: String,
    val cover: String,
    val dur: String,
    val meta: String,
)

data class FeedQuote(
    val name: String,
    val face: String,
    val text: String,
)

/** 动态卡片，字段与 Bili.java 的 dynMap 输出一致。 */
data class FeedPost(
    val id: String,
    val kind: String,
    val name: String,
    val face: String,
    val ch: String,
    val time: String,
    val action: String,
    val text: String,
    val video: FeedVideo?,
    val photos: List<String>,
    val quote: FeedQuote?,
    val likes: Long,
    val comments: Long,
    val shares: Long,
)

data class FeedPage(
    val login: Boolean,
    val items: List<FeedPost>,
    val offset: String,
    val hasMore: Boolean,
    val error: String?,
)

data class MeInfo(
    val login: Boolean,
    val mid: Long = 0L,
    val uname: String = "",
    val face: String = "",
    val level: Int = 0,
    val fans: String = "—",
    val following: String = "—",
    val vip: Boolean = false,
    val likes: String = "—",
    val error: String? = null,
)

data class LoginQr(val url: String, val key: String)
data class LoginPoll(val code: Int, val msg: String, val login: Boolean)

data class VideoPart(val cid: Long, val page: Int, val part: String, val duration: Long)

data class VideoInfo(
    val bvid: String,
    val aid: Long,
    val cid: Long,
    val title: String,
    val cover: String,
    val desc: String,
    val duration: Int,
    val pubdate: Long,
    val upName: String,
    val upMid: Long,
    val upFace: String,
    val views: Long,
    val danmaku: Long,
    val replies: Long,
    val likes: Long,
    val coins: Long,
    val favs: Long,
    val shares: Long,
    val pages: List<VideoPart>,
)

data class StreamInfo(
    val url: String,
    val backups: List<String>,
    val quality: Int,
    val accept: List<String>,
    val acceptQn: List<Int>,
    val login: Boolean,
)

data class RelatedItem(
    val bvid: String,
    val title: String,
    val cover: String,
    val dur: String,
    val up: String,
    val views: String,
    val danmaku: String,
    val date: String,
)

data class CommentReply(
    val name: String,
    val face: String,
    val text: String,
    val time: String,
    val likes: Long,
    val up: Boolean = false,
)

data class CommentItem(
    val id: String,
    val name: String,
    val face: String,
    val text: String,
    val time: String,
    val likes: Long,
    val rcount: Long,
    val replies: List<CommentReply>,
    val up: Boolean = false,
    val mine: Boolean = false,
)

data class ReplyPage(
    val items: List<CommentItem>,
    val total: Long,
    val next: String,
    val isEnd: Boolean,
    val limited: Boolean,
)

data class ReplySubPage(
    val items: List<CommentReply>,
    val total: Long,
    val page: Int,
    val isEnd: Boolean,
    val limited: Boolean,
)

data class DanmakuItem(val time: Double, val mode: Int, val color: Int, val text: String)

/**
 * 路线 B 的数据入口：继续复用 LocalServer（Bili.java 的 WBI 签名、会话与 /api/img 代理），
 * 仅以本地 HTTP + JSON 解析替代原来的 Web api.js。
 */
class HomeRepository(private val port: Int) {
    private val io: ExecutorService = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    fun loadHome(idx: Int, refresh: Boolean, callback: (Result<HomePage>) -> Unit) = async(callback) {
        val query = if (refresh) "ps=20&refresh=1" else "ps=20&idx=$idx"
        parseHome(getJson("http://127.0.0.1:$port/api/home?$query"), idx + 20)
    }

    fun loadRank(rid: String, callback: (Result<HomePage>) -> Unit) = async(callback) {
        parseHome(getJson("http://127.0.0.1:$port/api/rank?rid=$rid"), 0)
    }

    fun search(q: String, page: Int, callback: (Result<SearchPage>) -> Unit) = async(callback) {
        val enc = URLEncoder.encode(q, "UTF-8")
        val json = getJson("http://127.0.0.1:$port/api/search?q=$enc&page=$page")
        val items = parseItems(json.optJSONArray("items"))
        SearchPage(items, json.optInt("numPages", 1), json.optLong("numResults", items.size.toLong()))
    }

    fun loadFeed(offset: String, callback: (Result<FeedPage>) -> Unit) = async(callback) {
        val suffix = if (offset.isEmpty()) "" else "&offset=${URLEncoder.encode(offset, "UTF-8")}"
        parseFeed(getJson("http://127.0.0.1:$port/api/feed$suffix"))
    }

    fun loadMe(force: Boolean, callback: (Result<MeInfo>) -> Unit) = async(callback) {
        val json = getJson("http://127.0.0.1:$port/api/me" + if (force) "?t=${System.currentTimeMillis()}" else "")
        parseMe(json)
    }

    fun loadUpstat(mid: Long, callback: (Result<String>) -> Unit) = async(callback) {
        val json = getJson("http://127.0.0.1:$port/api/upstat?mid=$mid")
        val v = json.opt("likes")
        if (v == null || v === JSONObject.NULL) "—" else v.toString()
    }

    fun loginQr(callback: (Result<LoginQr>) -> Unit) = async(callback) {
        val json = getJson("http://127.0.0.1:$port/api/login/qr")
        LoginQr(json.optString("url"), json.optString("key"))
    }

    fun loginPoll(key: String, callback: (Result<LoginPoll>) -> Unit) = async(callback) {
        val json = getJson("http://127.0.0.1:$port/api/login/poll?key=${URLEncoder.encode(key, "UTF-8")}")
        LoginPoll(json.optInt("code", -1), json.optString("msg"), json.optBoolean("login"))
    }

    fun logout(callback: (Result<Unit>) -> Unit) = async(callback) {
        getJson("http://127.0.0.1:$port/api/logout")
        Unit
    }

    fun view(bvid: String, callback: (Result<VideoInfo>) -> Unit) = async(callback) {
        parseView(getJson("http://127.0.0.1:$port/api/view?bvid=${URLEncoder.encode(bvid, "UTF-8")}"))
    }

    fun playurl(bvid: String, cid: Long, qn: Int = 0, callback: (Result<StreamInfo>) -> Unit) = async(callback) {
        val q = if (qn > 0) "&qn=$qn" else ""
        parseStream(getJson("http://127.0.0.1:$port/api/playurl?bvid=${URLEncoder.encode(bvid, "UTF-8")}&cid=$cid$q"))
    }

    fun related(bvid: String, callback: (Result<List<RelatedItem>>) -> Unit) = async(callback) {
        val arr = getJson("http://127.0.0.1:$port/api/related?bvid=${URLEncoder.encode(bvid, "UTF-8")}").optJSONArray("items")
        parseRelated(arr)
    }

    fun replies(bvid: String, sort: Int, offset: String, callback: (Result<ReplyPage>) -> Unit) = async(callback) {
        val off = if (offset.isEmpty()) "" else "&offset=${URLEncoder.encode(offset, "UTF-8")}"
        parseReplies(
            getJson("http://127.0.0.1:$port/api/replies?bvid=${URLEncoder.encode(bvid, "UTF-8")}&sort=$sort$off")
        )
    }

    fun replySub(bvid: String, root: String, pn: Int, callback: (Result<ReplySubPage>) -> Unit) = async(callback) {
        parseReplySub(
            getJson("http://127.0.0.1:$port/api/reply/sub?bvid=${URLEncoder.encode(bvid, "UTF-8")}&root=${URLEncoder.encode(root, "UTF-8")}&pn=$pn")
        )
    }

    fun danmaku(cid: Long, callback: (Result<List<DanmakuItem>>) -> Unit) = async(callback) {
        val arr = getJson("http://127.0.0.1:$port/api/danmaku?cid=$cid").optJSONArray("items")
        val list = ArrayList<DanmakuItem>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text")
            if (text.isNotEmpty() && o.optDouble("time", -1.0) >= 0) {
                list.add(DanmakuItem(o.optDouble("time"), o.optInt("mode"), o.optInt("color"), text))
            }
        }
        list
    }

    fun shutdown() {
        io.shutdownNow()
    }

    private inline fun <T> async(crossinline callback: (Result<T>) -> Unit, crossinline block: () -> T) {
        io.execute {
            val result = runCatching { block() }
            main.post { callback(result) }
        }
    }

    private fun parseHome(json: JSONObject, fallbackNextIdx: Int): HomePage =
        HomePage(parseItems(json.optJSONArray("items")), json.optInt("nextIdx", fallbackNextIdx))

    private fun parseItems(arr: JSONArray?): List<HomeItem> {
        val items = ArrayList<HomeItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val bvid = o.optString("bvid")
                if (bvid.isEmpty()) continue
                items.add(
                    HomeItem(
                        bvid = bvid,
                        title = o.optString("title"),
                        cover = o.optString("cover"),
                        dur = o.optString("dur"),
                        up = o.optString("up"),
                        views = o.optString("views"),
                    )
                )
            }
        }
        return items
    }

    private fun parseFeed(json: JSONObject): FeedPage {
        val arr = json.optJSONArray("items")
        val items = ArrayList<FeedPost>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = o.optString("name")
                if (id.isEmpty() || name.isEmpty()) continue
                val v = optObj(o, "video")
                val video = if (v != null && v.optString("id").isNotEmpty()) {
                    FeedVideo(
                        id = v.optString("id"),
                        title = v.optString("title"),
                        cover = v.optString("cover"),
                        dur = v.optString("dur"),
                        meta = v.optString("meta"),
                    )
                } else null
                val photos = ArrayList<String>()
                val pa = o.optJSONArray("photos")
                if (pa != null) for (j in 0 until pa.length()) photos.add(pa.optString(j))
                val q = optObj(o, "quote")
                val quote = if (q != null && (q.optString("name").isNotEmpty() || q.optString("text").isNotEmpty())) {
                    FeedQuote(q.optString("name"), q.optString("face"), q.optString("text"))
                } else null
                items.add(
                    FeedPost(
                        id = id,
                        kind = o.optString("kind"),
                        name = name,
                        face = o.optString("face"),
                        ch = o.optString("ch").ifEmpty { "?" },
                        time = o.optString("time"),
                        action = o.optString("action"),
                        text = o.optString("text"),
                        video = video,
                        photos = photos,
                        quote = quote,
                        likes = o.optLong("likes"),
                        comments = o.optLong("comments"),
                        shares = o.optLong("shares"),
                    )
                )
            }
        }
        val login = json.optBoolean("login", false)
        val error = json.optString("error").ifEmpty { null }
        val offset = json.optString("offset")
        return FeedPage(
            login = login,
            items = items,
            offset = offset,
            hasMore = json.optBoolean("hasMore", false) && offset.isNotEmpty(),
            error = error,
        )
    }

    private fun parseMe(json: JSONObject): MeInfo {
        if (!json.optBoolean("login", false)) {
            return MeInfo(login = false, error = json.optString("error").ifEmpty { null })
        }
        fun nullableStr(key: String): String {
            val v = json.opt(key)
            return if (v == null || v === JSONObject.NULL) "—" else v.toString()
        }
        return MeInfo(
            login = true,
            mid = json.optLong("mid"),
            uname = json.optString("uname"),
            face = json.optString("face"),
            level = json.optInt("level"),
            fans = nullableStr("fans"),
            following = nullableStr("following"),
            vip = json.optBoolean("vip"),
        )
    }

    internal fun imageUrl(path: String): String =
        if (path.startsWith("/")) "http://127.0.0.1:$port$path" else path

    private fun parseView(json: JSONObject): VideoInfo {
        val owner = optObj(json, "owner") ?: JSONObject()
        val stat = optObj(json, "stat") ?: JSONObject()
        val pages = ArrayList<VideoPart>()
        val pa = json.optJSONArray("pages")
        if (pa != null) for (i in 0 until pa.length()) {
            val o = pa.optJSONObject(i) ?: continue
            pages.add(VideoPart(o.optLong("cid"), o.optInt("page"), o.optString("part"), o.optLong("duration")))
        }
        return VideoInfo(
            bvid = json.optString("bvid"),
            aid = json.optLong("aid"),
            cid = json.optLong("cid"),
            title = json.optString("title"),
            cover = json.optString("cover"),
            desc = json.optString("desc"),
            duration = json.optInt("duration"),
            pubdate = json.optLong("pubdate"),
            upName = owner.optString("name"),
            upMid = owner.optLong("mid"),
            upFace = owner.optString("face"),
            views = stat.optLong("view"),
            danmaku = stat.optLong("danmaku"),
            replies = stat.optLong("reply"),
            likes = stat.optLong("like"),
            coins = stat.optLong("coin"),
            favs = stat.optLong("favorite"),
            shares = stat.optLong("share"),
            pages = pages,
        )
    }

    private fun parseStream(json: JSONObject): StreamInfo {
        val accept = ArrayList<String>()
        val acceptQn = ArrayList<Int>()
        val labels = json.optJSONArray("accept")
        val qns = json.optJSONArray("acceptQn")
        if (labels != null) for (i in 0 until labels.length()) accept.add(labels.optString(i))
        if (qns != null) for (i in 0 until qns.length()) acceptQn.add(qns.optInt(i))
        val backups = ArrayList<String>()
        val ba = json.optJSONArray("backups")
        if (ba != null) for (i in 0 until ba.length()) {
            val u = ba.optString(i)
            if (u.isNotEmpty()) backups.add(u)
        }
        return StreamInfo(json.optString("url"), backups, json.optInt("quality"), accept, acceptQn, json.optBoolean("login"))
    }

    private fun parseRelated(arr: JSONArray?): List<RelatedItem> {
        val items = ArrayList<RelatedItem>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val bvid = o.optString("bvid")
            if (bvid.isEmpty()) continue
            items.add(
                RelatedItem(
                    bvid = bvid,
                    title = o.optString("title"),
                    cover = o.optString("cover"),
                    dur = o.optString("dur"),
                    up = o.optString("up"),
                    views = o.optString("views"),
                    danmaku = o.optString("danmaku"),
                    date = o.optString("date"),
                )
            )
        }
        return items
    }

    private fun parseReplies(json: JSONObject): ReplyPage =
        ReplyPage(
            items = parseComments(json.optJSONArray("items")),
            total = json.optLong("total"),
            next = json.optString("next"),
            isEnd = json.optBoolean("isEnd", true),
            limited = json.optBoolean("limited"),
        )

    private fun parseReplySub(json: JSONObject): ReplySubPage {
        val items = ArrayList<CommentReply>()
        val arr = json.optJSONArray("items")
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            items.add(parseReply(o))
        }
        return ReplySubPage(items, json.optLong("total"), json.optInt("page"), json.optBoolean("isEnd", true), json.optBoolean("limited"))
    }

    private fun parseComments(arr: JSONArray?): List<CommentItem> {
        val items = ArrayList<CommentItem>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isEmpty()) continue
            val reps = ArrayList<CommentReply>()
            val ra = o.optJSONArray("replies")
            if (ra != null) for (j in 0 until ra.length()) {
                val r = ra.optJSONObject(j) ?: continue
                reps.add(parseReply(r))
            }
            items.add(
                CommentItem(
                    id = id,
                    name = o.optString("name"),
                    face = o.optString("face"),
                    text = o.optString("text"),
                    time = o.optString("time"),
                    likes = o.optLong("likes"),
                    rcount = o.optLong("rcount"),
                    replies = reps,
                )
            )
        }
        return items
    }

    private fun parseReply(o: JSONObject): CommentReply = CommentReply(
        name = o.optString("name"),
        face = o.optString("face"),
        text = o.optString("text"),
        time = o.optString("time"),
        likes = o.optLong("likes"),
    )

    companion object {
        private fun optObj(json: JSONObject, key: String): JSONObject? {
            val v = json.opt(key)
            return if (v is JSONObject) v else null
        }

        internal fun getJson(url: String, timeoutMs: Int = 20_000): JSONObject {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("Accept", "application/json")
            try {
                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val text = if (stream == null) "" else BufferedInputStream(stream).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(text.ifEmpty { "{}" })
                if (code >= 400) {
                    throw IllegalStateException(json.optString("error").ifEmpty { "接口返回 $code" })
                }
                return json
            } finally {
                conn.disconnect()
            }
        }
    }
}

/** 回调式 Repository 的协程挂起桥接，供页面内顺序重试与轮询使用。 */
private suspend fun <T> awaitRepo(invoke: ((Result<T>) -> Unit) -> Unit): Result<T> =
    suspendCancellableCoroutine { cont ->
        invoke { r -> if (cont.isActive) cont.resume(r) }
    }

suspend fun HomeRepository.searchAwait(q: String, page: Int): Result<SearchPage> =
    awaitRepo { search(q, page, it) }

suspend fun HomeRepository.loginQrAwait(): Result<LoginQr> =
    awaitRepo { loginQr(it) }

suspend fun HomeRepository.loginPollAwait(key: String): Result<LoginPoll> =
    awaitRepo { loginPoll(key, it) }

suspend fun HomeRepository.viewAwait(bvid: String): Result<VideoInfo> =
    awaitRepo { view(bvid, it) }

suspend fun HomeRepository.playurlAwait(bvid: String, cid: Long, qn: Int = 0): Result<StreamInfo> =
    awaitRepo { playurl(bvid, cid, qn, it) }

suspend fun HomeRepository.relatedAwait(bvid: String): Result<List<RelatedItem>> =
    awaitRepo { related(bvid, it) }

suspend fun HomeRepository.repliesAwait(bvid: String, sort: Int, offset: String): Result<ReplyPage> =
    awaitRepo { replies(bvid, sort, offset, it) }

suspend fun HomeRepository.replySubAwait(bvid: String, root: String, pn: Int): Result<ReplySubPage> =
    awaitRepo { replySub(bvid, root, pn, it) }

suspend fun HomeRepository.danmakuAwait(cid: Long): Result<List<DanmakuItem>> =
    awaitRepo { danmaku(cid, it) }

/** 封面图内存缓存与后台解码，避免每次重组都重新请求 /api/img。 */
object CoverLoader {
    private val cache = LruCache<String, ImageBitmap>(4_000_000)
    private val io: ExecutorService = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    fun load(url: String, repo: HomeRepository, onLoaded: (ImageBitmap?) -> Unit) {
        if (url.isEmpty()) {
            onLoaded(null)
            return
        }
        val cached = synchronized(cache) { cache.get(url) }
        if (cached != null) {
            onLoaded(cached)
            return
        }
        io.execute {
            val bitmap: Bitmap? = try {
                val conn = URL(repo.imageUrl(url)).openConnection() as HttpURLConnection
                conn.connectTimeout = 12_000
                conn.readTimeout = 12_000
                try {
                    BufferedInputStream(conn.inputStream).use { BitmapFactory.decodeStream(it) }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Throwable) {
                null
            }
            val image = bitmap?.asImageBitmap()
            if (image != null) synchronized(cache) { cache.put(url, image) }
            main.post { onLoaded(image) }
        }
    }

    fun clear() {
        synchronized(cache) { cache.evictAll() }
    }
}
