package id.gesund.networktools

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

class MainActivity : Activity() {
    private val bg = Color.rgb(10,16,30)
    private val panel = Color.rgb(22,31,50)
    private val blue = Color.rgb(65,132,245)
    private val muted = Color.rgb(157,174,199)
    private lateinit var body: LinearLayout
    private lateinit var connection: TextView
    private val pool = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),dp(18),dp(20),dp(12)) }
        head.addView(txt("NETWORK TOOLS",12,blue,true))
        head.addView(txt("Network diagnostics",25,Color.WHITE,true))
        head.addView(txt("Peralatan jaringan lokal dan internet",13,muted,false))
        connection = txt("",12,muted,false); head.addView(connection)
        root.addView(head)
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16),dp(4),dp(16),dp(20)) }
        scroll.addView(body); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(dp(6),dp(6),dp(6),dp(6)); setBackgroundColor(Color.rgb(15,23,39)) }
        listOf("Beranda","Pemindai","Alat").forEachIndexed { i,s ->
            nav.addView(Button(this).apply { text=s; textSize=12f; setTextColor(Color.WHITE); setBackgroundColor(Color.TRANSPARENT); setOnClickListener { when(i){0->dashboard();1->scanner();else->tools()} } },LinearLayout.LayoutParams(0,dp(48),1f))
        }
        root.addView(nav); setContentView(root); refresh()
        if (ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),1)
        dashboard()
    }
    private fun refresh() {
        val cm=getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val cap=cm.getNetworkCapabilities(cm.activeNetwork)
        val ok=cap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true
        connection.text=if(ok) "● Terhubung ke jaringan" else "● Tidak ada koneksi internet"
        connection.setTextColor(if(ok) Color.rgb(75,205,145) else Color.rgb(255,180,90))
    }
    private fun dashboard() {
        body.removeAllViews(); title("Ringkasan jaringan")
        val d=netInfo()
        card {
            addView(txt("IP LOKAL",11,muted,true)); addView(txt(d["ip"]?:"Tidak tersedia",23,Color.WHITE,true))
            addView(txt("Gateway  ${d["gateway"]}",13,muted,false))
            addView(txt("Wi-Fi  ${d["ssid"]}",13,muted,false))
            addView(txt("DNS  ${d["dns"]}",13,muted,false))
            addView(txt("Hostname  ${d["host"]}",13,muted,false))
        }
        title("Peralatan")
        listOf(listOf("Pemindai LAN","Ping host"),listOf("Pencarian DNS","Cek port TCP"),listOf("Info router","QR Wi-Fi")).forEach { row ->
            val line=LinearLayout(this)
            row.forEach { name ->
                val b=Button(this).apply { text=name; textSize=12f; setTextColor(Color.WHITE); background=shape(blue,14); setOnClickListener {
                    when(name){"Pemindai LAN"->scanner();"Ping host"->ping();"Pencarian DNS"->dns();"Cek port TCP"->port();"Info router"->router();else->qr()}
                } }
                val lp=LinearLayout.LayoutParams(0,dp(56),1f); lp.setMargins(dp(4),dp(4),dp(4),dp(4)); line.addView(b,lp)
            }; body.addView(line)
        }
        title("Batasan Android")
        card { addView(txt("Android tidak menyediakan API publik umum untuk membaca kata sandi Wi-Fi tersimpan, memastikan status WPS router, atau membaca MAC semua perangkat lain. Pemindaian tidak selalu menemukan perangkat yang memblokir probe.",13,muted,false)) }
    }
    private fun scanner() {
        body.removeAllViews(); title("Pemindai jaringan lokal")
        val prefix=field(netInfo()["prefix"]?:"","Prefix IPv4, contoh 192.168.1")
        val out=result()
        button("Pindai alamat 1–254") {
            val p=prefix.text.toString().trim()
            if(!p.matches(Regex("[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}"))){out.text="Prefix IPv4 tidak valid.";return@button}
            out.text="Memindai jaringan…"
            pool.execute {
                val found=mutableListOf<String>()
                for(i in 1..254) try { val a=InetAddress.getByName("$p.$i"); if(a.isReachable(250)) found.add("${a.hostAddress}  ${a.canonicalHostName}") } catch(_:Exception){}
                runOnUiThread { out.text=if(found.isEmpty()) "Tidak ada host merespons. Perangkat mungkin memblokir probe." else found.joinToString("\n") }
            }
        }; body.addView(out)
        note("Gunakan hanya pada jaringan milik sendiri atau yang kamu punya izin untuk periksa.")
    }
    private fun ping() = singleTool("Uji reachability","Hostname atau IP") { h ->
        val t=System.currentTimeMillis()
        try { if(InetAddress.getByName(h).isReachable(3000)) "Host merespons (${System.currentTimeMillis()-t} ms)" else "Tidak ada respons; host mungkin memblokir probe." }
        catch(e:Exception) { "Gagal: ${e.message}" }
    }
    private fun dns() = singleTool("Pencarian DNS","Hostname, contoh example.com") { h ->
        try { InetAddress.getAllByName(h).joinToString("\n"){it.hostAddress} } catch(e:Exception){"Gagal: ${e.message}"}
    }
    private fun port() {
        body.removeAllViews(); title("Pemeriksaan port TCP")
        val host=field("","Hostname atau IP"); val port=field("80","Port 1–65535"); val out=result()
        button("Periksa port") {
            val h=host.text.toString().trim(); val n=port.text.toString().toIntOrNull()
            if(h.isEmpty()||n==null||n !in 1..65535){out.text="Host atau port tidak valid.";return@button}
            out.text="Memeriksa…"
            pool.execute {
                val msg=try { Socket().use{it.connect(InetSocketAddress(h,n),2500)}; "Port $n terbuka pada $h" }
                catch(_:Exception){"Port tertutup, difilter, atau host tidak dapat dijangkau."}
                runOnUiThread{out.text=msg}
            }
        }; body.addView(out); note("Hanya uji host yang kamu miliki atau mendapat izin.")
    }
    private fun singleTool(title:String,hint:String,work:(String)->String) {
        body.removeAllViews(); title(title); val input=field("",hint); val out=result()
        button("Jalankan") {
            val h=input.text.toString().trim(); if(h.isEmpty()){out.text="Masukkan tujuan.";return@button}
            out.text="Memproses…"; pool.execute { val r=work(h); runOnUiThread{out.text=r} }
        }; body.addView(out)
    }
    private fun router() {
        body.removeAllViews(); title("Informasi router")
        val d=netInfo()
        card { listOf("IP lokal" to d["ip"],"Gateway / router" to d["gateway"],"DNS" to d["dns"],"SSID" to d["ssid"],"Hostname" to d["host"]).forEach {
            addView(txt(it.first,11,muted,false)); addView(txt(it.second?:"Tidak tersedia",17,Color.WHITE,true)); addView(space(8))
        } }
        note("Status WPS dan kata sandi Wi-Fi tersimpan tidak dapat dibaca melalui API publik Android.")
    }
    private fun qr() {
        body.removeAllViews(); title("Buat QR Wi-Fi")
        val ssid=field("","Nama jaringan / SSID"); val pass=field("","Kata sandi Wi-Fi")
        pass.inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val out=result()
        button("Buat QR") {
            val s=ssid.text.toString(); val p=pass.text.toString()
            if(s.isBlank()){out.text="SSID wajib diisi.";return@button}
            try {
                val payload="WIFI:T:WPA;S:${esc(s)};P:${esc(p)};;"
                val matrix=MultiFormatWriter().encode(payload,BarcodeFormat.QR_CODE,640,640)
                val bmp=Bitmap.createBitmap(640,640,Bitmap.Config.RGB_565)
                for(x in 0 until 640) for(y in 0 until 640) bmp.setPixel(x,y,if(matrix[x,y]) Color.BLACK else Color.WHITE)
                val image=ImageView(this).apply{setImageBitmap(bmp);adjustViewBounds=true}
                body.addView(image,0); out.text="QR Wi-Fi berhasil dibuat."
            } catch(e:Exception){out.text="Gagal: ${e.message}"}
        }; body.addView(out)
        note("QR dibuat dari SSID dan kata sandi yang kamu masukkan sendiri.")
    }
    private fun tools() {
        body.removeAllViews(); title("Semua alat")
        listOf("Ping host" to {ping()},"Pencarian DNS" to {dns()},"Cek port TCP" to {port()},"Info router" to {router()},"QR Wi-Fi" to {qr()},"Pemindai LAN" to {scanner()}).forEach { item ->
            val b=Button(this).apply{text=item.first;setTextColor(Color.WHITE);background=shape(panel,14);setOnClickListener{item.second()}}
            val lp=LinearLayout.LayoutParams(-1,dp(52));lp.bottomMargin=dp(8);body.addView(b,lp)
        }
    }
    private fun netInfo():Map<String,String> {
        val m=mutableMapOf<String,String>()
        try {
            val wm=applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val dh=wm.dhcpInfo
            fun ip(n:Int)=if(n==0) "Tidak tersedia" else (0..3).joinToString("."){((n shr (it*8)) and 255).toString()}
            m["ip"]=ip(dh.ipAddress);m["gateway"]=ip(dh.gateway);m["dns"]=ip(dh.dns1)
            m["prefix"]=m["ip"]!!.split(".").take(3).joinToString(".")
            m["ssid"]=if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) wm.connectionInfo.ssid?.removeSurrounding("\"")?:"Tidak diketahui" else "Izin lokasi diperlukan"
        } catch(_:Exception){}
        m["host"]=try{InetAddress.getLocalHost().hostName}catch(_:Exception){"Android"}
        return m
    }
    private fun esc(s:String)=s.replace("\\","\\\\").replace(";","\\\\;").replace(",","\\\\,").replace(":","\\\\:")
    private fun title(s:String){body.addView(txt(s,18,Color.WHITE,true));body.addView(space(10))}
    private fun card(build:LinearLayout.()->Unit){val v=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(14),dp(15),dp(14));background=shape(panel,18);build()};val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(14);body.addView(v,lp)}
    private fun txt(s:String,size:Int,color:Int,bold:Boolean)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(3),0,dp(3))}
    private fun field(value:String,hintText:String)=EditText(this).apply{setText(value);hint=hintText;textSize=14f;setTextColor(Color.WHITE);setHintTextColor(muted);setPadding(dp(13),dp(8),dp(13),dp(8));background=shape(panel,12);val lp=LinearLayout.LayoutParams(-1,dp(52));lp.bottomMargin=dp(9);body.addView(this,lp)}
    private fun result()=txt("Hasil akan tampil di sini.",13,Color.WHITE,false).apply{setPadding(dp(13),dp(13),dp(13),dp(13));background=shape(panel,14)}
    private fun button(s:String,run:()->Unit){val b=Button(this).apply{text=s;setTextColor(Color.WHITE);background=shape(blue,13);setOnClickListener{run()}};val lp=LinearLayout.LayoutParams(-1,dp(50));lp.bottomMargin=dp(12);body.addView(b,lp)}
    private fun note(s:String)=card{addView(txt(s,13,muted,false))}
    private fun space(n:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(n))}
    private fun shape(color:Int,r:Int)=android.graphics.drawable.GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    override fun onDestroy(){super.onDestroy();pool.shutdownNow()}
}
