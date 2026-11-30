package com.honeyday.app.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.File
import kotlin.math.max

/**
 * Kullanıcının galeriden seçtiği ana sayfa görseli. Görsel küçültülüp uygulamanın özel
 * klasörüne kopyalanır; internete gönderilmez ve izin gerektirmez (Photo Picker).
 */
object HeaderImageStore {
    private const val MAX_PX = 1080

    fun file(context: Context) = File(context.filesDir, "header_image.jpg")

    fun save(context: Context, uri: Uri) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width; val h = info.size.height
            val scale = MAX_PX.toFloat() / max(w, h)
            if (scale < 1f) decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        file(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    fun load(context: Context): Bitmap? = file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

    fun clear(context: Context) { file(context).delete() }
}
