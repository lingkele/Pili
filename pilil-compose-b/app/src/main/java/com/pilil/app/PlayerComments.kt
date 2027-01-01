package com.pilil.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private data class SubState(
    val items: List<CommentReply> = emptyList(),
    val page: Int = 0,
    val end: Boolean = false,
    val limited: Boolean = false,
    val loading: Boolean = false,
)

@Composable
fun CommentSection(
    repo: HomeRepository,
    bvid: String,
    upName: String,
    dark: Boolean,
    hazeState: HazeState,
    navBarHeightDp: Int,
    onRequireLogin: () -> Unit,
    onToast: (String) -> Unit,
) {
    val p = palette(dark)
    var sort by remember(bvid) { mutableStateOf(2) } // 2 热门，0 最新
    var items by remember(bvid) { mutableStateOf(emptyList<CommentItem>()) }
    val local = remember(bvid) { mutableStateListOf<CommentItem>() }
    var total by remember(bvid) { mutableStateOf(0L) }
    var next by remember(bvid) { mutableStateOf("") }
    var isEnd by remember(bvid) { mutableStateOf(true) }
    var limited by remember(bvid) { mutableStateOf(false) }
    var loading by remember(bvid) { mutableStateOf(true) }
    var loadingMore by remember(bvid) { mutableStateOf(false) }
    val expanded = remember(bvid) { mutableStateMapOf<String, SubState>() }
    var replyTarget by remember(bvid) { mutableStateOf<String?>(null) }
    var inputTitle by remember(bvid) { mutableStateOf<String?>(null) }

    fun adapt(list: List<CommentItem>): List<CommentItem> = list.map { c -> c.copy(up = c.name == upName) }

    fun loadFirst(s: Int) {
        loading = true
        isEnd = true
        repo.replies(bvid, s, "") { r ->
            r.onSuccess { page ->
                items = adapt(page.items)
                total = page.total
                next = page.next
                limited = page.limited
                isEnd = page.limited || page.isEnd || page.next.isEmpty()
                loading = false
            }.onFailure {
                loading = false
                onToast("评论加载失败，稍后再试")
            }
        }
    }

    fun loadMore() {
        if (loadingMore || isEnd || next.isEmpty()) return
        loadingMore = true
        repo.replies(bvid, sort, next) { r ->
            r.onSuccess { page ->
                val known = items.map { it.id }.toSet()
                items = items + adapt(page.items.filter { it.id !in known })
                next = page.next
                limited = page.limited
                isEnd = page.limited || page.isEnd || page.next.isEmpty() || page.items.isEmpty()
                total = page.total
                loadingMore = false
            }.onFailure {
                loadingMore = false
                onToast("加载评论失败，稍后再试")
            }
        }
    }

    fun loadSub(rootId: String, pn: Int) {
        val cur = expanded[rootId] ?: SubState()
        expanded[rootId] = cur.copy(loading = true)
        repo.replySub(bvid, rootId, pn) { r ->
            r.onSuccess { page ->
                val got = page.items.map { it.copy(up = it.name == upName) }
                val merged = if (pn <= 1) got else (expanded[rootId]?.items ?: emptyList()) + got
                expanded[rootId] = SubState(
                    items = merged,
                    page = pn,
                    limited = page.limited,
                    end = page.limited || page.isEnd || got.isEmpty(),
                    loading = false,
                )
                if (got.isEmpty() && pn == 1) expanded.remove(rootId)
            }.onFailure {
                expanded[rootId] = (expanded[rootId] ?: SubState()).copy(loading = false, end = true)
                onToast("回复加载失败，稍后再试")
            }
        }
    }

    LaunchedEffect(bvid, sort) { loadFirst(sort) }

    val shown = (local + items).let { all ->
        if (sort == 2) all.sortedByDescending { it.likes } else all
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
        contentPadding = PaddingValues(
            top = 10.dp,
            bottom = (navBarHeightDp + 24).dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf(2 to "热门", 0 to "最新").forEach { (s, label) ->
                    Text(
                        label,
                        color = if (sort == s) Pink else p.inkDim,
                        fontSize = 13.sp,
                        fontWeight = if (sort == s) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sort == s) Pink.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { if (sort != s) sort = s }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("共 ${fmtCount(total + local.size)} 条", color = p.inkDim, fontSize = 11.sp)
            }
        }
        if (loading) {
            item {
                Text("正在加载评论…", color = p.inkDim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 24.dp))
            }
        } else if (shown.isEmpty()) {
            item {
                Text("还没有评论，来抢沙发", color = p.inkDim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 24.dp))
            }
        }
        items(shown, key = { it.id }) { c ->
            val cid = "$bvid#${c.id}"
            val liked = AppStore.isCollected("cmtLikes", cid)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.cardBg)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CommentAvatar(repo, c.face, c.name, p)
                    Spacer(Modifier.width(9.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        if (c.up) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "UP",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Pink).padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                        if (c.mine) {
                            Spacer(Modifier.width(4.dp))
                            Text("我", color = Pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(c.text, color = p.ink, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.time, color = p.inkDim, fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { AppStore.toggleCollection("cmtLikes", cid) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (liked) "♥" else "♡", color = if (liked) Pink else p.inkDim, fontSize = 13.sp)
                        Spacer(Modifier.width(3.dp))
                        Text(fmtCount(c.likes + if (liked) 1 else 0), color = if (liked) Pink else p.inkDim, fontSize = 10.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "回复",
                        color = p.inkDim,
                        fontSize = 10.sp,
                        modifier = Modifier.clickable { replyTarget = c.id; inputTitle = "回复 @${c.name}" },
                    )
                }
                val st = expanded[c.id]
                if (st != null) {
                    Column(Modifier.padding(top = 8.dp)) {
                        st.items.forEach { r -> SubReplyRow(r, p) }
                        if (st.limited) {
                            Text(
                                "登录后可查看剩余回复",
                                color = Pink,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { onRequireLogin() }.padding(vertical = 6.dp),
                            )
                        } else if (!st.end) {
                            Text(
                                if (st.loading) "加载中…" else "查看更多回复",
                                color = Pink,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable(enabled = !st.loading) { loadSub(c.id, st.page + 1) }.padding(vertical = 6.dp),
                            )
                        }
                    }
                } else if (c.replies.isNotEmpty() || c.rcount > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "展开 ${fmtCount(maxOf(c.rcount, c.replies.size.toLong()))} 条回复",
                        color = p.link,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            expanded[c.id] = SubState(loading = true)
                            loadSub(c.id, 1)
                        },
                    )
                }
            }
        }
        item {
            when {
                limited -> Text(
                    "登录后可查看更多评论",
                    color = Pink,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onRequireLogin)
                        .padding(vertical = 14.dp),
                )
                !isEnd -> Text(
                    if (loadingMore) "正在加载…" else "加载更多评论",
                    color = p.link,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !loadingMore, onClick = ::loadMore)
                        .padding(vertical = 14.dp),
                )
                !loading -> Text(
                    "已经到底啦",
                    color = p.inkDim,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                )
            }
        }
    }

    val title = inputTitle
    if (title != null) {
        InputSheet(
            title = title,
            placeholder = "说点什么…",
            dark = dark,
            onCancel = { inputTitle = null },
            onSend = { text ->
                val target = replyTarget
                val now = System.currentTimeMillis()
                val comment = CommentItem(
                    id = "m$now",
                    name = "我",
                    face = "",
                    text = text,
                    time = "刚刚",
                    likes = 0,
                    rcount = 0,
                    replies = emptyList(),
                    mine = true,
                )
                if (target != null) {
                    val cur = expanded[target] ?: SubState()
                    expanded[target] = cur.copy(items = cur.items + CommentReply("我", "", text, "刚刚", 0))
                } else {
                    local.add(0, comment)
                    sort = 0
                }
                inputTitle = null
                replyTarget = null
                onToast("评论已记录（仅本地显示）")
            },
        )
    }
}

@Composable
private fun SubReplyRow(r: CommentReply, p: PiliPalette) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 6.dp)) {
        Text("${r.name}${if (r.up) " UP" else ""}", color = p.link, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(5.dp))
        Text(r.text, color = p.ink, fontSize = 11.sp, modifier = Modifier.weight(1f))
    }
    Text("${r.time} · 赞 ${r.likes}", color = p.inkDim, fontSize = 9.sp, modifier = Modifier.padding(start = 8.dp))
}

@Composable
private fun CommentAvatar(repo: HomeRepository, face: String, name: String, p: PiliPalette) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF7DE3C3), Color(0xFF3FBF9C)))),
        contentAlignment = Alignment.Center,
    ) {
        if (face.isNotEmpty()) {
            RemoteImage(face, repo, Modifier.fillMaxSize())
        } else {
            Text((name.firstOrNull() ?: '?').toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun InputSheet(
    title: String,
    placeholder: String,
    dark: Boolean,
    max: Int = 120,
    onCancel: () -> Unit,
    onSend: (String) -> Unit,
) {
    val p = palette(dark)
    var text by remember { mutableStateOf(TextFieldValue("")) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onCancel),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(p.cardBg)
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.7f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .clickable(enabled = false) {}
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Text(title, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.fill)
                    .padding(12.dp),
            ) {
                if (text.text.isEmpty()) {
                    Text(placeholder, color = p.inkDim, fontSize = 13.sp)
                }
                BasicTextField(
                    value = text,
                    onValueChange = { if (it.text.length <= max) text = it },
                    textStyle = TextStyle(color = p.ink, fontSize = 13.sp),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("取消", color = p.inkDim, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onCancel).padding(horizontal = 12.dp, vertical = 6.dp))
                Text(
                    "发送",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (text.text.isNotBlank()) Pink else p.fill)
                        .clickable(enabled = text.text.isNotBlank()) { onSend(text.text.trim()) }
                        .padding(horizontal = 20.dp, vertical = 7.dp),
                )
            }
        }
    }
}
