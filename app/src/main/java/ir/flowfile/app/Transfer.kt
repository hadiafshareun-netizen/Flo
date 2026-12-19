package ir.flowfile.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

private fun iconFor(name: String): Pair<ImageVector, Color> {
    val e = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (e) {
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Rounded.PlayArrow to Blue
        "jpg", "jpeg", "png", "gif", "webp", "heic" -> Icons.Rounded.Image to Cyan
        "mp3", "m4a", "wav", "flac", "ogg", "aac" -> Icons.Rounded.MusicNote to Purple
        "zip", "rar", "7z", "tar", "gz" -> Icons.Rounded.Archive to Color(0xFFFFA000)
        "apk" -> Icons.Rounded.Android to Green
        else -> Icons.Rounded.Description to Color(0xFFFF4D67)
    }
}

@Composable
fun TransfersScreen(eng: Engine) {
    val c = LocalC.current
    val tr = LocalTr.current
    val fa = tr.rtl
    val list = eng.transfers.toList()
    val lastBatch = list.maxOfOrNull { it.batch } ?: 0
    val cur = list.filter { it.batch == lastBatch }
    val total = cur.sumOf { it.size }
    val done = cur.sumOf { if (it.status == 2) it.size else minOf(it.sent, it.size) }
    val active = cur.any { it.status <= 1 }
    val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else if (cur.isNotEmpty() && !active) 1f else 0f

    // سرعت: میانگین بایت‌های منتقل‌شده در هر ثانیه
    var speed by remember { mutableLongStateOf(0L) }
    val doneNow by rememberUpdatedState(list.sumOf { it.sent })
    LaunchedEffect(Unit) {
        var last = doneNow
        while (true) {
            delay(1000)
            val n = doneNow
            speed = (n - last).coerceAtLeast(0); last = n
        }
    }
    val remain = (total - done).coerceAtLeast(0)
    val sec = if (speed > 0) remain / speed else 0

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(tr["transfers"], color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) {
            Text(if (fa) "هنوز انتقالی انجام نشده. بعد از اتصال، فایل‌ها را از صفحه «خانه» بفرستید."
                 else "No transfers yet. After connecting, send files from Home.", color = c.sub, fontSize = 14.sp)
            return@Column
        }
        FCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (active) (if (fa) "در حال انتقال..." else "Transferring...")
                         else (if (fa) "انتقال کامل شد" else "Transfer complete"),
                        color = Cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(tr.n("${fmtSize(done)} / ${fmtSize(total)}"), color = c.sub, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp))
                    if (active) {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null, tint = Cyan, modifier = Modifier.size(18.dp))
                            Text(tr.n("%.1f MB/s".format(Locale.US, speed / 1048576f)), color = c.text, fontSize = 14.sp,
                                modifier = Modifier.padding(start = 4.dp))
                        }
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = Purple, modifier = Modifier.size(18.dp))
                            val eta = if (speed <= 0) "—" else if (sec >= 60) {
                                if (fa) "حدود ${sec / 60 + 1} دقیقه" else "~${sec / 60 + 1} min"
                            } else { if (fa) "حدود ${maxOf(sec, 1)} ثانیه" else "~${maxOf(sec, 1)} sec" }
                            Text(tr.n(eta), color = c.text, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                // دایره: پیشرفت کل فایل‌های این دسته
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                        val sw = 11.dp.toPx()
                        drawArc(c.card2, 0f, 360f, false, style = Stroke(sw))
                        drawArc(Brush.sweepGradient(listOf(Cyan, Blue, Purple, Cyan)), -90f, 360f * p, false,
                            style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text(tr.n("${(p * 100).toInt()}%"), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list.reversed(), key = { it.uid }) { t ->
                val (icon, col) = iconFor(t.name)
                val fp = if (t.size > 0) (t.sent.toFloat() / t.size).coerceIn(0f, 1f) else if (t.status == 2) 1f else 0f
                FCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(col),
                            contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.name, color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                            val dir = if (t.outgoing) (if (fa) "ارسال به " else "To ") else (if (fa) "دریافت از " else "From ")
                            Text(tr.n("${fmtSize(t.size)} • $dir${t.peer}"), color = c.sub, fontSize = 12.sp, maxLines = 1)
                        }
                        if (t.status <= 1) {
                            if (t.outgoing) Icon(if (t.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, tint = Cyan,
                                modifier = Modifier.clip(CircleShape).clickable { eng.togglePause(t) }.padding(6.dp))
                            Icon(Icons.Rounded.Close, null, tint = c.sub,
                                modifier = Modifier.clip(CircleShape).clickable { eng.cancel(t) }.padding(6.dp))
                        } else {
                            val (txt, tc) = when (t.status) {
                                2 -> (if (fa) "انجام شد" else "Done") to Green
                                3 -> (if (fa) "ناموفق" else "Failed") to Color(0xFFFF4D67)
                                else -> (if (fa) "لغو شد" else "Cancelled") to c.sub
                            }
                            Text(txt, color = tc, fontSize = 12.sp)
                        }
                    }
                    if (t.status <= 1) {
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.card2)) {
                            Box(Modifier.fillMaxWidth(fp).fillMaxHeight().clip(CircleShape).background(MainBrush))
                        }
                        Text(tr.n("${fmtSize(t.sent)} / ${fmtSize(t.size)}" + if (t.paused) (if (fa) "  (مکث)" else "  (paused)") else ""),
                            color = c.sub, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}
