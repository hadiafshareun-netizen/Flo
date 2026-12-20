package ir.flowfile.app

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class MItem(
    val uri: Uri, val name: String, val size: Long, val kind: Int, val date: Long, val pkg: String? = null
) // kind: 1 عکس، 2 ویدیو، 3 موسیقی، 4 برنامه

private val thumbCache = LruCache<String, ImageBitmap>(160)

private fun mediaPerms(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun hasMedia(ctx: Context) =
    mediaPerms().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

private fun loadAll(ctx: Context): List<MItem> {
    val out = ArrayList<MItem>()
    fun q(base: Uri, kind: Int) {
        try {
            ctx.contentResolver.query(
                base,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_ADDED),
                null, null, MediaStore.MediaColumns.DATE_ADDED + " DESC"
            )?.use { c ->
                var n = 0
                while (c.moveToNext() && n < 4000) {
                    val size = c.getLong(2)
                    if (size <= 0) continue
                    out.add(MItem(ContentUris.withAppendedId(base, c.getLong(0)),
                        c.getString(1) ?: "file", size, kind, c.getLong(3)))
                    n++
                }
            }
        } catch (_: Exception) { }
    }
    q(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, 1)
    q(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, 2)
    q(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, 3)
    try {
        val pm = ctx.packageManager
        for (ai in pm.getInstalledApplications(0)) {
            if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue
            val f = File(ai.sourceDir)
            out.add(MItem(Uri.fromFile(f), pm.getApplicationLabel(ai).toString().replace('/', '_') + ".apk",
                f.length(), 4, f.lastModified() / 1000, ai.packageName))
        }
    } catch (_: Exception) { }
    return out
}

private fun loadThumb(ctx: Context, m: MItem): ImageBitmap? = try {
    when {
        m.kind == 4 -> ctx.packageManager.getApplicationIcon(m.pkg!!).toBitmap(128, 128).asImageBitmap()
        Build.VERSION.SDK_INT >= 29 ->
            ctx.contentResolver.loadThumbnail(m.uri, android.util.Size(256, 256), null).asImageBitmap()
        m.kind == 1 -> {
            val o = BitmapFactory.Options().apply { inSampleSize = 8 }
            ctx.contentResolver.openInputStream(m.uri)?.use { BitmapFactory.decodeStream(it, null, o) }?.asImageBitmap()
        }
        else -> null
    }
} catch (_: Exception) { null }

@Composable
private fun Thumb(m: MItem, modifier: Modifier) {
    val ctx = LocalContext.current
    val c = LocalC.current
    val key = m.uri.toString()
    var bmp by remember(key) { mutableStateOf(thumbCache.get(key)) }
    LaunchedEffect(key) {
        if (bmp == null) {
            val b = withContext(Dispatchers.IO) { loadThumb(ctx, m) }
            if (b != null) { thumbCache.put(key, b); bmp = b }
        }
    }
    val b = bmp
    if (b != null) Image(b, null, modifier, contentScale = if (m.kind == 4) ContentScale.Fit else ContentScale.Crop)
    else Box(modifier.background(c.card2), contentAlignment = Alignment.Center) {
        Icon(when (m.kind) { 2 -> Icons.Rounded.Videocam; 3 -> Icons.Rounded.MusicNote; 4 -> Icons.Rounded.Android; else -> Icons.Rounded.Image },
            null, tint = Cyan.copy(alpha = 0.8f), modifier = Modifier.size(30.dp))
    }
}

@Composable
fun FilePickerScreen(eng: Engine, onClose: () -> Unit) {
    val c = LocalC.current
    val tr = LocalTr.current
    val fa = tr.rtl
    val ctx = LocalContext.current

    var granted by remember { mutableStateOf(hasMedia(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasMedia(ctx)
    }
    val sysPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) { eng.sendFiles(uris); onClose() }
    }
    var items by remember { mutableStateOf<List<MItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(granted) {
        loading = true
        items = withContext(Dispatchers.IO) { loadAll(ctx) }
        loading = false
    }

    var cat by remember { mutableIntStateOf(0) }       // 0 همه، 1 عکس، 2 ویدیو، 3 موسیقی، 4 برنامه، 5 فایل‌ها
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableIntStateOf(0) }
    var sortMenu by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, MItem>() }

    val shown = remember(items, cat, query, sort) {
        val f = items.filter { (cat == 0 && it.kind != 4 || cat == it.kind) && it.name.contains(query, ignoreCase = true) }
        when (sort) {
            1 -> f.sortedBy { it.date }
            2 -> f.sortedByDescending { it.size }
            3 -> f.sortedBy { it.size }
            4 -> f.sortedBy { it.name.lowercase() }
            else -> f.sortedByDescending { it.date }
        }
    }
    val totalSel = selected.values.sumOf { it.size }

    Column(Modifier.fillMaxSize()) {
        // ---- سربرگ
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(if (fa) "ارسال فایل" else "Send files", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.align(if (fa) Alignment.CenterStart else Alignment.CenterEnd)
                .clip(RoundedCornerShape(16.dp)).background(Cyan.copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Green))
                Text((if (fa) "متصل به " else "Connected to ") + (eng.members.firstOrNull() ?: ""),
                    color = Green, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp))
            }
            Icon(Icons.Rounded.ArrowBackIosNew, null, tint = c.text,
                modifier = Modifier.align(if (fa) Alignment.CenterEnd else Alignment.CenterStart)
                    .clip(CircleShape).clickable { onClose() }.padding(8.dp).size(20.dp))
        }
        // ---- جست‌وجو و مرتب‌سازی
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(c.card).padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = c.sub)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(if (fa) "جستجوی فایل‌ها" else "Search files", color = c.sub, fontSize = 14.sp)
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = c.text, fontSize = 14.sp),
                        cursorBrush = SolidColor(Cyan), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.width(8.dp))
            Box {
                Row(Modifier.clip(RoundedCornerShape(18.dp)).background(c.card).clickable { sortMenu = true }
                    .padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FilterList, null, tint = Cyan)
                    Text(if (fa) "مرتب‌سازی" else "Sort", color = c.text, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
                    Icon(Icons.Rounded.ExpandMore, null, tint = c.sub, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(sortMenu, { sortMenu = false }) {
                    listOf(
                        if (fa) "جدیدترین" else "Newest", if (fa) "قدیمی‌ترین" else "Oldest",
                        if (fa) "بزرگ‌ترین" else "Largest", if (fa) "کوچک‌ترین" else "Smallest",
                        if (fa) "نام" else "Name"
                    ).forEachIndexed { i, label ->
                        DropdownMenuItem(text = { Text(label, color = if (i == sort) Cyan else c.text) },
                            onClick = { sort = i; sortMenu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // ---- دسته‌ها
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cats: List<Triple<Int, ImageVector, String>> = listOf(
                Triple(0, Icons.Rounded.GridView, if (fa) "همه" else "All"),
                Triple(1, Icons.Rounded.Image, if (fa) "عکس‌ها" else "Photos"),
                Triple(2, Icons.Rounded.Videocam, if (fa) "ویدیوها" else "Videos"),
                Triple(3, Icons.Rounded.MusicNote, if (fa) "موسیقی" else "Music"),
                Triple(4, Icons.Rounded.Android, if (fa) "برنامه‌ها" else "Apps"),
                Triple(5, Icons.Rounded.Description, if (fa) "فایل‌ها" else "Files"))
            cats.forEach { (id, icon, label) ->
                val on = cat == id
                Column(
                    Modifier.width(66.dp).clip(RoundedCornerShape(18.dp))
                        .then(if (on) Modifier.background(SendBrush) else Modifier.background(c.card))
                        .clickable { cat = id }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, null, tint = if (on) Color.White else Purple, modifier = Modifier.size(24.dp))
                    Text(label, color = if (on) Color.White else c.sub, fontSize = 11.sp, maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // ---- محتوا
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                cat == 5 -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = Cyan, modifier = Modifier.size(54.dp))
                    Text(if (fa) "برای فایل‌های دیگر (PDF، فشرده، سند و ...) از مدیریت فایل گوشی انتخاب کنید"
                         else "Pick other files (PDF, archives, documents...) from the file manager",
                        color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
                    GradBtn(SendBrush, Modifier.fillMaxWidth(0.7f), { sysPicker.launch(arrayOf("*/*")) }) {
                        Spacer(Modifier.weight(1f))
                        Text(if (fa) "باز کردن مدیریت فایل" else "Open file manager", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                    }
                }
                !granted && cat != 4 -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Lock, null, tint = Cyan, modifier = Modifier.size(48.dp))
                    Text(if (fa) "برای نمایش عکس، ویدیو و موسیقی، به حافظه‌ی گوشی دسترسی بدهید"
                         else "Allow storage access to show photos, videos and music",
                        color = c.sub, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
                    GradBtn(SendBrush, Modifier.fillMaxWidth(0.7f), { permLauncher.launch(mediaPerms()) }) {
                        Spacer(Modifier.weight(1f))
                        Text(if (fa) "دسترسی به حافظه" else "Allow access", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                    }
                }
                loading && items.isEmpty() -> Text(if (fa) "در حال خواندن فایل‌ها..." else "Loading...",
                    color = c.sub, modifier = Modifier.align(Alignment.Center))
                shown.isEmpty() -> Text(if (fa) "فایلی پیدا نشد" else "Nothing found",
                    color = c.sub, modifier = Modifier.align(Alignment.Center))
                else -> LazyVerticalGrid(
                    GridCells.Fixed(4), Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(shown, key = { it.uri.toString() }) { m ->
                        val k = m.uri.toString()
                        val on = selected.containsKey(k)
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                            .then(if (on) Modifier.border(2.dp, Cyan, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { if (on) selected.remove(k) else selected[k] = m }) {
                            Thumb(m, Modifier.fillMaxSize().then(if (m.kind == 4) Modifier.padding(14.dp) else Modifier))
                            // نام برای موسیقی و برنامه
                            Column(Modifier.align(Alignment.BottomStart).padding(5.dp)) {
                                if (m.kind == 3 || m.kind == 4)
                                    Text(m.name, color = Color.White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.5f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp))
                                Text(tr.n(fmtSize(m.size)), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(7.dp))
                                        .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 5.dp, vertical = 2.dp))
                            }
                            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                                .then(if (on) Modifier.background(Cyan) else Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)),
                                contentAlignment = Alignment.Center) {
                                if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
        // ---- فهرست انتخاب‌شده‌ها
        if (expanded && selected.isNotEmpty()) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 170.dp).padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp))
                .background(c.card)) {
                items(selected.values.toList(), key = { it.uri.toString() }) { m ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, color = c.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(tr.n(fmtSize(m.size)), color = c.sub, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp))
                        Icon(Icons.Rounded.Close, null, tint = c.sub,
                            modifier = Modifier.clip(CircleShape).clickable { selected.remove(m.uri.toString()) }.padding(4.dp).size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // ---- نوار پایین: انتخاب‌ها و دکمه‌ی ارسال
        val sendBtn: @Composable RowScope.() -> Unit = {
            Row(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(20.dp)).alpha(if (selected.isEmpty()) 0.4f else 1f)
                .background(Brush.horizontalGradient(listOf(Cyan, Blue, Purple)))
                .clickable(enabled = selected.isNotEmpty()) {
                    val list = selected.values.toList()
                    eng.sendFiles(list.map { it.uri }, list.filter { it.kind == 4 }.associate { it.uri to it.name })
                    onClose()
                },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color.White)
                Text(if (fa) "ارسال" else "Send", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    modifier = Modifier.padding(start = 8.dp))
            }
        }
        val info: @Composable RowScope.() -> Unit = {
            Row(Modifier.weight(1f).clickable { if (selected.isNotEmpty()) expanded = !expanded }.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Image, null, tint = Cyan, modifier = Modifier.size(34.dp))
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(tr.n(if (fa) "${selected.size} فایل انتخاب شد" else "${selected.size} selected"),
                        color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (selected.isNotEmpty()) Text(tr.n(fmtSize(totalSel)), color = c.sub, fontSize = 11.sp)
                }
                Icon(if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.KeyboardArrowUp, null, tint = Cyan)
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(24.dp)).background(c.card)
            .border(1.dp, c.line, RoundedCornerShape(24.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (fa) { sendBtn(); info() } else { info(); sendBtn() }
        }
    }
}
