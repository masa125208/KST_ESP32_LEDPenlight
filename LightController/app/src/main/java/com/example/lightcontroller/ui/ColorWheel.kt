package com.example.lightcontroller.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.lightcontroller.ui.theme.AppOutline
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

fun rgbColor(rgb: Int) = Color(0xFF000000.toInt() or rgb)

fun hsToRgb(h: Float, s: Float): Int =
    android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 359.99f), s.coerceIn(0f, 1f), 1f)) and 0xFFFFFF

fun rgbToHs(rgb: Int): Pair<Float, Float> {
    val a = FloatArray(3)
    android.graphics.Color.colorToHSV(0xFF000000.toInt() or rgb, a)
    return a[0] to a[1]
}

/** 角度=色相、中心からの距離=鮮やかさ(明度は常に最大)。タップ/ドラッグで色を指定。 */
@Composable
fun ColorWheel(
    rgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var hs by remember { mutableStateOf(rgbToHs(rgb)) }
    LaunchedEffect(rgb) {
        if (hsToRgb(hs.first, hs.second) != (rgb and 0xFFFFFF)) hs = rgbToHs(rgb)
    }
    val currentOnChange by rememberUpdatedState(onColorChange)
    val currentEnabled by rememberUpdatedState(enabled)

    Canvas(
        modifier
            .aspectRatio(1f)
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun update(pos: Offset) {
                        val r = size.width / 2f
                        val d = pos - Offset(r, size.height / 2f)
                        val ang = ((Math.toDegrees(atan2(d.y, d.x).toDouble()) + 360.0) % 360.0).toFloat()
                        val s = (d.getDistance() / r).coerceIn(0f, 1f)
                        hs = ang to s
                        currentOnChange(hsToRgb(ang, s))
                    }
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    down.consume()
                    update(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        ev.changes.forEach { if (it.pressed) { update(it.position); it.consume() } }
                        if (ev.changes.none { it.pressed }) break
                    }
                }
            }
    ) {
        val r = size.minDimension / 2f
        val hues = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { rgbColor(hsToRgb(it % 360f, 1f)) }
        drawCircle(Brush.sweepGradient(hues), radius = r)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), radius = r), radius = r)
        drawCircle(AppOutline, radius = r, style = Stroke(1.dp.toPx()))

        val a = Math.toRadians(hs.first.toDouble())
        val dist = hs.second * r
        val p = Offset(center.x + (cos(a) * dist).toFloat(), center.y + (sin(a) * dist).toFloat())
        drawCircle(Color.Black.copy(alpha = 0.35f), 15.dp.toPx(), p)
        drawCircle(Color.White, 11.dp.toPx(), p)
        drawCircle(rgbColor(hsToRgb(hs.first, hs.second)), 8.dp.toPx(), p)
    }
}
