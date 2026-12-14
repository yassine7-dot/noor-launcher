package ma.noor.launcher

import android.app.Application
import android.content.Context
import java.util.SimpleTimeZone
import java.util.TimeZone

/**
 * تصحيح ساعة التطبيق.
 * المغرب رجع نهائياً إلى توقيت غرينيتش (GMT+0) يوم 20 شتنبر 2026، لكن أجهزة كثيرة لم تُحدَّث
 * وما زالت تحسب «الدار البيضاء» +1. الوضع التلقائي يصحّح ذلك، ويمكن أيضاً التعديل يدوياً بالساعات.
 */
object AppClock {
    private val MOROCCO = setOf("Africa/Casablanca", "Africa/El_Aaiun")
    private const val MOROCCO_GMT_SINCE = 1789869600000L // 2026-09-20 02:00 GMT
    private var deviceTz: TimeZone? = null

    val MODES = arrayOf("auto", "none", "-1", "+1", "-2", "+2")

    fun label(mode: String): String = when (mode) {
        "auto" -> L.t("تلقائي (توقيت المغرب GMT)", "Automatique (heure du Maroc GMT)", "Automatic (Morocco time GMT)")
        "none" -> L.t("ساعة الجهاز بدون تصحيح", "Heure de l'appareil sans correction", "Device time, no correction")
        "-1" -> L.t("ناقص ساعة (-1)", "Moins une heure (-1)", "Minus one hour (-1)")
        "+1" -> L.t("زائد ساعة (+1)", "Plus une heure (+1)", "Plus one hour (+1)")
        "-2" -> L.t("ناقص ساعتين (-2)", "Moins deux heures (-2)", "Minus two hours (-2)")
        "+2" -> L.t("زائد ساعتين (+2)", "Plus deux heures (+2)", "Plus two hours (+2)")
        else -> mode
    }

    /** يطبّق المنطقة الزمنية الصحيحة على كل التطبيق (الساعة، أوقات الصلاة، تنبيه الأذان). */
    fun apply(ctx: Context) {
        val dev = deviceTz ?: TimeZone.getDefault().also { deviceTz = it }
        val now = System.currentTimeMillis()
        val tz: TimeZone = when (val mode = Prefs(ctx).clockMode) {
            "none" -> dev
            "auto" ->
                if (dev.id in MOROCCO && now >= MOROCCO_GMT_SINCE && dev.getOffset(now) != 0)
                    TimeZone.getTimeZone("GMT")
                else dev
            else -> {
                val h = mode.removePrefix("+").toIntOrNull() ?: 0
                SimpleTimeZone(dev.getOffset(now) + h * 3_600_000, "Noor")
            }
        }
        TimeZone.setDefault(tz)
    }

    /** عند تغيير المنطقة الزمنية من إعدادات الجهاز. */
    fun onSystemTimeZoneChanged(ctx: Context) {
        TimeZone.setDefault(null)
        deviceTz = TimeZone.getDefault()
        apply(ctx)
    }
}

class NoorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        L.init(this)
        AppClock.apply(this)
    }
}
