package com.pilil.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputSharing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private val QUALITIES = listOf("1080P 高码率", "1080P", "720P", "自动")
private val DANMAKU_LEVELS = listOf("Lv.1 以上", "Lv.3 以上", "Lv.4 以上", "Lv.6 以上", "不限制")
private val BOOST_SPEEDS = listOf(2.0, 2.5, 3.0, 4.0)

@Composable
fun SettingsScreen(
    hazeState: HazeState,
    dark: Boolean,
    statusBarHeightDp: Int,
    navBarHeightDp: Int,
    loggedIn: Boolean,
    onScroll: (Int, Int) -> Unit,
    onDarkChanged: (Boolean) -> Unit,
    onToast: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val p = palette(dark)
    val listState = rememberLazyListState()
    var sheet by remember { mutableStateOf<ChoiceSheetData?>(null) }
    var confirm by remember { mutableStateOf<ConfirmData?>(null) }

    LaunchedEffect(Unit) {
        var last = 0
        snapshotFlow { listState.firstVisibleItemIndex * 1000 + listState.firstVisibleItemScrollOffset }
            .collect { now ->
                val dy = now - last
                last = now
                onScroll(now, dy)
            }
    }

    fun onToggle(key: String) {
        AppStore.toggleSetting(key)
        if (key == "dark" || key == "followSystem") onDarkChanged(AppStore.dark)
        val msg = when (key) {
            "dark" -> if (AppStore.dark) "深色模式已开启" else "深色模式已关闭"
            "followSystem" -> if (AppStore.followSystem) "已跟随系统外观" else "已关闭跟随系统"
            "danmaku" -> if (AppStore.danmaku) "弹幕已开启" else "弹幕已关闭"
            "autoplay" -> if (AppStore.autoplay) "已开启自动连播" else "已关闭自动连播"
            "wifiOnly" -> if (AppStore.wifiOnly) "仅 Wi-Fi 下缓存" else "移动网络也可缓存"
            "doubleTap" -> if (AppStore.doubleTap) "双击画面可暂停 / 继续" else "已关闭双击暂停"
            "boost" -> if (AppStore.boost) "长按画面即可加速" else "已关闭长按加速"
            "gestures" -> if (AppStore.gestures) "左右半屏滑动可调亮度 / 音量" else "已关闭滑动调节"
            "swipePages" -> if (AppStore.swipePages) "左右滑动可切换页面" else "已关闭滑动切换"
            "tabClickRefresh" -> if (AppStore.tabClickRefresh) "再次点击底栏将刷新" else "再次点击底栏回到顶部"
            else -> ""
        }
        if (msg.isNotEmpty()) onToast(msg)
    }

    fun onValue(key: String) {
        when (key) {
            "quality" -> sheet = ChoiceSheetData(
                "默认清晰度", null,
                QUALITIES.map { it to (it == AppStore.quality) },
            ) { picked ->
                AppStore.setSettingValue("quality", picked)
                onToast("默认清晰度：$picked")
            }
            "danmakuLevel" -> sheet = ChoiceSheetData(
                "屏蔽等级", "低于所选等级的弹幕将被隐藏",
                DANMAKU_LEVELS.map { it to (it == AppStore.danmakuLevel) },
            ) { picked ->
                AppStore.setSettingValue("danmakuLevel", picked)
                onToast("屏蔽等级：$picked")
            }
            "boostSpeed" -> sheet = ChoiceSheetData(
                "长按加速倍速", "长按画面时以该倍速播放，松手恢复",
                BOOST_SPEEDS.map { "${it.toFixed1()}×" to (AppStore.boostSpeed == it) },
            ) { picked ->
                AppStore.setSettingValue("boostSpeed", picked.dropLast(1).toDouble())
                onToast("长按加速：$picked")
            }
            "cache" -> confirm = ConfirmData(
                "清除 ${AppStore.cacheMB} MB 缓存？",
                "将清除封面与视频的临时缓存，不会影响收藏和历史。",
                "清除",
            ) {
                AppStore.clearCache()
                onToast("缓存已清除")
            }
            "about" -> sheet = ChoiceSheetData(
                "PiliL · 哔哩轻",
                "2.0.1 (compose)\n第三方哔哩哔哩客户端 · 极简设计提案\n与哔哩哔哩官方无关",
                listOf("检查更新" to false, "开源许可" to false),
            ) { picked ->
                onToast(if (picked == "检查更新") "已是最新版本" else "MIT License · 仅用于设计演示")
            }
        }
    }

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsGroup("外观", p) {
                ToggleRow("深色模式", PiliIcons.Moon, AppStore.dark, p) { onToggle("dark") }
                DividerLine(p)
                ToggleRow("跟随系统", PiliIcons.Clock, AppStore.followSystem, p) { onToggle("followSystem") }
            }
        }
        item {
            SettingsGroup("播放", p) {
                SettingRow(PiliIcons.Monitor, "默认清晰度", AppStore.quality, p) { onValue("quality") }
                DividerLine(p)
                ToggleRow("自动连播", PiliIcons.Autoplay, AppStore.autoplay, p) { onToggle("autoplay") }
                DividerLine(p)
                ToggleRow("仅 Wi-Fi 下缓存", PiliIcons.Download, AppStore.wifiOnly, p) { onToggle("wifiOnly") }
            }
        }
        item {
            SettingsGroup("弹幕", p) {
                ToggleRow("显示弹幕", PiliIcons.Comment, AppStore.danmaku, p) { onToggle("danmaku") }
                DividerLine(p)
                SettingRow(PiliIcons.Tune, "屏蔽等级", AppStore.danmakuLevel, p) { onValue("danmakuLevel") }
            }
        }
        item {
            SettingsGroup("手势", p) {
                ToggleRow("双击画面暂停 / 继续", PiliIcons.Play, AppStore.doubleTap, p) { onToggle("doubleTap") }
                DividerLine(p)
                ToggleRow("长按画面加速", PiliIcons.Bolt, AppStore.boost, p) { onToggle("boost") }
                DividerLine(p)
                SettingRow(PiliIcons.Clock, "加速倍速", "${AppStore.boostSpeed.toFixed1()}×", p) { onValue("boostSpeed") }
                DividerLine(p)
                ToggleRow("滑动调亮度 / 音量", PiliIcons.Tune, AppStore.gestures, p) { onToggle("gestures") }
            }
        }
        item {
            SettingsGroup("导航", p) {
                ToggleRow("左右滑动切换页面", PiliIcons.Chev, AppStore.swipePages, p) { onToggle("swipePages") }
                DividerLine(p)
                ToggleRow("再次点击底栏刷新", PiliIcons.History, AppStore.tabClickRefresh, p) { onToggle("tabClickRefresh") }
            }
        }
        item {
            SettingsGroup("存储与关于", p) {
                SettingRow(PiliIcons.Folder, "清除缓存", "${AppStore.cacheMB} MB", p) { onValue("cache") }
                DividerLine(p)
                SettingRow(PiliIcons.Info, "关于 PiliL", "2.0.1", p) { onValue("about") }
            }
        }
        if (loggedIn) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE5484D).copy(alpha = if (dark) 0.18f else 0.08f))
                        .clickable {
                            confirm = ConfirmData(
                                "退出当前账号？",
                                "退出后将无法同步收藏、历史与稍后再看。",
                                "退出登录",
                                onLogout,
                            )
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("退出登录", color = Color(0xFFE5484D), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        item {
            Text(
                "第三方客户端 · 与哔哩哔哩官方无关",
                color = p.inkDim,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
    }

    val curSheet = sheet
    if (curSheet != null) {
        ChoiceSheet(curSheet, dark) { sheet = null }
    }
    val curConfirm = confirm
    if (curConfirm != null) {
        ConfirmDialog(
            title = curConfirm.title,
            text = curConfirm.text,
            ok = curConfirm.ok,
            dark = dark,
            onCancel = { confirm = null },
            onConfirm = { confirm = null; curConfirm.onConfirm() },
        )
    }
}

private fun Double.toFixed1(): String = String.format(java.util.Locale.US, "%.1f", this)

@Composable
private fun SettingsGroup(title: String, p: PiliPalette, content: @Composable () -> Unit) {
    Column {
        Text(title, color = p.inkDim, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.cardBg),
        ) { content() }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    icon: ImageVector,
    on: Boolean,
    p: PiliPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = p.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        val track by animateColorAsState(if (on) Pink else p.fill, label = "track")
        Box(
            modifier = Modifier
                .size(40.dp, 23.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(track),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .padding(2.dp)
                    .size(19.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

internal data class ChoiceSheetData(
    val title: String,
    val note: String?,
    val items: List<Pair<String, Boolean>>,
    val onPick: (String) -> Unit,
)

@Composable
internal fun ChoiceSheet(data: ChoiceSheetData, dark: Boolean, onDismiss: () -> Unit) {
    val p = palette(dark)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(p.cardBg)
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.7f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .clickable(enabled = false) {}
                .padding(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Text(data.title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (data.note != null) {
                Spacer(Modifier.height(6.dp))
                Text(data.note, color = p.inkDim, fontSize = 11.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.height(14.dp))
            data.items.forEach { (label, active) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Pink.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { data.onPick(label); onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = if (active) Pink else p.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (active) Icon(PiliIcons.Check, contentDescription = null, tint = Pink, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "取消",
                color = p.inkDim,
                fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss).padding(vertical = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal data class ConfirmData(
    val title: String,
    val text: String,
    val ok: String,
    val onConfirm: () -> Unit,
)

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    ok: String,
    dark: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val p = palette(dark)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onCancel),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(p.cardBg)
                .clickable(enabled = false) {}
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(text, color = p.inkDim, fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "取消",
                    color = p.inkDim,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable(onClick = onCancel).padding(horizontal = 14.dp, vertical = 6.dp),
                )
                Text(
                    ok,
                    color = Color(0xFFE5484D),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(onClick = onConfirm).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}
