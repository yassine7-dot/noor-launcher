package ma.noor.launcher.radio

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** دليل الإذاعات المفتوح radio-browser.info — لجلب روابط بث محدّثة. */
object RadioBrowser {
    private val HOSTS = listOf(
        "https://de1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://de2.api.radio-browser.info",
        "https://all.api.radio-browser.info",
    )

    fun httpGet(url: String, timeout: Int = 8000): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeout
        c.readTimeout = timeout
        c.setRequestProperty("User-Agent", "NoorTvLauncher/1.0")
        try {
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } finally { c.disconnect() }
    } catch (e: Exception) { null }

    private fun api(path: String): JSONArray? {
        for (h in HOSTS) {
            val s = httpGet(h + path) ?: continue
            try { return JSONArray(s) } catch (_: Exception) { }
        }
        return null
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** يبحث عن رابط بث صالح لإذاعة معينة. */
    fun findUrl(st: Station): String? {
        val terms = st.search?.split('|')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: return null
        val cc = st.country?.let { "&countrycode=$it" } ?: ""
        for (term in terms) {
            val arr = api("/json/stations/search?name=${enc(term)}$cc&hidebroken=true&order=votes&reverse=true&limit=10")
                ?: continue
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val u = o.optString("url_resolved").ifBlank { o.optString("url") }
                if (u.isNotBlank()) return u
            }
        }
        return null
    }

    private fun toStations(arr: JSONArray?, kind: Kind): List<Station> {
        if (arr == null) return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<Station>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.optString("name").trim()
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }
            if (name.isEmpty() || url.isBlank() || !seen.add(name.lowercase())) continue
            val sub = listOf(o.optString("country"), o.optString("tags").split(',').firstOrNull() ?: "")
                .filter { it.isNotBlank() }.joinToString(" • ")
            out += Station("rb_" + o.optString("stationuuid", name), name, sub, url, null, kind, Station.colorFor(name), null)
        }
        return out
    }

    fun morocco(): List<Station> =
        toStations(api("/json/stations/bycountrycodeexact/MA?hidebroken=true&order=clickcount&reverse=true&limit=200"), Kind.ONLINE)

    fun quran(): List<Station> =
        toStations(api("/json/stations/bytag/quran?hidebroken=true&order=clickcount&reverse=true&limit=120"), Kind.ONLINE)
}
