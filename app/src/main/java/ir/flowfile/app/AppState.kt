package ir.flowfile.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

data class Msg(val text: String, val mine: Boolean, val time: String,
               val fileName: String? = null, val fileSize: String? = null)

class AppState(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("flowfile", Context.MODE_PRIVATE)
    var name by mutableStateOf(sp.getString("name", "") ?: "")
        private set
    var lang by mutableStateOf(sp.getString("lang", "fa") ?: "fa")
        private set
    var theme by mutableStateOf(sp.getString("theme", "dark") ?: "dark")
        private set
    var photo by mutableStateOf<ImageBitmap?>(load())
        private set
    val messages = mutableStateListOf<Msg>()

    fun updateName(v: String) { name = v.trim(); sp.edit().putString("name", name).apply() }
    fun updateLang(v: String) { lang = v; sp.edit().putString("lang", v).apply() }
    fun updateTheme(v: String) { theme = v; sp.edit().putString("theme", v).apply() }

    fun setPhoto(uri: Uri) {
        try {
            val f = File(ctx.filesDir, "profile.jpg")
            ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            photo = load()
        } catch (_: Exception) {}
    }

    private fun load(): ImageBitmap? {
        val f = File(ctx.filesDir, "profile.jpg")
        if (!f.exists()) return null
        val o = BitmapFactory.Options().apply { inSampleSize = 2 }
        return BitmapFactory.decodeFile(f.path, o)?.asImageBitmap()
    }
}
