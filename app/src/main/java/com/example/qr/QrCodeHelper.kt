package com.example.qr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object QrCodeHelper {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val QR_PREFIX = "pulsechat:code:"

    fun generateUserCodeFromUid(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        return buildString(6) {
            for (i in 0 until 6) {
                val idx = (digest[i].toInt() and 0xFF) % CODE_ALPHABET.length
                append(CODE_ALPHABET[idx])
            }
        }
    }

    fun buildQrPayload(userCode: String): String = "$QR_PREFIX${userCode.uppercase()}"

    fun parseQrCodePayload(raw: String): String? {
        val trimmed = raw.trim()
        val candidate = if (trimmed.startsWith(QR_PREFIX, ignoreCase = true)) {
            trimmed.substring(QR_PREFIX.length).trim()
        } else {
            trimmed
        }.uppercase()
        return candidate.takeIf { it.matches(Regex("^[A-Z0-9]{6}$")) }
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    suspend fun decodeQrFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Unable to read selected image")
            val original = stream.use { BitmapFactory.decodeStream(it) }
                ?: error("Invalid image file")

            val maxDim = 900
            val bitmap = if (original.width > maxDim || original.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height)
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * ratio).toInt().coerceAtLeast(1),
                    (original.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                original
            }

            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = MultiFormatReader().decode(binaryBitmap)
            parseQrCodePayload(result.text)
                ?: error("QR code does not contain a valid 6-character PulseChat code")
        }
    }

    fun shareUserCode(context: Context, displayName: String, userCode: String) {
        val shareText = "Add me on PulseChat!\nName: $displayName\nUser Code: $userCode"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PulseChat Friend Code")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share User Code"))
    }
}
