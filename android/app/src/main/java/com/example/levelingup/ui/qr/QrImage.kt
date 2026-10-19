// Draws your QR code (ZXing, reused from MorningRoutine) and shares it as a picture so you can print it.
package com.example.levelingup.ui.qr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File

object QrImage {
    /** Black-and-white QR bitmap. High error correction so a printed, creased code still scans. */
    fun bitmap(payload: String, sizePx: Int = 720): Bitmap? = try {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val m = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(m.width * m.height) { i -> if (m[i % m.width, i / m.width]) Color.BLACK else Color.WHITE }
        Bitmap.createBitmap(m.width, m.height, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, m.width, 0, 0, m.width, m.height) }
    } catch (e: Exception) {
        null
    }

    /** Opens the share sheet with the QR code as a PNG (send it to yourself, then print it). */
    fun share(context: Context, payload: String) {
        val bmp = bitmap(payload, 1200) ?: return
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "leveling-up-qr.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My Leveling Up wake-up QR code. Print it and stick it away from the bed.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share QR code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
