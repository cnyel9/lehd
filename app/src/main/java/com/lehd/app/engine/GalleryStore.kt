package com.lehd.app.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.util.Locale

data class HistoryItem(
    val uri: Uri,
    val name: String,
    val size: Long,
    val dateAdded: Long
)

/**
 * Simpan dan baca hasil upscale di galeri, folder Pictures/LevHD, via MediaStore.
 */
object GalleryStore {

    const val RELATIVE_DIR = "Pictures/LevHD"

    fun mimeFromName(name: String): String =
        when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/png"
        }

    fun save(context: Context, bytes: ByteArray, filename: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, mimeFromName(filename))
            put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_DIR)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Gagal menyimpan hasil ke galeri")
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Gagal menulis hasil ke galeri")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    fun listHistory(context: Context): List<HistoryItem> {
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("$RELATIVE_DIR/%")
        val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val items = mutableListOf<HistoryItem>()
        resolver.query(collection, projection, selection, args, sort)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                items.add(
                    HistoryItem(
                        uri = Uri.withAppendedPath(collection, id.toString()),
                        name = cursor.getString(nameIdx) ?: "",
                        size = cursor.getLong(sizeIdx),
                        dateAdded = cursor.getLong(dateIdx)
                    )
                )
            }
        }
        return items
    }
}
