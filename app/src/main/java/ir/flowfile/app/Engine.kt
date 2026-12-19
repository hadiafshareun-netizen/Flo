package ir.flowfile.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

// ---- پروتکل ساده روی TCP ----
private const val T_HELLO = 1
private const val T_CHAT = 2
private const val T_OFFER = 3
private const val T_CHUNK = 4
private const val T_END = 5
private const val T_CANCEL = 6
private const val T_BYE = 7
private const val CHUNK = 1 shl 19 // 512KB

data class Peer(val name: String, val address: String, val isOwner: Boolean)

/** status: 0 در صف، 1 در حال انتقال، 2 تمام، 3 ناموفق، 4 لغو */
class Transfer(
    val uid: Int, val fid: Int, val name: String, val size: Long,
    val outgoing: Boolean, val peer: String
) {
    var sent by mutableLongStateOf(0L)
    var status by mutableIntStateOf(0)
    var paused by mutableStateOf(false)
    var batch = 0
    @Volatile var cancelled = false
    var conn: Any? = null
}

class Engine private constructor(private val app: Context, private val st: AppState) {

    enum class Phase { IDLE, HOSTING, SEARCHING, CONNECTING, CONNECTED }

    var phase by mutableStateOf(Phase.IDLE)
        private set
    var notice by mutableStateOf<String?>(null)
    var thisDevice by mutableStateOf("")
        private set
    val peers = mutableStateListOf<Peer>()
    val members = mutableStateListOf<String>()
    val messages = mutableStateListOf<Msg>()
    val transfers = mutableStateListOf<Transfer>()

    /** متن بارکدی که گوشی گیرنده نشان می‌دهد */
    var qrPayload by mutableStateOf<String?>(null)
        private set
    @Volatile private var viaQr = false
    private var netCb: ConnectivityManager.NetworkCallback? = null

    private val ui = Handler(Looper.getMainLooper())
    private val pool = Executors.newCachedThreadPool()
    private val sendPool = Executors.newSingleThreadExecutor()
    private val conns = CopyOnWriteArrayList<Conn>()
    private val uidGen = AtomicInteger(1)
    private val fidGen = AtomicInteger(1)
    private var batch = 0

    private val mgr: WifiP2pManager? = app.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private var serverRunning = AtomicBoolean(false)
    @Volatile private var server: ServerSocket? = null
    @Volatile private var clientStarted = false
    private var isHost = false
    private var wifiLock: WifiManager.WifiLock? = null

    private fun T(fa: String, en: String) = if (st.lang == "fa") fa else en
    private fun now(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

    // ------------------------------------------------------------------ آماده‌سازی

    private fun precheck(): Boolean {
        if (mgr == null) {
            notice = T("این گوشی از Wi-Fi Direct پشتیبانی نمی‌کند", "This phone does not support Wi-Fi Direct")
            return false
        }
        val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!wm.isWifiEnabled) {
            notice = T("وای‌فای را روشن کنید (نیاز به اینترنت نیست)", "Turn on Wi-Fi (no internet needed)")
            return false
        }
        if (Build.VERSION.SDK_INT < 33) {
            val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            if (!LocationManagerCompat.isLocationEnabled(lm)) {
                notice = T("برای جستجوی دستگاه‌ها، موقعیت مکانی (GPS) را روشن کنید", "Turn on Location (GPS) to find devices")
                return false
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun ensureInit() {
        val m = mgr ?: return
        if (channel == null) channel = m.initialize(app, Looper.getMainLooper(), null)
        if (receiver == null) {
            val f = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) { handle(i) }
            }
            receiver = r
            ContextCompat.registerReceiver(app, r, f, ContextCompat.RECEIVER_EXPORTED)
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun handle(i: Intent) {
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            when (i.action) {
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    if (phase == Phase.SEARCHING) m.requestPeers(ch) { list -> updatePeers(list.deviceList) }
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    m.requestConnectionInfo(ch) { info -> if (info != null) onConnInfo(info) }
                }
                WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                    val d: WifiP2pDevice? = if (Build.VERSION.SDK_INT >= 33)
                        i.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE, WifiP2pDevice::class.java)
                    else i.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                    thisDevice = d?.deviceName ?: ""
                }
            }
        } catch (_: SecurityException) { }
    }

    private fun updatePeers(devs: Collection<WifiP2pDevice>) {
        val l = devs.map { Peer(it.deviceName ?: it.deviceAddress, it.deviceAddress, it.isGroupOwner) }
            .sortedByDescending { it.isOwner }
        peers.clear()
        peers.addAll(l)
    }

    private fun onConnInfo(info: WifiP2pInfo) {
        if (info.groupFormed) {
            if (info.isGroupOwner) {
                startServer()
                if (isHost) loadQr(info.groupOwnerAddress?.hostAddress ?: "192.168.49.1", 0)
            } else {
                val h = info.groupOwnerAddress?.hostAddress
                if (h != null) connectToOwner(h)
            }
        } else if (!isHost && !viaQr && phase == Phase.CONNECTED) {
            closeConns()
        }
    }

    // ------------------------------------------------------------------ دکمه‌های صفحه خانه

    /** «ایجاد اتصال»: این گوشی میزبان می‌شود تا گوشی‌های دیگر پیدایش کنند */
    @SuppressLint("MissingPermission")
    fun startHost() {
        notice = null
        if (phase != Phase.IDLE) return
        if (!precheck()) return
        isHost = true
        ensureInit()
        resetSession()
        phase = Phase.HOSTING
        startKeep()
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            m.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { createGroup() }
                override fun onFailure(reason: Int) { createGroup() }
            })
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
        }
    }

    @SuppressLint("MissingPermission")
    private fun createGroup() {
        val m = mgr ?: return
        val ch = channel ?: return
        val l = object : WifiP2pManager.ActionListener {
            override fun onSuccess() { ui.postDelayed({ requestInfo() }, 800) }
            override fun onFailure(reason: Int) { createPlainGroup() }
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                // گروه روی باند ۵ گیگاهرتز: سرعت چندین برابر باند ۲.۴
                val chars = "abcdefghjkmnpqrstuvwxyz23456789"
                fun rnd(n: Int) = (1..n).map { chars.random() }.joinToString("")
                val cfg = WifiP2pConfig.Builder()
                    .setNetworkName("DIRECT-FF-" + rnd(4))
                    .setPassphrase(rnd(10))
                    .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
                    .build()
                m.createGroup(ch, cfg, l)
            } else createPlainGroup()
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
        } catch (e: Exception) { createPlainGroup() }
    }

    @SuppressLint("MissingPermission")
    private fun createPlainGroup() {
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            m.createGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { ui.postDelayed({ requestInfo() }, 800) }
                override fun onFailure(reason: Int) {
                    fail(T("ساخت اتصال ناموفق بود (کد $reason). وای‌فای را خاموش و روشن کنید.",
                        "Could not create the link (code $reason). Toggle Wi-Fi and retry."))
                }
            })
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestInfo() {
        val m = mgr ?: return
        val ch = channel ?: return
        try { m.requestConnectionInfo(ch) { info -> if (info != null) onConnInfo(info) } } catch (_: SecurityException) { }
    }

    /** «پیوستن»: دنبال گوشی‌های میزبان اطراف می‌گردد */
    @SuppressLint("MissingPermission")
    fun startJoin() {
        notice = null
        if (phase != Phase.IDLE) return
        if (!precheck()) return
        isHost = false
        viaQr = false
        ensureInit()
        resetSession()
        phase = Phase.SEARCHING
        startKeep()
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            m.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { discover() }
                override fun onFailure(reason: Int) { discover() }
            })
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
        }
    }

    fun refresh() { if (phase == Phase.SEARCHING) discover() }

    @SuppressLint("MissingPermission")
    private fun discover() {
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            m.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    ui.postDelayed({ pullPeers() }, 1500)
                }
                override fun onFailure(reason: Int) {
                    notice = T("جستجو ناموفق بود (کد $reason). دوباره امتحان کنید.", "Search failed (code $reason). Try again.")
                }
            })
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
        }
    }

    @SuppressLint("MissingPermission")
    private fun pullPeers() {
        val m = mgr ?: return
        val ch = channel ?: return
        if (phase != Phase.SEARCHING) return
        try { m.requestPeers(ch) { list -> updatePeers(list.deviceList) } } catch (_: SecurityException) { }
    }

    @SuppressLint("MissingPermission")
    fun connectTo(p: Peer) {
        val m = mgr ?: return
        val ch = channel ?: return
        notice = null
        val cfg = WifiP2pConfig().apply {
            deviceAddress = p.address
            wps.setup = WpsInfo.PBC
            groupOwnerIntent = 0
        }
        phase = Phase.CONNECTING
        try {
            m.connect(ch, cfg, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { }
                override fun onFailure(reason: Int) {
                    if (phase == Phase.CONNECTING) {
                        phase = Phase.SEARCHING
                        notice = T("اتصال ناموفق بود (کد $reason)", "Connection failed (code $reason)")
                    }
                }
            })
        } catch (e: SecurityException) {
            fail(T("مجوز لازم داده نشده است", "Permission missing"))
            return
        }
        ui.postDelayed({
            if (phase == Phase.CONNECTING) {
                try { m.cancelConnect(ch, null) } catch (_: Exception) { }
                phase = Phase.SEARCHING
                notice = T("زمان اتصال تمام شد. روی گوشی میزبان تأیید را بزنید و دوباره امتحان کنید.",
                    "Connection timed out. Accept the prompt on the host phone and try again.")
            }
        }, 45000)
    }

    // ------------------------------------------------------------------ اتصال با بارکد

    @SuppressLint("MissingPermission")
    private fun loadQr(ip: String, attempt: Int) {
        val m = mgr ?: return
        val ch = channel ?: return
        try {
            m.requestGroupInfo(ch) { g ->
                val pass = g?.passphrase
                val ssid = g?.networkName
                if (g != null && g.isGroupOwner && !pass.isNullOrEmpty() && !ssid.isNullOrEmpty()) {
                    val nm = st.displayName.replace("|", " ")
                    ui.post { qrPayload = "FF1|$ssid|$pass|$ip|$PORT|$nm" }
                } else if (attempt < 8 && phase == Phase.HOSTING) {
                    ui.postDelayed({ loadQr(ip, attempt + 1) }, 1000)
                }
            }
        } catch (_: SecurityException) { }
    }

    /** اتصال به گوشی گیرنده با اسکن بارکد (بدون پیام دعوت) */
    fun joinByQr(text: String) {
        notice = null
        val p = text.trim().split("|")
        if (p.size < 6 || p[0] != "FF1") {
            notice = T("این بارکد مربوط به فلوفایل نیست", "This is not a FlowFile code")
            return
        }
        if (phase != Phase.IDLE && phase != Phase.SEARCHING) return
        if (!precheck()) return
        val ssid = p[1]; val pass = p[2]; val ip = p[3]
        val port = p[4].toIntOrNull() ?: PORT
        if (phase == Phase.SEARCHING) teardownP2p()
        isHost = false
        viaQr = true
        resetSession()
        phase = Phase.CONNECTING
        startKeep()
        if (Build.VERSION.SDK_INT >= 29) connectSpecifier(ssid, pass, ip, port)
        else connectLegacy(ssid, pass, ip, port)
    }

    private fun connectSpecifier(ssid: String, pass: String, ip: String, port: Int) {
        if (Build.VERSION.SDK_INT < 29) return
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val spec = WifiNetworkSpecifier.Builder().setSsid(ssid).setWpa2Passphrase(pass).build()
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(spec).build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                try { cm.bindProcessToNetwork(network) } catch (_: Exception) { }
                ui.post { connectToOwner(ip, port, network) }
            }
            override fun onUnavailable() {
                ui.post {
                    if (phase == Phase.CONNECTING) fail(T("به وای‌فای گوشی گیرنده وصل نشد. دوباره بارکد را اسکن کنید.",
                        "Could not join the receiver's Wi-Fi. Scan the code again."))
                }
            }
            override fun onLost(network: Network) { ui.post { if (viaQr) closeConns() } }
        }
        netCb = cb
        try { cm.requestNetwork(req, cb, ui, 60000) }
        catch (e: Exception) { fail(T("اتصال ناموفق بود", "Connection failed")) }
    }

    @Suppress("DEPRECATION")
    private fun connectLegacy(ssid: String, pass: String, ip: String, port: Int) {
        val wm = app.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val conf = WifiConfiguration().apply {
            SSID = "\"$ssid\""
            preSharedKey = "\"$pass\""
            allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
        }
        val id = wm.addNetwork(conf)
        if (id < 0) { fail(T("اتصال به وای‌فای ناموفق بود", "Could not add the Wi-Fi network")); return }
        wm.disconnect(); wm.enableNetwork(id, true); wm.reconnect()
        pool.execute {
            var ok = false
            for (i in 0 until 50) {
                val ci = wm.connectionInfo
                if (ci != null && ci.ssid == "\"$ssid\"" && ci.ipAddress != 0) { ok = true; break }
                try { Thread.sleep(500) } catch (_: InterruptedException) { }
            }
            if (!ok) { ui.post { if (phase == Phase.CONNECTING) fail(T("به وای‌فای گوشی گیرنده وصل نشد", "Could not join the receiver's Wi-Fi")) }; return@execute }
            try {
                val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                for (n in cm.allNetworks) {
                    val c = cm.getNetworkCapabilities(n)
                    if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) { cm.bindProcessToNetwork(n); break }
                }
            } catch (_: Exception) { }
            ui.post { connectToOwner(ip, port, null) }
        }
    }

    private fun releaseNet() {
        try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            netCb?.let { try { cm.unregisterNetworkCallback(it) } catch (_: Exception) { } }
            cm.bindProcessToNetwork(null)
        } catch (_: Exception) { }
        netCb = null
        viaQr = false
        qrPayload = null
    }

    /** توقف، لغو یا قطع اتصال */
    fun stop() {
        val list = conns.toList()
        val srv = server
        pool.execute {
            list.forEach { c -> c.safe { writeByte(T_BYE) }; c.close() }
            try { srv?.close() } catch (_: Exception) { }
        }
        teardownP2p()
        releaseNet()
        resetSessionState()
        isHost = false
        phase = Phase.IDLE
        stopKeep()
    }

    private fun fail(msg: String) {
        teardownP2p()
        releaseNet()
        resetSession()
        isHost = false
        phase = Phase.IDLE
        stopKeep()
        notice = msg
    }

    @SuppressLint("MissingPermission")
    private fun teardownP2p() {
        val m = mgr ?: return
        val ch = channel ?: return
        try { m.stopPeerDiscovery(ch, null) } catch (_: Exception) { }
        try { m.cancelConnect(ch, null) } catch (_: Exception) { }
        try { m.removeGroup(ch, null) } catch (_: Exception) { }
    }

    private fun closeConns() {
        val list = conns.toList()
        pool.execute { list.forEach { it.close() } }
    }

    private fun resetSessionState() {
        qrPayload = null
        members.clear()
        messages.clear()
        peers.clear()
        clientStarted = false
    }

    private fun resetSession() {
        closeConns()
        resetSessionState()
    }

    @Suppress("DEPRECATION")
    private fun startKeep() {
        try { ContextCompat.startForegroundService(app, Intent(app, KeepAliveService::class.java)) } catch (_: Exception) { }
        try {
            val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (wifiLock == null) {
                wifiLock = wm.createWifiLock(if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF, "flowfile")
            }
            wifiLock?.let { if (!it.isHeld) it.acquire() }
        } catch (_: Exception) { }
    }

    private fun stopKeep() {
        try { app.stopService(Intent(app, KeepAliveService::class.java)) } catch (_: Exception) { }
        try { wifiLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) { }
    }

    // ------------------------------------------------------------------ سوکت‌ها

    private fun startServer() {
        if (!serverRunning.compareAndSet(false, true)) return
        pool.execute {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(PORT))
                server = ss
                while (!ss.isClosed) {
                    val s = ss.accept()
                    newConn(s)
                }
            } catch (_: Exception) {
            } finally {
                server = null
                serverRunning.set(false)
            }
        }
    }

    private fun connectToOwner(host: String, port: Int = PORT, net: Network? = null) {
        if (clientStarted) return
        clientStarted = true
        pool.execute {
            var ok = false
            for (i in 0 until 20) {
                if (!clientStarted) return@execute
                try {
                    val s = net?.socketFactory?.createSocket() ?: Socket()
                    s.connect(InetSocketAddress(host, port), 3000)
                    newConn(s)
                    ok = true
                    break
                } catch (_: Exception) {
                    try { Thread.sleep(700) } catch (_: InterruptedException) { }
                }
            }
            if (!ok) ui.post {
                if (!isHost && phase != Phase.IDLE) fail(T("اتصال به میزبان برقرار نشد", "Could not reach the host"))
            }
        }
    }

    private fun newConn(s: Socket) {
        try {
            s.tcpNoDelay = true
            s.sendBufferSize = 4 shl 20
            s.receiveBufferSize = 4 shl 20
            s.keepAlive = true
        } catch (_: Exception) { }
        val c = Conn(s)
        conns.add(c)
        pool.execute { c.run() }
    }

    private class Target(val os: OutputStream, val uri: Uri?, val file: File?)
    private class Recv(val t: Transfer, val target: Target)

    private inner class Conn(val sock: Socket) {
        val inp = DataInputStream(BufferedInputStream(sock.getInputStream(), CHUNK))
        val out = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), CHUNK))
        @Volatile var name = ""
        private val wlock = Any()
        private val recv = java.util.concurrent.ConcurrentHashMap<Int, Recv>()
        private val rbuf = ByteArray(CHUNK)

        fun send(block: DataOutputStream.() -> Unit) {
            synchronized(wlock) { out.block(); out.flush() }
        }

        fun safe(block: DataOutputStream.() -> Unit) {
            try { send(block) } catch (_: Exception) { }
        }

        fun close() { try { sock.close() } catch (_: Exception) { } }

        fun run() {
            try {
                send { writeByte(T_HELLO); writeUTF(st.displayName) }
                loop@ while (true) {
                    when (inp.readByte().toInt()) {
                        T_HELLO -> { name = inp.readUTF(); onHello(this) }
                        T_CHAT -> {
                            val text = inp.readUTF()
                            val from = inp.readUTF()
                            onChat(this, text, from)
                        }
                        T_OFFER -> {
                            val fid = inp.readInt()
                            val fname = inp.readUTF()
                            val size = inp.readLong()
                            beginRecv(fid, fname, size)
                        }
                        T_CHUNK -> {
                            val fid = inp.readInt()
                            val n = inp.readInt()
                            if (n < 0 || n > rbuf.size) throw IOException("bad chunk")
                            inp.readFully(rbuf, 0, n)
                            val r = recv[fid]
                            if (r != null) {
                                try {
                                    r.target.os.write(rbuf, 0, n)
                                    r.t.sent += n
                                    if (r.t.cancelled) {
                                        abortRecv(fid, 4)
                                        safe { writeByte(T_CANCEL); writeInt(fid) }
                                    }
                                } catch (_: IOException) {
                                    abortRecv(fid, 3)
                                    safe { writeByte(T_CANCEL); writeInt(fid) }
                                }
                            }
                        }
                        T_END -> {
                            val fid = inp.readInt()
                            finishRecv(fid)
                        }
                        T_CANCEL -> {
                            val fid = inp.readInt()
                            abortRecv(fid, 4)
                            transfers.firstOrNull { it.outgoing && it.fid == fid && it.conn === this }?.cancelled = true
                        }
                        else -> break@loop
                    }
                }
            } catch (_: Exception) {
            } finally {
                for (k in recv.keys.toList()) abortRecv(k, 3)
                close()
                conns.remove(this)
                val n = name
                ui.post {
                    if (n.isNotEmpty()) members.remove(n)
                    transfers.filter { it.conn === this && it.status <= 1 }.forEach { it.status = 3 }
                    if (conns.isEmpty()) onAllGone()
                }
            }
        }

        private fun beginRecv(fid: Int, rawName: String, size: Long) {
            val clean = rawName.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").ifBlank { "file" }
            val t = Transfer(uidGen.getAndIncrement(), fid, clean, size, false, name)
            t.conn = this
            try {
                val target = openTarget(clean)
                recv[fid] = Recv(t, target)
                t.status = 1
            } catch (e: Exception) {
                t.status = 3
                safe { writeByte(T_CANCEL); writeInt(fid) }
            }
            ui.post {
                t.batch = batchFor()
                transfers.add(t)
            }
        }

        private fun finishRecv(fid: Int) {
            val r = recv.remove(fid) ?: return
            try {
                r.target.os.flush()
                r.target.os.close()
                if (r.target.uri != null) {
                    val v = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    app.contentResolver.update(r.target.uri, v, null, null)
                } else if (r.target.file != null) {
                    MediaScannerConnection.scanFile(app, arrayOf(r.target.file.path), null, null)
                }
                r.t.status = 2
                val from = name
                ui.post { messages.add(Msg("", false, now(), r.t.name, fmtSize(r.t.size), from)) }
            } catch (e: Exception) {
                r.t.status = 3
            }
        }

        fun abortRecv(fid: Int, status: Int) {
            val r = recv.remove(fid) ?: return
            try { r.target.os.close() } catch (_: Exception) { }
            try {
                if (r.target.uri != null) app.contentResolver.delete(r.target.uri, null, null)
                else r.target.file?.delete()
            } catch (_: Exception) { }
            r.t.status = status
        }

        fun cancelIncoming(t: Transfer) {
            t.cancelled = true
            abortRecv(t.fid, 4)
            safe { writeByte(T_CANCEL); writeInt(t.fid) }
        }
    }

    // ------------------------------------------------------------------ رویدادهای اتصال

    private fun onHello(c: Conn) {
        ui.post {
            if (phase == Phase.IDLE) return@post
            val n = c.name.ifBlank { "?" }
            if (!members.contains(n)) members.add(n)
            phase = Phase.CONNECTED
            notice = null
        }
    }

    private fun onChat(from: Conn, text: String, sender: String) {
        ui.post { messages.add(Msg(text, false, now(), from = sender)) }
        if (isHost) {
            conns.filter { it !== from }.forEach { o -> o.safe { writeByte(T_CHAT); writeUTF(text); writeUTF(sender) } }
        }
    }

    private fun onAllGone() {
        if (phase == Phase.IDLE) return
        members.clear()
        messages.clear() // با قطع ارتباط همه‌ی پیام‌ها پاک می‌شوند
        clientStarted = false
        if (isHost) {
            phase = Phase.HOSTING
        } else {
            teardownP2p()
            phase = Phase.IDLE
            stopKeep()
        }
        notice = T("اتصال قطع شد و پیام‌ها پاک شدند", "Disconnected. Messages were cleared.")
    }

    // ------------------------------------------------------------------ چت

    fun sendChat(text: String) {
        val t = text.trim().take(4000)
        if (t.isEmpty() || conns.isEmpty()) return
        messages.add(Msg(t, true, now()))
        val me = st.displayName
        val list = conns.toList()
        pool.execute { list.forEach { c -> c.safe { writeByte(T_CHAT); writeUTF(t); writeUTF(me) } } }
    }

    // ------------------------------------------------------------------ ارسال فایل

    private fun batchFor(): Int {
        if (transfers.none { it.status <= 1 }) batch++
        return batch
    }

    fun sendFiles(uris: List<Uri>, names: Map<Uri, String> = emptyMap()) {
        val targets = conns.toList()
        if (targets.isEmpty()) {
            notice = T("ابتدا دو گوشی را به هم وصل کنید", "Connect two phones first")
            return
        }
        for (u in uris) {
            val d0 = describe(u)
            val name = names[u] ?: d0.first
            val size = d0.second
            val fid = fidGen.getAndIncrement()
            val b = batchFor()
            val items = targets.map { c ->
                Transfer(uidGen.getAndIncrement(), fid, name, size, true, c.name).also { it.batch = b; it.conn = c }
            }
            transfers.addAll(items)
            messages.add(Msg("", true, now(), name, fmtSize(size)))
            sendPool.execute { items.forEach { t -> doSend(t.conn as Conn, t, u) } }
        }
    }

    private fun doSend(c: Conn, t: Transfer, u: Uri) {
        if (t.cancelled) { t.status = 4; return }
        t.status = 1
        val ins = try { app.contentResolver.openInputStream(u) } catch (_: Exception) { null }
        if (ins == null) { t.status = 3; return }
        try {
            c.send { writeByte(T_OFFER); writeInt(t.fid); writeUTF(t.name); writeLong(t.size) }
            val buf = ByteArray(CHUNK)
            while (true) {
                while (t.paused && !t.cancelled) Thread.sleep(100)
                if (t.cancelled) {
                    c.safe { writeByte(T_CANCEL); writeInt(t.fid) }
                    t.status = 4
                    return
                }
                val n = ins.read(buf)
                if (n < 0) break
                c.send { writeByte(T_CHUNK); writeInt(t.fid); writeInt(n); write(buf, 0, n) }
                t.sent += n
            }
            c.send { writeByte(T_END); writeInt(t.fid) }
            t.status = 2
        } catch (_: Exception) {
            t.status = if (t.cancelled) 4 else 3
        } finally {
            try { ins.close() } catch (_: Exception) { }
        }
    }

    fun togglePause(t: Transfer) { if (t.outgoing && t.status <= 1) t.paused = !t.paused }

    fun cancel(t: Transfer) {
        if (t.status > 1) return
        t.cancelled = true
        if (t.status == 0) t.status = 4
        if (!t.outgoing) {
            val c = t.conn as? Conn
            if (c != null) pool.execute { c.cancelIncoming(t) }
        }
    }

    private fun describe(u: Uri): Pair<String, Long> {
        var name = "file"
        var size = -1L
        if (u.scheme == "file") {
            val f = java.io.File(u.path ?: "")
            return Pair(f.name.ifBlank { name }, f.length())
        }
        try {
            app.contentResolver.query(u, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni) ?: name
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        } catch (_: Exception) { }
        if (size < 0) {
            size = try {
                app.contentResolver.openAssetFileDescriptor(u, "r")?.use { it.length } ?: 0L
            } catch (_: Exception) { 0L }
        }
        return Pair(name, size)
    }

    // ------------------------------------------------------------------ ذخیره‌ی فایل دریافتی در Download/FlowFile

    private fun openTarget(name: String): Target {
        if (Build.VERSION.SDK_INT >= 29) {
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/FlowFile")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                ?: throw IOException("insert failed")
            val os = app.contentResolver.openOutputStream(uri) ?: throw IOException("open failed")
            return Target(BufferedOutputStream(os, CHUNK), uri, null)
        }
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "FlowFile")
        dir.mkdirs()
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var f = File(dir, name)
        var i = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
            i++
        }
        return Target(BufferedOutputStream(FileOutputStream(f), CHUNK), null, f)
    }

    companion object {
        const val PORT = 8988

        @Volatile private var inst: Engine? = null
        fun get(c: Context): Engine = inst ?: synchronized(this) {
            inst ?: Engine(c.applicationContext, AppState.get(c)).also { inst = it }
        }

        fun essentialPerms(): List<String> {
            val l = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            l.add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT <= 28) l.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return l
        }

        fun requiredPerms(): List<String> {
            val l = essentialPerms().toMutableList()
            if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
            return l
        }

        fun hasEssential(c: Context): Boolean {
            val need = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            else need.add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT <= 28) need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return need.all { ContextCompat.checkSelfPermission(c, it) == PackageManager.PERMISSION_GRANTED }
        }
    }
}

fun fmtSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(Locale.US, b / 1073741824.0)
    b >= 1L shl 20 -> "%.1f MB".format(Locale.US, b / 1048576.0)
    b >= 1L shl 10 -> "%.0f KB".format(Locale.US, b / 1024.0)
    else -> "$b B"
}
