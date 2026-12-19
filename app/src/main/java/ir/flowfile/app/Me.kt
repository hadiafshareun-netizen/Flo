package ir.flowfile.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MeScreen(st: AppState) {
    val c = LocalC.current
    val tr = LocalTr.current
    val ctx = LocalContext.current
    var dialog by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) st.setPhoto(uri)
    }
    val soon = { Toast.makeText(ctx, tr["soon"], Toast.LENGTH_SHORT).show() }
    val shown = st.name.ifBlank { tr["user"] }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(tr["me"], color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(12.dp))
        FCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { picker.launch("image/*") }) {
                    Avatar(st, 84.dp)
                    Box(Modifier.align(Alignment.BottomEnd).size(28.dp).clip(CircleShape).background(Cyan),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CameraAlt, tr["change_photo"], tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.clickable { dialog = "name" }) {
                    Text(shown, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(tr["my_phone"], color = c.sub, fontSize = 13.sp)
                    Text("● " + tr["ready"], color = Green, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MenuRow(Icons.Rounded.Smartphone, tr["my_devices"], "", soon)
        MenuRow(Icons.Rounded.History, tr["history"], "", soon)
        MenuRow(Icons.Rounded.FolderOpen, tr["received_files"], "", soon)
        MenuRow(Icons.Rounded.Security, tr["privacy"], "", soon)
        MenuRow(Icons.Rounded.Language, tr["language"], tr[st.lang]) { dialog = "lang" }
        MenuRow(Icons.Rounded.LightMode, tr["theme"], tr[st.theme]) { dialog = "theme" }
        MenuRow(Icons.Rounded.Info, tr["about"], "") { dialog = "about" }
        Spacer(Modifier.height(8.dp))
        val eng = remember { Engine.get(ctx) }
        var si by remember { mutableStateOf<StorageInfo?>(null) }
        val doneCount = eng.transfers.count { it.status == 2 }
        LaunchedEffect(doneCount) { si = withContext(Dispatchers.IO) { readStorage(ctx) } }
        FCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storage, null, tint = Cyan, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(tr["storage"], color = c.text, fontWeight = FontWeight.Bold)
                    val x = si
                    if (x != null) {
                        Text(tr.n("${fmtSize(x.used)} ${tr["of"]} ${fmtSize(x.total)}") + (if (tr.rtl) " پر است" else " used"),
                            color = c.sub, fontSize = 12.sp)
                        Text(tr.n((if (tr.rtl) "آزاد: " else "Free: ") + fmtSize(x.free) + "  •  FlowFile: " + fmtSize(x.app)),
                            color = c.sub, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val frac = si?.let { if (it.total > 0) it.used.toFloat() / it.total else 0f } ?: 0f
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.card2)) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0.01f, 1f)).fillMaxHeight().clip(CircleShape).background(SendBrush)) }
        }
    }
    when (dialog) {
        "name" -> {
            var v by remember { mutableStateOf(st.name) }
            AlertDialog(onDismissRequest = { dialog = "" }, containerColor = c.card,
                title = { Text(tr["name"], color = c.text) },
                text = { Column {
                    OutlinedTextField(v, { v = it.take(24) }, singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.text, unfocusedTextColor = c.text))
                    Text(tr["name_hint"], color = c.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) } },
                confirmButton = { TextButton({ st.updateName(v); dialog = "" }) { Text(tr["ok"], color = Cyan) } })
        }
        "lang" -> Choice(tr["language"], listOf("fa" to tr["fa"], "en" to tr["en"]), st.lang,
            { st.updateLang(it); dialog = "" }) { dialog = "" }
        "theme" -> Choice(tr["theme"], listOf("dark" to tr["dark"], "light" to tr["light"], "auto" to tr["auto"]),
            st.theme, { st.updateTheme(it); dialog = "" }) { dialog = "" }
        "about" -> AlertDialog(onDismissRequest = { dialog = "" }, containerColor = c.card,
            title = { Text(tr["about"], color = c.text) }, text = { Text(tr["about_text"], color = c.sub) },
            confirmButton = { TextButton({ dialog = "" }) { Text(tr["close"], color = Cyan) } })
    }
}

@Composable
fun Choice(title: String, opts: List<Pair<String, String>>, sel: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    val c = LocalC.current
    AlertDialog(onDismissRequest = onClose, containerColor = c.card, title = { Text(title, color = c.text) },
        text = { Column {
            opts.forEach { (k, label) ->
                Row(Modifier.fillMaxWidth().clickable { onPick(k) }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(k == sel, { onPick(k) }, colors = RadioButtonDefaults.colors(selectedColor = Cyan))
                    Text(label, color = c.text, modifier = Modifier.padding(start = 8.dp))
                }
            } } },
        confirmButton = {})
}

@Composable
fun MenuRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    val c = LocalC.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(c.card)
        .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.card2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Cyan) }
        Spacer(Modifier.width(12.dp))
        Text(title, color = c.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, color = c.sub, fontSize = 13.sp)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.sub)
    }
}
