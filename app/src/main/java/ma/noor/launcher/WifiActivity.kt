package ma.noor.launcher

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.wifi.ScanResult
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * صفحة ويفي خاصة بنور: لائحة الشبكات، إدخال الرمز، الاتصال، النسيان، التشغيل/الإيقاف.
 * تُستعمل لأن صفحة الويفي في بعض أجهزة TV Box معطوبة (شاشة سوداء).
 */
@Suppress("DEPRECATION")
class WifiActivity : Activity() {

    private lateinit var wm: WifiManager
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var toggle: TextView
    private val main = Handler(Looper.getMainLooper())
    private var connectingTo: String? = null

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { render() }
    }
    private val rescan = object : Runnable {
        override fun run() { scan(); main.postDelayed(this, 12_000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = L.dir()
            setBackgroundColor(0xFF0B0F1A.toInt())
            setPadding(dp(60), dp(32), dp(60), dp(16))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text = L.t("الويفي", "Wi-Fi", "Wi-Fi"); textSize = 28f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        toggle = pill("").apply { setOnClickListener { setEnabled(!wm.isWifiEnabled) } }
        head.addView(toggle)
        head.addView(pill(L.t("تحديث", "Actualiser", "Refresh")).apply { setOnClickListener { scan(); toast(L.t("جارٍ البحث…", "Recherche…", "Scanning…")) } },
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
        root.addView(head)
        status = TextView(this).apply { textSize = 14f; setTextColor(0xCCFFFFFF.toInt()); setPadding(0, dp(8), 0, dp(14)) }
        root.addView(status)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { isFillViewport = true; addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 7)
        }
    }

    override fun onResume() {
        super.onResume()
        val f = IntentFilter().apply {
            addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)
        }
        registerReceiver(rx, f)
        render()
        main.post(rescan)
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(rx) } catch (_: Exception) { }
        main.removeCallbacks(rescan)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        scan(); render()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun scan() { try { if (wm.isWifiEnabled) wm.startScan() } catch (_: Exception) { } }

    private fun setEnabled(on: Boolean) {
        val ok = try { wm.setWifiEnabled(on) } catch (_: Exception) { false }
        if (!ok) toast(L.t("الجهاز لا يسمح بتشغيل الويفي من هنا", "L'appareil n'autorise pas cette action", "The device doesn't allow this here"))
        main.postDelayed({ render(); scan() }, 1500)
    }

    private fun clean(ssid: String?) = ssid?.removePrefix("\"")?.removeSuffix("\"")?.takeIf { it.isNotEmpty() && it != "<unknown ssid>" }

    private fun secured(r: ScanResult) = r.capabilities.contains("WPA") || r.capabilities.contains("WEP") || r.capabilities.contains("SAE")

    private fun bars(level: Int): String = when (WifiManager.calculateSignalLevel(level, 4)) {
        3 -> "▂▄▆█"; 2 -> "▂▄▆ "; 1 -> "▂▄  "; else -> "▂   "
    }

    private fun saved(): List<WifiConfiguration> = try { wm.configuredNetworks ?: emptyList() } catch (_: Exception) { emptyList() }

    private fun render() {
        val on = wm.isWifiEnabled
        toggle.text = if (on) L.t("الويفي: يعمل", "Wi-Fi : activé", "Wi-Fi: on") else L.t("الويفي: متوقف", "Wi-Fi : désactivé", "Wi-Fi: off")
        val info = wm.connectionInfo
        val cur = clean(info?.ssid)
        val ip = SysSettings.ip()
        status.text = when {
            !on -> L.t("الويفي متوقف. اضغط على الزر لتشغيله.", "Le Wi-Fi est désactivé.", "Wi-Fi is off.")
            cur != null && (info?.networkId ?: -1) != -1 -> L.t("متصل بـ ", "Connecté à ", "Connected to ") + cur + (ip?.let { "   ·   IP  $it" } ?: "")
            connectingTo != null -> L.t("جارٍ الاتصال بـ ", "Connexion à ", "Connecting to ") + connectingTo + "…"
            else -> L.t("غير متصل. اختر شبكة.", "Non connecté. Choisissez un réseau.", "Not connected. Pick a network.")
        }
        if (cur != null && cur == connectingTo) connectingTo = null

        val hadFocus = list.findFocus()?.tag as? String
        list.removeAllViews()
        if (!on) return
        val results = try { wm.scanResults ?: emptyList() } catch (_: Exception) { emptyList() }
        val best = results.filter { !it.SSID.isNullOrEmpty() }.groupBy { it.SSID }.map { (_, v) -> v.maxByOrNull { it.level }!! }
            .sortedWith(compareByDescending<ScanResult> { it.SSID == cur }.thenByDescending { it.level })
        if (best.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                    L.t("اسمح لنور بالوصول إلى الموقع لعرض الشبكات (شرط من Android).", "Autorisez la localisation pour voir les réseaux (exigé par Android).", "Allow location to list networks (required by Android).")
                else L.t("جارٍ البحث عن الشبكات…", "Recherche des réseaux…", "Searching for networks…")
                textSize = 15f; setTextColor(0xB3FFFFFF.toInt()); setPadding(0, dp(20), 0, 0)
            })
            return
        }
        val savedSsids = saved().mapNotNull { clean(it.SSID) }.toSet()
        for (r in best) {
            val isCur = r.SSID == cur
            val sub = when {
                isCur -> L.t("متصل", "Connecté", "Connected")
                r.SSID == connectingTo -> L.t("جارٍ الاتصال…", "Connexion…", "Connecting…")
                r.SSID in savedSsids -> L.t("محفوظة", "Enregistré", "Saved")
                secured(r) -> L.t("محمية بكلمة سر", "Sécurisé", "Secured")
                else -> L.t("مفتوحة", "Ouvert", "Open")
            }
            list.addView(row(r, sub, isCur, r.SSID in savedSsids))
        }
        hadFocus?.let { t -> list.findViewWithTag<View>(t)?.requestFocus() } ?: list.getChildAt(0)?.requestFocus()
    }

    private fun row(r: ScanResult, sub: String, isCur: Boolean, isSaved: Boolean): View = LinearLayout(this).apply {
        tag = r.SSID
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        isFocusable = true; isClickable = true
        setPadding(dp(18), dp(12), dp(18), dp(12))
        background = rowBg(false, isCur)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
        addView(TextView(context).apply {
            text = bars(r.level); textSize = 15f; setTextColor(if (isCur) 0xFF5FE3A6.toInt() else Color.WHITE)
            typeface = Typeface.MONOSPACE
        })
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), 0) }
        col.addView(TextView(context).apply { text = r.SSID; textSize = 17f; setTextColor(Color.WHITE); maxLines = 1 })
        col.addView(TextView(context).apply { text = sub; textSize = 12.5f; setTextColor(if (isCur) 0xFF5FE3A6.toInt() else 0x99FFFFFF.toInt()) })
        addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(context).apply { text = if (secured(r)) "🔒" else ""; textSize = 15f })
        setOnFocusChangeListener { v, f -> v.background = rowBg(f, isCur) }
        setOnClickListener { onPick(r, isSaved) }
        setOnLongClickListener { if (isSaved) forget(r.SSID); true }
    }

    private fun rowBg(f: Boolean, cur: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(if (f) 0x40FFFFFF else if (cur) 0x2236D399 else 0x14FFFFFF)
        if (f) setStroke(dp(2), Color.WHITE)
    }

    private fun pill(t: String) = TextView(this).apply {
        text = t; textSize = 14f; setTextColor(Color.WHITE); isFocusable = true; isClickable = true
        setPadding(dp(16), dp(8), dp(16), dp(8))
        background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0x26FFFFFF) }
        setOnFocusChangeListener { v, f ->
            (v.background as GradientDrawable).setColor(if (f) Color.WHITE else 0x26FFFFFF)
            (v as TextView).setTextColor(if (f) Color.BLACK else Color.WHITE)
        }
    }

    private fun onPick(r: ScanResult, isSaved: Boolean) {
        if (clean(wm.connectionInfo?.ssid) == r.SSID) {
            Ui.dialog(this).setTitle(r.SSID).setItems(arrayOf(
                L.t("قطع الاتصال", "Déconnecter", "Disconnect"), L.t("نسيان الشبكة", "Oublier le réseau", "Forget network"),
            )) { _, i -> if (i == 0) wm.disconnect() else forget(r.SSID); main.postDelayed({ render() }, 800) }.show()
            return
        }
        val existing = saved().firstOrNull { clean(it.SSID) == r.SSID }
        if (existing != null) { join(existing.networkId, r.SSID); return }
        if (!secured(r)) { connect(r, null); return }
        val input = EditText(this).apply {
            hint = L.t("كلمة سر الويفي", "Mot de passe Wi-Fi", "Wi-Fi password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setSingleLine()
        }
        Ui.dialog(this).setTitle(r.SSID).setView(LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input, -1, -2) })
            .setPositiveButton(L.t("اتصال", "Connecter", "Connect")) { _, _ ->
                val pw = input.text.toString()
                if (pw.length < 8 && !r.capabilities.contains("WEP")) toast(L.t("كلمة السر قصيرة (8 أحرف على الأقل)", "Mot de passe trop court (8 min.)", "Password too short (8+)"))
                else connect(r, pw)
            }
            .setNegativeButton(L.t("إلغاء", "Annuler", "Cancel"), null).show()
        input.requestFocus()
    }

    private fun connect(r: ScanResult, pw: String?) {
        val c = WifiConfiguration().apply {
            SSID = "\"" + r.SSID + "\""
            when {
                pw == null -> allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                r.capabilities.contains("WEP") -> {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.OPEN)
                    allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.SHARED)
                    wepKeys[0] = if (pw.matches(Regex("[0-9A-Fa-f]{10}|[0-9A-Fa-f]{26}"))) pw else "\"" + pw + "\""
                    wepTxKeyIndex = 0
                }
                else -> preSharedKey = "\"" + pw + "\""
            }
        }
        val id = try { wm.addNetwork(c) } catch (_: Exception) { -1 }
        if (id == -1) {
            toast(L.t("تعذّر حفظ الشبكة على هذا الجهاز", "Impossible d'enregistrer ce réseau", "Couldn't save this network"))
            return
        }
        try { wm.saveConfiguration() } catch (_: Exception) { }
        join(id, r.SSID)
    }

    private fun join(id: Int, ssid: String) {
        connectingTo = ssid
        try { wm.disconnect(); wm.enableNetwork(id, true); wm.reconnect() } catch (_: Exception) { }
        render()
        main.postDelayed({
            if (connectingTo == ssid && clean(wm.connectionInfo?.ssid) != ssid) {
                connectingTo = null; render()
                toast(L.t("لم يتم الاتصال. تأكد من كلمة السر.", "Échec de connexion. Vérifiez le mot de passe.", "Couldn't connect. Check the password."))
            }
        }, 20_000)
    }

    private fun forget(ssid: String) {
        saved().filter { clean(it.SSID) == ssid }.forEach { try { wm.removeNetwork(it.networkId) } catch (_: Exception) { } }
        try { wm.saveConfiguration() } catch (_: Exception) { }
        toast(L.t("تم نسيان ", "Réseau oublié : ", "Forgot ") + ssid)
        render()
    }
}
