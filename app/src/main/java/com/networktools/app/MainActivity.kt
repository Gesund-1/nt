package com.networktools.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newFixedThreadPool(24)
    private lateinit var page: LinearLayout
    private lateinit var pageScroll: ScrollView
    private lateinit var navHome: LinearLayout
    private lateinit var navScan: LinearLayout
    private lateinit var navTools: LinearLayout
    private lateinit var navSettings: LinearLayout
    private var selectedTab = "home"

    private val ink = Color.rgb(22, 32, 51)
    private val muted = Color.rgb(112, 124, 145)
    private val accent = Color.rgb(55, 104, 235)
    private val canvas = Color.rgb(245, 247, 251)
    private val line = Color.rgb(228, 233, 242)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = canvas
        window.navigationBarColor = white
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        buildShell()
        showHome()
        requestNetworkPermissions()
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(canvas) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(14)); setBackgroundColor(white)
        }
        val logo = ImageView(this).apply { setImageResource(R.drawable.ic_app_logo); scaleType = ImageView.ScaleType.FIT_CENTER }
        header.addView(logo, LinearLayout.LayoutParams(dp(42), dp(42)))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        brand.addView(label("Network Tools", 18f, ink, true))
        brand.addView(label("NETWORK DIAGNOSTICS", 9f, muted, true).apply { letterSpacing = .12f; setPadding(0, dp(2), 0, 0) })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val status = TextView(this).apply {
            text = "LOCAL"; textSize = 10f; letterSpacing = .08f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(28, 133, 91)); setPadding(dp(11), dp(7), dp(11), dp(7))
            background = rounded(Color.rgb(231, 248, 240), 30)
        }
        header.addView(status)
        root.addView(header)

        pageScroll = ScrollView(this).apply { clipToPadding = false; isFillViewport = true }
        page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(22)) }
        pageScroll.addView(page)
        root.addView(pageScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8)); background = topBorder()
        }
        navHome = navItem("Home", R.drawable.ic_nav_home) { showHome() }
        navScan = navItem("Scan", R.drawable.ic_nav_scan) { showScan() }
        navTools = navItem("Tools", R.drawable.ic_nav_tools) { showTools() }
        navSettings = navItem("Settings", R.drawable.ic_nav_settings) { showSettings() }
        listOf(navHome, navScan, navTools, navSettings).forEach { bottom.addView(it, LinearLayout.LayoutParams(0, dp(54), 1f)) }
        root.addView(bottom)
        setContentView(root)
    }

    private fun navItem(title: String, icon: Int, action: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; isClickable = true; isFocusable = true
        addView(ImageView(this@MainActivity).apply { setImageResource(icon); tag = "nav_icon" }, LinearLayout.LayoutParams(dp(21), dp(21)))
        addView(label(title, 10f, muted).apply { gravity = Gravity.CENTER; tag = "nav_label"; setPadding(0, dp(3), 0, 0) })
        setOnClickListener { action() }
    }

    private fun updateNav(tab: String) {
        selectedTab = tab
        val pairs = listOf("home" to navHome, "scan" to navScan, "tools" to navTools, "settings" to navSettings)
        pairs.forEach { (key, view) ->
            val color = if (key == tab) accent else muted
            (view.findViewWithTag<View>("nav_icon") as? ImageView)?.setColorFilter(color)
            (view.findViewWithTag<View>("nav_label") as? TextView)?.apply { setTextColor(color); typeface = Typeface.create("sans-serif-medium", if (key == tab) Typeface.BOLD else Typeface.NORMAL) }
        }
    }

    private fun resetPage(tab: String, title: String, subtitle: String) {
        updateNav(tab); page.removeAllViews(); pageScroll.scrollTo(0, 0)
        page.addView(label(title, 25f, ink, true))
        page.addView(label(subtitle, 13f, muted).apply { setPadding(0, dp(5), 0, dp(16)) })
    }

    private fun showHome() {
        resetPage("home", "Network overview", "Pantau koneksi dan jalankan pemeriksaan jaringan.")
        val info = getNetworkSnapshot()
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(Color.rgb(25, 48, 91), 20)
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val heroTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heroTexts.addView(label("CURRENT CONNECTION", 10f, Color.rgb(174, 195, 230), true).apply { letterSpacing = .1f })
        heroTexts.addView(label(info.first, 20f, white, true).apply { setPadding(0, dp(5), 0, 0) })
        heroTexts.addView(label("IP lokal  ${info.second}", 12f, Color.rgb(206, 219, 241)).apply { setPadding(0, dp(4), 0, 0) })
        heroTop.addView(heroTexts, LinearLayout.LayoutParams(0, -2, 1f))
        heroTop.addView(ImageView(this).apply { setImageResource(R.drawable.ic_app_logo); alpha = .95f }, LinearLayout.LayoutParams(dp(54), dp(54)))
        hero.addView(heroTop)
        val divider = View(this).apply { setBackgroundColor(Color.rgb(65, 88, 130)) }
        hero.addView(divider, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(16); bottomMargin = dp(12) })
        val details = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        details.addView(heroMetric("ROUTER / GATEWAY", info.third), LinearLayout.LayoutParams(0, -2, 1f))
        details.addView(heroMetric("DNS SERVER", info.fourth), LinearLayout.LayoutParams(0, -2, 1f))
        hero.addView(details)
        page.addView(hero, matchWrap().apply { bottomMargin = dp(20) })

        sectionTitle("Quick tools", "Pemeriksaan yang sering digunakan")
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(toolTile("IP & Hostname", "Alamat perangkat dan router", R.drawable.ic_network) { showNetworkDetails() }, weighted())
        row1.addView(toolTile("Wi-Fi scanner", "Temukan host di jaringan", R.drawable.ic_scan) { scanDevices() }, weighted().apply { leftMargin = dp(10) })
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(toolTile("Ping & DNS", "Uji host dan resolusi", R.drawable.ic_dns) { pingDns() }, weighted())
        row2.addView(toolTile("Port scanner", "Periksa port TCP", R.drawable.ic_ports) { portScan() }, weighted().apply { leftMargin = dp(10) })
        grid.addView(row1); grid.addView(row2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        page.addView(grid)
        sectionTitle("More utilities", "Keamanan Wi-Fi dan berbagi jaringan")
        page.addView(listAction("Wi-Fi security & WPS", "Status WPS dan batasan akses sandi", R.drawable.ic_shield) { wifiSecurity() })
        page.addView(listAction("Wi-Fi QR generator", "Buat QR untuk membagikan jaringan", R.drawable.ic_qr) { qrTool() })
    }

    private fun showScan() {
        resetPage("scan", "Wi-Fi scanner", "Cari perangkat yang merespons pada subnet lokal kamu.")
        page.addView(infoBanner("Gunakan pemindaian hanya pada jaringan milikmu atau jaringan yang kamu punya izin untuk periksa."))
        page.addView(listAction("Mulai scan jaringan", "Deteksi host aktif dan hostname yang tersedia", R.drawable.ic_scan) { scanDevices() })
        page.addView(listAction("Lihat informasi IP", "IP pengguna, gateway, DNS, dan SSID", R.drawable.ic_network) { showNetworkDetails() })
    }

    private fun showTools() {
        resetPage("tools", "Network tools", "Utilitas diagnostik jaringan dalam satu tempat.")
        page.addView(listAction("Ping & DNS lookup", "Periksa konektivitas dan alamat domain", R.drawable.ic_dns) { pingDns() })
        page.addView(listAction("TCP port scanner", "Uji port pada host yang diizinkan", R.drawable.ic_ports) { portScan() })
        page.addView(listAction("Wi-Fi security & WPS", "Informasi WPS dan akses password", R.drawable.ic_shield) { wifiSecurity() })
        page.addView(listAction("Generate Wi-Fi QR", "Buat QR SSID dan password yang dimasukkan", R.drawable.ic_qr) { qrTool() })
    }

    private fun showSettings() {
        resetPage("settings", "Settings", "Informasi aplikasi dan privasi.")
        page.addView(listAction("Network permissions", "Izin Android untuk informasi Wi-Fi", R.drawable.ic_shield) { requestNetworkPermissions(); showMessage("Permintaan izin jaringan telah diperiksa.") })
        page.addView(listAction("About Network Tools", "Versi 1.0.0 · Android Native", R.drawable.ic_info) { showMessage("Network Tools\nVersi 1.0.0\nDiagnostik lokal. Data pemeriksaan tidak dikirim ke server aplikasi.") })
        page.addView(infoBanner("Android membatasi akses aplikasi ke password Wi-Fi tersimpan, alamat MAC perangkat lain, dan beberapa detail SSID. Aplikasi mengikuti pembatasan sistem dan tidak melakukan pembobolan WPS."))
    }

    private fun sectionTitle(title: String, sub: String) {
        val block = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(11)) }
        block.addView(label(title, 17f, ink, true)); block.addView(label(sub, 11f, muted).apply { setPadding(0, dp(3), 0, 0) })
        page.addView(block, matchWrap().apply { topMargin = dp(2) })
    }

    private fun toolTile(title: String, desc: String, icon: Int, action: () -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(14), dp(13), dp(14)); background = cardBackground(); isClickable = true; isFocusable = true; setOnClickListener { action() } }
        box.addView(iconView(icon, 38))
        box.addView(label(title, 14f, ink, true).apply { setPadding(0, dp(12), 0, dp(4)) })
        box.addView(label(desc, 11f, muted))
        return box
    }

    private fun listAction(title: String, desc: String, icon: Int, action: () -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(13), dp(13), dp(13)); background = cardBackground(); isClickable = true; isFocusable = true; setOnClickListener { action() } }
        row.addView(iconView(icon, 38))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        texts.addView(label(title, 14f, ink, true)); texts.addView(label(desc, 11f, muted).apply { setPadding(0, dp(4), 0, 0) })
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label("›", 24f, muted))
        row.layoutParams = matchWrap().apply { bottomMargin = dp(9) }
        return row
    }

    private fun infoBanner(message: String): View = TextView(this).apply {
        text = message; textSize = 12f; setTextColor(Color.rgb(68, 87, 119)); setPadding(dp(14), dp(13), dp(14), dp(13))
        background = rounded(Color.rgb(235, 241, 252), 13); layoutParams = matchWrap().apply { bottomMargin = dp(12) }
    }

    private fun heroMetric(title: String, value: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(title, 9f, Color.rgb(174, 195, 230), true))
        addView(label(value, 12f, white, true).apply { setPadding(0, dp(4), dp(8), 0); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
    }

    private fun showNetworkDetails() {
        val snap = getNetworkSnapshot()
        showMessage("INFORMASI JARINGAN\n\nSSID: ${snap.first}\nIP pengguna: ${snap.second}\nIP router / gateway: ${snap.third}\nDNS server: ${snap.fourth}\nHostname: ${deviceHostname()}\n\nIP publik tidak diperiksa karena aplikasi tidak menghubungi layanan eksternal. Android dapat membatasi sebagian informasi Wi-Fi.")
    }

    private fun getNetworkSnapshot(): List<String> {
        @Suppress("DEPRECATION")
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val dhcp = wm.dhcpInfo
        @Suppress("DEPRECATION")
        val ssid = try { wm.connectionInfo.ssid?.replace("\"", "") ?: "Tidak tersedia" } catch (_: Exception) { "Tidak tersedia" }
        return listOf(ssid, intIp(dhcp.ipAddress), intIp(dhcp.gateway), listOf(intIp(dhcp.dns1), intIp(dhcp.dns2)).filter { it != "Tidak tersedia" }.joinToString(" / ").ifBlank { "Tidak tersedia" })
    }

    private fun deviceHostname(): String = try { InetAddress.getLocalHost().hostName } catch (_: Exception) { "Android device" }
    private fun intIp(v: Int): String = if (v == 0) "Tidak tersedia" else (0..3).joinToString(".") { ((v shr (8 * it)) and 255).toString() }

    @Suppress("DEPRECATION")
    private fun scanDevices() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val d = wm.dhcpInfo
        if (d.ipAddress == 0 || d.netmask == 0) { showMessage("Wi-Fi belum terhubung atau informasi subnet dibatasi Android."); return }
        val base = intIp(d.ipAddress).split(".").take(3).joinToString(".")
        showMessage("Memindai $base.1–254 ...\n\nHanya perangkat yang merespons yang ditampilkan. MAC address perangkat lain tidak dapat dibaca oleh aplikasi biasa.")
        val found = java.util.Collections.synchronizedList(mutableListOf<String>())
        val latch = CountDownLatch(254)
        for (i in 1..254) worker.execute {
            val ip = "$base.$i"
            try {
                val addr = InetAddress.getByName(ip)
                if (addr.isReachable(450)) found.add("$ip  |  ${try { addr.canonicalHostName } catch (_: Exception) { "hostname tidak tersedia" }}")
            } catch (_: Exception) { } finally { latch.countDown() }
        }
        worker.execute { latch.await(); showMessage("HASIL SCAN $base.0/24\nHost merespons: ${found.size}\n\n${found.sorted().joinToString("\n").ifBlank { "Tidak ada host terdeteksi. Router atau firewall mungkin memblokir ping." }}") }
    }

    private fun pingDns() {
        val input = EditText(this).apply { hint = "Hostname atau IP, contoh: example.com" }
        AlertDialog.Builder(this).setTitle("Ping & DNS lookup").setView(input).setNegativeButton("Batal", null).setPositiveButton("Jalankan") { _, _ ->
            val target = input.text.toString().trim(); if (target.isBlank()) return@setPositiveButton
            showMessage("Memeriksa $target ...")
            worker.execute {
                val result = try {
                    val start = System.currentTimeMillis(); val addresses = InetAddress.getAllByName(target)
                    val dns = addresses.joinToString("\n") { it.hostAddress ?: "?" }
                    val pingStart = System.currentTimeMillis(); val reachable = addresses.first().isReachable(2500); val elapsed = System.currentTimeMillis() - pingStart
                    "DNS LOOKUP: $target\nAlamat:\n$dns\n\nPing / Java reachability: ${if (reachable) "terjangkau" else "tidak mendapat respons"}\nWaktu: ${elapsed} ms\nLookup: ${System.currentTimeMillis() - start} ms"
                } catch (e: Exception) { "Gagal: ${e.message}" }
                showMessage(result)
            }
        }.show()
    }

    private fun portScan() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), 0) }
        val host = EditText(this).apply { hint = "IP / hostname target" }
        val ports = EditText(this).apply { hint = "Port, contoh: 22,80,443"; setText("21,22,53,80,443,3000,5000,8000,8080,8443"); inputType = InputType.TYPE_CLASS_TEXT }
        layout.addView(host); layout.addView(ports)
        AlertDialog.Builder(this).setTitle("TCP port scanner").setMessage("Gunakan hanya pada perangkat atau jaringan yang kamu miliki atau diizinkan untuk diuji.").setView(layout).setNegativeButton("Batal", null).setPositiveButton("Scan") { _, _ ->
            val h = host.text.toString().trim(); val ps = ports.text.toString().split(",").mapNotNull { it.trim().toIntOrNull()?.takeIf { p -> p in 1..65535 } }.distinct().take(128)
            if (h.isBlank() || ps.isEmpty()) return@setPositiveButton
            showMessage("Memeriksa port pada $h ...")
            worker.execute {
                val open = mutableListOf<Int>()
                ps.forEach { p -> try { Socket().use { it.connect(InetSocketAddress(h, p), 650); open.add(p) } } catch (_: Exception) { } }
                showMessage("TARGET: $h\nPort diperiksa: ${ps.joinToString(", ")}\n\nPort TCP terbuka: ${open.joinToString(", ").ifBlank { "Tidak ada yang terdeteksi" }}")
            }
        }.show()
    }

    private fun wifiSecurity() {
        showMessage("WI-FI SECURITY & WPS\n\nWPS\nAndroid modern tidak menyediakan API publik yang andal untuk membaca status WPS router. Aplikasi ini tidak mencoba PIN, tidak melakukan brute-force, dan tidak mengambil password tersimpan.\n\nPASSWORD WI-FI\nAndroid membatasi aplikasi biasa agar tidak dapat membaca password Wi-Fi tersimpan. Gunakan Setelan Wi-Fi > jaringan tersimpan > Bagikan / QR jika tersedia.\n\nQR WI-FI\nKamu dapat membuat QR sendiri dengan memasukkan SSID dan password secara manual melalui menu QR.")
    }

    private fun qrTool() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), 0) }
        val ssid = EditText(this).apply { hint = "Nama Wi-Fi (SSID)" }
        val pass = EditText(this).apply { hint = "Password Wi-Fi (manual)"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val type = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("WPA", "WEP", "nopass")) }
        layout.addView(ssid); layout.addView(pass); layout.addView(type)
        AlertDialog.Builder(this).setTitle("Buat QR Wi-Fi").setView(layout).setNegativeButton("Batal", null).setPositiveButton("Buat QR") { _, _ ->
            val s = ssid.text.toString(); val p = pass.text.toString(); val sec = type.selectedItem.toString()
            if (s.isBlank()) return@setPositiveButton
            val raw = "WIFI:T:$sec;S:${escapeQr(s)};P:${escapeQr(p)};;"
            try {
                val matrix = QRCodeWriter().encode(raw, BarcodeFormat.QR_CODE, 640, 640)
                val bmp = Bitmap.createBitmap(640, 640, Bitmap.Config.RGB_565)
                for (x in 0 until 640) for (y in 0 until 640) bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                val img = ImageView(this).apply { setImageBitmap(bmp); adjustViewBounds = true }
                val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(12), dp(16), dp(12)); addView(img, LinearLayout.LayoutParams(-1, dp(280))) }
                AlertDialog.Builder(this).setTitle("QR Wi-Fi").setView(box).setPositiveButton("Tutup", null).show()
                showMessage("QR dibuat secara lokal di perangkat. Password tidak dikirim ke server aplikasi.")
            } catch (e: Exception) { showMessage("Gagal membuat QR: ${e.message}") }
        }.show()
    }

    private fun escapeQr(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")

    private fun showMessage(message: String) {
        runOnUiThread {
            AlertDialog.Builder(this).setTitle("Network Tools").setMessage(message).setPositiveButton("Tutup", null).show()
        }
    }

    private fun requestNetworkPermissions() {
        val wanted = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) wanted.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        if (Build.VERSION.SDK_INT <= 32 && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) wanted.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (wanted.isNotEmpty()) ActivityCompat.requestPermissions(this, wanted.toTypedArray(), 41)
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private fun iconView(res: Int, size: Int) = ImageView(this).apply { setImageResource(res); scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(dp(8), dp(8), dp(8), dp(8)); background = rounded(Color.rgb(237, 243, 255), 12); layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)) }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun cardBackground() = GradientDrawable().apply { setColor(white); cornerRadius = dp(16).toFloat(); setStroke(dp(1), line) }
    private fun topBorder() = GradientDrawable().apply { setColor(white); setStroke(dp(1), line) }
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun weighted() = LinearLayout.LayoutParams(0, -1, 1f)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
