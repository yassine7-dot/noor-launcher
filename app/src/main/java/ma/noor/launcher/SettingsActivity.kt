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
        setContentView(R.layout.activity_settings)
        prefs = Prefs(this)
        list = findViewById(R.id.list)
        findViewById<TextView>(R.id.appInfo).text =
            "نور لانشر " + ma.noor.launcher.update.Updater.currentVersion(this) + "  •  Powered by YASSINE BIYI"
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
        row("المدينة", prefs.cityName) { pickCity() }
        row("تحديد الموقع تلقائياً (عبر الإنترنت)", "") { autoLocate() }
        row("طريقة حساب أوقات الصلاة", CalcMethod.from(prefs.method).label) { pickMethod() }
        row("تصحيح أوقات الصلاة يدوياً (دقائق)", offsetsSummary()) { pickOffsetPrayer() }
        row("تصحيح التاريخ الهجري", signed(prefs.hijriAdjust) + " يوم") { pickHijri() }
        row("خلفية الطبيعة (تتجدد كل يوم)", if (prefs.wallpaperOn) "مفعّلة" else "متوقفة") {
            prefs.wallpaperOn = !prefs.wallpaperOn; build()
        }
        if (prefs.wallpaperOn) row("صورة خلفية أخرى", "") {
            prefs.wallpaperTime = 0L
            prefs.wallpaperIndex = (prefs.wallpaperIndex + 1) % 8
            Toast.makeText(this, "ستتغير الخلفية عند الرجوع إلى الواجهة", Toast.LENGTH_SHORT).show()
        }
        row("تصحيح الساعة", AppClock.label(prefs.clockMode)) { pickClock() }
        row("صيغة الساعة", if (prefs.use24h) "24 ساعة" else "12 ساعة") {
            prefs.use24h = !prefs.use24h; build()
        }
        row("تنبيه وقت الأذان", if (prefs.adhanAlert) "مفعّل" else "متوقف") {
            prefs.adhanAlert = !prefs.adhanAlert; AdhanScheduler.schedule(this); build()
        }
        row("الواجهة الرئيسية للجهاز", if (AutoStart.isDefaultHome(this)) "مفعّلة ✓" else "غير مفعّلة — اضغط للتفعيل") {
            if (AutoStart.isDefaultHome(this)) Toast.makeText(this, "نور لانشر هي الواجهة الرئيسية", Toast.LENGTH_SHORT).show()
            else AutoStart.requestDefaultHome(this)
        }
        if (!AutoStart.isDefaultHome(this)) {
            row("تعويض واجهة Android بنور لانشر (زر Home)",
                if (ma.noor.launcher.boot.HomeRedirectService.isEnabled(this)) "مفعّل ✓" else "اضغط للتفعيل") {
                AutoStart.openAccessibility(this)
            }
        }
        row("فتح الواجهة عند تشغيل التلفاز", if (prefs.autoStart) "مفعّل" else "متوقف") {
            prefs.autoStart = !prefs.autoStart
            AutoStart.startWatcher(this)
            if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) AutoStart.requestOverlay(this)
            build()
        }
        if (prefs.autoStart && !AutoStart.canOpenFromBackground(this)) {
            row("إذن الظهور فوق التطبيقات (مطلوب)", "اضغط للسماح") { AutoStart.requestOverlay(this) }
        }
        row("تطبيقات الشاشة الرئيسية", if (prefs.favorites.isEmpty()) "تلقائي" else "${prefs.favorites.size} تطبيق") {
            AppsActivity.pick(this)
        }
        row("إعدادات الجهاز (Wi-Fi، الصوت، …)", "") {
            Ui.safeStart(this, Intent(Settings.ACTION_SETTINGS))
        }
        row("البحث عن تحديث", "النسخة " + ma.noor.launcher.update.Updater.currentVersion(this)) {
            ma.noor.launcher.update.Updater.check(this, manual = true)
        }
        row("حول التطبيق", "تطوير ياسين بيي • " + ma.noor.launcher.update.Updater.currentVersion(this)) {
            Ui.dialog(this).setTitle("نور لانشر " + ma.noor.launcher.update.Updater.currentVersion(this))
                .setMessage("واجهة لأجهزة Android TV Box مع الساعة وأوقات الصلاة والإذاعات المغربية وإذاعات القرآن الكريم.\n\nأوقات الصلاة محسوبة فلكياً حسب موقعك، يمكنك تعديلها بالدقائق لتطابق تقويم وزارة الأوقاف.\n\nتصميم وتطوير: ياسين بيي\nPowered by YASSINE BIYI\n\n© 2026 YASSINE BIYI — جميع الحقوق محفوظة")
                .setPositiveButton("حسناً", null).show()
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
        return if (parts.isEmpty()) "بدون تعديل" else parts.joinToString("، ")
    }

    private fun changed() { AdhanScheduler.schedule(this); build() }

    private fun pickCity() {
        val names = Cities.ALL.map { it.name }.toTypedArray()
        val cur = Cities.ALL.indexOfFirst { it.name == prefs.cityName }
        Ui.dialog(this).setTitle("اختر المدينة").setSingleChoiceItems(names, cur) { d, i ->
            val c = Cities.ALL[i]
            prefs.cityName = c.name; prefs.latitude = c.lat; prefs.longitude = c.lng
            d.dismiss(); changed()
        }.show()
    }

    private fun autoLocate() {
        Toast.makeText(this, "جارٍ تحديد الموقع…", Toast.LENGTH_SHORT).show()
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
                if (r == null) Toast.makeText(this, "تعذر تحديد الموقع، اختر المدينة يدوياً", Toast.LENGTH_LONG).show()
                else {
                    prefs.cityName = r.first.ifBlank { "موقعي" }; prefs.latitude = r.second; prefs.longitude = r.third
                    Toast.makeText(this, "تم: ${prefs.cityName}", Toast.LENGTH_SHORT).show()
                    changed()
                }
            }
        }
    }

    private fun pickMethod() {
        val ms = CalcMethod.values()
        val cur = ms.indexOf(CalcMethod.from(prefs.method))
        Ui.dialog(this).setTitle("طريقة الحساب").setSingleChoiceItems(ms.map { it.label }.toTypedArray(), cur) { d, i ->
            prefs.method = ms[i].name; d.dismiss(); changed()
        }.show()
    }

    private fun pickOffsetPrayer() {
        val items = (0 until 6).map { "${Prayer.NAMES[it]}  (${signed(prefs.prayerOffset(it))} د)" }.toTypedArray()
        Ui.dialog(this).setTitle("اختر الصلاة").setItems(items) { _, i -> pickOffset(i) }.show()
    }

    private fun pickOffset(p: Int) {
        val values = (-15..15).toList()
        val labels = values.map { "${signed(it)} دقيقة" }.toTypedArray()
        Ui.dialog(this).setTitle("تصحيح ${Prayer.NAMES[p]}")
            .setSingleChoiceItems(labels, values.indexOf(prefs.prayerOffset(p))) { d, i ->
                prefs.setPrayerOffset(p, values[i]); d.dismiss(); changed()
            }.show()
    }

    private fun pickClock() {
        val modes = AppClock.MODES
        Ui.dialog(this).setTitle("تصحيح الساعة")
            .setSingleChoiceItems(modes.map { AppClock.label(it) }.toTypedArray(), modes.indexOf(prefs.clockMode).coerceAtLeast(0)) { d, i ->
                prefs.clockMode = modes[i]
                AppClock.apply(this)
                d.dismiss(); changed()
                val c = java.util.Calendar.getInstance()
                Toast.makeText(this, "الساعة الآن: " + String.format(java.util.Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)), Toast.LENGTH_LONG).show()
            }.show()
    }

    private fun pickHijri() {
        val values = (-2..2).toList()
        Ui.dialog(this).setTitle("تصحيح التاريخ الهجري")
            .setSingleChoiceItems(values.map { "${signed(it)} يوم" }.toTypedArray(), values.indexOf(prefs.hijriAdjust)) { d, i ->
                prefs.hijriAdjust = values[i]; d.dismiss(); build()
            }.show()
    }
}
