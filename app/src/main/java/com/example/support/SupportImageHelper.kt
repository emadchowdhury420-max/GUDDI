package com.example.support

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object SupportImageHelper {
    private const val MAX_DIMENSION_PX = 800
    private const val MAX_ENCODED_BYTES = 260_000

    suspend fun encodeScreenshotUri(context: Context, uri: Uri): Result<EncodedSupportAttachment> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
                val fileName = resolveDisplayName(context, uri) ?: "screenshot_${System.currentTimeMillis()}.jpg"

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: throw IllegalStateException("Unable to read selected screenshot.")

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw IllegalStateException("Selected file is not a valid image.")
                }

                val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while ((maxSide / sampleSize) > MAX_DIMENSION_PX * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: throw IllegalStateException("Selected file is not a valid image.")

                val scaled = scaleDownIfNeeded(rawBitmap, MAX_DIMENSION_PX)
                if (scaled !== rawBitmap) rawBitmap.recycle()

                val jpegBytes: ByteArray = try {
                    var quality = 82
                    var encoded: ByteArray
                    do {
                        ByteArrayOutputStream().use { baos ->
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                            encoded = baos.toByteArray()
                        }
                        quality -= 12
                    } while (encoded.size > MAX_ENCODED_BYTES && quality >= 30)
                    encoded
                } finally {
                    scaled.recycle()
                }

                if (jpegBytes.size > 320_000) {
                    throw IllegalStateException("Screenshot is too large even after compression. Choose a smaller image.")
                }

                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                if (base64.length > 440_000) {
                    throw IllegalStateException("Screenshot encoded size exceeds limit.")
                }

                EncodedSupportAttachment(
                    fileName = fileName.take(150),
                    mimeType = if (mimeType.length <= 80) "image/jpeg" else "image/jpeg",
                    byteSize = jpegBytes.size,
                    base64Data = base64
                )
            }
        }

    fun encodeBitmapToBase64(bitmap: Bitmap, maxDim: Int = 800): String {
        val scaled = scaleDownIfNeeded(bitmap, maxDim)
        val jpegBytes = ByteArrayOutputStream().use { baos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            baos.toByteArray()
        }
        return Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
    }

    fun decodeBase64ToBitmap(base64Data: String): Bitmap? {
        if (base64Data.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
