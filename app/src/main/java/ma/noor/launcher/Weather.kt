package ma.noor.launcher

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/** الطقس الحالي في المدينة المختارة (Open-Meteo، مجاني وبدون مفتاح). يتحدّث كل 30 دقيقة. */
object Weather {
    data class Now(val temp: Int, val code: Int, val isDay: Boolean, val max: Int, val min: Int)

    private const val EVERY = 30 * 60 * 1000L
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false

    fun cached(ctx: Context): Now? {
        val p = Prefs(ctx)
        val s = p.weatherJson
        if (s.isEmpty()) return null
        return try {
            val o = JSONObject(s)
            if (o.optString("city") != p.cityName) null
            else Now(o.getInt("t"), o.getInt("c"), o.getBoolean("d"), o.getInt("mx"), o.getInt("mn"))
        } catch (_: Exception) { null }
    }

    /** يعرض المحفوظ فوراً ثم يجلب الجديد إذا مرّت 30 دقيقة أو تغيّرت المدينة. */
    fun update(ctx: Context, force: Boolean = false, onResult: (Now?) -> Unit) {
        val p = Prefs(ctx)
        val old = cached(ctx)
        onResult(old)
        if (busy) return
        if (!force && old != null && System.currentTimeMillis() - p.weatherTime < EVERY) return
        busy = true
        val lat = p.latitude; val lng = p.longitude; val city = p.cityName
        thread {
            val now = try {
                val txt = ma.noor.launcher.radio.RadioBrowser.httpGet(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng" +
                        "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min" +
                        "&timezone=auto&forecast_days=1", 10000
                )
                val o = JSONObject(txt!!)
                val c = o.getJSONObject("current")
                val d = o.getJSONObject("daily")
                Now(
                    c.getDouble("temperature_2m").roundToInt(), c.getInt("weather_code"), c.optInt("is_day", 1) == 1,
                    d.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                    d.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()
                )
            } catch (_: Exception) { null }
            main.post {
                busy = false
                if (now != null) {
                    p.weatherJson = JSONObject().put("city", city).put("t", now.temp).put("c", now.code)
                        .put("d", now.isDay).put("mx", now.max).put("mn", now.min).toString()
                    p.weatherTime = System.currentTimeMillis()
                    onResult(now)
                }
            }
        }
    }

    fun icon(n: Now): Int = when (n.code) {
        0, 1 -> if (n.isDay) R.drawable.wx_sun else R.drawable.wx_moon
        2, 3 -> R.drawable.wx_cloud
        45, 48 -> R.drawable.wx_fog
        in 51..67, in 80..82 -> R.drawable.wx_rain
        in 71..77, 85, 86 -> R.drawable.wx_snow
        in 95..99 -> R.drawable.wx_storm
        else -> R.drawable.wx_cloud
    }

    fun label(code: Int): String = when (code) {
        0 -> L.t("صافٍ", "Dégagé", "Clear")
        1 -> L.t("صافٍ غالباً", "Plutôt dégagé", "Mostly clear")
        2 -> L.t("غائم جزئياً", "Partiellement nuageux", "Partly cloudy")
        3 -> L.t("غائم", "Couvert", "Overcast")
        45, 48 -> L.t("ضباب", "Brouillard", "Fog")
        in 51..57 -> L.t("رذاذ", "Bruine", "Drizzle")
        in 61..67, in 80..82 -> L.t("ممطر", "Pluie", "Rain")
        in 71..77, 85, 86 -> L.t("ثلج", "Neige", "Snow")
        in 95..99 -> L.t("عاصفة رعدية", "Orage", "Thunderstorm")
        else -> ""
    }
}
