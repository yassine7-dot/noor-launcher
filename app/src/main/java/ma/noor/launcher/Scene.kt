package ma.noor.launcher

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import kotlin.concurrent.thread

/**
 * الخلفية الافتراضية (جبال بالنهار أو عند الغروب) محفوظة بدقة 4K،
 * وتُفك على قدّ الشاشة فقط حتى تبقى الذاكرة خفيفة على الأجهزة الضعيفة.
 */
object Scene {
    private val main = Handler(Looper.getMainLooper())
    private var cached: Bitmap? = null
    private var cachedKey = ""

    fun show(a: Activity, into: ImageView, dark: Boolean) {
        val key = if (dark) "scene_night.jpg" else "scene_day.jpg"
        cached?.let { if (cachedKey == key) { if (into.drawable == null) into.setImageBitmap(it); return } }
        val dm = a.resources.displayMetrics
        val target = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1280)
        thread {
            val bmp = try {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                a.assets.open(key).use { BitmapFactory.decodeStream(it, null, o) }
                var sample = 1
                while (o.outWidth / (sample * 2) >= target) sample *= 2
                a.assets.open(key).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888 // بلا تدرّج متقطع في السماء
                    })
                }
            } catch (_: Throwable) { null }
            main.post {
                if (bmp != null && !a.isFinishing) {
                    cached = bmp; cachedKey = key
                    into.setImageBitmap(bmp)
                }
            }
        }
    }
}
