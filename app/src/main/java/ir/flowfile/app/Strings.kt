package ir.flowfile.app

import androidx.compose.runtime.staticCompositionLocalOf

private val fa = mapOf(
    "app" to "فلوفایل", "tagline" to "انتقال سریع، ساده، مطمئن",
    "home" to "خانه", "chat" to "چت", "transfers" to "انتقال‌ها", "me" to "من",
    "net_ok" to "متصل به شبکه", "ready" to "آماده اتصال",
    "ready_sub" to "دستگاه نزدیک برای اشتراک‌گذاری فایل پیدا شد",
    "send" to "ارسال فایل", "send_sub" to "انتقال فایل از این دستگاه به دستگاه دیگر",
    "recv" to "دریافت فایل", "recv_sub" to "دریافت فایل از دستگاه‌های اطراف",
    "sending" to "در حال ارسال", "receiving" to "در حال دریافت",
    "connected" to "متصل", "nearby" to "گوشی نزدیک", "online" to "آنلاین",
    "pause" to "مکث", "resume" to "ادامه", "cancel" to "لغو انتقال", "done" to "انتقال کامل شد",
    "back" to "بازگشت", "queue" to "در صف", "eta_min" to "حدود %d دقیقه", "eta_sec" to "حدود %d ثانیه",
    "f1" to "ویدیو سفر.mp4", "f2" to "عکس‌های تعطیلات.zip", "f3" to "موسیقی مورد علاقه.mp3",
    "type_msg" to "پیام بنویسید...", "received" to "دریافت شد",
    "chat_note" to "پیام‌ها فقط تا زمانی که اتصال برقرار است نگهداری می‌شوند و بعد از قطع اتصال پاک می‌شوند.",
    "m1" to "سلام!", "m2" to "فایل‌ها رسید، ممنون", "m3" to "ممنون، عالیه",
    "chats" to "گفتگوها", "new_group" to "گروه جدید", "demo" to "نمونه‌ی نمایشی",
    "my_devices" to "دستگاه‌های من", "history" to "تاریخچه انتقال‌ها", "received_files" to "فایل‌های دریافتی",
    "privacy" to "حریم خصوصی و امنیت", "language" to "زبان برنامه", "theme" to "حالت نمایش",
    "about" to "درباره فلوفایل", "storage" to "فضای ذخیره‌سازی", "of" to "از", "gb" to "گیگابایت",
    "dark" to "تیره", "light" to "روشن", "auto" to "خودکار", "fa" to "فارسی", "en" to "English",
    "name" to "نام نمایشی", "name_hint" to "این نام در چت و هنگام ارسال فایل به دیگران نشان داده می‌شود",
    "ok" to "تأیید", "close" to "بستن", "soon" to "به‌زودی",
    "user" to "کاربر فلوفایل", "my_phone" to "گوشی من", "change_photo" to "تغییر عکس پروفایل",
    "about_text" to "فلوفایل: انتقال فایل و چت آفلاین بین دستگاه‌های نزدیک.\nنسخه‌ی طراحی اولیه",
    "no_hist" to "تاریخچه‌ی انتقال",
)
private val en = mapOf(
    "app" to "FlowFile", "tagline" to "Fast, simple, reliable transfer",
    "home" to "Home", "chat" to "Chat", "transfers" to "Transfers", "me" to "Me",
    "net_ok" to "Network connected", "ready" to "Ready to connect",
    "ready_sub" to "A nearby device was found for sharing files",
    "send" to "Send files", "send_sub" to "Transfer files from this device to another",
    "recv" to "Receive files", "recv_sub" to "Receive files from nearby devices",
    "sending" to "Sending", "receiving" to "Receiving",
    "connected" to "Connected", "nearby" to "Nearby phone", "online" to "Online",
    "pause" to "Pause", "resume" to "Resume", "cancel" to "Cancel transfer", "done" to "Transfer complete",
    "back" to "Back", "queue" to "In queue", "eta_min" to "About %d min", "eta_sec" to "About %d sec",
    "f1" to "Trip video.mp4", "f2" to "Holiday photos.zip", "f3" to "Favorite music.mp3",
    "type_msg" to "Type a message...", "received" to "Received",
    "chat_note" to "Messages are kept only while the connection is active and are deleted when it ends.",
    "m1" to "Hi!", "m2" to "Files arrived, thanks", "m3" to "Thanks, great",
    "chats" to "Chats", "new_group" to "New group", "demo" to "Demo preview",
    "my_devices" to "My devices", "history" to "Transfer history", "received_files" to "Received files",
    "privacy" to "Privacy & security", "language" to "App language", "theme" to "Display mode",
    "about" to "About FlowFile", "storage" to "Storage", "of" to "of", "gb" to "GB",
    "dark" to "Dark", "light" to "Light", "auto" to "Auto", "fa" to "فارسی", "en" to "English",
    "name" to "Display name", "name_hint" to "This name is shown in chats and when sending files",
    "ok" to "OK", "close" to "Close", "soon" to "Coming soon",
    "user" to "FlowFile user", "my_phone" to "My phone", "change_photo" to "Change profile photo",
    "about_text" to "FlowFile: offline file transfer and chat between nearby devices.\nEarly design version",
    "no_hist" to "Transfer history",
)

class Tr(val lang: String) {
    val rtl get() = lang == "fa"
    operator fun get(k: String): String = (if (rtl) fa else en)[k] ?: k
    fun n(s: String): String =
        if (!rtl) s else s.map { if (it in '0'..'9') '۰' + (it - '0') else if (it == '.') '٫' else it }.joinToString("")
}

val LocalTr = staticCompositionLocalOf { Tr("fa") }
