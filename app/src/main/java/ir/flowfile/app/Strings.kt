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
    "create" to "دریافت فایل", "create_sub" to "این گوشی منتظر فرستنده می‌ماند",
    "join" to "ارسال فایل", "join_sub" to "پیدا کردن گوشی گیرنده و اتصال",
    "searching" to "در حال جست‌وجوی دستگاه‌ها", "waiting" to "در انتظار پیوستن دستگاه‌ها",
    "host_hint" to "روی گوشی دیگر «ارسال فایل» را بزنید و این گوشی را انتخاب کنید. اگر پیام دعوت آمد، تأیید کنید. نام این گوشی:",
    "connecting" to "در حال اتصال...", "connect_hint" to "اگر روی گوشی میزبان پیام تأیید آمد، قبول کنید.",
    "stop" to "توقف", "disconnect" to "قطع اتصال", "send_files" to "ارسال فایل", "open_chat" to "باز کردن چت",
    "connected_to" to "متصل به", "no_peers" to "هنوز دستگاهی پیدا نشد. روی گوشی دیگر «دریافت فایل» را بزنید.",
    "host_tag" to "میزبان", "perm_needed" to "برای اتصال باید مجوزهای درخواستی را بدهید",
    "saved_in" to "ذخیره در Download/FlowFile", "failed" to "ناموفق", "cancelled" to "لغو شد",
    "history_t" to "تاریخچه", "no_transfers" to "هنوز انتقالی انجام نشده", "connect_first" to "ابتدا دو گوشی را به هم وصل کنید",
    "retry" to "جستجوی مجدد", "no_chat" to "برای چت ابتدا دو گوشی را به هم وصل کنید",
    "group_chat" to "چت گروهی", "free" to "آزاد",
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
    "create" to "Receive files", "create_sub" to "This phone waits for the sender",
    "join" to "Send files", "join_sub" to "Find the receiving phone and connect",
    "searching" to "Searching for devices", "waiting" to "Waiting for devices to join",
    "host_hint" to "On the other phone tap \"Send files\" and pick this phone. Accept the invitation if it appears. This phone:",
    "connecting" to "Connecting...", "connect_hint" to "Accept the prompt on the host phone if it appears.",
    "stop" to "Stop", "disconnect" to "Disconnect", "send_files" to "Send files", "open_chat" to "Open chat",
    "connected_to" to "Connected to", "no_peers" to "No device found yet. On the other phone tap \"Receive files\".",
    "host_tag" to "Host", "perm_needed" to "Please grant the requested permissions to connect",
    "saved_in" to "Saved in Download/FlowFile", "failed" to "Failed", "cancelled" to "Cancelled",
    "history_t" to "History", "no_transfers" to "No transfers yet", "connect_first" to "Connect two phones first",
    "retry" to "Search again", "no_chat" to "Connect two phones first to chat",
    "group_chat" to "Group chat", "free" to "free",
    "no_hist" to "Transfer history",
)

class Tr(val lang: String) {
    val rtl get() = lang == "fa"
    operator fun get(k: String): String = (if (rtl) fa else en)[k] ?: k
    fun n(s: String): String =
        if (!rtl) s else s.map { if (it in '0'..'9') '۰' + (it - '0') else if (it == '.') '٫' else it }.joinToString("")
}

val LocalTr = staticCompositionLocalOf { Tr("fa") }
