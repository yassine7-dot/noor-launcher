package ma.noor.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import ma.noor.launcher.adhan.AdhanScheduler
import ma.noor.launcher.boot.AutoStart
import ma.noor.launcher.prayer.CalcMethod
import ma.noor.launcher.prayer.Cities
import ma.noor.launcher.prayer.Prayer
import ma.noor.launcher.radio.RadioBrowser
import org.json.JSONObject
import kotlin.concurrent.thread

class SettingsActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout
    private val main = Handler(Looper.getMainLooper())

    private lateinit var cats: LinearLayout
    private var cat = 0
    private val dark get() = prefs.themeDark
    private val ink get() = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B2330.toInt()
    private val ink2 get() = if (dark) 0x99FFFFFF.toInt() else 0x991B2330.toInt()
    private val accent get() = if (dark) 0xFF5FE3A6.toInt() else 0xFF1E7BD8.toInt()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_settings)
        prefs = Prefs(this)
        list = findViewById(R.id.list)
        cats = findViewById(R.id.cats)
        cat = intent.getIntExtra("cat", 0)
        buildAll()
        cats.getChildAt(cat)?.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        Wallpaper.show(this, findViewById(R.id.wallpaper), findViewById(R.id.wallScrim))
    }

    override fun onRestart() {
        super.onRestart()
        build()
    }

    private val catNames get() = listOf(
        R.drawable.ic_home to L.t("الشاشة الرئيسية", "Écran d'accueil", "Home screen"),
        R.drawable.qs_sleep to L.t("مواقيت الصلاة", "Heures de prière", "Prayer times"),
        R.drawable.ic_refresh to L.t("الساعة واللغة", "Heure et langue", "Clock & language"),
        R.drawable.qs_tv to L.t("الخلفية والمظهر", "Fond et apparence", "Wallpaper & look"),
        R.drawable.ic_play to L.t("التشغيل والنوم", "Lecture et veille", "Playback & sleep"),
        R.drawable.ic_settings to L.t("التلفاز والتشغيل التلقائي", "TV et démarrage auto", "TV & auto-start"),
        R.drawable.ic_check to L.t("التحديثات وحول التطبيق", "Mises à jour et à propos", "Updates & about"),
    )

    /** بناء اللوح كاملاً بألوان المظهر المختار */
    private fun buildAll() {
        val panel = findViewById<View>(R.id.panel)
        panel.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            if (dark) intArrayOf(0xEB0F1622.toInt(), 0xE60A0F18.toInt()) else intArrayOf(0xEBEEF1F5.toInt(), 0xE6E2E7ED.toInt()))
        findViewById<TextView>(R.id.title).apply { text = L.t("باقي الإعدادات", "Autres paramètres", "More settings"); setTextColor(ink) }
        findViewById<TextView>(R.id.appInfo).apply {
            text = L.t("نور لانشر ", "Noor Launcher ", "Noor Launcher ") + ma.noor.launcher.update.Updater.currentVersion(this@SettingsActivity) + "  •  Powered by YASSINE BIYI"
            setTextColor(ink2)
        }
        cats.removeAllViews()
        catNames.forEachIndexed { i, (icon, name) ->
            val v = TextView(this).apply {
                text = name; textSize = 13.5f; maxLines = 1
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                compoundDrawablePadding = dp(10)
                isFocusable = true; isClickable = true
                setCompoundDrawablesRelativeWithIntrinsicBounds(androidx.core.content.ContextCompat.getDrawable(this@SettingsActivity, icon)?.mutate()?.apply { setBounds(0, 0, dp(18), dp(18)) }, null, null, null)
            }
            v.setOnFocusChangeListener { _, f -> if (f && cat != i) { cat = i; build() }; styleCat(v, i) }
            v.setOnClickListener { cat = i; build(); list.getChildAt(0)?.requestFocus() }
            cats.addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(3) })
        }
        build()
    }

    private fun styleCat(v: TextView, i: Int) {
        val on = i == cat
        val f = v.hasFocus()
        val bg = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(when {
                f -> if (dark) 0xFFFFFFFF.toInt() else 0xFF1E7BD8.toInt()
                on -> if (dark) 0x26FFFFFF else 0x261E7BD8
                else -> 0
            })
        }
        v.background = bg
        val c = if (f) (if (dark) 0xFF0B1420.toInt() else 0xFFFFFFFF.toInt()) else ink
        v.setTextColor(c)
        v.typeface = android.graphics.Typeface.create("sans-serif-medium", if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        v.compoundDrawablesRelative[0]?.setTint(c)
    }

    private fun onOff(b: Boolean) = if (b) L.t("مفعّل", "Activé", "On") else L.t("متوقف", "Désactivé", "Off")

    private fun build() {
        val focusedIndex = (0 until list.childCount).firstOrNull { list.getChildAt(it).hasFocus() }
        list.removeAllViews()
        for (i in 0 until cats.childCount) styleCat(cats.getChildAt(i) as TextView, i)
        when (cat) {
            0 -> {
                section(L.t("المظهر", "Apparence", "Appearance"))
                row(L.t("لون الواجهة", "Couleur de l'interface", "Interface color"), if (dark) L.t("داكن", "Sombre", "Dark") else L.t("فاتح", "Clair", "Light")) {
                    prefs.themeDark = !prefs.themeDark; buildAll(); cats.getChildAt(cat)?.let { } ; list.getChildAt(1)?.requestFocus()
                }
                section(L.t("أعلى الشاشة", "Haut de l'écran", "Top of screen"))
                toggle(L.t("إظهار الصلاة القادمة", "Afficher la prochaine prière", "Show next prayer"), prefs.showPrayer) { prefs.showPrayer = !prefs.showPrayer; build() }
                row(L.t("الطقس والمدينة", "Météo et ville", "Weather & city"), L.city(prefs.cityName)) { pickCity() }
                section(L.t("شاهد الآن", "À regarder", "Watch now"))
                toggle(L.t("إظهار \"شاهد الآن\"", "Afficher « À regarder »", "Show \"Watch now\""), prefs.showWatch) { prefs.showWatch = !prefs.showWatch; build() }
                row(L.t("مصدر البوسترات (مفتاح TMDB)", "Source des affiches (clé TMDB)", "Poster source (TMDB key)"),
                    if (prefs.tmdbKey.isBlank()) L.t("Netfly فقط", "Netfly seulement", "Netfly only") else L.t("Netfly ثم TMDB ✓", "Netfly puis TMDB ✓", "Netfly then TMDB ✓")) { askTmdb() }
                section(L.t("شريط التطبيقات", "Barre d'applications", "Apps bar"))
                row(L.t("تطبيقات الشاشة الرئيسية", "Applications de l'accueil", "Home screen apps"), "${prefs.favorites.size}") { AppsActivity.pick(this) }
            }
            1 -> {
                row(L.t("المدينة", "Ville", "City"), L.city(prefs.cityName)) { pickCity() }
                row(L.t("تحديد الموقع تلقائياً (عبر الإنترنت)", "Localisation automatique (Internet)", "Detect location automatically (Internet)"), "") { autoLocate() }
                row(L.t("طريقة حساب أوقات الصلاة", "Méthode de calcul des prières", "Prayer time calculation method"), CalcMethod.from(prefs.method).label) { pickMethod() }
                row(L.t("تصحيح أوقات الصلاة يدوياً (دقائق)", "Ajuster les heures de prière (minutes)", "Adjust prayer times (minutes)"), offsetsSummary()) { pickOffsetPrayer() }
                row(L.t("تصحيح التاريخ الهجري", "Corriger la date hégirienne", "Adjust Hijri date"), signed(prefs.hijriAdjust) + L.t(" يوم", " jour", " day")) { pickHijri() }
                toggle(L.t("تنبيه وقت الأذان", "Alerte de l'adhan", "Adhan alert"), prefs.adhanAlert) { prefs.adhanAlert = !prefs.adhanAlert; AdhanScheduler.schedule(this); build() }
            }
            2 -> {
                row("اللغة / Langue / Language", L.NAMES[L.CODES.indexOf(L.lang).coerceAtLeast(0)]) { pickLanguage() }
                row(L.t("تصحيح الساعة", "Correction de l'heure", "Clock correction"), AppClock.label(prefs.clockMode)) { pickClock() }
                row(L.t("صيغة الساعة", "Format de l'heure", "Clock format"), if (prefs.use24h) L.t("24 ساعة", "24 heures", "24-hour") else L.t("12 ساعة", "12 heures", "12-hour")) {
                    prefs.use24h = !prefs.use24h; build()
                }
            }
            3 -> {
                row(L.t("لون الواجهة", "Couleur de l'interface", "Interface color"), if (dark) L.t("داكن", "Sombre", "Dark") else L.t("فاتح", "Clair", "Light")) {
                    prefs.themeDark = !prefs.themeDark; buildAll(); list.getChildAt(0)?.requestFocus()
                }
                toggle(L.t("خلفية الطبيعة (تتجدد كل يوم)", "Fond d'écran nature", "Nature wallpaper"), prefs.wallpaperOn) { prefs.wallpaperOn = !prefs.wallpaperOn; build() }
                if (prefs.wallpaperOn) row(L.t("اختيار الخلفية", "Choisir le fond d'écran", "Choose wallpaper"), if (prefs.wallpaperFixed.isEmpty()) L.t("تلقائي كل يوم", "Automatique chaque jour", "Automatic every day") else L.t("صورة مختارة", "Image choisie", "Chosen picture")) {
                    startActivity(Intent(this, WallpaperPickerActivity::class.java))
                }
                row(L.t("الشاشة الهادئة (صور الطبيعة)", "Écran ambiant (nature)", "Ambient screen (nature)"), ambientLabel(prefs.ambientMinutes)) { pickAmbient() }
            }
            4 -> {
                row(L.t("عرض أغنية Spotify في الشاشة الهادئة", "Afficher la musique Spotify (écran ambiant)", "Show Spotify song on ambient screen"),
                    if (ma.noor.launcher.media.NowPlaying.hasAccess(this)) L.t("مفعّل ✓", "Activé ✓", "On ✓") else L.t("اضغط للتفعيل", "Appuyez pour activer", "Press to enable")) {
                    val ok = try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); true } catch (_: Exception) { false }
                    if (!ok) Ui.dialog(this).setTitle(L.t("الوصول إلى الإشعارات", "Accès aux notifications", "Notification access"))
                        .setMessage(L.t("جهازك لا يعرض هذه الصفحة. فعّلها مرة واحدة عبر الأمر:\n\n", "Cette page n'existe pas sur votre appareil. Activez-la une fois avec :\n\n", "Your device doesn't show this page. Enable it once with:\n\n") + ma.noor.launcher.media.NowPlaying.ADB)
                        .setPositiveButton("OK", null).show()
                }
                row(L.t("إطفاء التلفاز مع مؤقّت النوم", "Éteindre la TV avec la minuterie", "Turn off TV with sleep timer"),
                    if (ma.noor.launcher.sleep.SleepTimer.canSleepDevice(this)) L.t("مفعّل ✓", "Activé ✓", "On ✓") else L.t("اضغط للتفعيل", "Appuyez pour activer", "Press to enable")) {
                    val ok = try {
                        startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                            .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, android.content.ComponentName(this, ma.noor.launcher.sleep.SleepAdmin::class.java)))
                        true
                    } catch (_: Exception) { false }
                    if (!ok) Ui.dialog(this).setTitle(L.t("إطفاء التلفاز", "Éteindre la TV", "Turn off TV"))
                        .setMessage(L.t("فعّله مرة واحدة عبر الأمر:\n\n", "Activez-le une fois avec :\n\n", "Enable it once with:\n\n") + ma.noor.launcher.sleep.SleepTimer.ADB)
                        .setPositiveButton("OK", null).show()
                }
            }
            5 -> {
                row(L.t("الواجهة الرئيسية للجهاز", "Écran d'accueil de l'appareil", "Device home screen"), if (AutoStart.isDefaultHome(this)) L.t("مفعّلة ✓", "Activé ✓", "On ✓") else L.t("اضغط للتفعيل", "Appuyez pour activer", "Press to enable")) {
                    if (AutoStart.isDefaultHome(this)) Toast.makeText(this, L.t("نور لانشر هي الواجهة الرئيسية", "Noor Launcher est l'écran d'accueil", "Noor Launcher is the home screen"), Toast.LENGTH_SHORT).show()
                    else AutoStart.requestDefaultHome(this)
                }
                if (!AutoStart.isDefaultHome(this)) {
                    row(L.t("تعويض واجهة Android بنور لانشر (زر Home)", "Remplacer l'accueil Android (touche Home)", "Replace Android home (Home key)"),
                        if (ma.noor.launcher.boot.HomeRedirectService.isEnabled(this)) L.t("مفعّل ✓", "Activé ✓", "On ✓") else L.t("اضغط للتفعيل", "Appuyez pour activer", "Press to enable")) {
                        AutoStart.openAccessibility(this)
                    }
                }
                toggle(L.t("فتح الواجهة عند تشغيل التلفاز", "Ouvrir à l'allumage de la TV", "Open when the TV turns on"), prefs.autoStart) {
                    prefs.autoStart = !prefs.autoStart
                    AutoStart.startWatcher(this)
                    if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) AutoStart.requestOverlay(this)
                    build()
                }
                if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) {
                    row(L.t("إذن الظهور فوق التطبيقات (مطلوب)", "Autorisation « superposition » (requise)", "\"Display over other apps\" (required)"), L.t("اضغط للسماح", "Appuyez pour autoriser", "Press to allow")) { AutoStart.requestOverlay(this) }
                }
                row(L.t("إعدادات الجهاز", "Paramètres de l'appareil", "Device settings"), "") { Ui.safeStart(this, Intent(Settings.ACTION_SETTINGS)) }
            }
            else -> {
                row(L.t("البحث عن تحديث", "Rechercher une mise à jour", "Check for updates"), L.t("النسخة ", "Version ", "Version ") + ma.noor.launcher.update.Updater.currentVersion(this)) {
                    ma.noor.launcher.update.Updater.check(this, manual = true)
                }
                row(L.t("حول التطبيق", "À propos", "About"), L.t("تطوير ياسين بيي", "Développé par Yassine Biyi", "Developed by Yassine Biyi")) { about() }
            }
        }
        focusedIndex?.let { list.getChildAt(it.coerceAtMost(list.childCount - 1))?.requestFocus() }
    }

    private fun section(t: String) {
        list.addView(TextView(this).apply {
            text = t; textSize = 11.5f; setTextColor(accent)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            setPadding(dp(10), dp(10), dp(10), dp(4))
        })
    }

    private fun rowBg(): android.graphics.drawable.Drawable {
        val sl = android.graphics.drawable.StateListDrawable()
        sl.addState(intArrayOf(android.R.attr.state_focused), android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(if (dark) 0x26FFFFFF else 0xFFFFFFFF.toInt())
            setStroke(dp(2), if (dark) 0xFFFFFFFF.toInt() else 0xFF1E7BD8.toInt())
        })
        sl.addState(intArrayOf(), android.graphics.drawable.ColorDrawable(0))
        return sl
    }

    private fun baseRow(title: String, end: View?, onClick: () -> Unit): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rowBg(); isFocusable = true; isClickable = true
            setOnClickListener { onClick() }
        }
        r.addView(TextView(this).apply { text = title; textSize = 13.5f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f))
        if (end != null) r.addView(end)
        list.addView(r)
        return r
    }

    private fun row(title: String, value: String, onClick: () -> Unit) {
        val end = if (value.isEmpty()) TextView(this).apply { text = "‹"; textSize = 16f; setTextColor(ink2) }
        else TextView(this).apply { text = "$value  ‹"; textSize = 12f; setTextColor(ink2); maxLines = 1; maxWidth = dp(200) }
        baseRow(title, end, onClick)
    }

    private fun toggle(title: String, on: Boolean, onClick: () -> Unit) {
        val track = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (on) 0xFF1E7BD8.toInt() else if (dark) 0x4DFFFFFF else 0xFFC3CAD4.toInt())
            }
            addView(View(this@SettingsActivity).apply {
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0xFFFFFFFF.toInt()) }
            }, FrameLayout.LayoutParams(dp(15), dp(15), android.view.Gravity.CENTER_VERTICAL or (if (on) android.view.Gravity.END else android.view.Gravity.START)).apply { setMargins(dp(2), 0, dp(2), 0) })
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(20))
        }
        baseRow(title, track, onClick)
    }

    private fun askTmdb() {
        val e = android.widget.EditText(this).apply { setText(prefs.tmdbKey); hint = "API key (v3)"; setSingleLine() }
        val box = FrameLayout(this).apply { setPadding(dp(24), dp(8), dp(24), 0); addView(e) }
        Ui.dialog(this).setTitle(L.t("مفتاح TMDB لبوسترات الأفلام", "Clé TMDB pour les affiches", "TMDB key for posters"))
            .setMessage(L.t("أولاً تُعرض أفلام Netfly إن سمح الجهاز. وإلا تُعرض الأفلام الرائجة من themoviedb.org (حساب مجاني ← Settings ← API).", "D'abord les films Netfly si l'appareil le permet. Sinon, les films tendance de themoviedb.org (compte gratuit → Settings → API).", "Netfly titles first if the device allows. Otherwise trending movies from themoviedb.org (free account → Settings → API)."))
            .setView(box)
            .setPositiveButton(L.t("حفظ", "Enregistrer", "Save")) { _, _ -> prefs.tmdbKey = e.text.toString().trim(); prefs.postersTime = 0; build() }
            .setNegativeButton(L.t("إلغاء", "Annuler", "Cancel"), null).show()
    }

    private fun about() {
        Ui.dialog(this).setTitle(L.t("نور لانشر ", "Noor Launcher ", "Noor Launcher ") + ma.noor.launcher.update.Updater.currentVersion(this))
            .setMessage(L.t("واجهة لأجهزة Android TV Box مع الساعة وأوقات الصلاة والقرآن الكريم والإذاعات المغربية.\n\nتصميم وتطوير: ياسين بيي\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — جميع الحقوق محفوظة", "Écran d'accueil pour Android TV Box : horloge, heures de prière, Saint Coran et radios marocaines.\n\nConception et développement : Yassine Biyi\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — Tous droits réservés", "Home screen for Android TV boxes: clock, prayer times, Holy Quran and Moroccan radios.\n\nDesign & development: Yassine Biyi\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — All rights reserved"))
            .setPositiveButton(L.t("حسناً", "OK", "OK"), null).show()
    }

    private fun signed(v: Int) = if (v > 0) "+$v" else "$v"

    private fun offsetsSummary(): String {
        val parts = (0 until 6).filter { prefs.prayerOffset(it) != 0 }
            .map { "${Prayer.NAMES[it]} ${signed(prefs.prayerOffset(it))}" }
        return if (parts.isEmpty()) L.t("بدون تعديل", "Sans correction", "No adjustment") else parts.joinToString(L.t("، ", ", ", ", "))
    }

    private fun changed() { AdhanScheduler.schedule(this); build() }

    private fun pickCity() {
        val names = Cities.ALL.map { L.city(it.name) }.toTypedArray()
        val cur = Cities.ALL.indexOfFirst { it.name == prefs.cityName }
        Ui.dialog(this).setTitle(L.t("اختر المدينة", "Choisir la ville", "Choose city")).setSingleChoiceItems(names, cur) { d, i ->
            val c = Cities.ALL[i]
            prefs.cityName = c.name; prefs.latitude = c.lat; prefs.longitude = c.lng
            d.dismiss(); changed()
        }.show()
    }

    private fun autoLocate() {
        Toast.makeText(this, L.t("جارٍ تحديد الموقع…", "Localisation en cours…", "Detecting location…"), Toast.LENGTH_SHORT).show()
        thread {
            var result: Triple<String, Double, Double>? = null
            try {
                RadioBrowser.httpGet("https://ipwho.is/?lang=ar")?.let {
                    val o = JSONObject(it)
                    if (o.optBoolean("success", false)) result = Triple(o.optString("city"), o.getDouble("latitude"), o.getDouble("longitude"))
                }
                if (result == null) RadioBrowser.httpGet("https://ipapi.co/json/")?.let {
                    val o = JSONObject(it)
                    if (o.has("latitude")) result = Triple(o.optString("city"), o.getDouble("latitude"), o.getDouble("longitude"))
                }
            } catch (e: Exception) { }
            main.post {
                val r = result
                if (r == null) Toast.makeText(this, L.t("تعذر تحديد الموقع، اختر المدينة يدوياً", "Localisation impossible, choisissez la ville", "Couldn't detect location, choose the city manually"), Toast.LENGTH_LONG).show()
                else {
                    prefs.cityName = r.first.ifBlank { "موقعي" }; prefs.latitude = r.second; prefs.longitude = r.third
                    Toast.makeText(this, L.t("تم: ", "OK : ", "Done: ") + L.city(prefs.cityName), Toast.LENGTH_SHORT).show()
                    changed()
                }
            }
        }
    }

    private fun pickMethod() {
        val ms = CalcMethod.values()
        val cur = ms.indexOf(CalcMethod.from(prefs.method))
        Ui.dialog(this).setTitle(L.t("طريقة الحساب", "Méthode de calcul", "Calculation method")).setSingleChoiceItems(ms.map { it.label }.toTypedArray(), cur) { d, i ->
            prefs.method = ms[i].name; d.dismiss(); changed()
        }.show()
    }

    private fun pickOffsetPrayer() {
        val items = (0 until 6).map { "${Prayer.NAMES[it]}  (${signed(prefs.prayerOffset(it))} " + L.t("د", "min", "min") + ")" }.toTypedArray()
        Ui.dialog(this).setTitle(L.t("اختر الصلاة", "Choisir la prière", "Choose prayer")).setItems(items) { _, i -> pickOffset(i) }.show()
    }

    private fun pickOffset(p: Int) {
        val values = (-15..15).toList()
        val labels = values.map { "${signed(it)} " + L.t("دقيقة", "min", "min") }.toTypedArray()
        Ui.dialog(this).setTitle(L.t("تصحيح ", "Ajuster ", "Adjust ") + Prayer.NAMES[p])
            .setSingleChoiceItems(labels, values.indexOf(prefs.prayerOffset(p))) { d, i ->
                prefs.setPrayerOffset(p, values[i]); d.dismiss(); changed()
            }.show()
    }

    private fun ambientLabel(m: Int) = if (m == 0) L.t("متوقفة", "Désactivé", "Off")
        else L.t("بعد $m دقيقة بدون استعمال", "après $m min d'inactivité", "after $m min of inactivity")

    private fun pickAmbient() {
        val values = listOf(0, 1, 2, 5, 10, 15)
        Ui.dialog(this).setTitle(L.t("الشاشة الهادئة", "Écran ambiant", "Ambient screen"))
            .setSingleChoiceItems(values.map { ambientLabel(it) }.toTypedArray(), values.indexOf(prefs.ambientMinutes).coerceAtLeast(0)) { d, i ->
                prefs.ambientMinutes = values[i]; d.dismiss(); build()
            }.show()
    }

    private fun pickLanguage() {
        Ui.dialog(this).setTitle("اللغة / Langue / Language")
            .setSingleChoiceItems(L.NAMES, L.CODES.indexOf(L.lang).coerceAtLeast(0)) { d, i ->
                d.dismiss()
                L.change(this, L.CODES[i])
            }.show()
    }

    private fun pickClock() {
        val modes = AppClock.MODES
        Ui.dialog(this).setTitle(L.t("تصحيح الساعة", "Correction de l'heure", "Clock correction"))
            .setSingleChoiceItems(modes.map { AppClock.label(it) }.toTypedArray(), modes.indexOf(prefs.clockMode).coerceAtLeast(0)) { d, i ->
                prefs.clockMode = modes[i]
                AppClock.apply(this)
                d.dismiss(); changed()
                val c = java.util.Calendar.getInstance()
                Toast.makeText(this, L.t("الساعة الآن: ", "Il est : ", "Time now: ") + String.format(java.util.Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)), Toast.LENGTH_LONG).show()
            }.show()
    }

    private fun pickHijri() {
        val values = (-2..2).toList()
        Ui.dialog(this).setTitle(L.t("تصحيح التاريخ الهجري", "Corriger la date hégirienne", "Adjust Hijri date"))
            .setSingleChoiceItems(values.map { "${signed(it)} " + L.t("يوم", "jour", "day") }.toTypedArray(), values.indexOf(prefs.hijriAdjust)) { d, i ->
                prefs.hijriAdjust = values[i]; d.dismiss(); build()
            }.show()
    }
}
