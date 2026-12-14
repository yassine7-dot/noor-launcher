package ma.noor.launcher.prayer

import ma.noor.launcher.Prefs
import java.util.Calendar

object PrayerRepo {
    fun calculator(p: Prefs) = PrayerCalculator(
        p.latitude, p.longitude, CalcMethod.from(p.method), IntArray(6) { p.prayerOffset(it) }
    )

    fun timesFor(p: Prefs, day: Calendar): LongArray = calculator(p).timesFor(day)

    /** الصلاة القادمة بعد اللحظة [after]: (رقم الصلاة، الوقت). */
    fun nextPrayer(p: Prefs, after: Long): Pair<Int, Long> {
        val calc = calculator(p)
        for (dayOffset in 0..2) {
            val c = Calendar.getInstance().apply { timeInMillis = after; add(Calendar.DAY_OF_YEAR, dayOffset) }
            val t = calc.timesFor(c)
            for (i in Prayer.FIVE) if (t[i] > after) return i to t[i]
        }
        return Prayer.FAJR to after + 86_400_000L
    }
}
