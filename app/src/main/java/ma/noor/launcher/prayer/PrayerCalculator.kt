package ma.noor.launcher.prayer

import ma.noor.launcher.L

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

object Prayer {
    const val FAJR = 0
    const val SUNRISE = 1
    const val DHUHR = 2
    const val ASR = 3
    const val MAGHRIB = 4
    const val ISHA = 5
    val NAMES = arrayOf(L.t("الفجر", "Fajr", "Fajr"), L.t("الشروق", "Chourouq", "Sunrise"), L.t("الظهر", "Dhohr", "Dhuhr"), L.t("العصر", "Asr", "Asr"), L.t("المغرب", "Maghrib", "Maghrib"), L.t("العشاء", "Icha", "Isha"))
    /** الصلوات الخمس (بدون الشروق) */
    val FIVE = intArrayOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
}

/**
 * طرق الحساب. adjust = تعديل بالدقائق لكل وقت (فجر، شروق، ظهر، عصر، مغرب، عشاء).
 * الطريقة المغربية: الفجر 19° والعشاء 17° مع احتياط الظهر والمغرب كما في تقويم وزارة الأوقاف.
 */
enum class CalcMethod(
    val label: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutes: Int = 0,
    val adjust: IntArray = IntArray(6),
) {
    MOROCCO(L.t("وزارة الأوقاف المغربية", "Ministère des Habous (Maroc)", "Morocco Ministry of Habous"), 19.0, 17.0, 0, intArrayOf(0, 0, 5, 0, 5, 0)),
    MWL(L.t("رابطة العالم الإسلامي", "Ligue islamique mondiale", "Muslim World League"), 18.0, 17.0),
    UMM_AL_QURA(L.t("أم القرى - مكة", "Umm al-Qura - La Mecque", "Umm al-Qura - Mecca"), 18.5, 0.0, 90),
    EGYPT(L.t("الهيئة المصرية للمساحة", "Autorité égyptienne", "Egyptian Authority"), 19.5, 17.5),
    ALGERIA(L.t("وزارة الشؤون الدينية - الجزائر", "Ministère des Affaires religieuses - Algérie", "Ministry of Religious Affairs - Algeria"), 18.0, 17.0, 0, intArrayOf(0, 0, 0, 0, 3, 0)),
    TUNISIA(L.t("تونس", "Tunisie", "Tunisia"), 18.0, 18.0),
    FRANCE(L.t("اتحاد مسلمي فرنسا (12°)", "UOIF France (12°)", "UOIF France (12°)"), 12.0, 12.0),
    ISNA(L.t("أمريكا الشمالية ISNA", "Amérique du Nord ISNA", "North America ISNA"), 15.0, 15.0),
    KARACHI(L.t("جامعة العلوم الإسلامية - كراتشي", "Université des sciences islamiques - Karachi", "University of Islamic Sciences - Karachi"), 18.0, 18.0);

    companion object {
        fun from(name: String?): CalcMethod = values().firstOrNull { it.name == name } ?: MOROCCO
    }
}

/** حساب أوقات الصلاة فلكياً (خوارزمية PrayTimes) بدون إنترنت. */
class PrayerCalculator(
    private val lat: Double,
    private val lng: Double,
    private val method: CalcMethod,
    private val offsets: IntArray = IntArray(6),
) {
    private var jDate = 0.0

    /** أوقات اليوم المحلي المعطى كـ epoch millis (6 أوقات). */
    fun timesFor(day: Calendar): LongArray {
        val midnight = (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val tz = midnight.timeZone.getOffset(midnight.timeInMillis + 12 * 3_600_000L) / 3_600_000.0
        val h = computeHours(
            midnight.get(Calendar.YEAR), midnight.get(Calendar.MONTH) + 1,
            midnight.get(Calendar.DAY_OF_MONTH), tz
        )
        // ضبط على الدقيقة
        return LongArray(6) { midnight.timeInMillis + (h[it] * 60.0).roundToLong() * 60_000L }
    }

    fun computeHours(y: Int, m: Int, d: Int, tz: Double): DoubleArray {
        jDate = julian(y, m, d) - lng / (15.0 * 24.0)
        var t = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0)
        repeat(2) { t = computeTimes(t) }
        val r = DoubleArray(6) { t[it] + tz - lng / 15.0 }

        // خطوط العرض العليا: احتياط بطريقة الزاوية
        val night = 24.0 - r[Prayer.MAGHRIB] + r[Prayer.SUNRISE]
        if (r[Prayer.FAJR].isNaN()) r[Prayer.FAJR] = r[Prayer.SUNRISE] - night * method.fajrAngle / 60.0
        if (method.ishaMinutes > 0) {
            r[Prayer.ISHA] = r[Prayer.MAGHRIB] + method.ishaMinutes / 60.0
        } else if (r[Prayer.ISHA].isNaN()) {
            r[Prayer.ISHA] = r[Prayer.MAGHRIB] + night * method.ishaAngle / 60.0
        }
        for (i in 0 until 6) r[i] += (method.adjust[i] + offsets[i]) / 60.0
        return r
    }

    private fun computeTimes(t: DoubleArray): DoubleArray {
        val p = DoubleArray(6) { t[it] / 24.0 }
        return doubleArrayOf(
            sunAngleTime(method.fajrAngle, p[0], true),
            sunAngleTime(0.833, p[1], true),
            midDay(p[2]),
            asrTime(1.0, p[3]),
            sunAngleTime(0.833, p[4], false),
            sunAngleTime(if (method.ishaAngle > 0) method.ishaAngle else 18.0, p[5], false),
        )
    }

    private fun midDay(t: Double): Double = fixHour(12 - sunPosition(jDate + t)[1])

    private fun sunAngleTime(angle: Double, t: Double, ccw: Boolean): Double {
        val decl = sunPosition(jDate + t)[0]
        val noon = midDay(t)
        val v = (-sin(dtr(angle)) - sin(dtr(decl)) * sin(dtr(lat))) / (cos(dtr(decl)) * cos(dtr(lat)))
        val tt = rtd(acos(v)) / 15.0
        return noon + if (ccw) -tt else tt
    }

    private fun asrTime(factor: Double, t: Double): Double {
        val decl = sunPosition(jDate + t)[0]
        val angle = -rtd(atan(1.0 / (factor + tan(dtr(abs(lat - decl))))))
        return sunAngleTime(angle, t, false)
    }

    /** [declination, equationOfTime] */
    private fun sunPosition(jd: Double): DoubleArray {
        val dd = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * dd)
        val q = fixAngle(280.459 + 0.98564736 * dd)
        val l = fixAngle(q + 1.915 * sin(dtr(g)) + 0.020 * sin(dtr(2 * g)))
        val e = 23.439 - 0.00000036 * dd
        val ra = rtd(atan2(cos(dtr(e)) * sin(dtr(l)), cos(dtr(l)))) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = rtd(asin(sin(dtr(e)) * sin(dtr(l))))
        return doubleArrayOf(decl, eqt)
    }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year; var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun dtr(d: Double) = d * Math.PI / 180.0
    private fun rtd(r: Double) = r * 180.0 / Math.PI
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)
}
