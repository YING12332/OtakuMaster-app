package com.example.otakumaster.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import java.io.File
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 只保存经解码验证的静态图片。使用独立文件名，写入失败时仍可读取上次的壁纸。 */
internal class HomeWallpaperStore(private val app: Context) {
    private val folder get() = File(app.filesDir, "home_wallpapers")
    private val validName = Regex("wallpaper_-?[0-9]+[.]webp")

    private fun decode(source: ImageDecoder.Source): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = min(2560.0 / maxOf(w, h), sqrt(4_000_000.0 / w / h))
            if (scale < 1.0) {
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    suspend fun read(name: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (name == null || !validName.matches(name)) return@withContext null
        try {
            decode(ImageDecoder.createSource(File(folder, name)))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Log.w("HomeWallpaper", "无法加载首页背景", error)
            null
        }
    }

    suspend fun importImage(uri: Uri): String = withContext(Dispatchers.IO) {
        require(uri.scheme == "content")
        val bitmap = decode(ImageDecoder.createSource(app.contentResolver, uri))
        try {
            check(folder.isDirectory || folder.mkdirs())
            val file = File.createTempFile("wallpaper_", ".webp", folder)
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 94, it)) }
                file.name
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        } finally {
            bitmap.recycle()
        }
    }

    // 只清理本应用生成的背景副本，绝不删除相册原图或使用存档中的任意路径。
    suspend fun pruneExcept(active: String?) = withContext(Dispatchers.IO) {
        folder.listFiles()?.forEach { file ->
            if (file.name != active && validName.matches(file.name)) file.delete()
        }
    }
}
