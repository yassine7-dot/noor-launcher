package ma.noor.launcher

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.text.format.Formatter
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * كل إعدادات الجهاز داخل نور: الويفي، البلوتوث، الصوت، الشاشة، التطبيقات، التخزين، الوقت، حول الجهاز.
 * بنفس ستايل التطبيق، وبلا الحاجة لصفحات إعدادات الجهاز (المعطوبة في بعض أجهزة TV Box).
 */
@Suppress("DEPRECATION")
class DeviceActivity : Activity() {

    companion object {
        const val EXTRA_SECTION = "section"
        const val WIFI = "wifi"; const val BT = "bt"; const val SOUND = "sound"; const val DISPLAY = "display"
        const val APPS = "apps"; const val STORAGE = "storage"; const val TIME = "time"; const val ABOUT = "about"; const val DEV = "dev"; const val NOOR = "noor"
    }

    private lateinit var side: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var title: TextView
    private var section = SOUND
    private val main = Handler(Looper.getMainLooper())
    private val bt: BluetoothAdapter? by lazy { try { BluetoothAdapter.getDefaultAdapter() } catch (_: Exception) { null } }
    private val found = LinkedHashMap<String, BluetoothDevice>()
    private var rxOn = false

    private val btRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == BluetoothDevice.ACTION_FOUND) {
                val d: BluetoothDevice? = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                if (d != null) found[d.address] = d
            }
            if (section == BT) main.removeCallbacks(redraw).also { main.postDelayed(redraw, 300) }
        }
    }
    private val redraw = Runnable { show(section, keepFocus = true) }
    private val tick = object : Runnable {
        override fun run() { if (section == TIME || section == STORAGE) show(section, keepFocus = true); main.postDelayed(this, 5000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun t(ar: String, fr: String, en: String) = L.t(ar, fr, en)

    private data class Sec(val id: String, val icon: Int, val label: String)

    private val sections by lazy {
        listOf(
            Sec(WIFI, R.drawable.qs_wifi, t("الويفي", "Wi-Fi", "Wi-Fi")),
            Sec(BT, R.drawable.qs_bt, t("البلوتوث", "Bluetooth", "Bluetooth")),
            Sec(SOUND, R.drawable.qs_sound, t("الصوت", "Son", "Sound")),
            Sec(DISPLAY, R.drawable.qs_display, t("الشاشة", "Écran", "Display")),
            Sec(APPS, R.drawable.qs_apps, t("التطبيقات", "Applications", "Apps")),
            Sec(STORAGE, R.drawable.qs_storage, t("التخزين والذاكرة", "Stockage et mémoire", "Storage & memory")),
            Sec(TIME, R.drawable.qs_time, t("التاريخ والوقت", "Date et heure", "Date & time")),
            Sec(ABOUT, R.drawable.qs_info, t("حول الجهاز", "À propos", "About")),
            Sec(DEV, R.drawable.qs_dev, t("وضع المطور", "Options développeur", "Developer options")),
            Sec(NOOR, R.drawable.qs_more, t("إعدادات نور", "Paramètres Noor", "Noor settings")),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        section = intent.getStringExtra(EXTRA_SECTION) ?: SOUND

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = L.dir()
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF101828.toInt(), 0xFF070A12.toInt()))
        }
        // القائمة الجانبية
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(36), dp(32), dp(16), dp(16)); setBackgroundColor(0x33000000) }
        left.addView(TextView(this).apply {
            text = t("الإعدادات", "Paramètres", "Settings"); textSize = 26f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setPadding(dp(8), 0, 0, dp(18))
        })
        side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(side) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(left, LinearLayout.LayoutParams(dp(290), -1))

        // المحتوى
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(40), dp(36), dp(48), dp(16)) }
        title = TextView(this).apply { textSize = 22f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setPadding(0, 0, 0, dp(16)) }
        right.addView(title)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(right, LinearLayout.LayoutParams(0, -1, 1f))
        setContentView(root)

        for (s in sections) side.addView(sideRow(s))
        show(section)
        side.post { side.findViewWithTag<View>(section)?.requestFocus() }
    }

    override fun onResume() {
        super.onResume()
        val f = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED); addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        try { registerReceiver(btRx, f); rxOn = true } catch (_: Exception) { }
        main.postDelayed(tick, 5000)
        if (section != WIFI && section != NOOR) show(section, keepFocus = true)
    }

    override fun onPause() {
        super.onPause()
        if (rxOn) try { unregisterReceiver(btRx) } catch (_: Exception) { }
        rxOn = false
        main.removeCallbacks(tick)
        try { bt?.cancelDiscovery() } catch (_: Exception) { }
    }

    // ───────── التنقل بالريموت ─────────

    private fun inSide(v: View?): Boolean { var p = v?.parent; while (p != null) { if (p === side) return true; p = p.parent }; return false }
    private fun inContent(v: View?): Boolean { var p = v?.parent; while (p != null) { if (p === content) return true; p = p.parent }; return false }
    private val rtl get() = L.dir() == View.LAYOUT_DIRECTION_RTL

    private fun focusables(): List<View> {
        val out = ArrayList<View>()
        fun walk(v: View) { if (v.isFocusable && v.visibility == View.VISIBLE) out += v else if (v is LinearLayout) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(content); return out
    }

    private fun toContent(): Boolean {
        val f = focusables().firstOrNull() ?: return true
        f.requestFocus(); return true
    }

    private fun toSide(): Boolean { side.findViewWithTag<View>(section)?.requestFocus(); return true }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) {
            val cur = currentFocus
            val towardContent = if (rtl) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
            val towardSide = if (rtl) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
            when {
                inSide(cur) && (e.keyCode == towardContent) -> {
                    if (section == WIFI || section == NOOR) { open(section); return true }
                    return toContent()
                }
                inSide(cur) && e.keyCode == towardSide -> return true
                inContent(cur) && cur?.tag == "i:snd.vol" && (e.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) -> return super.dispatchKeyEvent(e)
                inContent(cur) && (e.keyCode == towardSide || e.keyCode == KeyEvent.KEYCODE_BACK) -> return toSide()
                inContent(cur) && e.keyCode == towardContent -> return true
                inContent(cur) && (e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || e.keyCode == KeyEvent.KEYCODE_DPAD_UP) -> {
                    val l = focusables(); val i = l.indexOf(cur)
                    val j = if (e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) i + 1 else i - 1
                    if (i >= 0 && j in l.indices) l[j].requestFocus()
                    return true
                }
                inSide(cur) && (e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || e.keyCode == KeyEvent.KEYCODE_DPAD_UP) -> {
                    val i = (0 until side.childCount).firstOrNull { side.getChildAt(it) === cur } ?: -1
                    val j = if (e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) i + 1 else i - 1
                    if (i >= 0 && j in 0 until side.childCount) side.getChildAt(j).requestFocus()
                    return true
                }
            }
        } else if (e.action == KeyEvent.ACTION_UP && e.keyCode == KeyEvent.KEYCODE_BACK && inContent(currentFocus)) return true
        return super.dispatchKeyEvent(e)
    }

    // ───────── عناصر الواجهة ─────────

    private fun sideRow(s: Sec): View = LinearLayout(this).apply {
        tag = s.id; orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        isFocusable = true; isClickable = true
        setPadding(dp(14), dp(11), dp(14), dp(11))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
        addView(ImageView(context).apply { setImageResource(s.icon) }, LinearLayout.LayoutParams(dp(22), dp(22)))
        addView(TextView(context).apply { text = s.label; textSize = 16f; setTextColor(Color.WHITE); setPadding(dp(14), 0, 0, 0); maxLines = 1 })
        background = sideBg(false, s.id == section)
        setOnFocusChangeListener { v, f ->
            v.background = sideBg(f, s.id == section)
            // التنقل بالريموت فوق/تحت يغيّر القسم مباشرة (إلا الويفي وإعدادات نور: بالضغط فقط)
            if (f && s.id != section && s.id != WIFI && s.id != NOOR) show(s.id)
        }
        setOnClickListener { open(s.id) }
    }

    private fun sideBg(focus: Boolean, sel: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(26).toFloat()
        setColor(when { focus -> 0x40FFFFFF; sel -> 0x1FFFFFFF; else -> 0 })
        if (focus) setStroke(dp(2), Color.WHITE)
    }

    private fun open(id: String) {
        when (id) {
            WIFI -> startActivity(Intent(this, WifiActivity::class.java))
            NOOR -> startActivity(Intent(this, SettingsActivity::class.java))
            else -> { show(id); content.post { toContent() } }
        }
    }


    private fun refreshSide() {
        for (i in 0 until side.childCount) side.getChildAt(i).let { it.background = sideBg(it.hasFocus(), it.tag == section) }
    }

    /** بطاقة قابلة للضغط: عنوان + وصف + قيمة على الجهة الأخرى */
    private fun item(label: String, sub: String? = null, value: String? = null, key: String = label, onClick: (() -> Unit)? = null): View =
        LinearLayout(this).apply {
            tag = "i:$key"; orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(context).apply { text = label; textSize = 17f; setTextColor(Color.WHITE); maxLines = 1 })
            if (!sub.isNullOrEmpty()) col.addView(TextView(context).apply { text = sub; textSize = 13f; setTextColor(0x99FFFFFF.toInt()) })
            addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            if (value != null) addView(TextView(context).apply { text = value; textSize = 15f; setTextColor(0xCCFFFFFF.toInt()); setPadding(dp(12), 0, 0, 0) })
            background = cardBg(false)
            isFocusable = true
            setOnFocusChangeListener { v, f -> v.background = cardBg(f) }
            if (onClick != null) { isClickable = true; setOnClickListener { onClick() } }
        }

    private fun cardBg(f: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(14).toFloat()
        setColor(if (f) 0x40FFFFFF else 0x14FFFFFF)
        if (f) setStroke(dp(2), Color.WHITE)
    }

    private fun header(s: String) = TextView(this).apply {
        text = s; textSize = 13f; setTextColor(0xFF8AB4F8.toInt()); setPadding(dp(4), dp(14), 0, dp(8))
    }

    private fun bar(pct: Int) = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100; progress = pct.coerceIn(0, 100)
        layoutParams = LinearLayout.LayoutParams(-1, dp(10)).apply { bottomMargin = dp(12); topMargin = dp(2) }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun show(id: String, keepFocus: Boolean = false) {
        section = id
        refreshSide()
        val focusKey = if (keepFocus) (content.findFocus()?.tag as? String) else null
        content.removeAllViews()
        title.text = sections.firstOrNull { it.id == id }?.label ?: ""
        when (id) {
            BT -> buildBt()
            SOUND -> buildSound()
            DISPLAY -> buildDisplay()
            APPS -> buildApps()
            STORAGE -> buildStorage()
            TIME -> buildTime()
            ABOUT -> buildAbout()
            DEV -> buildDev()
            WIFI -> content.addView(item(t("فتح صفحة الويفي", "Ouvrir le Wi-Fi", "Open Wi-Fi"), t("البحث عن الشبكات والاتصال", "Rechercher et se connecter", "Scan and connect"), key = "wifi") { open(WIFI) })
            NOOR -> content.addView(item(t("فتح إعدادات نور", "Ouvrir les paramètres Noor", "Open Noor settings"), key = "noor") { open(NOOR) })
        }
        if (focusKey != null) (content.findViewWithTag<View>(focusKey) ?: focusables().firstOrNull())?.requestFocus()
    }

    // ───────── البلوتوث ─────────

    private fun buildBt() {
        val a = bt
        if (a == null) { content.addView(item(t("هذا الجهاز لا يتوفر على بلوتوث", "Pas de Bluetooth sur cet appareil", "No Bluetooth on this device"))); return }
        val on = try { a.isEnabled } catch (_: Exception) { false }
        content.addView(item(t("البلوتوث", "Bluetooth", "Bluetooth"), null, if (on) t("يعمل", "Activé", "On") else t("متوقف", "Désactivé", "Off"), "bt.toggle") {
            val ok = try { if (on) a.disable() else a.enable() } catch (_: Exception) { false }
            if (!ok) try { startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } catch (_: Exception) { toast(t("الجهاز لا يسمح بذلك", "Action non autorisée", "Not allowed")) }
            main.postDelayed({ show(BT, true) }, 1200)
        })
        if (!on) return
        val bonded = try { a.bondedDevices?.toList() ?: emptyList() } catch (_: Exception) { emptyList() }
        content.addView(header(t("الأجهزة المرتبطة", "Appareils associés", "Paired devices")))
        if (bonded.isEmpty()) content.addView(item(t("لا يوجد جهاز مرتبط", "Aucun appareil", "No paired device")))
        for (d in bonded) content.addView(item(name(d), d.address, null, "bt.${d.address}") {
            Ui.dialog(this).setTitle(name(d)).setItems(arrayOf(t("إلغاء الربط", "Dissocier", "Unpair"))) { _, _ ->
                try { d.javaClass.getMethod("removeBond").invoke(d) } catch (_: Exception) { toast(t("تعذّر إلغاء الربط", "Impossible", "Failed")) }
                main.postDelayed({ show(BT, true) }, 800)
            }.show()
        })
        val scanning = try { a.isDiscovering } catch (_: Exception) { false }
        content.addView(header(t("أجهزة قريبة", "Appareils à proximité", "Nearby devices")))
        content.addView(item(if (scanning) t("جارٍ البحث…", "Recherche…", "Searching…") else t("بحث عن أجهزة", "Rechercher des appareils", "Search for devices"),
            t("شغّل وضع الربط في الكاسك أو الريموت أولاً", "Mettez l'appareil en mode appairage", "Put the device in pairing mode first"), null, "bt.scan") {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 8)
            found.clear()
            try { a.cancelDiscovery(); a.startDiscovery() } catch (_: Exception) { }
            main.postDelayed({ show(BT, true) }, 500)
        })
        val bondedAddr = bonded.map { it.address }.toSet()
        for (d in found.values.filter { it.address !in bondedAddr }) content.addView(item(name(d), d.address, t("ربط", "Associer", "Pair"), "bt.${d.address}") {
            try { a.cancelDiscovery(); d.createBond() } catch (_: Exception) { toast(t("تعذّر الربط", "Échec", "Failed")) }
            toast(t("جارٍ الربط…", "Association…", "Pairing…"))
        })
    }

    private fun name(d: BluetoothDevice) = try { d.name } catch (_: Exception) { null } ?: d.address

    // ───────── الصوت ─────────

    private fun buildSound() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = cur * 100 / max
        content.addView(item(t("مستوى الصوت", "Volume", "Volume"), t("استعمل يمين / يسار في الريموت", "Utilisez gauche / droite", "Use left / right"), "$pct%", "snd.vol") {}.apply {
            setOnKeyListener { _, code, ev ->
                if (ev.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
                val dir = when (code) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> if (rtl) -1 else 1
                    KeyEvent.KEYCODE_DPAD_LEFT -> if (rtl) 1 else -1
                    else -> 0
                }
                if (dir == 0) return@setOnKeyListener false
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (dir > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
                show(SOUND, true); true
            }
        })
        content.addView(bar(pct))
        content.addView(item(t("رفع الصوت", "Monter le son", "Volume up"), key = "snd.up") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); show(SOUND, true) })
        content.addView(item(t("خفض الصوت", "Baisser le son", "Volume down"), key = "snd.down") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); show(SOUND, true) })
        val muted = cur == 0
        content.addView(item(if (muted) t("إرجاع الصوت", "Réactiver le son", "Unmute") else t("كتم الصوت", "Couper le son", "Mute"), key = "snd.mute") {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, if (muted) max / 2 else 0, 0); show(SOUND, true)
        })
        content.addView(header(t("متقدم", "Avancé", "Advanced")))
        content.addView(item(t("مخرج الصوت (HDMI / SPDIF)", "Sortie audio (HDMI / SPDIF)", "Audio output (HDMI / SPDIF)"), t("يفتح إعدادات الجهاز", "Ouvre les paramètres de l'appareil", "Opens device settings"), key = "snd.adv") {
            sysOpen(Settings.ACTION_SOUND_SETTINGS)
        })
    }

    // ───────── الشاشة ─────────

    private fun buildDisplay() {
        val dm = resources.displayMetrics
        val (w, h) = try {
            val d = windowManager.defaultDisplay
            if (Build.VERSION.SDK_INT >= 23) d.mode.physicalWidth to d.mode.physicalHeight
            else android.graphics.Point().also { d.getRealSize(it) }.let { it.x to it.y }
        } catch (_: Exception) { dm.widthPixels to dm.heightPixels }
        val hz = try { windowManager.defaultDisplay.refreshRate.toInt() } catch (_: Exception) { 0 }
        content.addView(item(t("دقة الإشارة", "Résolution", "Resolution"), null, "${w}×${h}" + if (hz > 0) " · ${hz}Hz" else "", "dsp.res"))
        content.addView(item(t("دقة الواجهة", "Résolution de l'interface", "UI resolution"), null, "${dm.widthPixels}×${dm.heightPixels}", "dsp.ui"))
        val timeout = try { Settings.System.getInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT) } catch (_: Exception) { -1 }
        if (timeout > 0) content.addView(item(t("إطفاء الشاشة بعد", "Veille de l'écran", "Screen off after"), null, fmtMin(timeout), "dsp.to"))
        content.addView(header(t("متقدم", "Avancé", "Advanced")))
        content.addView(item(t("تغيير الدقة و HDR", "Changer la résolution / HDR", "Change resolution / HDR"), t("يفتح إعدادات الشاشة في الجهاز", "Ouvre les réglages d'écran de l'appareil", "Opens device display settings"), key = "dsp.adv") {
            sysOpen(Settings.ACTION_DISPLAY_SETTINGS)
        })
        content.addView(item(t("الشاشة الهادئة", "Écran ambiant", "Ambient screen"), key = "dsp.amb") { startActivity(Intent(this, AmbientActivity::class.java)) })
        content.addView(item(t("الخلفية", "Fond d'écran", "Wallpaper"), key = "dsp.wall") { startActivity(Intent(this, WallpaperPickerActivity::class.java)) })
    }

    private fun fmtMin(ms: Int): String {
        val m = ms / 60000
        return if (m >= 1) "$m " + t("دقيقة", "min", "min") else "${ms / 1000} " + t("ثانية", "s", "s")
    }

    // ───────── التطبيقات ─────────

    private fun buildApps() {
        val pm = packageManager
        val all = try { pm.getInstalledApplications(0) } catch (_: Exception) { emptyList<ApplicationInfo>() }
        val mine = all.filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        content.addView(header(t("التطبيقات المثبّتة", "Applications installées", "Installed apps") + " (${mine.size})"))
        if (mine.isEmpty()) content.addView(item(t("لا توجد تطبيقات مثبّتة", "Aucune application", "No apps")))
        for (ai in mine) {
            val label = ai.loadLabel(pm).toString()
            val ver = try { pm.getPackageInfo(ai.packageName, 0).versionName } catch (_: Exception) { null }
            val size = try { java.io.File(ai.sourceDir).length() } catch (_: Exception) { 0L }
            content.addView(item(label, ai.packageName + (ver?.let { "  ·  v$it" } ?: ""), if (size > 0) Formatter.formatShortFileSize(this, size) else null, "app.${ai.packageName}") {
                appMenu(ai.packageName, label)
            })
        }
        content.addView(header(t("تطبيقات النظام", "Applications système", "System apps")))
        content.addView(item(t("عدد تطبيقات النظام", "Applications système", "System apps"), null, "${all.size - mine.size}", "app.sys"))
    }

    private fun appMenu(pkg: String, label: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: packageManager.getLeanbackLaunchIntentForPackage(pkg)
        val items = mutableListOf<Pair<String, () -> Unit>>()
        if (launch != null) items += t("فتح", "Ouvrir", "Open") to { Ui.safeStart(this, launch) }
        items += t("إيقاف إجباري", "Forcer l'arrêt", "Force stop") to {
            try { (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg) } catch (_: Exception) { }
            toast(t("تم الإيقاف", "Arrêtée", "Stopped"))
        }
        items += t("إلغاء التثبيت", "Désinstaller", "Uninstall") to { Ui.safeStart(this, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))) }
        items += t("معلومات التطبيق", "Infos de l'application", "App info") to { Ui.safeStart(this, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
        Ui.dialog(this).setTitle(label).setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }

    // ───────── التخزين والذاكرة ─────────

    private fun buildStorage() {
        try {
            val st = StatFs(Environment.getDataDirectory().path)
            val total = st.blockCountLong * st.blockSizeLong
            val free = st.availableBlocksLong * st.blockSizeLong
            val used = total - free
            content.addView(item(t("التخزين الداخلي", "Stockage interne", "Internal storage"),
                t("مستعمل ", "Utilisé ", "Used ") + Formatter.formatShortFileSize(this, used) + t(" من ", " sur ", " of ") + Formatter.formatShortFileSize(this, total),
                t("حر ", "Libre ", "Free ") + Formatter.formatShortFileSize(this, free), "st.disk"))
            content.addView(bar((used * 100 / total.coerceAtLeast(1)).toInt()))
        } catch (_: Exception) { }
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val usedRam = mi.totalMem - mi.availMem
        content.addView(item(t("الذاكرة (RAM)", "Mémoire (RAM)", "Memory (RAM)"),
            t("مستعملة ", "Utilisée ", "Used ") + Formatter.formatShortFileSize(this, usedRam) + t(" من ", " sur ", " of ") + Formatter.formatShortFileSize(this, mi.totalMem),
            t("حرة ", "Libre ", "Free ") + Formatter.formatShortFileSize(this, mi.availMem), "st.ram"))
        content.addView(bar((usedRam * 100 / mi.totalMem.coerceAtLeast(1)).toInt()))
        content.addView(item(t("تحرير الذاكرة", "Libérer la mémoire", "Free up memory"), t("يوقف التطبيقات الخاملة في الخلفية", "Arrête les applis inactives en arrière-plan", "Stops idle background apps"), key = "st.clean") {
            val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
            val pm = packageManager
            try {
                pm.getInstalledApplications(0).forEach { if (it.packageName != packageName) try { am.killBackgroundProcesses(it.packageName) } catch (_: Exception) { } }
            } catch (_: Exception) { }
            main.postDelayed({
                val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
                val gained = (after - before).coerceAtLeast(0)
                toast(t("تم تحرير ", "Libéré : ", "Freed ") + Formatter.formatShortFileSize(this, gained))
                show(STORAGE, true)
            }, 1200)
        })
        content.addView(item(t("مسح ذاكرة نور المؤقتة", "Vider le cache de Noor", "Clear Noor cache"), key = "st.cache") {
            try { cacheDir.deleteRecursively(); externalCacheDir?.deleteRecursively() } catch (_: Exception) { }
            toast(t("تم", "Fait", "Done")); show(STORAGE, true)
        })
    }

    // ───────── التاريخ والوقت ─────────

    private fun buildTime() {
        val now = System.currentTimeMillis()
        val tz = TimeZone.getDefault()
        val fmt = SimpleDateFormat("EEEE d MMMM yyyy  ·  HH:mm", L.locale())
        content.addView(item(t("الوقت في نور", "Heure dans Noor", "Time in Noor"), fmt.format(Date(now)), null, "tm.now"))
        content.addView(item(t("المنطقة الزمنية", "Fuseau horaire", "Time zone"), tz.id, gmt(tz.getOffset(now)), "tm.tz"))
        val auto = try { Settings.Global.getInt(contentResolver, Settings.Global.AUTO_TIME) == 1 } catch (_: Exception) { false }
        content.addView(item(t("الوقت التلقائي من الإنترنت", "Heure automatique", "Automatic time"), null, if (auto) t("مفعّل", "Activé", "On") else t("متوقف", "Désactivé", "Off"), "tm.auto"))
        content.addView(header(t("الضبط", "Réglage", "Adjust")))
        content.addView(item(t("تصحيح الساعة داخل نور", "Corriger l'heure dans Noor", "Fix the clock in Noor"),
            t("إذا كانت ساعة الجهاز غالطة، صحّحها هنا (الساعة والصلاة)", "Si l'heure de l'appareil est fausse (horloge et prières)", "If the device clock is wrong (clock and prayers)"), AppClock.label(Prefs(this).clockMode), "tm.fix") {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        content.addView(item(t("ضبط تاريخ ووقت الجهاز", "Date et heure de l'appareil", "Device date & time"), t("يفتح إعدادات الجهاز", "Ouvre les paramètres de l'appareil", "Opens device settings"), key = "tm.sys") {
            sysOpen(Settings.ACTION_DATE_SETTINGS)
        })
    }

    private fun gmt(off: Int): String {
        val m = off / 60000
        return String.format(Locale.US, "GMT%s%02d:%02d", if (m < 0) "-" else "+", Math.abs(m) / 60, Math.abs(m) % 60)
    }

    // ───────── حول الجهاز ─────────

    private fun buildAbout() {
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
        content.addView(item(t("الموديل", "Modèle", "Model"), null, "${Build.MANUFACTURER} ${Build.MODEL}".trim(), "ab.model"))
        content.addView(item(t("المعالج", "Processeur", "Board"), null, Build.HARDWARE ?: Build.BOARD, "ab.hw"))
        content.addView(item("Android", null, "${Build.VERSION.RELEASE}  (API ${Build.VERSION.SDK_INT})", "ab.os"))
        content.addView(item(t("نسخة النظام", "Version du système", "Build"), Build.DISPLAY, null, "ab.build"))
        content.addView(item(t("عنوان IP", "Adresse IP", "IP address"), t("للاتصال بالـ ADB: المنفذ 5555", "Pour ADB : port 5555", "For ADB: port 5555"), SysSettings.ip() ?: "—", "ab.ip"))
        content.addView(item(t("مدة التشغيل", "Allumé depuis", "Uptime"), null, Ui.fmtDuration(SystemClock.elapsedRealtime()), "ab.up"))
        content.addView(item(t("نسخة نور", "Version de Noor", "Noor version"), null, ver ?: "", "ab.noor"))
        content.addView(header(t("متقدم", "Avancé", "Advanced")))
        content.addView(item(t("إعادة تشغيل الجهاز", "Redémarrer", "Restart"), t("اضغط مطولاً على زر التشغيل في الريموت", "Appui long sur le bouton power de la télécommande", "Long-press the remote's power button"), key = "ab.rb"))
        content.addView(item(t("إعدادات الجهاز الأصلية", "Paramètres d'origine", "Original device settings"), t("للحالات الخاصة فقط", "Pour les cas particuliers", "For special cases only"), key = "ab.sys") {
            val mbox = packageManager.getLaunchIntentForPackage("com.mbx.settingsmbox")
            if (mbox != null) Ui.safeStart(this, mbox) else sysOpen(Settings.ACTION_SETTINGS)
        })
    }

    // ───────── وضع المطور ─────────

    private fun devOn() = try { Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) == 1 } catch (_: Exception) { false }
    private fun adbOn() = try { Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED) == 1 } catch (_: Exception) { false }

    private fun buildDev() {
        val dev = devOn(); val adb = adbOn()
        content.addView(item(t("وضع المطور", "Mode développeur", "Developer mode"), null, if (dev) t("مفعّل", "Activé", "On") else t("غير مفعّل", "Désactivé", "Off"), "dv.state"))
        content.addView(item(t("تصحيح USB / ADB", "Débogage USB / ADB", "USB debugging / ADB"),
            if (canWrite()) t("اضغط للتشغيل أو الإيقاف", "Appuyez pour activer / désactiver", "Press to toggle") else t("يُشغَّل من خيارات المطور", "S'active dans les options développeur", "Enable it in developer options"),
            if (adb) t("يعمل", "Activé", "On") else t("متوقف", "Désactivé", "Off"), "dv.adb") {
            if (canWrite()) {
                try { Settings.Global.putInt(contentResolver, Settings.Global.ADB_ENABLED, if (adb) 0 else 1) } catch (_: Exception) { }
                main.postDelayed({ show(DEV, true) }, 600)
            } else openDev()
        })
        content.addView(item(t("فتح خيارات المطور", "Ouvrir les options développeur", "Open developer options"),
            if (dev) t("هنا تشغّل تصحيح USB", "Activez ici le débogage USB", "Turn on USB debugging here") else t("إذا لم تُفتح: اضغط 7 مرات على Build في «حول»", "Sinon : appuyez 7 fois sur Build dans « À propos »", "If it won't open: press Build 7 times in About"),
            null, "dv.open") { openDev() })
        if (!dev) content.addView(item(t("تفعيل وضع المطور", "Activer le mode développeur", "Enable developer mode"),
            t("يفتح «حول الجهاز»: اضغط 7 مرات على Build", "Ouvre « À propos » : appuyez 7 fois sur Build", "Opens About: press Build 7 times"), null, "dv.enable") { openAboutSys() })
        content.addView(header(t("الاتصال من التيليفون", "Connexion depuis le téléphone", "Connect from phone")))
        content.addView(item(t("عنوان ADB", "Adresse ADB", "ADB address"), t("أدخله في تطبيق ADB في التيليفون", "À saisir dans l'appli ADB du téléphone", "Enter it in the phone's ADB app"), (SysSettings.ip() ?: "—") + ":5555", "dv.ip"))
    }

    private fun canWrite() = checkSelfPermissionCompat("android.permission.WRITE_SECURE_SETTINGS")
    private fun checkSelfPermissionCompat(p: String) = try { checkCallingOrSelfPermission(p) == PackageManager.PERMISSION_GRANTED } catch (_: Exception) { false }

    private fun openDev() {
        val list = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Intent.ACTION_MAIN).setClassName("com.android.tv.settings", "com.android.tv.settings.system.development.DevelopmentActivity"),
            Intent(Intent.ACTION_MAIN).setClassName("com.android.settings", "com.android.settings.Settings\$DevelopmentSettingsActivity"),
        )
        for (i in list) {
            if (i.resolveActivity(packageManager) == null) continue
            try { startActivity(i); return } catch (_: Exception) { }
        }
        toast(t("فعّل وضع المطور أولاً: اضغط 7 مرات على Build", "Activez d'abord le mode développeur (7 × Build)", "Enable developer mode first (press Build 7 times)"))
        openAboutSys()
    }

    private fun openAboutSys() {
        val list = listOf(
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Intent.ACTION_MAIN).setClassName("com.android.tv.settings", "com.android.tv.settings.about.AboutActivity"),
        )
        for (i in list) {
            if (i.resolveActivity(packageManager) == null) continue
            try { startActivity(i); return } catch (_: Exception) { }
        }
        packageManager.getLaunchIntentForPackage("com.mbx.settingsmbox")?.let { Ui.safeStart(this, it) } ?: sysOpen(Settings.ACTION_SETTINGS)
    }

    private fun sysOpen(action: String) = SysSettings.open(this, action)
}
