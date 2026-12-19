package ir.flowfile.app

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@Composable
fun Avatar(st: AppState, size: Dp) {
    val ph = st.photo
    Box(Modifier.size(size).clip(CircleShape).background(MainBrush), contentAlignment = Alignment.Center) {
        if (ph != null) Image(ph, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

@Composable
fun HomeScreen(st: AppState, eng: Engine, onOpenChat: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    val ctx = LocalContext.current

    // فهرست پیش‌نیازهای اتصال (مجوزها، وای‌فای، موقعیت، دوربین) که کاربر می‌تواند فعالشان کند
    var gate by remember { mutableStateOf<Pair<List<Need>, () -> Unit>?>(null) }
    fun withNeeds(needs: List<Need>, action: () -> Unit) { gate = needs to action }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r ->
        val txt = r.contents
        if (txt != null) eng.joinByQr(txt)
    }
    fun scan() {
        val o = ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt(if (tr.rtl) "بارکد گوشی گیرنده را اسکن کنید" else "Scan the receiver's QR code")
            .setBeepEnabled(false).setOrientationLocked(true).setCaptureActivity(PortraitCapture::class.java)
        scanner.launch(o)
    }
    val base = listOf(Need.PERMS, Need.WIFI, Need.LOCATION)
    gate?.let { g ->
        RequirementsDialog(g.first, onReady = { gate = null; g.second() }, onDismiss = { gate = null })
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) eng.sendFiles(uris)
    }

    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 1.03f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("FlowFile", color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(tr["app"], color = c.text, fontSize = 15.sp)
            }
            Spacer(Modifier.weight(1f))
            val label = when (eng.phase) {
                Engine.Phase.IDLE -> tr["ready"]
                Engine.Phase.HOSTING -> tr["waiting"]
                Engine.Phase.SEARCHING -> tr["searching"]
                Engine.Phase.CONNECTING -> tr["connecting"]
                Engine.Phase.CONNECTED -> tr["connected"]
            }
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (eng.phase == Engine.Phase.CONNECTED) Green else Yellow))
            Spacer(Modifier.width(5.dp))
            Text(label, color = c.sub, fontSize = 11.sp)
            Spacer(Modifier.width(10.dp))
            Avatar(st, 40.dp)
        }

        Hologram(
            when (eng.phase) { Engine.Phase.IDLE -> 0; Engine.Phase.CONNECTED -> 2; else -> 1 },
            Modifier.fillMaxWidth().height(if (eng.phase == Engine.Phase.IDLE || eng.phase == Engine.Phase.CONNECTED) 290.dp else 210.dp)
        )

        val title = when (eng.phase) {
            Engine.Phase.IDLE -> tr["ready"]
            Engine.Phase.HOSTING -> tr["waiting"]
            Engine.Phase.SEARCHING -> tr["searching"]
            Engine.Phase.CONNECTING -> tr["connecting"]
            Engine.Phase.CONNECTED -> tr["connected"]
        }
        StatusPill(title, eng.phase != Engine.Phase.CONNECTED && eng.phase != Engine.Phase.IDLE)
        Spacer(Modifier.height(10.dp))

        val note = eng.notice
        if (note != null) {
            Text(note, color = Yellow, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
        }

        when (eng.phase) {
            Engine.Phase.IDLE -> {
                Text(tr["ready_sub"], color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp))
                BigAction(SendBrush, Icons.Rounded.ArrowUpward, tr["join"], tr["join_sub"]) {
                    withNeeds(base) { eng.startJoin() }
                }
                Spacer(Modifier.height(10.dp))
                BigAction(RecvBrush, Icons.Rounded.ArrowDownward, tr["create"], tr["create_sub"]) {
                    withNeeds(base) { eng.startHost() }
                }
                Spacer(Modifier.height(10.dp))
                OutlineBtn(if (tr.rtl) "اتصال سریع با اسکن بارکد" else "Quick connect: scan QR code") {
                    withNeeds(listOf(Need.PERMS, Need.WIFI, Need.CAMERA)) { scan() }
                }
            }
            Engine.Phase.HOSTING -> {
                FCard(Modifier.fillMaxWidth()) {
                    val qr = eng.qrPayload
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (qr != null) {
                            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
                                QrCode(qr, Modifier.size(150.dp))
                            }
                            Text(if (tr.rtl) "بارکد را با گوشی فرستنده اسکن کنید" else "Scan this code with the sender phone",
                                color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        } else {
                            Text(if (tr.rtl) "در حال ساخت بارکد..." else "Creating QR code...", color = c.sub, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(tr["host_hint"], color = c.sub, fontSize = 13.sp)
                    Text(eng.thisDevice.ifBlank { "—" }, color = Cyan, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                OutlineBtn(tr["stop"]) { eng.stop() }
            }
            Engine.Phase.SEARCHING -> {
                if (eng.peers.isEmpty()) {
                    Text(tr["no_peers"], color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                }
                eng.peers.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                        .background(c.card).clickable { eng.connectTo(p) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        DeviceAvatar(44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = c.text, fontWeight = FontWeight.Bold)
                            if (p.isOwner) Text(tr["host_tag"], color = Green, fontSize = 12.sp)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.sub)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlineBtn(if (tr.rtl) "اسکن بارکد" else "Scan QR code") {
                    withNeeds(listOf(Need.PERMS, Need.WIFI, Need.CAMERA)) { scan() }
                }
                Spacer(Modifier.height(8.dp))
                GradBtn(SendBrush, Modifier.fillMaxWidth(), { eng.refresh() }) {
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.Refresh, null, tint = Color.White)
                    Text(tr["retry"], color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                OutlineBtn(tr["stop"]) { eng.stop() }
            }
            Engine.Phase.CONNECTING -> {
                Text(tr["connect_hint"], color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                OutlineBtn(tr["stop"]) { eng.stop() }
            }
            Engine.Phase.CONNECTED -> {
                FCard(Modifier.fillMaxWidth()) {
                    Text(tr["connected_to"], color = c.sub, fontSize = 12.sp)
                    Text(eng.members.joinToString("، "), color = Cyan, fontSize = 20.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(12.dp))
                BigAction(SendBrush, Icons.Rounded.ArrowUpward, tr["send_files"], tr["send_sub"]) {
                    picker.launch(arrayOf("*/*"))
                }
                Spacer(Modifier.height(10.dp))
                BigAction(RecvBrush, Icons.Rounded.ChatBubble, tr["open_chat"], tr["chat_note"]) { onOpenChat() }
                Spacer(Modifier.height(10.dp))
                OutlineBtn(tr["disconnect"]) { eng.stop() }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun StatusPill(text: String, animated: Boolean) {
    val a by rememberInfiniteTransition(label = "dots").animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.clip(shape).background(Color(0xFF0A1040))
                .border(1.5.dp, MainBrush, shape).padding(horizontal = 26.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Cyan, Blue, Purple).forEachIndexed { i, col ->
                    val al = if (animated) (if (i == 1) 1.3f - a else a) .coerceIn(0.3f, 1f) else 1f
                    Box(Modifier.size(10.dp).clip(CircleShape).background(col.copy(alpha = al)))
                }
            }
        }
    }
}

@Composable
fun OutlineBtn(text: String, onClick: () -> Unit) {
    val c = LocalC.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, c.line, RoundedCornerShape(22.dp))
        .clickable { onClick() }.padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = c.sub, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BigAction(brush: Brush, icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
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
