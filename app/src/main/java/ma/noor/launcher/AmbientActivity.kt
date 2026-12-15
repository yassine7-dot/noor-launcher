package ma.noor.launcher

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import ma.noor.launcher.radio.RadioState
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * الشاشة الهادئة: عند عدم استعمال الريموت مدة معيّنة تظهر صور طبيعة تتحرك ببطء وتتبدل بهدوء،
 * والإذاعة تبقى تعمل. أي ضغطة ترجع إلى الواجهة.
 */
class AmbientActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var front: ImageView
    private lateinit var back: ImageView
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var radio: TextView
    private val urls = ArrayList<String>()
    private var index = 0
    private var next: Bitmap? = null
    private var alive = true
    private lateinit var musicCard: LinearLayout
    private lateinit var musicArt: ImageView
    private lateinit var musicApp: TextView
    private lateinit var musicTitle: TextView
    private lateinit var musicArtist: TextView
    private var lastTrack = ""

    /** تحديث بطاقة الأغنية كل 3 ثوانٍ */
    private val musicTick = object : Runnable {
        override fun run() {
            val t = ma.noor.launcher.media.Playing.current(this@AmbientActivity)
            if (t == null) {
                if (musicCard.visibility == View.VISIBLE) musicCard.animate().alpha(0f).setDuration(600).withEndAction { musicCard.visibility = View.GONE }.start()
                lastTrack = ""
            } else {
                // القرآن: اسم القارئ وصورته فقط
                val sub = if (t.isQuran) "" else t.sub
                val key = t.title + "|" + sub + "|" + t.ours
                if (key != lastTrack) {
                    lastTrack = key
                    musicApp.text = "● " + t.app
                    musicTitle.text = t.title
                    musicArtist.text = sub
                    musicArtist.visibility = if (sub.isBlank()) View.GONE else View.VISIBLE
                    if (t.art != null) { musicArt.setImageBitmap(t.art); musicArt.visibility = View.VISIBLE } else musicArt.visibility = View.GONE
                    musicCard.alpha = 0f; musicCard.visibility = View.VISIBLE
                    musicCard.animate().alpha(1f).setDuration(800).start()
                }
            }
            main.postDelayed(this, 3000)
        }
    }

    private val radioListener: () -> Unit = { updateRadio() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        back = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f }
        front = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f }
        root.addView(back, FrameLayout.LayoutParams(-1, -1))
        root.addView(front, FrameLayout.LayoutParams(-1, -1))
        // تظليل خفيف في الأسفل حتى تبقى الساعة واضحة
        root.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0x99000000.toInt(), 0x00000000))
        }, FrameLayout.LayoutParams(-1, dp(220), Gravity.BOTTOM))

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = L.dir()
            setPadding(dp(48), 0, dp(48), dp(34))
        }
        clock = TextView(this).apply {
            textSize = 56f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setShadowLayer(12f, 0f, 2f, 0x99000000.toInt())
        }
        date = TextView(this).apply {
            textSize = 18f
            setTextColor(0xE6FFFFFF.toInt())
            setShadowLayer(10f, 0f, 2f, 0x99000000.toInt())
        }
        radio = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFF30D158.toInt())
            setPadding(0, dp(6), 0, 0)
            setShadowLayer(10f, 0f, 2f, 0x99000000.toInt())
        }
        info.addView(clock); info.addView(date); info.addView(radio)
        root.addView(info, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START))

        // بطاقة الأغنية (Spotify وغيره): صورة الألبوم + العنوان + الفنان
        musicCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = L.dir()
            setPadding(dp(6), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(0x66000000) }
            visibility = View.GONE
        }
        musicArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(0xFF2A2A31.toInt()) }
        }
        musicCard.addView(musicArt, LinearLayout.LayoutParams(dp(40), dp(40)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        musicApp = TextView(this).apply {
            textSize = 9f; setTextColor(0xB3FFFFFF.toInt()); setPadding(dp(10), 0, 0, 0)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        musicTitle = TextView(this).apply {
            textSize = 15f; setTextColor(Color.WHITE); maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(380)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        musicArtist = TextView(this).apply {
            textSize = 12f; setTextColor(0xCCFFFFFF.toInt()); maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(380)
        }
        texts.addView(musicTitle); texts.addView(musicArtist)
        musicCard.addView(texts)
        musicCard.addView(musicApp)
        root.addView(musicCard, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(dp(40), 0, dp(40), dp(42))
        })
        setContentView(root)

        // أول صورة: الخلفية الحالية المحفوظة في الجهاز
        val saved = File(filesDir, "wallpaper.jpg")
        if (saved.exists()) thread { decodeFile(saved)?.let { b -> main.post { showBitmap(b) } } }
        loadList()
        tick.run()
        musicTick.run()
    }

    override fun onResume() {
        super.onResume()
        RadioState.addListener(radioListener)
        updateRadio()
    }

    override fun onPause() {
        RadioState.removeListener(radioListener)
        super.onPause()
        finish() // لا تبقى في الخلفية
    }

    override fun onDestroy() {
        alive = false
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // أي ضغطة في الريموت ترجع إلى الواجهة
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) finish()
        return true
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        finish(); return true
    }

    private val tick = object : Runnable {
        override fun run() {
            val c = Calendar.getInstance()
            clock.text = String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
            date.text = Ui.DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + "  " + c.get(Calendar.DAY_OF_MONTH) + " " +
                Ui.MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR)
            main.postDelayed(this, 1000L * (60 - c.get(Calendar.SECOND)).coerceAtLeast(1))
        }
    }

    private fun updateRadio() {
        val st = RadioState.station
        radio.text = "" // يظهر الآن في بطاقة التشغيل
        radio.visibility = if (radio.text.isEmpty()) View.GONE else View.VISIBLE
    }

    /** قائمة صور طبيعة من Wikimedia Commons (قسم عشوائي في كل مرة). */
    private fun loadList() {
        val themes = listOf(
            "snow winter landscape", "sea coast beach", "mountain landscape", "forest trees",
            "lake reflection", "waterfall", "desert dunes", "landscape sunset", "meadow flowers"
        ).shuffled().take(3)
        thread {
            val dm = resources.displayMetrics
            val width = if (maxOf(dm.widthPixels, dm.heightPixels) > 2000) 2560 else 1920
            val found = ArrayList<String>()
            for (t in themes) {
                val q = URLEncoder.encode("$t incategory:Featured_pictures_on_Wikimedia_Commons filew:>2400", "UTF-8")
                val txt = Wallpaper.get(
                    "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6" +
                        "&gsrlimit=25&gsrsearch=$q&prop=imageinfo&iiprop=url|size&iiurlwidth=$width"
                ) ?: continue
                try {
                    val pages = JSONObject(txt).getJSONObject("query").getJSONObject("pages")
                    for (k in pages.keys()) {
                        val ii = pages.getJSONObject(k).optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                        if (ii.optInt("width") < ii.optInt("height") * 1.3) continue
                        ii.optString("thumburl").takeIf { it.isNotBlank() }?.let { found += it }
                    }
                } catch (_: Exception) { }
            }
            found.shuffle()
            main.post {
                if (!alive) return@post
                urls.addAll(found)
                if (urls.isNotEmpty()) prefetchThenShow(if (front.drawable == null) 0L else 12_000L)
            }
        }
    }

    private fun prefetchThenShow(delay: Long) {
        if (!alive || urls.isEmpty()) return
        val url = urls[index % urls.size]
        index++
        thread {
            val b = download(url)
            main.postDelayed({
                if (!alive) return@postDelayed
                if (b != null) showBitmap(b)
                prefetchThenShow(15_000L)
            }, delay)
        }
    }

    /** تبديل هادئ بين صورتين مع حركة بطيئة (تقريب وانزلاق). */
    private fun showBitmap(b: Bitmap) {
        val old = front
        front = back; back = old
        front.setImageBitmap(b)
        front.bringToFront()
        val zoomIn = Random.nextBoolean()
        val from = if (zoomIn) 1.0f else 1.14f
        val to = if (zoomIn) 1.14f else 1.0f
        val dx = dp(if (Random.nextBoolean()) 30 else -30).toFloat()
        front.animate().cancel()
        front.scaleX = from; front.scaleY = from; front.translationX = -dx / 2; front.alpha = 0f
        front.animate().alpha(1f).setDuration(2500).start()
        front.animate().scaleX(to).scaleY(to).translationX(dx / 2).setDuration(20_000).setInterpolator(LinearInterpolator()).start()
        back.animate().alpha(0f).setDuration(2500).start()
        bringInfoToFront()
    }

    private fun bringInfoToFront() {
        val root = front.parent as FrameLayout
        (0 until root.childCount).map { root.getChildAt(it) }.filter { it !is ImageView }.forEach { it.bringToFront() }
    }

    private fun decodeFile(f: File): Bitmap? = try {
        val dm = resources.displayMetrics
        val target = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1280)
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / (s * 2) >= target) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.RGB_565 })
    } catch (_: Throwable) { null }

    private fun download(url: String): Bitmap? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", Wallpaper.UA)
        val b = c.inputStream.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }) }
        c.disconnect(); b
    } catch (_: Throwable) { null }
}
