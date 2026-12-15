package ma.noor.launcher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import ma.noor.launcher.L
import ma.noor.launcher.Prefs
import ma.noor.launcher.apps.AppsRepo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** بوسترات «شاهد الآن»: من لائحة متابعة Netfly إن وُجدت، وإلا من قاعدة الأفلام TMDB. */
object Posters {
    data class Item(val title: String, val image: String, val intentUri: String?)

    private val exec = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    private val mem = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** حزمة تطبيق Netfly إن كان مثبتاً */
    fun netflyPackage(): String? =
        AppsRepo.cache.firstOrNull { it.pkg.contains("netfly", true) || it.label.contains("netfly", true) }?.pkg

    fun load(ctx: Context, cb: (List<Item>) -> Unit) {
        val app = ctx.applicationContext
        exec.execute {
            var list = try { watchNext(app) } catch (_: Throwable) { emptyList() }
            if (list.isEmpty()) list = try { tmdb(app) } catch (_: Throwable) { emptyList() }
            main.post { cb(list) }
        }
    }

    /** لائحة «متابعة المشاهدة» في Android TV (تعمل إذا سمح النظام بقراءتها) */
    private fun watchNext(ctx: Context): List<Item> {
        if (Build.VERSION.SDK_INT < 26) return emptyList()
        val pkg = netflyPackage()
        val out = ArrayList<Item>()
        val uri = Uri.parse("content://android.media.tv/watch_next_program")
        ctx.contentResolver.query(uri, arrayOf("title", "poster_art_uri", "intent_uri", "package_name"), null, null, null)?.use { c ->
            while (c.moveToNext() && out.size < 15) {
                val p = c.getString(3) ?: ""
                if (pkg != null && p != pkg) continue
                val img = c.getString(1) ?: continue
                out += Item(c.getString(0) ?: "", img, c.getString(2))
            }
        }
        return out
    }

    /** الأفلام الرائجة هذا الأسبوع من TMDB (يتطلب مفتاحاً مجانياً) */
    private fun tmdb(ctx: Context): List<Item> {
        val p = Prefs(ctx)
        val key = p.tmdbKey.trim()
        if (key.isEmpty()) return emptyList()
        val lang = when (L.lang) { "fr" -> "fr-FR"; "en" -> "en-US"; else -> "ar" }
        val fresh = System.currentTimeMillis() - p.postersTime < 6 * 3600_000L
        var json = if (fresh) p.postersJson else ""
        if (json.isEmpty()) {
            json = http("https://api.themoviedb.org/3/trending/movie/week?api_key=" + Uri.encode(key) + "&language=" + lang) ?: p.postersJson
            if (json.isNotEmpty()) { p.postersJson = json; p.postersTime = System.currentTimeMillis() }
        }
        if (json.isEmpty()) return emptyList()
        val arr: JSONArray = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Item>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val b = o.optString("backdrop_path", "")
            if (b.isEmpty() || b == "null") continue
            out += Item(o.optString("title", o.optString("name", "")), "https://image.tmdb.org/t/p/w780$b", null)
            if (out.size >= 15) break
        }
        return out
    }

    private fun http(u: String): String? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "NoorTvLauncher/1.0")
        if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
    } catch (_: Exception) { null }

    /** تحميل الصورة في ImageView مع ذاكرة مؤقتة */
    fun into(ctx: Context, url: String, iv: ImageView) {
        iv.tag = url
        mem.get(url)?.let { iv.setImageBitmap(it); return }
        iv.setImageDrawable(null)
        val app = ctx.applicationContext
        exec.execute {
            val bmp = try { fetch(app, url) } catch (_: Throwable) { null }
            if (bmp != null) {
                mem.put(url, bmp)
                main.post { if (iv.tag == url) iv.setImageBitmap(bmp) }
            }
        }
    }

    private fun fetch(ctx: Context, url: String): Bitmap? {
        val f = File(ctx.cacheDir, "poster_" + url.hashCode().toString(16))
        val bytes = if (f.exists()) f.readBytes() else {
            val b = if (url.startsWith("http")) {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 12000; c.readTimeout = 20000
                c.inputStream.use { it.readBytes() }
            } else ctx.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() } ?: return null
            f.writeBytes(b); b
        }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1; while (o.outWidth / s > 640) s *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
    }
}
