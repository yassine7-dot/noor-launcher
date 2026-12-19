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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * معرض الخلفيات: أقسام (ثلج، بحار، جبال، غابات، صحراء…) من صور Wikimedia Commons المختارة (Featured)،
 * وصور اليوم من Bing، وخيار «تلقائي»، وخلفيات مدمجة تعمل بدون إنترنت.
 */
class WallpaperPickerActivity : Activity() {
    private companion object {
        const val BUILTIN_Q = "@builtin"
        const val TEAMS_Q = "@teams"
        const val DEFAULT = "default"
        const val ASSET = "asset:"
    }

    private class Item(val key: String, val thumb: String, val title: String)
    private class Theme(val label: String, val query: String?)

    private val themes by lazy {
        listOf(
            Theme(L.t("خلفيات مدمجة", "Fonds intégrés", "Built-in"), BUILTIN_Q),
            Theme(L.t("ألوان الفرق", "Couleurs des équipes", "Team colours"), TEAMS_Q),
            Theme(L.t("ثلج", "Neige", "Snow"), "snow winter landscape"),
            Theme(L.t("بحار وشواطئ", "Mer et plages", "Sea & beaches"), "sea coast beach"),
            Theme(L.t("جبال", "Montagnes", "Mountains"), "mountain landscape"),
            Theme(L.t("غابات", "Forêts", "Forests"), "forest trees"),
            Theme(L.t("بحيرات", "Lacs", "Lakes"), "lake reflection"),
            Theme(L.t("شلالات", "Cascades", "Waterfalls"), "waterfall"),
            Theme(L.t("صحراء", "Désert", "Desert"), "desert dunes"),
            Theme(L.t("سماء ونجوم", "Ciel et étoiles", "Sky & stars"), "night sky stars milky way"),
            Theme(L.t("صور اليوم", "Images du jour", "Pictures of the day"), null),
        )
    }

    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(4)
    private val cache = LruCache<String, Bitmap>(36)
    private val items = ArrayList<Item>()
    private lateinit var adapter: Adapter
    private lateinit var status: TextView
    private lateinit var prefs: Prefs
    private lateinit var tabs: LinearLayout
    private var loadId = 0

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        prefs = Prefs(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_main)
            layoutDirection = L.dir()
            setPadding(dp(48), dp(18), dp(48), 0)
        }
        root.addView(TextView(this).apply {
            text = L.t("اختيار الخلفية", "Choisir le fond d'écran", "Choose wallpaper")
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        })
        // أقسام الصور
        tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(4)) }
        val auto = tab(L.t("تلقائي", "Automatique", "Automatic")) { chooseAuto() }
        tabs.addView(auto)
        themes.forEachIndexed { i, th -> tabs.addView(tab(th.label) { select(i) }) }
        root.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(tabs)
        })
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF9B9BA4.toInt())
            setPadding(dp(4), dp(4), 0, 0)
        }
        root.addView(status)
        val rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@WallpaperPickerActivity, 4)
            clipToPadding = false
            setPadding(0, dp(6), 0, dp(24))
        }
        adapter = Adapter()
        rv.adapter = adapter
        root.addView(rv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        select(0)
        tabs.getChildAt(1)?.requestFocus()
    }

    override fun onDestroy() {
        pool.shutdownNow()
        super.onDestroy()
    }

    private fun tab(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 16f
        setTextColor(Color.WHITE)
        setPadding(dp(18), dp(8), dp(18), dp(8))
        background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(Color.WHITE) })
            addState(intArrayOf(android.R.attr.state_selected), GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xFF30D158.toInt()) })
            addState(intArrayOf(), GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0x33FFFFFF) })
        }
        isFocusable = true
        isClickable = true
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) }
        setOnFocusChangeListener { v, has -> (v as TextView).setTextColor(if (has) Color.BLACK else Color.WHITE) }
        setOnClickListener { onClick() }
    }

    private fun select(i: Int) {
        for (k in 0 until tabs.childCount) tabs.getChildAt(k).isSelected = k == i + 1
        val th = themes[i]
        val id = ++loadId
        items.clear(); adapter.notifyDataSetChanged()
        status.text = L.t("جارٍ تحميل الصور…", "Chargement des images…", "Loading pictures…")
        thread {
            val found = when (th.query) {
                null -> bing()
                BUILTIN_Q -> builtins()
                TEAMS_Q -> (1..Wallpaper.TEAM_COUNT).map { n ->
                    Item(Wallpaper.teamKey(n), ASSET + Wallpaper.builtinAsset(Wallpaper.teamKey(n)), Wallpaper.teamTitle(n))
                }
                else -> commons(th.query!!)
            }
            main.post {
                if (isFinishing || id != loadId) return@post
                items.clear(); items.addAll(found); adapter.notifyDataSetChanged()
                status.text = if (found.isEmpty()) L.t("تعذّر تحميل الصور، تحقق من الإنترنت", "Impossible de charger les images, vérifiez Internet", "Couldn't load pictures, check the Internet")
                else if (th.query == BUILTIN_Q || th.query == TEAMS_Q) L.t("تعمل بدون إنترنت • اختر صورة، أو «تبديل تلقائي» لتتغير كل يوم", "Sans Internet • choisissez une image, ou « Changement automatique » pour en changer chaque jour", "Works offline • pick one, or \"Auto change\" for a new one every day")
                else "${found.size} " + L.t("صورة • اختر صورة بالريموت ثم اضغط OK", "images • choisissez avec la télécommande puis OK", "pictures • pick one with the remote and press OK")
            }
        }
    }

    /** الخلفيات المدمجة في التطبيق + خيار التبديل التلقائي اليومي بينها. */
    private fun builtins(): List<Item> {
        val out = ArrayList<Item>()
        out += Item(DEFAULT, ASSET + (if (prefs.themeDark) "scene_night.jpg" else "scene_day.jpg"),
            L.t("الافتراضية: جبال (4K)", "Par défaut : montagnes (4K)", "Default: mountains (4K)"))
        out += Item(Wallpaper.BUILTIN_AUTO, ASSET + Wallpaper.builtinAsset(Wallpaper.builtinToday()),
            L.t("تبديل تلقائي كل يوم", "Changement automatique chaque jour", "Auto change every day"))
        for (n in 1..Wallpaper.BUILTIN_COUNT) {
            val key = Wallpaper.BUILTIN + n
            out += Item(key, ASSET + Wallpaper.builtinAsset(key), Wallpaper.builtinTitle(n))
        }
        return out
    }

    /** صور Featured من Wikimedia Commons، أفقية وبدقة عالية فقط. */
    private fun commons(query: String): List<Item> {
        val best = commonsIn(query, "Featured_pictures_on_Wikimedia_Commons")
        if (best.size >= 16) return best
        val seen = best.map { it.key }.toHashSet()
        return best + commonsIn(query, "Quality_images").filter { seen.add(it.key) }
    }

    private fun commonsIn(query: String, category: String): List<Item> {
        val q = URLEncoder.encode("$query incategory:$category filew:>2400", "UTF-8")
        val txt = Wallpaper.get(
            "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6" +
                "&gsrlimit=60&gsrsearch=$q&prop=imageinfo&iiprop=url|size&iiurlwidth=500"
        ) ?: return emptyList()
        return try {
            val pages = JSONObject(txt).getJSONObject("query").getJSONObject("pages")
            val out = ArrayList<Pair<Int, Item>>()
            for (k in pages.keys()) {
                val pg = pages.getJSONObject(k)
                val ii = pg.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val w = ii.optInt("width"); val h = ii.optInt("height")
                if (w < h * 1.3) continue // أفقية فقط
                val title = pg.optString("title")
                val name = title.removePrefix("File:").substringBeforeLast('.').replace('_', ' ')
                out += pg.optInt("index", 999) to Item(Wallpaper.COMMONS + title, ii.optString("thumburl"), name)
            }
            out.sortedBy { it.first }.map { it.second }
        } catch (_: Exception) { emptyList() }
    }

    /** صور اليوم من Bing (عدة دول للحصول على صور أكثر). */
    private fun bing(): List<Item> {
        val found = LinkedHashMap<String, Item>()
        for (m in listOf("en-US", "fr-FR", "en-GB", "de-DE", "ja-JP", "en-AU", "en-CA", "it-IT")) for (idx in listOf(0, 7)) {
            try {
                val txt = Wallpaper.get("https://www.bing.com/HPImageArchive.aspx?format=js&idx=$idx&n=8&mkt=$m") ?: continue
                val arr = JSONObject(txt).getJSONArray("images")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val base = o.optString("urlbase")
                    val key = base.substringAfter("OHR.").substringBefore("_")
                    if (base.isNotEmpty() && !found.containsKey(key))
                        found[key] = Item(base, "https://www.bing.com${base}_640x360.jpg",
                            o.optString("title").ifBlank { o.optString("copyright").substringBefore("(").trim() })
                }
            } catch (_: Exception) { }
            if (found.size >= 48) break
        }
        return found.values.toList()
    }

    private fun chooseAuto() {
        prefs.wallpaperOn = true
        prefs.wallpaperFixed = ""
        prefs.wallpaperTime = 0L
        Toast.makeText(this, L.t("تم: صورة جديدة كل يوم", "OK : nouvelle image chaque jour", "Done: new picture every day"), Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun choose(it: Item) {
        if (it.key == DEFAULT) {
            prefs.wallpaperOn = false
            Toast.makeText(this, L.t("تم: الخلفية الافتراضية", "OK : fond par défaut", "Done: default background"), Toast.LENGTH_SHORT).show()
            finish(); return
        }
        prefs.wallpaperOn = true
        prefs.wallpaperFixed = it.key
        prefs.wallpaperTime = 0L
        val msg = if (it.key == Wallpaper.BUILTIN_AUTO)
            L.t("تم: خلفية مدمجة جديدة كل يوم، بدون إنترنت", "OK : un fond intégré différent chaque jour, sans Internet", "Done: a different built-in wallpaper every day, offline")
        else L.t("تم اختيار الخلفية، ستظهر بعد ثوانٍ", "Fond choisi, il apparaîtra dans quelques secondes", "Wallpaper chosen, it will appear in a few seconds")
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun loadThumb(url: String, into: ImageView) {
        into.tag = url
        cache.get(url)?.let { into.setImageBitmap(it); return }
        into.setImageDrawable(null)
        pool.execute {
            val bmp = if (url.startsWith(ASSET)) { try {
                // صورة مصغّرة من الخلفيات المدمجة (1920 ← 480 بكسل)
                val name = url.removePrefix(ASSET)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                assets.open(name).use { BitmapFactory.decodeStream(it, null, o) }
                var s = 1
                while (o.outWidth / (s * 2) >= 480) s *= 2
                assets.open(name).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.RGB_565 })
                }
            } catch (_: Exception) { null } } else try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 15000
                c.setRequestProperty("User-Agent", Wallpaper.UA)
                val b = c.inputStream.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }) }
                c.disconnect(); b
            } catch (_: Exception) { null }
            if (bmp != null) {
                cache.put(url, bmp)
                main.post { if (into.tag == url) into.setImageBitmap(bmp) }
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
            loadThumb(it.thumb, h.img)
            h.mark.visibility = if (prefs.wallpaperFixed == it.key) View.VISIBLE else View.GONE
            h.box.setOnClickListener { _ -> choose(it) }
        }
    }
}
