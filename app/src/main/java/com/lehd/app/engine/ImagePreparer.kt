package com.lehd.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.util.Locale

data class PreparedImage(
    val bytes: ByteArray,
    val filename: String,
    val mime: String
)

sealed class PrepareResult {
    data class Ok(val image: PreparedImage) : PrepareResult()
    data class Rejected(val message: String) : PrepareResult()
}

/**
 * Aturan format sama seperti web LeHD:
 * JPG/JPEG dan PNG lolos apa adanya; format lain yang bisa didecode Android
 * dikonversi ke JPG kualitas 92 latar putih; GIF dan SVG ditolak;
 * file hasil akhir di atas 6 MB ditolak dengan pesan batas 6 MB.
 */
object ImagePreparer {

    const val MAX_BYTES = 6 * 1024 * 1024

    const val FORMAT_MESSAGE =
        "Format ini tidak didukung. Yang didukung JPG/JPEG dan PNG, format gambar lain dikonversi ke JPG otomatis. GIF dan SVG tidak didukung."

    fun formatMb(bytes: Int): String {
        val mb = bytes / 1048576.0
        return String.format(Locale.US, "%.2f", mb).replace('.', ',')
    }

    fun sizeRejection(bytes: Int): String =
        "File ini ${formatMb(bytes)} MB, melebihi batas 6 MB dari pemrosesnya. Pakai gambar di bawah 6 MB ya."

    fun prepare(rawBytes: ByteArray, displayName: String, mimeType: String?): PrepareResult {
        val name = displayName.ifBlank { "gambar" }
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = (mimeType ?: mimeFromExt(ext)).lowercase(Locale.US)

        if (mime == "image/gif" || ext == "gif" || mime == "image/svg+xml" || ext == "svg") {
            return PrepareResult.Rejected(FORMAT_MESSAGE)
        }

        val prepared: PreparedImage = when {
            mime == "image/jpeg" || ext == "jpg" || ext == "jpeg" -> {
                val fixedName = if (ext == "jpg" || ext == "jpeg") name else "$name.jpg"
                PreparedImage(rawBytes, fixedName, "image/jpeg")
            }
            mime == "image/png" || ext == "png" -> {
                val fixedName = if (ext == "png") name else "$name.png"
                PreparedImage(rawBytes, fixedName, "image/png")
            }
            else -> {
                val bitmap = runCatching { BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) }
                    .getOrNull() ?: return PrepareResult.Rejected(FORMAT_MESSAGE)
                val jpgBytes = encodeJpgOnWhite(bitmap)
                bitmap.recycle()
                val base = name.replace(Regex("\\.[a-z0-9]+$", RegexOption.IGNORE_CASE), "")
                PreparedImage(jpgBytes, "$base.jpg", "image/jpeg")
            }
        }

        if (prepared.bytes.size > MAX_BYTES) {
            return PrepareResult.Rejected(sizeRejection(prepared.bytes.size))
        }
        return PrepareResult.Ok(prepared)
    }

    private fun encodeJpgOnWhite(src: Bitmap): ByteArray {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, 0f, 0f, null)
        val stream = ByteArrayOutputStream()
        out.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        out.recycle()
        return stream.toByteArray()
    }

    private fun mimeFromExt(ext: String): String = when (ext) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "bmp" -> "image/bmp"
        "avif" -> "image/avif"
        "ico" -> "image/x-icon"
        else -> "application/octet-stream"
    }
}
