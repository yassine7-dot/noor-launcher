package ma.noor.launcher

import android.content.Context
import ma.noor.launcher.prayer.CalcMethod

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("noor_prefs", Context.MODE_PRIVATE)

    var cityName: String
        get() = sp.getString("city_name", "الدار البيضاء")!!
        set(v) = sp.edit().putString("city_name", v).apply()

    var latitude: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("lat", java.lang.Double.doubleToRawLongBits(33.5731)))
        set(v) = sp.edit().putLong("lat", java.lang.Double.doubleToRawLongBits(v)).apply()

    var longitude: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("lng", java.lang.Double.doubleToRawLongBits(-7.5898)))
        set(v) = sp.edit().putLong("lng", java.lang.Double.doubleToRawLongBits(v)).apply()

    var method: String
        get() = sp.getString("method", CalcMethod.MOROCCO.name)!!
        set(v) = sp.edit().putString("method", v).apply()

    var hijriAdjust: Int
        get() = sp.getInt("hijri_adj", 0)
        set(v) = sp.edit().putInt("hijri_adj", v).apply()

    var use24h: Boolean
        get() = sp.getBoolean("use24h", true)
        set(v) = sp.edit().putBoolean("use24h", v).apply()

    var adhanAlert: Boolean
        get() = sp.getBoolean("adhan_alert", true)
        set(v) = sp.edit().putBoolean("adhan_alert", v).apply()

    /** فتح الواجهة تلقائياً عند إقلاع الجهاز أو تشغيل التلفاز */
    var autoStart: Boolean
        get() = sp.getBoolean("auto_start", true)
        set(v) = sp.edit().putBoolean("auto_start", v).apply()

    var askedDefaultHome: Boolean
        get() = sp.getBoolean("asked_home", false)
        set(v) = sp.edit().putBoolean("asked_home", v).apply()

    /** تصحيح الساعة: auto | none | -1 | +1 | -2 | +2 */
    var clockMode: String
        get() = sp.getString("clock_mode", "auto")!!
        set(v) = sp.edit().putString("clock_mode", v).apply()

    var wallpaperOn: Boolean
        get() = sp.getBoolean("wall_on", true)
        set(v) = sp.edit().putBoolean("wall_on", v).apply()

    var wallpaperTime: Long
        get() = sp.getLong("wall_time", 0L)
        set(v) = sp.edit().putLong("wall_time", v).apply()

    /** صورة ثابتة اختارها المستعمل ("" = تلقائي كل يوم) */
    var wallpaperFixed: String
        get() = sp.getString("wall_fixed", "")!!
        set(v) = sp.edit().putString("wall_fixed", v).apply()

    var wallpaperBase: String
        get() = sp.getString("wall_base", "")!!
        set(v) = sp.edit().putString("wall_base", v).apply()

    var wallpaperIndex: Int
        get() = sp.getInt("wall_idx", 0)
        set(v) = sp.edit().putInt("wall_idx", v).apply()

    var language: String
        get() = sp.getString("language", "ar")!!
        set(v) = sp.edit().putString("language", v).commit().let { }

    /** الشاشة الهادئة بعد كم دقيقة بدون استعمال (0 = متوقفة) */
    var ambientMinutes: Int
        get() = sp.getInt("ambient_min", 2)
        set(v) = sp.edit().putInt("ambient_min", v).apply()

    var weatherJson: String
        get() = sp.getString("weather", "")!!
        set(v) = sp.edit().putString("weather", v).apply()

    var weatherTime: Long
        get() = sp.getLong("weather_time", 0L)
        set(v) = sp.edit().putLong("weather_time", v).apply()

    /** وقت انتهاء مؤقّت النوم (0 = متوقف) */
    var sleepAt: Long
        get() = sp.getLong("sleep_at", 0L)
        set(v) = sp.edit().putLong("sleep_at", v).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) = sp.edit().putLong("last_update_check", v).apply()

    var askedAccessibility: Boolean
        get() = sp.getBoolean("asked_a11y", false)
        set(v) = sp.edit().putBoolean("asked_a11y", v).apply()

    fun prayerOffset(i: Int) = sp.getInt("off_$i", 0)
    fun setPrayerOffset(i: Int, v: Int) = sp.edit().putInt("off_$i", v).apply()

    /** تطبيقات مدمجة (CloudStream، Downloader): ما أُضيف منها للشريط وما أخفاه المستعمل */
    var extrasAdded: Set<String>
        get() = sp.getStringSet("extras_added", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("extras_added", v).apply()
    var extrasHidden: Set<String>
        get() = sp.getStringSet("extras_hidden", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("extras_hidden", v).apply()

    var favorites: List<String>
        get() = sp.getString("favs", "")!!.split('|').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favs", v.joinToString("|")).apply()

    var customStations: String
        get() = sp.getString("custom_stations", "[]")!!
        set(v) = sp.edit().putString("custom_stations", v).apply()

    fun resolvedUrl(id: String): String? = sp.getString("url_$id", null)
    fun setResolvedUrl(id: String, url: String?) = sp.edit().putString("url_$id", url).apply()

    var lastStation: String?
        get() = sp.getString("last_station", null)
        set(v) = sp.edit().putString("last_station", v).apply()

    var lastQuranStation: String?
        get() = sp.getString("last_quran", null)
        set(v) = sp.edit().putString("last_quran", v).apply()

    var showPrayer: Boolean
        get() = sp.getBoolean("show_prayer", true)
        set(v) = sp.edit().putBoolean("show_prayer", v).apply()

    var showWatch: Boolean
        get() = sp.getBoolean("show_watch", true)
        set(v) = sp.edit().putBoolean("show_watch", v).apply()

    /** لون الواجهة: داكن أو فاتح */
    var themeDark: Boolean
        get() = sp.getBoolean("theme_dark", false)
        set(v) = sp.edit().putBoolean("theme_dark", v).apply()

    /** مفتاح TMDB لبوسترات «شاهد الآن» */
    var tmdbKey: String
        get() = sp.getString("tmdb_key", "")!!
        set(v) = sp.edit().putString("tmdb_key", v).apply()

    var postersJson: String
        get() = sp.getString("posters_json", "")!!
        set(v) = sp.edit().putString("posters_json", v).apply()

    var postersTime: Long
        get() = sp.getLong("posters_time", 0)
        set(v) = sp.edit().putLong("posters_time", v).apply()

    var dockV2: Boolean
        get() = sp.getBoolean("dock_v2", false)
        set(v) = sp.edit().putBoolean("dock_v2", v).apply()
}
