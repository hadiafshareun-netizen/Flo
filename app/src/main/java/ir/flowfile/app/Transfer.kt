package ir.flowfile.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class TFile(val key: String, val mb: Float, val icon: ImageVector, val color: Color)

fun sizeText(mb: Float) = if (mb >= 1024) "%.2f GB".format(mb / 1024) else "%.0f MB".format(mb)

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    val c = LocalC.current
    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.text,
            modifier = Modifier.align(Alignment.CenterStart).clip(CircleShape).clickable { onBack() }.padding(6.dp))
        Text(title, color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

/** نمایش طراحی صفحه‌ی انتقال. فعلاً داده‌ها نمونه‌ی نمایشی هستند و بعداً به موتور انتقال واقعی وصل می‌شوند. */
@Composable
fun TransferScreen(isSend: Boolean, onBack: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    val files = remember {
        listOf(
            TFile("f1", 1228f, Icons.Rounded.PlayArrow, Blue),
            TFile("f2", 480f, Icons.Rounded.Image, Cyan),
            TFile("f3", 92f, Icons.Rounded.MusicNote, Purple))
    }
    val total = files.sumOf { it.mb.toDouble() }.toFloat()
    val speed = 12.5f
    var sent by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(paused) {
        while (!paused && sent < total) { delay(100); sent = minOf(total, sent + 5f) }
    }
    var start = 0f; var idx = files.size - 1
    run { var acc = 0f
        for ((i, f) in files.withIndex()) { if (sent < acc + f.mb) { idx = i; start = acc; return@run }; acc += f.mb }
        start = total - files.last().mb }
    val cur = files[idx]
    val curP = ((sent - start) / cur.mb).coerceIn(0f, 1f)
    val totalP = (sent / total).coerceIn(0f, 1f)
    val finished = sent >= total
    val sec = ((total - sent) / speed).toInt()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar(if (isSend) tr["sending"] else tr["receiving"], onBack)
        FCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(c.card2), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Smartphone, null, tint = Cyan, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(tr["nearby"], color = c.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Green)); Spacer(Modifier.width(5.dp))
                        Text(tr["connected"], color = Green, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(cur.color),
                            contentAlignment = Alignment.Center) { Icon(cur.icon, null, tint = Color.White) }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(tr[cur.key], color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(tr.n(sizeText(cur.mb)), color = c.sub, fontSize = 12.sp)
                        }
                    }
                    Text(if (finished) tr["done"] else tr["sending"] + "...", color = Cyan, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 10.dp))
                }
                // دایره: درصد کل انتقال (همه‌ی فایل‌ها)
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                        val sw = 11.dp.toPx()
                        drawArc(c.card2, 0f, 360f, false, style = Stroke(sw))
                        drawArc(Brush.sweepGradient(listOf(Cyan, Blue, Purple, Cyan)), -90f, 360f * totalP, false,
                            style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text(tr.n("${(totalP * 100).toInt()}%"), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, null, tint = Cyan, modifier = Modifier.size(20.dp))
                Text(tr.n("12.5 MB/s"), color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.Schedule, null, tint = Purple, modifier = Modifier.size(20.dp))
                val eta = if (finished) "—" else if (sec >= 60) tr["eta_min"].format(sec / 60 + 1) else tr["eta_sec"].format(sec.coerceAtLeast(1))
                Text(tr.n(eta), color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            // نوار: درصد همین فایل
            Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(c.card2)) {
                Box(Modifier.fillMaxWidth(curP).fillMaxHeight().clip(CircleShape).background(MainBrush))
            }
            Text(tr.n("${sizeText((sent - start).coerceAtLeast(0f).coerceAtMost(cur.mb))} / ${sizeText(cur.mb)}"),
                color = c.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradBtn(SendBrush, Modifier.weight(1f), { if (finished) onBack() else paused = !paused }) {
                    Spacer(Modifier.weight(1f))
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, tint = Color.White)
                    Text(if (finished) tr["back"] else if (paused) tr["resume"] else tr["pause"], color = Color.White,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                    Spacer(Modifier.weight(1f))
                }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).border(1.dp, c.line, RoundedCornerShape(22.dp))
                    .clickable { onBack() }.padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    Text(tr["cancel"], color = c.sub, fontWeight = FontWeight.Medium) }
            }
        }
        Spacer(Modifier.height(12.dp))
        FCard(Modifier.fillMaxWidth()) {
            Text(tr["queue"], color = c.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            files.forEachIndexed { i, f ->
                if (i > idx) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(f.color.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center) { Icon(f.icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr[f.key], color = c.text, fontSize = 14.sp)
                            Text(tr.n(sizeText(f.mb)), color = c.sub, fontSize = 12.sp)
                        }
                        Icon(Icons.Rounded.Schedule, null, tint = c.sub)
                    }
                }
            }
        }
    }
}

@Composable
fun TransfersScreen() {
    val c = LocalC.current
    val tr = LocalTr.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(tr["transfers"], color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        FCard(Modifier.fillMaxWidth()) {
            Text(tr["no_hist"], color = c.text, fontWeight = FontWeight.Bold)
            Text(tr["demo"], color = c.sub, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            listOf("f1" to 1228f, "f2" to 480f, "f3" to 92f).forEach { (k, mb) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Green)
                    Spacer(Modifier.width(10.dp))
                    Column { Text(tr[k], color = c.text, fontSize = 14.sp); Text(tr.n(sizeText(mb)), color = c.sub, fontSize = 12.sp) }
                }
            }
        }
    }
}
