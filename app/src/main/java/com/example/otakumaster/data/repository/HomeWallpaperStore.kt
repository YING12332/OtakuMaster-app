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
    companion object {
        val validName = Regex("wallpaper_-?[0-9]+[.]webp")
    }

    private fun decode(source: ImageDecoder.Source, maxEdge: Int = 2560): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = min(maxEdge.toDouble() / maxOf(w, h), sqrt(4_000_000.0 / w / h))
            if (scale < 1.0) {
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    suspend fun read(name: String?, thumbnail: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        if (name == null || !validName.matches(name)) return@withContext null
        try {
            decode(ImageDecoder.createSource(File(folder, name)), if (thumbnail) 384 else 2560)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            Log.w("HomeWallpaper", "无法加载首页背景", error)
            null
        }
    }

    suspend fun importImage(uri: Uri, recent: List<String>): String = withContext(Dispatchers.IO) {
        require(uri.scheme == "content")
        val bitmap = decode(ImageDecoder.createSource(app.contentResolver, uri))
        try {
            check(folder.isDirectory || folder.mkdirs())
            val file = File.createTempFile("wallpaper_", ".webp", folder)
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 94, it)) }
                // 比较应用生成的 WebP，重新从相册选同一张图也能沿用之前的参数。
                val duplicate = recent.firstOrNull { name ->
                    validName.matches(name) && sameImage(file, File(folder, name))
                }
                if (duplicate != null) file.delete()
                duplicate ?: file.name
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun sameImage(file: File, other: File): Boolean {
        if (!other.isFile || file.length() != other.length()) return false
        file.inputStream().use { a ->
            other.inputStream().use { b ->
                val left = ByteArray(8192)
                val right = ByteArray(8192)
                while (true) {
                    val n = a.read(left)
                    if (n != b.read(right)) return false
                    if (n < 0) return true
                    if (!left.contentEquals(right)) return false
                }
            }
        }
    }

    // 只清理本应用生成的背景副本，绝不删除相册原图或使用存档中的任意路径。
    suspend fun pruneExcept(retained: Set<String>) = withContext(Dispatchers.IO) {
        folder.listFiles()?.forEach { file ->
            if (file.name !in retained && validName.matches(file.name)) file.delete()
        }
    }
}
