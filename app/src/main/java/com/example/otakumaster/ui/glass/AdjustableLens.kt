package com.example.otakumaster.ui.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.LayoutDirection
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.runtimeShaderEffect

/**
 * Backdrop 的 lens 只提供色散和景深开关。自定义档按圆角边缘距离计算位移，
 * 通过 uniform 连续控制镜头方向和分色距离，滑动时复用同一个着色器。
 */
internal fun BackdropEffectScope.adjustableLens(
    corners: RoundedCornerShape, band: Float, displacement: Float, depth: Float, dispersion: Float
) {
    if (band <= 0f || displacement <= 0f) return
    padding = (padding - band).coerceAtLeast(0f)
    val limit = size.minDimension / 2f
    val ltr = layoutDirection == LayoutDirection.Ltr
    val tl = corners.topStart.toPx(size, this).coerceAtMost(limit)
    val tr = corners.topEnd.toPx(size, this).coerceAtMost(limit)
    val bl = corners.bottomStart.toPx(size, this).coerceAtMost(limit)
    val br = corners.bottomEnd.toPx(size, this).coerceAtMost(limit)
    runtimeShaderEffect("OtakuAdjustableLens", AdjustableLensShader, "image") {
        setFloatUniform("extent", size.width / 2f, size.height / 2f)
        setFloatUniform("insetPx", padding)
        if (ltr) setFloatUniform("radii", tl, tr, bl, br)
        else setFloatUniform("radii", tr, tl, br, bl)
        setFloatUniform("optics", band, displacement, depth, dispersion)
    }
}

private const val AdjustableLensShader = """
uniform shader image;
uniform float2 extent;
uniform float insetPx;
uniform float4 radii;
uniform float4 optics;

half4 main(float2 pixel) {
    float2 p = pixel - extent - float2(insetPx);
    float2 pair = p.y < 0.0 ? radii.xy : radii.zw;
    float r = p.x < 0.0 ? pair.x : pair.y;
    float2 d = abs(p) - extent;
    float2 q = d + float2(r);
    float inside = r - length(max(q, float2(0.0))) - min(max(q.x, q.y), 0.0);
    if (inside >= optics.x) return image.eval(pixel);

    float2 corner = max(d + float2(min(1.5 * r, min(extent.x, extent.y))), float2(0.0));
    float2 axis = d.x > d.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float2 normal = sign(p) * (length(corner) > 0.001 ? normalize(corner) : axis);
    float2 direction = normal + optics.z * p / max(length(p), 0.001);
    float t = clamp(1.0 - inside / optics.x, 0.0, 1.0);
    float amount = optics.y * (1.0 - sqrt(max(0.0, 1.0 - t*t)));
    float2 shift = direction * (amount / max(length(direction), 0.001));
    float2 base = pixel - shift;
    half4 c = image.eval(base);
    if (optics.w <= 0.0) return c;
    float2 uv = clamp(p / extent, float2(-1.0), float2(1.0));
    float2 split = shift * (optics.w * uv.x * uv.y);
    half4 a = image.eval(base - split);
    half4 b = image.eval(base + split);
    half4 mid = image.eval(base - split * 0.5);
    half4 endColor = image.eval(base + split * 0.5);
    return half4((a.r + mid.r + c.r * 0.25) / 2.25,
                 (mid.g + 2.0 * c.g + endColor.g) * 0.25,
                 (b.b + endColor.b + c.b * 0.25) / 2.25,
                 (a.a + b.a + mid.a + endColor.a + c.a) * 0.2);
}
"""
