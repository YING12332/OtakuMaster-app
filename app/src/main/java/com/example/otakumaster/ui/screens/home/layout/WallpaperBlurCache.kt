package com.example.otakumaster.ui.screens.home.layout

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.Log
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 随当前壁纸释放。只保留一张已裁剪、已模糊的底图，主题遮罩仍由页面绘制。 */
internal class WallpaperBlurCache(private val source: Bitmap, private val percent: Int) {
    private val lock = Mutex()
    @Volatile private var cached: Bitmap? = null

    fun peek(size: IntSize): Bitmap? = cached?.takeIf { it.width == size.width && it.height == size.height }

    suspend fun render(size: IntSize): Bitmap? = lock.withLock {
        peek(size)?.let { return it }
        if (size.width <= 0 || size.height <= 0 || size.width.toLong() * size.height > 5_000_000L) return null
        cached = null
        try {
            withContext(Dispatchers.Default) { snapshot(size.width, size.height) }.also { cached = it }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: RuntimeException) {
            Log.w("Wallpaper", "设备不支持离屏模糊，保留实时效果", error)
            null
        }
    }

    private fun snapshot(width: Int, height: Int): Bitmap? {
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val dx = (width - source.width * scale) / 2
        val dy = (height - source.height * scale) / 2
        val radius = minOf(width, height) * percent.coerceIn(1, 100) * .001f
        val node = RenderNode("HomeWallpaper").apply {
            setPosition(0, 0, width, height)
            setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }
        val canvas = node.beginRecording()
        try {
            canvas.drawBitmap(source, null, RectF(dx, dy, width - dx, height - dy), Paint(Paint.FILTER_BITMAP_FLAG))
        } finally {
            node.endRecording()
        }
        val usage = HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 1, usage).use { reader ->
            val renderer = HardwareRenderer()
            try {
                renderer.setSurface(reader.surface)
                renderer.setContentRoot(node)
                renderer.isOpaque = false
                renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                reader.acquireNextImage()?.use { image ->
                    image.hardwareBuffer?.use { buffer ->
                        // wrapHardwareBuffer 持有独立引用，无需保持 ImageReader 或渲染器存活。
                        return Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB))
                    }
                }
                return null
            } finally {
                renderer.destroy()
                node.discardDisplayList()
            }
        }
    }
}
