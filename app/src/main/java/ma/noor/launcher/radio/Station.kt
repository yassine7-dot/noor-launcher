package ma.noor.launcher.radio

import org.json.JSONArray
import org.json.JSONObject

enum class Kind { QURAN, MOROCCO, ONLINE, CUSTOM, ADD }

data class Station(
    val id: String,
    val name: String,
    val subtitle: String,
    /** رابط مباشر (اختياري) */
    val url: String?,
    /** كلمات بحث بديلة في دليل Radio-Browser مفصولة بـ | (لإيجاد رابط محدّث تلقائياً) */
    val search: String?,
    val kind: Kind,
    val color: Int,
    val country: String? = "MA",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("subtitle", subtitle)
        .put("url", url ?: "").put("search", search ?: "")
        .put("kind", kind.name).put("color", color).put("country", country ?: "")

    companion object {
        fun fromJson(o: JSONObject) = Station(
            o.getString("id"), o.getString("name"), o.optString("subtitle"),
            o.optString("url").ifBlank { null }, o.optString("search").ifBlank { null },
            try { Kind.valueOf(o.optString("kind")) } catch (e: Exception) { Kind.CUSTOM },
            o.optInt("color", 0xFF00695C.toInt()), o.optString("country").ifBlank { null }
        )

        fun listFromJson(s: String): List<Station> = try {
            val a = JSONArray(s); (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
        } catch (e: Exception) { emptyList() }

        fun listToJson(l: List<Station>): String = JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()

        private val PALETTE = intArrayOf(
            0xFF00695C.toInt(), 0xFF1565C0.toInt(), 0xFF6A1B9A.toInt(), 0xFFC62828.toInt(),
            0xFFEF6C00.toInt(), 0xFF2E7D32.toInt(), 0xFF283593.toInt(), 0xFFAD1457.toInt(),
            0xFF4E342E.toInt(), 0xFF00838F.toInt()
        )
        fun colorFor(key: String) = PALETTE[(key.hashCode() and 0x7fffffff) % PALETTE.size]
    }
}
