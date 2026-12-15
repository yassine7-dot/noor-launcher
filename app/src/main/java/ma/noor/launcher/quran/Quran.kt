package ma.noor.launcher.quran

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.core.content.ContextCompat
import ma.noor.launcher.L
import ma.noor.launcher.R
import ma.noor.launcher.radio.Kind
import ma.noor.launcher.radio.Station
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** المصحف بالسور بأصوات القرّاء (ملفات السور من mp3quran.net). */
object Quran {
    data class Reciter(val id: String, val name: String, val riwaya: String, val base: String, val color: Int)

    val RECITERS = listOf(
        Reciter("dosari", "ياسر الدوسري", "حفص", "https://server11.mp3quran.net/yasser/", 0xFF1E6B52.toInt()),
        Reciter("koshi", "العيون الكوشي", "ورش", "https://server11.mp3quran.net/koshi/", 0xFF8A5A1E.toInt()),
        Reciter("sudais", "عبد الرحمن السديس", "حفص", "https://server11.mp3quran.net/sds/", 0xFF22507A.toInt()),
        Reciter("afasy", "مشاري العفاسي", "حفص", "https://server8.mp3quran.net/afs/", 0xFF5A2A6A.toInt()),
        Reciter("husary", "محمود خليل الحصري", "حفص", "https://server13.mp3quran.net/husr/", 0xFF6B3A2A.toInt()),
        Reciter("maher", "ماهر المعيقلي", "حفص", "https://server12.mp3quran.net/maher/", 0xFF2A4A6B.toInt()),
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

    private val MADANI = setOf(2, 3, 4, 5, 8, 9, 22, 24, 33, 47, 48, 49, 55, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110)

    fun surahName(n: Int) = L.t("سورة ", "Sourate ", "Surah ") + SURAH[(n - 1).coerceIn(0, 113)]
    fun meta(n: Int) = (if (n in MADANI) L.t("مدنية", "Médinoise", "Medinan") else L.t("مكية", "Mecquoise", "Meccan")) +
        " • " + AYAT[n - 1] + L.t(" آية", " versets", " verses")

    fun url(r: Reciter, surah: Int) = r.base + String.format(java.util.Locale.US, "%03d.mp3", surah)

    /** محطة تشغيل سورة لقارئ (ثم تتابع السور) */
    fun station(reciterId: String, surah: Int): Station {
        val r = reciter(reciterId)
        return Station("quran_${r.id}", r.name, surahName(surah), "surah:${r.id}:$surah", null, Kind.QURAN, r.color, null)
    }

    fun parse(url: String?): Pair<String, Int>? {
        if (url == null || !url.startsWith("surah:")) return null
        val p = url.split(':')
        if (p.size != 3) return null
        val n = p[2].toIntOrNull()?.coerceIn(1, 114) ?: return null
        return p[1] to n
    }

    // ---------- صور القرّاء (يختارها المستخدم) ----------
    private val cache = HashMap<String, Bitmap?>()

    private fun file(ctx: Context, id: String) = File(ctx.filesDir, "reciter_$id.jpg")

    /** صورة القارئ إن أضافها المستخدم، وإلا بطاقة مزخرفة */
    fun art(ctx: Context, r: Reciter): Bitmap {
        if (!cache.containsKey(r.id)) {
            val f = file(ctx, r.id)
            cache[r.id] = if (f.exists()) try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null } else null
        }
        return cache[r.id] ?: pattern(ctx, r)
    }

    fun hasPhoto(ctx: Context, r: Reciter) = file(ctx, r.id).exists()

    fun removePhoto(ctx: Context, r: Reciter) { file(ctx, r.id).delete(); cache.remove(r.id) }

    /** تحميل صورة من رابط (يُستدعى خارج الواجهة) */
    fun downloadPhoto(ctx: Context, r: Reciter, link: String): Boolean = try {
        val c = URL(link).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "NoorTvLauncher/1.0")
        val bytes = c.inputStream.use { it.readBytes() }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1; while (o.outWidth / s > 1000) s *= 2
        val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
        if (b == null) false else {
            file(ctx, r.id).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            cache[r.id] = b
            true
        }
    } catch (_: Exception) { false }

    private val patterns = HashMap<String, Bitmap>()

    /** بطاقة مزخرفة: تدرّج لوني + نجمة ثمانية ذهبية + رمز المصحف */
    fun pattern(ctx: Context, r: Reciter): Bitmap = patterns.getOrPut(r.id) {
        val w = 360; val h = 360
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val light = Color.rgb((Color.red(r.color) + 60).coerceAtMost(255), (Color.green(r.color) + 60).coerceAtMost(255), (Color.blue(r.color) + 60).coerceAtMost(255))
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), light, r.color, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // زخرفة خفيفة
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x22FFFFFF
        var y = 0f
        while (y < h + 60) { var x = 0f; while (x < w + 60) { c.drawPath(star(x, y, 26f, 18f), p); x += 60f }; y += 60f }
        // النجمة الكبيرة
        p.color = 0xFFEBC77A.toInt(); p.strokeWidth = 5f
        c.drawPath(star(w / 2f, h / 2f, 120f, 92f), p)
        p.style = Paint.Style.FILL; p.color = 0x33000000
        c.drawPath(star(w / 2f, h / 2f, 117f, 89f), p)
        ContextCompat.getDrawable(ctx, R.drawable.ic_book)?.mutate()?.let { d ->
            d.setTint(Color.WHITE)
            d.setBounds(w / 2 - 62, h / 2 - 62, w / 2 + 62, h / 2 + 62)
            d.draw(c)
        }
        b
    }

    private fun star(cx: Float, cy: Float, ro: Float, ri: Float): Path {
        val path = Path()
        for (i in 0 until 16) {
            val a = Math.PI * i / 8 - Math.PI / 2
            val rr = if (i % 2 == 0) ro else ri
            val x = (cx + rr * Math.cos(a)).toFloat(); val y = (cy + rr * Math.sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}
