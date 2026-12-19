package ir.flowfile.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val st = AppState.get(this)
        val eng = Engine.get(this)
        setContent { FlowApp(st, eng) }
    }
}

@Composable
fun FlowApp(st: AppState, eng: Engine) {
    val dark = when (st.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val c = if (dark) DarkC else LightC
    val tr = Tr(st.lang)
    val dir = if (tr.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalC provides c, LocalTr provides tr, LocalLayoutDirection provides dir) {
        var tab by remember { mutableIntStateOf(0) }
        var chatOpen by remember { mutableStateOf(false) }
        var pickerOpen by remember { mutableStateOf(false) }
        // اگر اتصال قطع شد، صفحه‌ی گفتگو بسته شود
        LaunchedEffect(eng.phase) { if (eng.phase != Engine.Phase.CONNECTED) { chatOpen = false; pickerOpen = false } }
        // وقتی انتقال فایل شروع شد، صفحه انتقال‌ها نشان داده شود
        LaunchedEffect(eng.transfers.size) { if (eng.transfers.isNotEmpty() && !chatOpen) { tab = 2; pickerOpen = false } }
        BackHandler(enabled = pickerOpen || chatOpen || tab != 0) {
            if (pickerOpen) pickerOpen = false else if (chatOpen) chatOpen = false else tab = 0
        }
        Column(Modifier.fillMaxSize().background(c.bg).systemBarsPadding().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    pickerOpen -> FilePickerScreen(eng) { pickerOpen = false }
                    chatOpen -> ConversationScreen(st, eng) { chatOpen = false }
                    tab == 0 -> HomeScreen(st, eng, { pickerOpen = true }) { tab = 1; chatOpen = true }
                    tab == 1 -> ChatListScreen(eng) { chatOpen = true }
                    tab == 2 -> TransfersScreen(eng)
                    else -> MeScreen(st)
                }
            }
            if (!chatOpen && !pickerOpen) BottomBar(tab) { tab = it }
        }
    }
}

@Composable
fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    val items = listOf<Pair<ImageVector, String>>(
        Icons.Rounded.Home to tr["home"], Icons.Rounded.ChatBubble to tr["chat"],
        Icons.Rounded.SwapHoriz to tr["transfers"], Icons.Rounded.Person to tr["me"])
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp)).background(c.card).padding(vertical = 8.dp),
    ) {
        items.forEachIndexed { i, (icon, label) ->
            val on = i == selected
            Column(
                Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, null, tint = if (on) Cyan else c.sub, modifier = Modifier.size(26.dp))
                Text(label, color = if (on) Cyan else c.sub, fontSize = 12.sp)
                Box(Modifier.padding(top = 3.dp).width(28.dp).height(3.dp).clip(CircleShape)
                    .background(if (on) Cyan else Color.Transparent))
            }
        }
    }
}
