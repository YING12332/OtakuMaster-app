package com.example.otakumaster.ui.screens.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.otakumaster.data.network.MAX_AVATAR_BYTES
import com.example.otakumaster.ui.glass.GlassAction
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

internal fun decodeAvatar(context: Context, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val size = info.size
        val factor = minOf(1f, 1600f / maxOf(size.width, size.height))
        decoder.setTargetSize((size.width * factor).roundToInt().coerceAtLeast(1),
            (size.height * factor).roundToInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

/** x、y 为裁剪中心在原图中的比例，预览与最终编码共用同一个像素区域。 */
internal data class AvatarCrop(val x: Float = .5f, val y: Float = .5f, val zoom: Float = 1f) {
    fun rect(bitmap: Bitmap): android.graphics.Rect {
        val side = (minOf(bitmap.width, bitmap.height) / zoom).roundToInt().coerceAtLeast(1)
        val left = (bitmap.width * x - side / 2f).roundToInt().coerceIn(0, bitmap.width - side)
        val top = (bitmap.height * y - side / 2f).roundToInt().coerceIn(0, bitmap.height - side)
        return android.graphics.Rect(left, top, left + side, top + side)
    }

    fun move(bitmap: Bitmap, pan: Offset, width: Float, scale: Float): AvatarCrop {
        val src = rect(bitmap)
        val ratio = src.width() / width
        val next = AvatarCrop((src.exactCenterX() - pan.x * ratio) / bitmap.width,
            (src.exactCenterY() - pan.y * ratio) / bitmap.height, (zoom * scale).coerceIn(1f, 5f))
        val bounds = next.rect(bitmap)
        return next.copy(x = bounds.exactCenterX() / bitmap.width, y = bounds.exactCenterY() / bitmap.height)
    }
}

internal fun encodeAvatar(bitmap: Bitmap, crop: AvatarCrop): ByteArray {
    val output = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(output).drawBitmap(bitmap, crop.rect(bitmap), android.graphics.Rect(0, 0, 256, 256),
        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    return ByteArrayOutputStream().use {
        check(output.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, it))
        check(it.size() <= MAX_AVATAR_BYTES)
        it.toByteArray()
    }
}

@Composable
internal fun AvatarEditor(bitmap: Bitmap, cancel: () -> Unit, save: (AvatarCrop) -> Unit) {
    var crop by remember(bitmap) { mutableStateOf(AvatarCrop()) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Dialog(onDismissRequest = cancel) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("裁剪头像", style = MaterialTheme.typography.titleLarge)
                    TextButton({ crop = AvatarCrop() }) { Text("重置") }
                }
                Text("拖动图片调整位置，双指或滑动下方滑块缩放。", style = MaterialTheme.typography.bodyMedium)
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(bitmap) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        crop = crop.move(bitmap, pan, size.width.toFloat(), zoom)
                    }
                }) {
                    val rect = crop.rect(bitmap)
                    drawImage(image, IntOffset(rect.left, rect.top), IntSize(rect.width(), rect.height()),
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
                    drawCircle(Color.White, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                }
                Slider(value = crop.zoom, onValueChange = { crop = crop.copy(zoom = it) }, valueRange = 1f..5f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassAction(cancel, Modifier.weight(1f), quiet = true) { Text("取消") }
                    GlassAction({ save(crop) }, Modifier.weight(1f)) { Text("保存头像") }
                }
            }
        }
    }
}
