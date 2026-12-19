package ir.flowfile.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DeviceAvatar(size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(MainBrush), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Smartphone, null, tint = Color.White, modifier = Modifier.size((size * 0.55f).dp))
    }
}

@Composable
fun ChatListScreen(eng: Engine, onOpen: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    val fa = tr.rtl
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(tr["chats"], color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (eng.phase == Engine.Phase.CONNECTED) {
            FCard(Modifier.fillMaxWidth().clickable { onOpen() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeviceAvatar(48)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(eng.members.joinToString("، "), color = c.text, fontWeight = FontWeight.Bold)
                        val last = eng.messages.lastOrNull()
                        Text(
                            last?.let { if (it.fileName != null) "📎 " + it.fileName else it.text } ?: tr["online"],
                            color = c.sub, fontSize = 12.sp, maxLines = 1
                        )
                    }
                }
            }
        } else {
            Text(
                if (fa) "برای گفتگو، اول از صفحه «خانه» دو گوشی را وصل کنید."
                else "To chat, first connect two phones from Home.",
                color = c.sub, fontSize = 14.sp
            )
        }
        Text(tr["chat_note"], color = c.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
fun ConversationScreen(st: AppState, eng: Engine, onBack: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val msgs = eng.messages
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) eng.sendFiles(uris) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.text,
                modifier = Modifier.clip(CircleShape).clickable { onBack() }.padding(6.dp))
            DeviceAvatar(42)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(eng.members.joinToString("، ").ifBlank { "—" }, color = c.text, fontWeight = FontWeight.Bold)
                Text("● " + tr["online"], color = Green, fontSize = 12.sp)
            }
        }
        Text(tr["chat_note"], color = c.sub, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), list,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(msgs.toList()) { m ->
                // پیام‌های من همیشه سمت راست صفحه هستند
                val align = if (m.mine) (if (rtl) Alignment.Start else Alignment.End)
                            else (if (rtl) Alignment.End else Alignment.Start)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
                    val shape = RoundedCornerShape(18.dp)
                    val bg = if (m.mine) Modifier.background(Brush.horizontalGradient(listOf(Cyan, Blue)), shape)
                             else Modifier.background(c.card2, shape)
                    Box(Modifier.widthIn(max = 280.dp).then(bg).padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Column {
                            if (!m.mine && m.from.isNotBlank() && eng.members.size > 1)
                                Text(m.from, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (m.fileName != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFF4D67)),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Description, null, tint = Color.White) }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(m.fileName, color = if (m.mine) Color.White else c.text,
                                            fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                        Text(tr.n(m.fileSize ?: ""), color = if (m.mine) Color.White.copy(alpha = .8f) else c.sub, fontSize = 12.sp)
                                        Text(
                                            if (m.mine) (if (tr.rtl) "✓ ارسال شد" else "✓ Sent")
                                            else (if (tr.rtl) "✓ ذخیره شد در Download/FlowFile" else "✓ Saved to Download/FlowFile"),
                                            color = if (m.mine) Color.White else Green, fontSize = 12.sp)
                                    }
                                }
                            } else Text(m.text, color = if (m.mine) Color.White else c.text, fontSize = 15.sp)
                        }
                    }
                    Text(tr.n(m.time), color = c.sub, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AttachFile, null, tint = Purple,
                modifier = Modifier.clip(CircleShape).clickable { picker.launch(arrayOf("*/*")) }.padding(8.dp))
            Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(c.card)
                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (text.isEmpty()) Text(tr["type_msg"], color = c.sub, fontSize = 15.sp)
                BasicTextField(text, { text = it }, textStyle = TextStyle(color = c.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(Cyan), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(48.dp).clip(CircleShape).background(SendBrush).clickable {
                if (text.isNotBlank()) { eng.sendChat(text); text = "" }
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color.White)
            }
        }
    }
}
