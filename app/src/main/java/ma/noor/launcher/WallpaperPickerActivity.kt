package ma.noor.launcher

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.radio.RadioBrowser
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/** معرض صور الخلفية: يختار المستعمل صورة طبيعة بالريموت، أو «تلقائي» لصورة جديدة كل يوم. */
class WallpaperPickerActivity : Activity() {
    private class Item(val base: String, val title: String)

    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(4)
    private val cache = LruCache<String, Bitmap>(36)
    private val items = ArrayList<Item>()
    private lateinit var adapter: Adapter
    private lateinit var status: TextView
    private lateinit var prefs: Prefs

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_main)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(56), dp(22), dp(56), 0)
        }
        root.addView(TextView(this).apply {
            text = "اختيار الخلفية"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        })
        status = TextView(this).apply {
            text = "جارٍ تحميل الصور…"
            textSize = 15f
            setTextColor(0xFF9B9BA4.toInt())
        }
        root.addView(status)
        val rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@WallpaperPickerActivity, 4)
            clipToPadding = false
            setPadding(0, dp(12), 0, dp(24))
        }
        adapter = Adapter()
        rv.adapter = adapter
        root.addView(rv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        items.add(Item("", "تلقائي: صورة جديدة كل يوم"))
        adapter.notifyDataSetChanged()
        load()
    }

    override fun onDestroy() {
        pool.shutdownNow()
        super.onDestroy()
    }

    private fun load() {
        thread {
            val found = LinkedHashMap<String, Item>()
            val markets = listOf("en-US", "fr-FR", "en-GB", "de-DE", "ja-JP", "en-AU", "en-CA", "it-IT", "es-ES")
            for (m in markets) for (idx in listOf(0, 7)) {
                try {
                    val txt = RadioBrowser.httpGet("https://www.bing.com/HPImageArchive.aspx?format=js&idx=$idx&n=8&mkt=$m", 8000) ?: continue
                    val arr = JSONObject(txt).getJSONArray("images")
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val base = o.optString("urlbase")
                        val key = base.substringAfter("OHR.").substringBefore("_")
                        if (base.isNotEmpty() && !found.containsKey(key)) {
                            found[key] = Item(base, o.optString("title").ifBlank { o.optString("copyright").substringBefore("(").trim() })
                        }
                    }
                } catch (_: Exception) { }
                if (found.size >= 48) break
            }
            main.post {
                if (isFinishing) return@post
                items.addAll(found.values)
                adapter.notifyDataSetChanged()
                status.text = if (found.isEmpty()) "تعذّر تحميل الصور، تحقق من الإنترنت"
                else "${found.size} صورة • اختر صورة بالريموت ثم اضغط OK"
            }
        }
    }

    private fun choose(it: Item) {
        prefs.wallpaperOn = true
        prefs.wallpaperFixed = it.base
        if (it.base.isEmpty()) prefs.wallpaperTime = 0L
        Toast.makeText(this, if (it.base.isEmpty()) "تم: صورة جديدة كل يوم" else "تم اختيار الخلفية، ستظهر بعد ثوانٍ", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun loadThumb(base: String, into: ImageView) {
        into.tag = base
        cache.get(base)?.let { into.setImageBitmap(it); return }
        into.setImageDrawable(null)
        pool.execute {
            val bmp = try {
                val c = URL("https://www.bing.com${base}_640x360.jpg").openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 15000
                c.setRequestProperty("User-Agent", "NoorTvLauncher")
                val b = c.inputStream.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }) }
                c.disconnect(); b
            } catch (_: Exception) { null }
            if (bmp != null) {
                cache.put(base, bmp)
                main.post { if (into.tag == base) into.setImageBitmap(bmp) }
            }
        }
    }

    private inner class VH(val box: FrameLayout, val img: ImageView, val label: TextView, val mark: TextView) : RecyclerView.ViewHolder(box)

    private inner class Adapter : RecyclerView.Adapter<VH>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val box = FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(118)).apply {
                    setMargins(dp(8), dp(8), dp(8), dp(8))
                }
                setBackgroundResource(R.drawable.card_bg)
                isFocusable = true
                isClickable = true
                clipToOutline = true
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            val img = ImageView(parent.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            box.addView(img, FrameLayout.LayoutParams(-1, -1))
            val label = TextView(parent.context).apply {
                setTextColor(Color.WHITE)
                textSize = 12f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(8), dp(14), dp(8), dp(6))
                background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xCC000000.toInt(), 0x00000000))
            }
            box.addView(label, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            val mark = TextView(parent.context).apply {
                text = "✓"
                textSize = 16f
                setTextColor(Color.BLACK)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF30D158.toInt()) }
            }
            box.addView(mark, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
            Ui.zoom(box, 1.08f)
            return VH(box, img, label, mark)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val it = items[position]
            h.label.text = it.title
            if (it.base.isEmpty()) {
                h.img.tag = ""
                h.img.setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0F7A55.toInt(), 0xFF0E2230.toInt())))
                h.label.textSize = 15f
            } else {
                h.label.textSize = 12f
                loadThumb(it.base, h.img)
            }
            h.mark.visibility = if (prefs.wallpaperFixed == it.base) View.VISIBLE else View.GONE
            h.box.setOnClickListener { _ -> choose(it) }
            if (position == 0 && !h.box.hasFocus()) h.box.post { if (currentFocus == null) h.box.requestFocus() }
        }
    }
}
