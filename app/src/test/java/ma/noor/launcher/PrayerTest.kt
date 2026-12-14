package ma.noor.launcher

import ma.noor.launcher.prayer.CalcMethod
import ma.noor.launcher.prayer.Hijri
import ma.noor.launcher.prayer.PrayerCalculator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerTest {
    private fun fmt(h: Double): String {
        val m = Math.round(h * 60).toInt()
        return String.format("%02d:%02d", m / 60, m % 60)
    }

    @Test
    fun casablanca() {
        val c = PrayerCalculator(33.5731, -7.5898, CalcMethod.MOROCCO)
        val h = c.computeHours(2026, 12, 14, 1.0)
        println("Casablanca 2026-12-14: " + h.joinToString { fmt(it) })
        assertTrue(h[0] in 6.4..7.1)   // الفجر
        assertTrue(h[2] in 13.2..13.6) // الظهر
        assertTrue(h[4] in 18.1..18.6) // المغرب
        val h2 = c.computeHours(2026, 6, 21, 1.0)
        println("Casablanca 2026-06-21: " + h2.joinToString { fmt(it) })
    }

    @Test
    fun calendarApi() {
        TimeZone.setDefault(TimeZone.getTimeZone("Africa/Casablanca"))
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 14, 10, 0) }
        val t = PrayerCalculator(34.0209, -6.8416, CalcMethod.MOROCCO).timesFor(cal)
        t.forEach { val k = Calendar.getInstance().apply { timeInMillis = it }; print("${k.get(Calendar.HOUR_OF_DAY)}:${k.get(Calendar.MINUTE)} ") }
        println()
    }

    @Test
    fun hijri() {
        val r = Hijri.fromGregorian(2026, 12, 14)
        println("Hijri 2026-12-14: " + r.joinToString("-"))
        println("Hijri 2026-02-18: " + Hijri.fromGregorian(2026, 2, 18).joinToString("-"))
        assertArrayEquals(intArrayOf(1447, 9, 1), Hijri.fromGregorian(2026, 2, 18, 0).let { if (it[2] == 1) it else Hijri.fromGregorian(2026, 2, 19) })
    }
}
