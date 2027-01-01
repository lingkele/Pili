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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun MeScreen(
    repo: HomeRepository,
    hazeState: HazeState,
    dark: Boolean,
    me: MeInfo,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    onScroll: (Int, Int) -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    val p = palette(dark)
    val listState = rememberLazyListState()
    var logoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset }
            .collect { now ->
                val dy = now - last
                last = now
                onScroll(now, dy)
            }
    }
    if (logoutConfirm) {
        ConfirmDialog(
            title = "退出当前账号？",
            text = "退出后将无法同步收藏、历史与稍后再看。",
            ok = "退出登录",
            dark = dark,
            onCancel = { logoutConfirm = false },
            onConfirm = { logoutConfirm = false; onLogout() },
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.cardBg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF9AA3AE), Color(0xFF6F7A86)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (me.login && me.face.isNotEmpty()) {
                            RemoteImage(me.face, repo, Modifier.fillMaxSize())
                        } else {
                            Icon(PiliIcons.User, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        if (me.login) {
                            Text(
                                "LV${me.level}",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 2.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFFFB7299))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (me.login) me.uname else "还没有登录",
                            color = p.ink,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        val bio = if (me.login) {
                            (if (me.vip) "大会员 · " else "") + if (me.mid > 0) "UID ${me.mid}" else ""
                        } else "登录后可同步关注、收藏与观看进度"
                        Text(bio, color = p.inkDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (me.login) p.fill else Pink)
                            .clickable { if (me.login) logoutConfirm = true else onLogin() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            if (me.login) "退出" else "登录",
                            color = if (me.login) p.ink else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (!me.login) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.fill)
                            .clickable(onClick = onLogin)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("扫码登录", color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("用哔哩哔哩手机客户端扫一扫，安全快捷", color = p.inkDim, fontSize = 10.sp)
                        }
                        Text("去登录", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatCell(if (me.login) me.following else "—", "关注", p)
                    StatCell(if (me.login) me.fans else "—", "粉丝", p)
                    StatCell(if (me.login) me.likes else "—", "获赞", p)
                }
            }
        }
        item {
            Text("常用功能", color = p.inkDim, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.cardBg)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val cells = listOf(
                    Triple("历史", PiliIcons.History, "history"),
                    Triple("收藏", PiliIcons.Star, "fav"),
                    Triple("下载", PiliIcons.Download, "download"),
                    Triple("稍后看", PiliIcons.Bookmark, "later"),
                )
                cells.forEach { (label, icon, key) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (key == "history" && AppStore.recent.isNotEmpty()) {
                                    onToast("向下滚动查看最近观看")
                                } else if (!me.login) {
                                    onLogin()
                                } else {
                                    onToast("$label：与 B 站账号同步的能力还在开发中")
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(p.fill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = p.ink, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(label, color = p.ink, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("最近观看", color = p.inkDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (AppStore.recent.isNotEmpty()) {
                    Text(
                        "清空",
                        color = p.link,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { AppStore.clearRecent(); onToast("已清空最近观看") },
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.cardBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                val recent = AppStore.recent.take(6)
                if (recent.isEmpty()) {
                    Text(
                        "播放过的视频会出现在这里",
                        color = p.inkDim,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 26.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    recent.forEachIndexed { index, h ->
                        if (index > 0) Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenVideo(h.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp, 56.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(p.fill),
                            ) {
                                RemoteImage(h.cover, repo, Modifier.fillMaxSize())
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.title, color = p.ink, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                val meta = buildString {
                                    if (h.pos > 0) append("看到 ").append(fmtClock(h.pos))
                                    else append("刚刚看过")
                                    if (h.up.isNotEmpty()) append(" · ").append(h.up)
                                }
                                Text(meta, color = p.inkDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.cardBg),
            ) {
                SettingRow(PiliIcons.Folder, "我的收藏夹", if (me.login) "已同步" else "登录后可见", p) {
                    if (!me.login) onLogin() else onToast("收藏夹：与 B 站账号同步的能力还在开发中")
                }
                DividerLine(p)
                SettingRow(PiliIcons.Heart, "关注的人", if (me.login) me.following else "未登录", p) {
                    if (!me.login) onLogin() else onToast("关注列表：与 B 站账号同步的能力还在开发中")
                }
                DividerLine(p)
                SettingRow(PiliIcons.Gear, "设置", "播放、弹幕、外观", p, onOpenSettings)
            }
        }
        item {
            Text(
                "第三方客户端 · 与哔哩哔哩官方无关",
                color = p.inkDim,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, p: PiliPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = p.inkDim, fontSize = 11.sp)
    }
}

@Composable
internal fun SettingRow(
    icon: ImageVector,
    label: String,
    value: String,
    p: PiliPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = p.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = p.inkDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(4.dp))
        Icon(PiliIcons.Chev, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(15.dp))
    }
}

@Composable
internal fun DividerLine(p: PiliPalette) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(p.line))
}
