package com.pilil.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HOT = listOf("机械臂", "关东煮", "芙莉莲", "城市夜行", "海钓", "义乌 七天", "手搓咖啡机", "秦岭 纪录片")

@Composable
fun SearchScreen(
    repo: HomeRepository,
    hazeState: HazeState,
    dark: Boolean,
    query: String,
    submitNonce: Int,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    onScroll: (Int, Int) -> Unit,
    onPickQuery: (String) -> Unit,
    onToast: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val p = palette(dark)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf(emptyList<HomeItem>()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var numPages by remember { mutableIntStateOf(1) }
    var totalResults by remember { mutableIntStateOf(0) }
    var seq by remember { mutableIntStateOf(0) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var clearHistConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset }
            .collect { now ->
                val dy = now - last
                last = now
                onScroll(now, dy)
            }
    }

    suspend fun searchWithRetry(q: String, targetPage: Int): Result<SearchPage> {
        var lastErr: Throwable? = null
        for (i in 0 until 3) {
            val r = repo.searchAwait(q, targetPage)
            if (r.isSuccess && r.getOrThrow().items.isNotEmpty()) return r
            lastErr = r.exceptionOrNull()
            if (i == 2) return r
            delay(700L + i * 500L)
        }
        return Result.failure(lastErr ?: IllegalStateException("搜索失败"))
    }

    suspend fun run(immediate: Boolean, q: String) {
        val my = ++seq
        loading = true
        loadingMore = false
        page = 1
        error = null
        if (immediate) results = emptyList()
        searchWithRetry(q, 1).onSuccess { res ->
            if (my != seq) return
            results = res.items.filter { it.bvid.isNotEmpty() }
            numPages = res.numPages.coerceAtLeast(1)
            totalResults = res.numResults.toInt()
            AppStore.rememberSearch(q)
        }.onFailure { e ->
            if (my != seq) return
            error = e.message ?: "搜索失败，请稍后再试"
            results = emptyList()
        }
        if (my == seq) loading = false
    }

    // 输入防抖 420ms
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            ++seq
            results = emptyList()
            error = null
            loading = false
            loadingMore = false
            return@LaunchedEffect
        }
        delay(420L)
        run(false, q)
    }

    // 提交（回车 / 点热词历史）立即发起
    LaunchedEffect(submitNonce) {
        if (submitNonce <= 0) return@LaunchedEffect
        val q = query.trim()
        if (q.isNotEmpty()) run(true, q)
    }

    LaunchedEffect(retryNonce) {
        if (retryNonce <= 0) return@LaunchedEffect
        val q = query.trim()
        if (q.isNotEmpty()) run(true, q)
    }

    suspend fun loadMore(q: String) {
        if (loadingMore || page >= numPages) return
        val my = seq
        loadingMore = true
        repo.searchAwait(q, page + 1).onSuccess { res ->
            if (my != seq) return
            val seen = results.map { it.bvid }.toSet()
            results = results + res.items.filter { it.bvid.isNotEmpty() && it.bvid !in seen }
            page += 1
            numPages = res.numPages.coerceAtLeast(page)
        }.onFailure {
            if (my == seq) onToast("加载更多失败，稍后再试")
        }
        if (my == seq) loadingMore = false
    }

    if (clearHistConfirm) {
        ConfirmDialog(
            title = "清空搜索历史？",
            text = "清空后无法恢复。",
            ok = "清空",
            dark = dark,
            onCancel = { clearHistConfirm = false },
            onConfirm = {
                clearHistConfirm = false
                AppStore.clearSearch()
                onToast("已清空搜索历史")
            },
        )
    }

    val q = query.trim()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .hazeSource(state = hazeState, inputSharing = HazeInputSharing.Auto),
        contentPadding = PaddingValues(
            top = (statusBarHeightDp + 64).dp,
            bottom = (navBarHeightDp + 36).dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (q.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.cardBg)
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("搜索历史", color = p.inkDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (AppStore.searchHistory.isNotEmpty()) {
                            Icon(
                                PiliIcons.Trash,
                                contentDescription = "清空搜索历史",
                                tint = p.inkDim,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { clearHistConfirm = true },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (AppStore.searchHistory.isEmpty()) {
                        Text("暂无搜索历史", color = p.inkDim, fontSize = 12.sp)
                    } else {
                        FlowChips(AppStore.searchHistory, p) { picked -> onPickQuery(picked) }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.cardBg)
                        .padding(14.dp),
                ) {
                    Text("大家都在搜", color = p.inkDim, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    FlowChips(HOT, p, onPickQuery)
                }
            }
        } else if (loading && results.isEmpty() && error == null) {
            item {
                Text("正在搜索「$q」…", color = p.inkDim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
            items(5) { ResultSkeleton(p.fill) }
        } else if (error != null && results.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(PiliIcons.Search, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(error ?: "搜索失败", color = p.inkDim, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "重试",
                        color = Pink,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { retryNonce += 1 },
                    )
                }
            }
        } else {
            item {
                val count = if (totalResults >= results.size) totalResults else results.size
                if (count > 0) Text("找到 $count 个结果", color = p.inkDim, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
            }
            if (results.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(PiliIcons.Search, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("没有找到「$q」相关内容", color = p.inkDim, fontSize = 13.sp)
                        Spacer(Modifier.height(16.dp))
                        FlowChips(HOT.take(4), p, onPickQuery)
                    }
                }
            } else {
                items(results, key = { it.bvid }) { item ->
                    SearchResultRow(item, repo, p, onOpenVideo)
                }
                item {
                    if (page < numPages) {
                        Text(
                            if (loadingMore) "正在加载…" else "加载更多",
                            color = p.link,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !loadingMore) {
                                    scope.launch { loadMore(q) }
                                }
                                .padding(vertical = 14.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowChips(labels: List<String>, p: PiliPalette, onPick: (String) -> Unit) {
    val rows = labels.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { label ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(p.fill)
                            .clickable { onPick(label) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = p.ink,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    item: HomeItem,
    repo: HomeRepository,
    p: PiliPalette,
    onOpenVideo: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardBg)
            .clickable { onOpenVideo(item.bvid) }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(108.dp, 68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(p.fill),
        ) {
            RemoteImage(item.cover, repo, Modifier.fillMaxSize())
            if (item.dur.isNotEmpty()) {
                Text(
                    item.dur,
                    color = Color.White,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = p.ink, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            val meta = buildString {
                append(item.up)
                if (item.views.isNotEmpty()) append(" · ").append(item.views)
            }
            Text(meta, color = p.inkDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ResultSkeleton(fill: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fill.copy(alpha = 0.35f))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(108.dp, 68.dp).clip(RoundedCornerShape(8.dp)).background(fill))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(fill))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(0.6f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(fill))
        }
    }
}
