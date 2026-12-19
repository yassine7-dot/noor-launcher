package ma.noor.launcher

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import ma.noor.launcher.radio.RadioBrowser
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * خلفية طبيعة بجودة عالية (صور Bing بدقة 4K عند توفرها).
 * - تلقائي: صورة اليوم، تتجدد كل يوم.
 * - أو صورة ثابتة يختارها المستعمل من «اختيار الخلفية».
 * تُحفظ في الجهاز فتبقى ظاهرة بدون إنترنت.
 */
object Wallpaper {
    private const val DAY = 24 * 60 * 60 * 1000L
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false
    private var shownBase: String? = null

    private fun file(a: Activity) = File(a.filesDir, "wallpaper.jpg")

    fun show(a: Activity, image: ImageView, scrim: View) {
        val p = Prefs(a)
        if (!p.wallpaperOn) {
            image.setImageDrawable(null); image.visibility = View.GONE; scrim.visibility = View.GONE
            shownBase = null
            return
        }
        val f = file(a)
        if (f.exists() && (image.drawable == null || shownBase != p.wallpaperBase)) {
            shownBase = p.wallpaperBase
            decodeInto(a, f, image, scrim)
        }
        // الخلفيات المدمجة: صورة ثابتة أو تبديل تلقائي يومي، وكلاهما بدون إنترنت
        val fixed = if (p.wallpaperFixed == BUILTIN_AUTO) builtinToday() else p.wallpaperFixed
        val need = if (fixed.isNotEmpty()) p.wallpaperBase != fixed || !f.exists()
        else !f.exists() || System.currentTimeMillis() - p.wallpaperTime > DAY
        if (!need || busy) return
        busy = true
        thread {
            // وضع «تلقائي» بدون إنترنت ولا صورة محفوظة: نعرض خلفية مدمجة
            val base = if (fixed.isNotEmpty()) fixed else todayBase() ?: if (!f.exists()) builtinToday() else null
            val ok = base != null && (base == p.wallpaperBase && f.exists() || download(a, base))
            main.post {
                busy = false
                if (ok && base != null && !a.isFinishing) {
                    p.wallpaperBase = base
                    p.wallpaperTime = System.currentTimeMillis()
                    shownBase = base
                    decodeInto(a, f, image, scrim)
                }
            }
        }
    }

    private fun todayBase(): String? = try {
        RadioBrowser.httpGet("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=en-US", 10000)?.let {
            JSONObject(it).getJSONArray("images").getJSONObject(0).getString("urlbase")
        }
    } catch (_: Exception) { null }

    private fun download(a: Activity, base: String): Boolean {
        val tmp = File(a.filesDir, "wallpaper.tmp")
        val ok = if (base.startsWith(BUILTIN)) {
            try {
                a.assets.open(builtinAsset(base)).use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                true
            } catch (_: Exception) { false }
        } else if (base.startsWith(COMMONS)) {
            val title = base.removePrefix(COMMONS)
            listOf(3840, 2560, 1920).any { w -> commonsUrl(title, w)?.let { fetch(it, tmp) } == true }
        } else {
            fetch("https://www.bing.com${base}_UHD.jpg", tmp) || fetch("https://www.bing.com${base}_1920x1080.jpg", tmp)
        }
        return ok && tmp.renameTo(file(a))
    }

    /** خلفيات مدمجة في التطبيق (assets/wallpapers/1..5.jpg) تعمل بدون إنترنت. */
    const val BUILTIN = "builtin:"
    const val BUILTIN_AUTO = "builtin:auto"
    const val BUILTIN_COUNT = 5

    fun builtinAsset(key: String) = "wallpapers/${key.removePrefix(BUILTIN)}.jpg"

    /** خلفية مدمجة مختلفة كل يوم. */
    fun builtinToday(): String {
        val cal = java.util.Calendar.getInstance()
        val day = cal.get(java.util.Calendar.YEAR) * 366 + cal.get(java.util.Calendar.DAY_OF_YEAR)
        return BUILTIN + (day % BUILTIN_COUNT + 1)
    }

    /** خلفيات بألوان الفرق والمغرب (بدون شعارات) بدقة 4K */
    const val TEAM_COUNT = 5
    fun teamKey(n: Int) = BUILTIN + "t" + n
    fun teamTitle(n: Int): String = when (n) {
        1 -> L.t("الأزرق والعنابي", "Bleu et grenat", "Blue & garnet")
        2 -> L.t("الأخضر والأبيض", "Vert et blanc", "Green & white")
        3 -> L.t("الأحمر والأبيض", "Rouge et blanc", "Red & white")
        4 -> L.t("الأبيض والذهبي", "Blanc et or", "White & gold")
        else -> L.t("ألوان المغرب", "Couleurs du Maroc", "Morocco colours")
    }

    fun builtinTitle(n: Int): String = when (n) {
        1 -> L.t("صحراء ليلية", "Désert la nuit", "Desert night")
        2 -> L.t("جبال عند الغروب", "Montagnes au coucher du soleil", "Mountain sunset")
        3 -> L.t("بحر عند الفجر", "Mer à l'aube", "Sea at dawn")
        4 -> L.t("زخرفة مغربية", "Motif marocain", "Moroccan pattern")
        else -> L.t("شفق فوق البحيرة", "Aurore sur le lac", "Aurora over the lake")
    }

    const val COMMONS = "commons:"
    const val UA = "NoorTvLauncher/1.1 (https://github.com/yassine7-dot/noor-launcher)"

    /** رابط صورة من Wikimedia Commons بعرض معيّن (أو الأصل إن كان أصغر). */
    fun commonsUrl(title: String, width: Int): String? = try {
        val q = java.net.URLEncoder.encode(title, "UTF-8")
        val txt = get("https://commons.wikimedia.org/w/api.php?action=query&format=json&prop=imageinfo&iiprop=url&iiurlwidth=$width&titles=$q")
        val pages = JSONObject(txt!!).getJSONObject("query").getJSONObject("pages")
        val ii = pages.getJSONObject(pages.keys().next()).getJSONArray("imageinfo").getJSONObject(0)
        ii.optString("thumburl").ifBlank { ii.optString("url") }.ifBlank { null }
    } catch (_: Exception) { null }

    fun get(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", UA)
        val r = if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        c.disconnect(); r
    } catch (_: Exception) { null }

    fun fetch(url: String, out: File): Boolean = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", UA)
        val ok = c.responseCode in 200..299 && run {
            c.inputStream.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            out.length() > 20_000
        }
        c.disconnect()
        ok
    } catch (_: Exception) {
        false
    }

    private fun decodeInto(a: Activity, f: File, image: ImageView, scrim: View) {
        thread {
            val bmp = try {
                val dm = a.resources.displayMetrics
                val target = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1280)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= target) sample *= 2
                BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } catch (_: Throwable) {
                null
            }
            main.post {
                if (bmp != null && !a.isFinishing) {
                    image.setImageBitmap(bmp)
                    image.visibility = View.VISIBLE
                    scrim.visibility = View.VISIBLE
                    image.alpha = 0f
                    image.animate().alpha(1f).setDuration(600).start()
                }
            }
        }
    }
}
