package ir.flowfile.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.CaptureActivity
import kotlinx.coroutines.delay

class PortraitCapture : CaptureActivity()

enum class Need { PERMS, WIFI, LOCATION, CAMERA }

private fun isOk(ctx: Context, n: Need): Boolean = when (n) {
    Need.PERMS -> Engine.hasEssential(ctx)
    Need.WIFI -> (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
    Need.LOCATION -> if (Build.VERSION.SDK_INT >= 33) true else
        LocationManagerCompat.isLocationEnabled(ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
    Need.CAMERA -> ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
}

private fun launchIntent(ctx: Context, i: Intent) {
    try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
}

private fun appSettings(ctx: Context) =
    launchIntent(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))

/** فهرست چیزهایی که برای اتصال لازم است؛ کاربر با یک لمس هرکدام را فعال می‌کند و وقتی همه آماده شد، خودکار ادامه می‌دهد. */
@Composable
fun RequirementsDialog(needs: List<Need>, onReady: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalC.current
    val fa = LocalTr.current.rtl
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(600); tick++ } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        if (needs.any { !isOk(ctx, it) && (it == Need.PERMS || it == Need.CAMERA) }) appSettings(ctx)
    }
    val t = tick // باعث بازخوانی وضعیت‌ها می‌شود
    val states = needs.map { it to (t >= 0 && isOk(ctx, it)) }
    val all = states.all { it.second }
    LaunchedEffect(all) { if (all) { delay(500); onReady() } }

    fun fix(n: Need) {
        when (n) {
            Need.PERMS -> {
                val miss = Engine.requiredPerms().filter {
                    ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
                if (miss.isEmpty()) appSettings(ctx) else launcher.launch(miss.toTypedArray())
            }
            Need.CAMERA -> launcher.launch(arrayOf(Manifest.permission.CAMERA))
            Need.WIFI -> {
                if (Build.VERSION.SDK_INT >= 29) launchIntent(ctx, Intent(Settings.Panel.ACTION_WIFI))
                else {
                    @Suppress("DEPRECATION")
                    try { (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled = true }
                    catch (_: Exception) { launchIntent(ctx, Intent(Settings.ACTION_WIFI_SETTINGS)) }
                }
            }
            Need.LOCATION -> launchIntent(ctx, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(if (fa) "آماده‌سازی اتصال" else "Get ready to connect", color = c.text, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (fa) "موارد قرمز را فعال کنید؛ بعد از آماده شدن همه، خودکار ادامه می‌دهد."
                     else "Enable the items marked red. It continues automatically when all are ready.",
                    color = c.sub, fontSize = 13.sp)
                states.forEach { (n, ok) ->
                    val (title, desc, icon) = when (n) {
                        Need.PERMS -> Triple(if (fa) "مجوز دستگاه‌های نزدیک" else "Nearby devices permission",
                            if (fa) "برای پیدا کردن و وصل شدن به گوشی دیگر" else "To find and connect to the other phone", Icons.Rounded.Devices)
                        Need.WIFI -> Triple(if (fa) "وای‌فای روشن باشد" else "Turn on Wi‑Fi",
                            if (fa) "نیازی به اینترنت نیست، فقط روشن باشد" else "No internet needed, it just has to be on", Icons.Rounded.Wifi)
                        Need.LOCATION -> Triple(if (fa) "موقعیت مکانی (Location) روشن باشد" else "Turn on Location",
                            if (fa) "اندروید برای جست‌وجوی وای‌فای دایرکت لازم دارد" else "Android requires it to scan for Wi‑Fi Direct", Icons.Rounded.LocationOn)
                        Need.CAMERA -> Triple(if (fa) "دسترسی به دوربین" else "Camera permission",
                            if (fa) "برای اسکن بارکد" else "To scan the QR code", Icons.Rounded.QrCodeScanner)
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card2)
                        .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = if (ok) Green else Cyan)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(desc, color = c.sub, fontSize = 11.sp)
                        }
                        if (ok) Icon(Icons.Rounded.CheckCircle, null, tint = Green)
                        else Box(Modifier.clip(CircleShape).background(SendBrush).clickable { fix(n) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(if (fa) "فعال کن" else "Enable", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(if (fa) "بستن" else "Close", color = c.sub) } }
    )
}

/** بارکد QR که مستقیم روی Canvas کشیده می‌شود */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) {
        try {
            QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
                mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
        } catch (_: Exception) { null }
    }
    Canvas(modifier) {
        val m = matrix ?: return@Canvas
        val cell = size.width / m.width
        drawRect(Color.White)
        for (y in 0 until m.height) for (x in 0 until m.width) {
            if (m.get(x, y)) drawRect(Color(0xFF0B1030), Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
        }
    }
}
