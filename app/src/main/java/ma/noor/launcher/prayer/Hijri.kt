package ma.noor.launcher.prayer

import ma.noor.launcher.L

/** التقويم الهجري الجدولي (خوارزمية حسابية) مع إمكانية تصحيح ±أيام. */
object Hijri {
    val MONTHS = arrayOf(
        L.t("محرم", "Mouharram", "Muharram"), L.t("صفر", "Safar", "Safar"), L.t("ربيع الأول", "Rabii al-awal", "Rabi al-Awwal"), L.t("ربيع الآخر", "Rabii al-akhir", "Rabi al-Akhir"), L.t("جمادى الأولى", "Joumada al-oula", "Jumada al-Ula"), L.t("جمادى الآخرة", "Joumada al-akhira", "Jumada al-Akhira"),
        L.t("رجب", "Rajab", "Rajab"), L.t("شعبان", "Chaabane", "Shaban"), L.t("رمضان", "Ramadan", "Ramadan"), L.t("شوال", "Chawwal", "Shawwal"), L.t("ذو القعدة", "Dhou al-qiida", "Dhu al-Qadah"), L.t("ذو الحجة", "Dhou al-hijja", "Dhu al-Hijjah")
    )

    /** يعيد [سنة، شهر (1-12)، يوم] */
    fun fromGregorian(y: Int, m: Int, d: Int, adjustDays: Int = 0): IntArray {
        val a = (14 - m) / 12
        val yy = y + 4800 - a
        val mm = m + 12 * a - 3
        val jdn = d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045 + adjustDays

        var l = jdn - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l) / 709
        val day = l - (709 * month) / 24
        val year = 30 * n + j - 30
        return intArrayOf(year, month, day)
    }
}
