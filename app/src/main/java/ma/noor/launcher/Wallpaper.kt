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
 * خلفية طبيعة بجودة عالية تتجدد كل يوم (صورة اليوم من Bing، بدقة 4K عند توفرها).
 * تُحفظ في الجهاز فتبقى ظاهرة بدون إنترنت.
 */
object Wallpaper {
    private const val DAY = 24 * 60 * 60 * 1000L
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false

    private fun file(a: Activity) = File(a.filesDir, "wallpaper.jpg")

    /** يعرض الصورة المحفوظة فوراً، ثم يحدّثها إن كانت قديمة. */
    fun show(a: Activity, image: ImageView, scrim: View, forceNew: Boolean = false) {
        val p = Prefs(a)
        if (!p.wallpaperOn) {
            image.setImageDrawable(null); image.visibility = View.GONE; scrim.visibility = View.GONE
            return
        }
        val f = file(a)
        if (f.exists() && !forceNew && image.drawable == null) decodeInto(a, f, image, scrim)
        val stale = System.currentTimeMillis() - p.wallpaperTime > DAY
        if ((forceNew || !f.exists() || stale) && !busy) {
            if (forceNew) p.wallpaperIndex = (p.wallpaperIndex + 1) % 8
            else if (stale && p.wallpaperTime != 0L) p.wallpaperIndex = 0 // يوم جديد: صورة اليوم
            busy = true
            thread {
                val ok = download(a, p.wallpaperIndex)
                main.post {
                    busy = false
                    if (ok && !a.isFinishing) {
                        p.wallpaperTime = System.currentTimeMillis()
                        decodeInto(a, f, image, scrim)
                    }
                }
            }
        }
    }

    private fun download(a: Activity, idx: Int): Boolean {
        return try {
            val json = RadioBrowser.httpGet(
                "https://www.bing.com/HPImageArchive.aspx?format=js&idx=$idx&n=1&mkt=en-US", 10000
            ) ?: return false
            val base = JSONObject(json).getJSONArray("images").getJSONObject(0).getString("urlbase")
            val tmp = File(a.filesDir, "wallpaper.tmp")
            val ok = fetch("https://www.bing.com${base}_UHD.jpg", tmp) || fetch("https://www.bing.com${base}_1920x1080.jpg", tmp)
            if (ok) tmp.renameTo(file(a)) else false
        } catch (_: Exception) {
            false
        }
    }

    private fun fetch(url: String, out: File): Boolean = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "NoorTvLauncher")
        val ok = c.responseCode in 200..299 && run {
            c.inputStream.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            out.length() > 50_000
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
                    inPreferredConfig = Bitmap.Config.RGB_565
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
