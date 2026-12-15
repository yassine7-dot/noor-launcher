package ma.noor.launcher.radio

import ma.noor.launcher.Prefs

object StationRepo {
    private fun q(id: String, name: String, sub: String, url: String?, search: String?, country: String?, color: Long) =
        Station(id, name, sub, url, search, Kind.QURAN, color.toInt(), country)

    private fun m(id: String, name: String, sub: String, url: String?, search: String, color: Long) =
        Station(id, name, sub, url, search, Kind.MOROCCO, color.toInt(), "MA")

    /** إذاعات القرآن الكريم */
    val QURAN = listOf(
        q("q_m6", "إذاعة محمد السادس للقرآن الكريم", "المغرب", null,
            "Mohammed VI|Coran|القرآن الكريم|Quran", "MA", 0xFF1B5E20),
        q("q_cairo", "إذاعة القرآن الكريم من القاهرة", "مصر", "https://n0e.radiojar.com/8s5u5tpdtwzuv",
            "القرآن الكريم|Quran Kareem|Holy Quran", "EG", 0xFF00695C),
        q("q_saudi", "إذاعة القرآن الكريم - السعودية", "المملكة العربية السعودية", "https://stream.radiojar.com/4wqre23fytzuv",
            "القرآن الكريم|Quran", "SA", 0xFF2E7D32),
        q("q_afasy", "مشاري راشد العفاسي", "تلاوات متواصلة", "https://backup.qurango.net/radio/mishary_alafasi",
            "Alafasy|Afasy|العفاسي", null, 0xFF1565C0),
        q("q_abdulbasit", "عبد الباسط عبد الصمد (مجوّد)", "تلاوات متواصلة", "https://backup.qurango.net/radio/abdulbasit_abdulsamad_mojawwad",
            "Abdul Basit|عبد الباسط", null, 0xFF6A1B9A),
        q("q_husary", "محمود خليل الحصري", "تلاوات متواصلة", "https://backup.qurango.net/radio/mahmoud_khalil_alhussary",
            "Husary|Hussary|الحصري", null, 0xFF4E342E),
        q("q_minshawi", "محمد صديق المنشاوي", "تلاوات متواصلة", "https://backup.qurango.net/radio/mohammed_siddiq_alminshawi",
            "Minshawi|المنشاوي", null, 0xFF283593),
        q("q_maher", "ماهر المعيقلي", "تلاوات متواصلة", "https://backup.qurango.net/radio/maher",
            "Maher|المعيقلي", null, 0xFF00838F),
        q("q_ghamdi", "سعد الغامدي", "تلاوات متواصلة", "https://backup.qurango.net/radio/saad_alghamdi",
            "Ghamdi|الغامدي", null, 0xFFAD1457),
    )

    /** الإذاعات المغربية — الروابط تُجلب وتُحدَّث تلقائياً من دليل Radio-Browser */
    val MOROCCO = listOf(
        m("m_watania", "الإذاعة الوطنية", "SNRT", null, "Watania|Nationale|الوطنية|SNRT", 0xFFC62828),
        m("m_amazigh", "الإذاعة الأمازيغية", "SNRT", null, "Amazigh|Amazighe|الأمازيغية", 0xFFEF6C00),
        m("m_inter", "Chaîne Inter", "SNRT", null, "Chaine Inter|Chaîne Inter", 0xFF1565C0),
        m("m_medi1", "ميدي 1 راديو", "Medi1", null, "Medi 1|Medi1", 0xFF283593),
        m("m_2m", "راديو دوزيم", "2M", null, "Radio 2M|2M", 0xFFAD1457),
        m("m_hit", "هيت راديو", "Hit Radio", null, "Hit Radio|HitRadio", 0xFF6A1B9A),
        m("m_mars", "راديو مارس", "الرياضة", null, "Radio Mars|Mars", 0xFFC62828),
        m("m_chada", "شدى إف إم", "Chada FM", null, "Chada", 0xFF00838F),
        m("m_aswat", "راديو أصوات", "Aswat", null, "Aswat|أصوات", 0xFF2E7D32),
        m("m_mfm", "إم إف إم", "MFM Radio", null, "MFM", 0xFF4E342E),
        m("m_med", "ميد راديو", "Med Radio", null, "Med Radio|MedRadio", 0xFF00695C),
        m("m_luxe", "لوكس راديو", "Luxe Radio", null, "Luxe", 0xFFEF6C00),
        m("m_cap", "كاب راديو", "Cap Radio", null, "Cap Radio", 0xFF1565C0),
        m("m_plus", "راديو بلوس", "Radio Plus", null, "Radio Plus", 0xFF283593),
        m("m_atlantic", "أطلنتيك راديو", "Atlantic Radio", null, "Atlantic", 0xFF00838F),
        m("m_medina", "مدينة إف إم", "Medina FM", null, "Medina", 0xFF6A1B9A),
    )

    val ADD_ITEM = Station("__add__", "إضافة إذاعة", "أدخل اسم ورابط البث", null, null, Kind.ADD, 0xFF455A64.toInt())

    @Volatile var onlineMorocco: List<Station>? = null
    @Volatile var onlineQuran: List<Station>? = null

    fun custom(p: Prefs) = Station.listFromJson(p.customStations)

    fun addCustom(p: Prefs, name: String, url: String) {
        val l = custom(p).toMutableList()
        l += Station("c_${System.currentTimeMillis()}", name, url, url, null, Kind.CUSTOM, Station.colorFor(name), null)
        p.customStations = Station.listToJson(l)
    }

    fun removeCustom(p: Prefs, id: String) {
        p.customStations = Station.listToJson(custom(p).filter { it.id != id })
    }

    fun defaultQuran(p: Prefs): Station =
        p.lastQuranStation?.let { s -> try { Station.fromJson(org.json.JSONObject(s)) } catch (e: Exception) { null } }
            ?.takeIf { ma.noor.launcher.quran.Quran.parse(it.url) != null }
            ?: ma.noor.launcher.quran.Quran.station("dosari", 1)

    fun last(p: Prefs): Station? =
        p.lastStation?.let { s -> try { Station.fromJson(org.json.JSONObject(s)) } catch (e: Exception) { null } }
}
