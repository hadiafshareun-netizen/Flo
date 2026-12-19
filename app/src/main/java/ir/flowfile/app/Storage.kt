package ir.flowfile.app

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import java.io.File

class StorageInfo(val total: Long, val free: Long, val app: Long) {
    val used get() = (total - free).coerceAtLeast(0)
}

/** حجم واقعی حافظه‌ی گوشی و فضای فایل‌های دریافتی فلوفایل */
fun readStorage(ctx: Context): StorageInfo {
    val sf = try { StatFs(Environment.getExternalStorageDirectory().path) } catch (_: Exception) { StatFs(Environment.getDataDirectory().path) }
    val total = sf.totalBytes
    val free = sf.availableBytes
    var app = 0L
    try {
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.MediaColumns.SIZE),
                MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?", arrayOf("Download/FlowFile%"), null
            )?.use { c -> while (c.moveToNext()) app += c.getLong(0) }
        } else {
            val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "FlowFile")
            app = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    } catch (_: Exception) { }
    return StorageInfo(total, free, app)
}
