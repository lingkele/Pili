package com.pilil.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** 扫码登录弹窗：走 /api/login/qr 与 /api/login/poll，二维码由 zxing 在 Compose 内绘制。 */
@Composable
fun LoginSheet(
    repo: HomeRepository,
    dark: Boolean,
    onDismiss: () -> Unit,
    onLoggedIn: () -> Unit,
) {
    val p = palette(dark)
    var qr by remember { mutableStateOf<LoginQr?>(null) }
    var qrBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var stateText by remember { mutableStateOf("正在生成二维码…") }
    var error by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableIntStateOf(0) }

    LaunchedEffect(generation) {
        qr = null
        qrBitmap = null
        error = null
        stateText = "正在生成二维码…"
        repo.loginQrAwait().onSuccess { result ->
            qr = result
            qrBitmap = encodeQr(result.url)
            stateText = "二维码已生成，等待扫码…"
        }.onFailure { e ->
            error = e.message ?: "二维码获取失败"
            stateText = ""
        }
    }

    val currentQr = qr
    if (currentQr != null && error == null) {
        LaunchedEffect(currentQr.key) {
            while (true) {
                delay(2000L)
                val r = repo.loginPollAwait(currentQr.key).getOrNull() ?: continue
                when (r.code) {
                    0 -> if (r.login) {
                        stateText = "登录成功，正在同步…"
                        onLoggedIn()
                        delay(500L)
                        onDismiss()
                        break
                    } else {
                        generation += 1
                        break
                    }
                    86090 -> stateText = "已扫码，请在手机上确认登录"
                    86038 -> {
                        stateText = "二维码已过期，正在重新生成…"
                        generation += 1
                        break
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(enabled = true, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(288.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(p.cardBg)
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.16f else 0.7f), RoundedCornerShape(20.dp))
                .clickable(enabled = false) {}
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("扫码登录", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("打开哔哩哔哩 App → 我的 → 扫一扫", color = p.inkDim, fontSize = 12.sp)
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .size(212.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    Image(
                        painter = BitmapPainter(bmp),
                        contentDescription = "登录二维码",
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                    )
                } else if (error != null) {
                    Text(error ?: "二维码获取失败", color = Color(0xFFB3261E), fontSize = 12.sp, textAlign = TextAlign.Center)
                } else {
                    Text("生成中…", color = Color(0xFF666666), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stateText, color = p.inkDim, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (error != null) {
                    Text(
                        "重试",
                        color = p.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { generation += 1 }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    "取消",
                    color = p.ink,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
