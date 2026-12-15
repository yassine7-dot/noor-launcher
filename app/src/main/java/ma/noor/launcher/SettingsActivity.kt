package ma.noor.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_settings)
        prefs = Prefs(this)
        list = findViewById(R.id.list)
        findViewById<TextView>(R.id.appInfo).text =
            L.t("نور لانشر ", "Noor Launcher ", "Noor Launcher ") + ma.noor.launcher.update.Updater.currentVersion(this) + "  •  Powered by YASSINE BIYI"
        build()
        list.getChildAt(0)?.requestFocus()
    }

    override fun onRestart() {
        super.onRestart()
        build()
    }

    private fun build() {
        val focusedIndex = (0 until list.childCount).firstOrNull { list.getChildAt(it).hasFocus() } ?: 0
        list.removeAllViews()
        row("اللغة / Langue / Language", L.NAMES[L.CODES.indexOf(L.lang).coerceAtLeast(0)]) { pickLanguage() }
        row(L.t("إعدادات الجهاز (Wi-Fi، الصوت، …)", "Paramètres de l'appareil (Wi-Fi, son, …)", "Device settings (Wi-Fi, sound, …)"), "") {
            Ui.safeStart(this, Intent(Settings.ACTION_SETTINGS))
        }
        row(L.t("المدينة", "Ville", "City"), L.city(prefs.cityName)) { pickCity() }
        row(L.t("تحديد الموقع تلقائياً (عبر الإنترنت)", "Localisation automatique (Internet)", "Detect location automatically (Internet)"), "") { autoLocate() }
        row(L.t("طريقة حساب أوقات الصلاة", "Méthode de calcul des prières", "Prayer time calculation method"), CalcMethod.from(prefs.method).label) { pickMethod() }
        row(L.t("تصحيح أوقات الصلاة يدوياً (دقائق)", "Ajuster les heures de prière (minutes)", "Adjust prayer times (minutes)"), offsetsSummary()) { pickOffsetPrayer() }
        row(L.t("تصحيح التاريخ الهجري", "Corriger la date hégirienne", "Adjust Hijri date"), signed(prefs.hijriAdjust) + L.t(" يوم", " jour", " day")) { pickHijri() }
        row(L.t("خلفية الطبيعة (تتجدد كل يوم)", "Fond d'écran nature", "Nature wallpaper"), if (prefs.wallpaperOn) L.t("مفعّلة", "Activé", "On") else L.t("متوقفة", "Désactivé", "Off")) {
            prefs.wallpaperOn = !prefs.wallpaperOn; build()
        }
        if (prefs.wallpaperOn) row(L.t("اختيار الخلفية", "Choisir le fond d'écran", "Choose wallpaper"), if (prefs.wallpaperFixed.isEmpty()) L.t("تلقائي كل يوم", "Automatique chaque jour", "Automatic every day") else L.t("صورة مختارة", "Image choisie", "Chosen picture")) {
            startActivity(Intent(this, WallpaperPickerActivity::class.java))
        }
        row(L.t("الشاشة الهادئة (صور الطبيعة)", "Écran ambiant (nature)", "Ambient screen (nature)"), ambientLabel(prefs.ambientMinutes)) { pickAmbient() }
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
        row(L.t("تصحيح الساعة", "Correction de l'heure", "Clock correction"), AppClock.label(prefs.clockMode)) { pickClock() }
        row(L.t("صيغة الساعة", "Format de l'heure", "Clock format"), if (prefs.use24h) L.t("24 ساعة", "24 heures", "24-hour") else L.t("12 ساعة", "12 heures", "12-hour")) {
            prefs.use24h = !prefs.use24h; build()
        }
        row(L.t("تنبيه وقت الأذان", "Alerte de l'adhan", "Adhan alert"), if (prefs.adhanAlert) L.t("مفعّل", "Activé", "On") else L.t("متوقف", "Désactivé", "Off")) {
            prefs.adhanAlert = !prefs.adhanAlert; AdhanScheduler.schedule(this); build()
        }
        row(L.t("الواجهة الرئيسية للجهاز", "Écran d'accueil de l'appareil", "Device home screen"), if (AutoStart.isDefaultHome(this)) L.t("مفعّلة ✓", "Activé ✓", "On ✓") else L.t("غير مفعّلة — اضغط للتفعيل", "Désactivé — appuyez pour activer", "Off — press to enable")) {
            if (AutoStart.isDefaultHome(this)) Toast.makeText(this, L.t("نور لانشر هي الواجهة الرئيسية", "Noor Launcher est l'écran d'accueil", "Noor Launcher is the home screen"), Toast.LENGTH_SHORT).show()
            else AutoStart.requestDefaultHome(this)
        }
        if (!AutoStart.isDefaultHome(this)) {
            row(L.t("تعويض واجهة Android بنور لانشر (زر Home)", "Remplacer l'accueil Android (touche Home)", "Replace Android home (Home key)"),
                if (ma.noor.launcher.boot.HomeRedirectService.isEnabled(this)) L.t("مفعّل ✓", "Activé ✓", "On ✓") else L.t("اضغط للتفعيل", "Appuyez pour activer", "Press to enable")) {
                AutoStart.openAccessibility(this)
            }
        }
        row(L.t("فتح الواجهة عند تشغيل التلفاز", "Ouvrir à l'allumage de la TV", "Open when the TV turns on"), if (prefs.autoStart) L.t("مفعّل", "Activé", "On") else L.t("متوقف", "Désactivé", "Off")) {
            prefs.autoStart = !prefs.autoStart
            AutoStart.startWatcher(this)
            if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) AutoStart.requestOverlay(this)
            build()
        }
        if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) {
            row(L.t("إذن الظهور فوق التطبيقات (مطلوب)", "Autorisation « superposition » (requise)", "\"Display over other apps\" (required)"), L.t("اضغط للسماح", "Appuyez pour autoriser", "Press to allow")) { AutoStart.requestOverlay(this) }
        }
        row(L.t("تطبيقات الشاشة الرئيسية", "Applications de l'accueil", "Home screen apps"), if (prefs.favorites.isEmpty()) L.t("تلقائي", "Automatique", "Automatic") else "${prefs.favorites.size} تطبيق") {
            AppsActivity.pick(this)
        }
        row(L.t("البحث عن تحديث", "Rechercher une mise à jour", "Check for updates"), L.t("النسخة ", "Version ", "Version ") + ma.noor.launcher.update.Updater.currentVersion(this)) {
            ma.noor.launcher.update.Updater.check(this, manual = true)
        }
        row(L.t("حول التطبيق", "À propos", "About"), L.t("تطوير ياسين بيي • ", "Développé par Yassine Biyi • ", "Developed by Yassine Biyi • ") + ma.noor.launcher.update.Updater.currentVersion(this)) {
            Ui.dialog(this).setTitle(L.t("نور لانشر ", "Noor Launcher ", "Noor Launcher ") + ma.noor.launcher.update.Updater.currentVersion(this))
                .setMessage(L.t("واجهة لأجهزة Android TV Box مع الساعة وأوقات الصلاة والإذاعات المغربية وإذاعات القرآن الكريم.\n\nأوقات الصلاة محسوبة فلكياً حسب موقعك، يمكنك تعديلها بالدقائق لتطابق تقويم وزارة الأوقاف.\n\nتصميم وتطوير: ياسين بيي\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — جميع الحقوق محفوظة", "Écran d'accueil pour Android TV Box : horloge, heures de prière, radios marocaines et radios du Saint Coran.\n\nLes heures de prière sont calculées selon votre position ; ajustez-les à la minute près selon le calendrier du ministère des Habous.\n\nConception et développement : Yassine Biyi\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — Tous droits réservés", "Home screen for Android TV boxes: clock, prayer times, Moroccan radios and Holy Quran radios.\n\nPrayer times are calculated for your location; adjust them by the minute to match the Ministry of Habous calendar.\n\nDesign & development: Yassine Biyi\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — All rights reserved"))
                .setPositiveButton(L.t("حسناً", "OK", "OK"), null).show()
        }
        list.getChildAt(focusedIndex.coerceAtMost(list.childCount - 1))?.requestFocus()
    }

    private fun row(title: String, value: String, onClick: () -> Unit) {
        val v = layoutInflater.inflate(R.layout.item_setting, list, false)
        v.findViewById<TextView>(R.id.title).text = title
        v.findViewById<TextView>(R.id.value).apply { text = value; visibility = if (value.isEmpty()) View.GONE else View.VISIBLE }
        v.setOnClickListener { onClick() }
        Ui.zoom(v, 1.02f)
        list.addView(v)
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
