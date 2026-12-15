package ma.noor.launcher.quran

import ma.noor.launcher.L
import ma.noor.launcher.radio.Kind
import ma.noor.launcher.radio.Station

/** المصحف كاملاً في 60 حزباً بأصوات القرّاء (ملفات السور من mp3quran.net). */
object Quran {
    data class Reciter(val id: String, val name: String, val riwaya: String, val bases: List<String>, val color: Int)

    val RECITERS = listOf(
        Reciter("dosari", "ياسر الدوسري", "حفص", listOf("https://server11.mp3quran.net/yasser/"), 0xFF1E6B52.toInt()),
        Reciter("koshi", "العيون الكوشي", "ورش", listOf("https://server11.mp3quran.net/koshi/"), 0xFF8A5A1E.toInt()),
        Reciter("sudais", "عبد الرحمن السديس", "حفص", listOf("https://server11.mp3quran.net/sds/"), 0xFF22507A.toInt()),
    )

    fun reciter(id: String) = RECITERS.firstOrNull { it.id == id } ?: RECITERS.first()

    val SURAH = arrayOf(
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
        "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه",
        "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
        "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
        "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
        "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
        "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
        "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
        "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
        "المسد", "الإخلاص", "الفلق", "الناس",
    )

    val AYAT = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )

    /** بداية كل حزب (السورة، الآية) — 60 حزباً */
    val HIZB = arrayOf(
        1 to 1, 2 to 75, 2 to 142, 2 to 203, 2 to 253, 3 to 15, 3 to 93, 3 to 171, 4 to 24, 4 to 88,
        4 to 148, 5 to 27, 5 to 82, 6 to 36, 6 to 111, 7 to 1, 7 to 88, 7 to 171, 8 to 41, 9 to 34,
        9 to 93, 10 to 26, 11 to 6, 11 to 84, 12 to 53, 13 to 19, 15 to 1, 16 to 51, 17 to 1, 17 to 99,
        18 to 75, 20 to 1, 21 to 1, 22 to 1, 23 to 1, 24 to 21, 25 to 21, 26 to 111, 27 to 56, 28 to 51,
        29 to 46, 31 to 22, 33 to 31, 34 to 24, 36 to 28, 37 to 145, 39 to 32, 40 to 41, 41 to 47, 43 to 24,
        46 to 1, 48 to 18, 51 to 31, 55 to 1, 58 to 1, 62 to 1, 67 to 1, 72 to 1, 78 to 1, 87 to 1,
    )

    fun url(base: String, surah: Int) = base + String.format(java.util.Locale.US, "%03d.mp3", surah)

    /** موضع بداية الحزب داخل سورته (نسبة تقريبية حسب رقم الآية) */
    fun startFraction(h: Int): Float {
        val (s, a) = HIZB[h - 1]
        return if (a <= 1) 0f else (a - 1).toFloat() / AYAT[s - 1]
    }

    /** الحزب الذي توجد فيه سورة معيّنة (تقريبياً، حسب بداية السورة) */
    fun hizbOfSurah(surah: Int, fraction: Float = 0f): Int {
        var r = 1
        for (i in HIZB.indices) {
            val (s, a) = HIZB[i]
            val pos = if (a <= 1) 0f else (a - 1).toFloat() / AYAT[s - 1]
            if (s < surah || (s == surah && pos <= fraction + 0.001f)) r = i + 1
        }
        return r
    }

    fun hizbLabel(h: Int) = L.t("الحزب $h", "Hizb $h", "Hizb $h")

    /** محطة تشغيل حزب لقارئ */
    fun station(reciterId: String, h: Int): Station {
        val r = reciter(reciterId)
        return Station("hizb_${r.id}_$h", r.name, hizbLabel(h), "hizb:${r.id}:$h", null, Kind.QURAN, r.color, null)
    }

    /** عنصر في القائمة (يعرض رقم الحزب وأين يبدأ) */
    fun listItem(reciterId: String, h: Int): Station {
        val r = reciter(reciterId)
        val (s, a) = HIZB[h - 1]
        val sub = L.t("سورة ", "Sourate ", "Surah ") + SURAH[s - 1] + if (a > 1) " • " + L.t("آية ", "v. ", "v. ") + a else ""
        return Station("hizb_${r.id}_$h", hizbLabel(h), sub, "hizb:${r.id}:$h", null, Kind.QURAN, r.color, null)
    }

    fun parse(url: String?): Pair<String, Int>? {
        if (url == null || !url.startsWith("hizb:")) return null
        val p = url.split(':')
        if (p.size != 3) return null
        val h = p[2].toIntOrNull()?.coerceIn(1, 60) ?: return null
        return p[1] to h
    }
}
