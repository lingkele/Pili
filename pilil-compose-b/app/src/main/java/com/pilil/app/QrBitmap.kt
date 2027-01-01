package com.pilil.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import java.util.EnumMap

/** 纯 Compose 扫码登录二维码位图生成，替代 Web 版 qrcode.js canvas 绘制。 */
fun encodeQr(text: String, size: Int = 440): ImageBitmap? = try {
    val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
    hints[EncodeHintType.MARGIN] = 2
    hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
    val matrix = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    val black = android.graphics.Color.BLACK
    val white = android.graphics.Color.WHITE
    for (y in 0 until size) {
        for (x in 0 until size) {
            bitmap.setPixel(x, y, if (matrix.get(x, y)) black else white)
        }
    }
    bitmap.asImageBitmap()
} catch (_: Throwable) {
    null
}
