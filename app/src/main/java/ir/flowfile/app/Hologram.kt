package ir.flowfile.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlin.math.*

private class P3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun rot(ax: Float, ay: Float, az: Float) {
        var c = cos(ax); var s = sin(ax)
        val y1 = y * c - z * s; val z1 = y * s + z * c; y = y1; z = z1
        c = cos(ay); s = sin(ay)
        val x2 = x * c + z * s; val z2 = -x * s + z * c; x = x2; z = z2
        c = cos(az); s = sin(az)
        val x3 = x * c - y * s; val y3 = x * s + y * c; x = x3; y = y3
    }
}

private class Cam(val cx: Float, val cy: Float, val r: Float, val tilt: Float) {
    var depth = 0f
    var scale = 1f
    fun pr(p: P3): Offset {
        val ct = cos(tilt); val st = sin(tilt)
        val y1 = p.y * ct - p.z * st
        val z1 = p.y * st + p.z * ct
        depth = z1
        scale = 1f / (1f - z1 * 0.22f)
        return Offset(cx + p.x * scale * r, cy + y1 * scale * r)
    }
}

/** هولوگرام سه‌بعدی: حلقه‌های گردان، کره‌ی نقطه‌ای، پایه‌ی نورانی و آرم برنامه در مرکز.
 *  state: 0 آماده، 1 در حال جست‌وجو / انتظار / اتصال، 2 متصل */
@Composable
fun Hologram(state: Int, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "holo")
    val tS = inf.animateFloat(0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "t")
    val accent = if (state == 2) Green else Cyan
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { drawHolo(tS.value, accent, state) }
        Image(
            painterResource(R.drawable.logo), null,
            Modifier.fillMaxHeight(0.30f).aspectRatio(1f)
                .graphicsLayer { translationY = -sin(tS.value * 4f) * 6.dp.toPx() - 6.dp.toPx() }
                .clip(RoundedCornerShape(24)),
        )
    }
}

private fun DrawScope.drawHolo(t: Float, accent: Color, state: Int) {
    val w = size.width; val h = size.height
    val cx = w / 2f; val cy = h * 0.44f
    val r = min(w * 0.40f, h * 0.36f)
    val cam = Cam(cx, cy, r, 0.42f)
    val tmp = P3()

    // --- پایه‌ی نورانی
    val baseY = cy + r * 1.28f
    val ry = r * 0.30f
    drawOval(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), Offset(cx, baseY), r * 1.3f),
        Offset(cx - r * 1.3f, baseY - ry * 1.3f), Size(r * 2.6f, ry * 2.6f))
    for (i in 1..4) {
        val rr = r * (0.35f + i * 0.25f)
        drawOval(accent.copy(alpha = 0.55f - i * 0.1f), Offset(cx - rr, baseY - rr * 0.30f), Size(rr * 2, rr * 0.6f),
            style = Stroke(2f))
    }
    // نقطه‌های چرخان روی پایه
    for (i in 0 until 36) {
        val a = t * 2f + i * (2f * PI.toFloat() / 36f)
        val rr = r * 1.35f
        val px = cx + cos(a) * rr; val py = baseY + sin(a) * rr * 0.30f
        val front = (sin(a) + 1f) / 2f
        drawCircle(accent.copy(alpha = 0.25f + 0.6f * front), 2.2f + 1.6f * front, Offset(px, py))
    }
    // موج گسترشونده
    if (state == 1) {
        for (k in 0 until 2) {
            val ph = ((t / (2f * PI.toFloat()) * 5f) + k * 0.5f) % 1f
            val rr = r * (0.3f + 1.2f * ph)
            drawOval(accent.copy(alpha = (1f - ph) * 0.7f), Offset(cx - rr, baseY - rr * 0.30f), Size(rr * 2, rr * 0.6f),
                style = Stroke(3f))
        }
    }
    // --- ستون نور
    val cone = Path().apply {
        moveTo(cx - r * 0.55f, baseY); lineTo(cx + r * 0.55f, baseY)
        lineTo(cx + r * 0.18f, cy); lineTo(cx - r * 0.18f, cy); close()
    }
    drawPath(cone, Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.28f)), cy, baseY))

    // --- درخشش مرکز
    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Purple.copy(alpha = 0.25f), Color.Transparent),
        Offset(cx, cy), r * 0.9f), r * 0.9f, Offset(cx, cy))

    // --- کره‌ی نقطه‌ای (فیبوناچی)
    val n = 150
    val gold = (PI * (3.0 - sqrt(5.0))).toFloat()
    for (i in 0 until n) {
        val yy = 1f - (i / (n - 1f)) * 2f
        val rad = sqrt(1f - yy * yy)
        val th = gold * i
        tmp.x = cos(th) * rad * 0.92f; tmp.y = yy * 0.92f; tmp.z = sin(th) * rad * 0.92f
        tmp.rot(0f, t * 0.7f, 0f)
        val o = cam.pr(tmp)
        val d = ((cam.depth + 1f) / 2f).coerceIn(0f, 1f)
        drawCircle(accent.copy(alpha = 0.12f + 0.75f * d), (0.8f + 2.2f * d) * cam.scale, o)
    }

    // --- سه حلقه‌ی ژیروسکوپی
    val seg = 72
    val xs = FloatArray(seg + 1); val ys = FloatArray(seg + 1); val zs = FloatArray(seg + 1)
    for (k in 0 until 3) {
        val col = when (k) { 0 -> accent; 1 -> Blue; else -> Purple }
        val rad = 1.05f + 0.1f * k
        for (i in 0..seg) {
            val th = i * 2f * PI.toFloat() / seg
            tmp.x = cos(th) * rad; tmp.y = sin(th) * rad; tmp.z = 0f
            when (k) {
                0 -> tmp.rot(0f, t, 0f)
                1 -> tmp.rot(1.5708f + 0.4f * sin(t), t * 0.7f, 0f)
                else -> tmp.rot(0.9f, -t * 1.1f + 1f, 0.6f)
            }
            val o = cam.pr(tmp)
            xs[i] = o.x; ys[i] = o.y; zs[i] = cam.depth
        }
        for (i in 0 until seg) {
            val d = (((zs[i] + zs[i + 1]) / 2f + 1.3f) / 2.6f).coerceIn(0f, 1f)
            drawLine(col.copy(alpha = 0.15f + 0.85f * d), Offset(xs[i], ys[i]), Offset(xs[i + 1], ys[i + 1]),
                strokeWidth = 1.5f + 2.5f * d)
        }
    }

    // --- دو گوشی که دور هولوگرام می‌چرخند
    for (k in 0 until 2) {
        val a = t * 2f + k * PI.toFloat()
        tmp.x = cos(a) * 1.35f; tmp.y = -0.15f + 0.12f * sin(a * 2f); tmp.z = sin(a) * 1.35f
        val o = cam.pr(tmp)
        val d = ((cam.depth + 1.5f) / 3f).coerceIn(0.3f, 1f)
        val col = if (k == 0) Cyan else Purple
        val rr = r * 0.13f * cam.scale
        if (state == 2) drawLine(Green.copy(alpha = 0.5f * d), o, Offset(cx, cy), 2.5f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.6f * d), Color.Transparent), o, rr * 2.2f), rr * 2.2f, o)
        drawCircle(col.copy(alpha = d), rr, o)
        drawRoundRect(Color.White.copy(alpha = d), Offset(o.x - rr * 0.32f, o.y - rr * 0.55f),
            Size(rr * 0.64f, rr * 1.1f), androidx.compose.ui.geometry.CornerRadius(rr * 0.12f))
    }
}
