package ir.flowfile.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Avatar(st: AppState, size: androidx.compose.ui.unit.Dp) {
    val ph = st.photo
    Box(Modifier.size(size).clip(CircleShape).background(MainBrush), contentAlignment = Alignment.Center) {
        if (ph != null) Image(ph, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

@Composable
fun HomeScreen(st: AppState, onSend: () -> Unit, onRecv: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("FlowFile", color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(tr["app"], color = c.text, fontSize = 15.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(8.dp).clip(CircleShape).background(Green))
            Spacer(Modifier.width(5.dp))
            Text(tr["net_ok"], color = Green, fontSize = 11.sp)
            Spacer(Modifier.width(10.dp))
            Avatar(st, 40.dp)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Radar() }
        Text(tr["ready"], color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(tr["ready_sub"], color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 16.dp))
        BigAction(SendBrush, Icons.Rounded.ArrowUpward, tr["send"], tr["send_sub"], onSend)
        Spacer(Modifier.height(10.dp))
        BigAction(RecvBrush, Icons.Rounded.ArrowDownward, tr["recv"], tr["recv_sub"], onRecv)
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun BigAction(brush: androidx.compose.ui.graphics.Brush, icon: androidx.compose.ui.graphics.vector.ImageVector,
              title: String, sub: String, onClick: () -> Unit) {
    GradBtn(brush, Modifier.fillMaxWidth(), onClick) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White)
    }
}

@Composable
fun Radar() {
    val t by rememberInfiniteTransition(label = "r").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "t")
    val d = LocalDensity.current
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            for (i in 0 until 4) {
                val p = (t + i / 4f) % 1f
                drawCircle(Cyan.copy(alpha = (1f - p) * 0.55f), maxR * (0.2f + 0.8f * p), style = Stroke(2f))
            }
            val a = center + Offset(-maxR * 0.5f, maxR * 0.4f)
            val b = center + Offset(maxR * 0.55f, -maxR * 0.5f)
            drawLine(Cyan.copy(alpha = 0.7f), a, center, 4f)
            drawLine(Purple.copy(alpha = 0.7f), center, b, 4f)
            drawCircle(Blue.copy(alpha = 0.35f), maxR * 0.17f, a); drawCircle(Blue, maxR * 0.13f, a)
            drawCircle(Purple.copy(alpha = 0.35f), maxR * 0.17f, b); drawCircle(Purple, maxR * 0.13f, b)
        }
        Image(painterResource(R.drawable.logo), null, Modifier.size(84.dp).clip(CircleShape))
        val off = 0.dp
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val r = maxWidth / 2
            Icon(Icons.Rounded.Smartphone, null, tint = Color.White, modifier = Modifier
                .absoluteOffset(r - r * 0.5f - 12.dp + off, r + r * 0.4f - 12.dp).size(24.dp))
            Icon(Icons.Rounded.TabletMac, null, tint = Color.White, modifier = Modifier
                .absoluteOffset(r + r * 0.55f - 12.dp, r - r * 0.5f - 12.dp).size(24.dp))
        }
    }
}
