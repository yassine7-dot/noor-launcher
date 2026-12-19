package ma.noor.launcher.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.L

/** شريط التطبيقات بمربعات صغيرة متلاصقة (بأسلوب سامسونج). */
class DockAdapter(
    private val onClick: (AppEntry) -> Unit,
    private val onMenu: (AppEntry) -> Unit,
    private val onAdd: () -> Unit,
) : RecyclerView.Adapter<DockAdapter.VH>() {
    var items: List<AppEntry> = emptyList()
        set(v) { field = v; notifyDataSetChanged() }
    var onKey: ((AppEntry, Int, KeyEvent) -> Boolean)? = null
    var moving: String? = null
    var dark = true
    /** إظهار زر الإضافة في آخر الشريط */
    var showAdd = true
    /** مسافة عمودية بين المربعات (في شبكة التطبيقات) */
    var vGap = 0
    /** وضع البطاقات العريضة (بأسلوب Google TV) */
    var wide = false
    /** مقاس البطاقة العريضة بالـ dp (يُحسب حسب الشاشة) */
    var cardW = 124
    var cardH = 70

    private val colors = HashMap<String, Int>()

    init { setHasStableIds(true) }

    override fun getItemCount() = items.size + if (showAdd) 1 else 0
    override fun getItemId(position: Int) = if (position < items.size) items[position].pkg.hashCode().toLong() else -7L

    class VH(v: View, val banner: ImageView, val box: LinearLayout, val icon: ImageView, val label: TextView, val cap: TextView) : RecyclerView.ViewHolder(v)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val c = parent.context
        val d = c.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val root = FrameLayout(c).apply {
            isFocusable = true; isClickable = true
            layoutParams = if (wide) RecyclerView.LayoutParams(dp(cardW), dp(cardH)).apply { setMargins(dp(6), dp(5), dp(6), dp(5)) }
                else RecyclerView.LayoutParams(dp(68), dp(68)).apply { setMargins(dp(1), dp(vGap), dp(1), dp(vGap)) }
            if (wide) clipToOutline = true
        }
        val banner = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(banner, FrameLayout.LayoutParams(-1, -1))
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val icon = ImageView(c)
        box.addView(icon, LinearLayout.LayoutParams(dp(if (wide) 28 else 34), dp(if (wide) 28 else 34)))
        val label = TextView(c).apply {
            textSize = if (wide) 10.5f else 8.5f; maxLines = 1; gravity = Gravity.CENTER
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(3), dp(3), dp(3), 0)
        }
        box.addView(label, LinearLayout.LayoutParams(-1, -2))
        root.addView(box, FrameLayout.LayoutParams(-1, -1))
        // اسم صغير أسفل البانر (للقرآن والإذاعات)
        val cap = TextView(c).apply {
            textSize = 8.5f; maxLines = 1; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        root.addView(cap, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = dp(4) })
        return VH(root, banner, box, icon, label, cap)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val v = h.itemView
        val ctx = v.context
        if (position >= items.size) {
            // زر الإضافة
            h.banner.visibility = View.GONE; h.cap.visibility = View.GONE; h.box.visibility = View.VISIBLE
            h.icon.setImageResource(ma.noor.launcher.R.drawable.ic_add)
            h.icon.imageTintList = android.content.res.ColorStateList.valueOf(if (dark) Color.WHITE else 0xFF1B2330.toInt())
            h.label.text = L.t("إضافة", "Ajouter", "Add")
            setBase(h, if (dark) 0x1FFFFFFF else 0x14000000, if (dark) Color.WHITE else 0xFF1B2330.toInt())
            v.setOnClickListener { onAdd() }
            v.setOnLongClickListener(null)
            v.setOnKeyListener(null)
            focusAnim(h, if (dark) 0x1FFFFFFF else 0x14000000, if (dark) Color.WHITE else 0xFF1B2330.toInt())
            return
        }
        val e = items[position]
        h.icon.imageTintList = null
        val special = e.pkg.startsWith("noor.")
        val bg: Int
        val fg: Int
        if (wide && special) {
            // القرآن والإذاعات في البطاقة العريضة: لون خاص + أيقونة + اسم
            h.banner.visibility = View.GONE; h.cap.visibility = View.GONE; h.box.visibility = View.VISIBLE
            h.icon.setImageDrawable(e.icon)
            val quran = e.pkg == AppsRepo.QURAN
            h.icon.imageTintList = android.content.res.ColorStateList.valueOf(if (quran) 0xFFF3D38B.toInt() else Color.WHITE)
            h.label.text = e.label
            bg = if (quran) 0xFF0F5B45.toInt() else 0xFF8E2038.toInt(); fg = Color.WHITE
        } else if (wide && e.banner != null) {
            // بانر التلفاز الرسمي للتطبيق (16:9) يملأ البطاقة
            h.banner.setImageDrawable(e.banner); h.banner.visibility = View.VISIBLE
            h.box.visibility = View.GONE; h.cap.visibility = View.GONE
            bg = Color.BLACK; fg = Color.WHITE
        } else if (special && e.banner != null) {
            // القرآن والإذاعات: رسم خاص كامل
            h.banner.setImageDrawable(e.banner); h.banner.visibility = View.VISIBLE
            h.box.visibility = View.GONE
            h.cap.visibility = View.VISIBLE
            h.cap.text = e.label
            bg = Color.BLACK; fg = Color.WHITE
        } else {
            // باقي التطبيقات: الشعار في الوسط والاسم صغير تحته، والخلفية بلون التطبيق
            h.banner.visibility = View.GONE; h.cap.visibility = View.GONE; h.box.visibility = View.VISIBLE
            h.icon.setImageDrawable(e.icon ?: e.banner)
            h.label.text = e.label
            bg = colors.getOrPut(e.pkg) { avg(e.banner ?: e.icon) }
            fg = if (lum(bg) > 0.6f) 0xFF1B2330.toInt() else Color.WHITE
        }
        setBase(h, bg, fg)
        (v as FrameLayout).foreground = if (moving == e.pkg) GradientDrawable().apply { setColor(0); setStroke((3 * ctx.resources.displayMetrics.density).toInt(), 0xFF5FE3A6.toInt()) } else null
        v.setOnClickListener { onClick(e) }
        v.setOnLongClickListener { onMenu(e); true }
        v.setOnKeyListener { _, k, ev ->
            val cb = onKey
            if (cb != null && cb(e, k, ev)) return@setOnKeyListener true
            if (k == KeyEvent.KEYCODE_MENU && ev.action == KeyEvent.ACTION_UP) { onMenu(e); true } else false
        }
        focusAnim(h, bg, fg)
    }

    private fun setBase(h: VH, bg: Int, fg: Int) {
        h.itemView.background = if (wide) GradientDrawable().apply {
            cornerRadius = 11 * h.itemView.resources.displayMetrics.density; setColor(bg)
        } else ColorDrawable(bg)
        h.label.setTextColor(fg)
    }

    /** عند التركيز: يكبر المربع ويصير أسود مثل سامسونج */
    private fun focusAnim(h: VH, bg: Int, fg: Int) {
        if (wide) {
            h.itemView.setOnFocusChangeListener { v, f ->
                val d = v.resources.displayMetrics.density
                if (moving == null) (v as FrameLayout).foreground = if (f) GradientDrawable().apply {
                    cornerRadius = 11 * d; setColor(0); setStroke((3 * d).toInt(), Color.WHITE)
                } else null
                val an = v.animate().scaleX(if (f) 1.12f else 1f).scaleY(if (f) 1.12f else 1f).setDuration(140).withLayer()
                if (!ma.noor.launcher.BuildConfig.LITE) an.translationZ(if (f) 24f else 0f)
                an.start()
            }
            return
        }
        h.itemView.setOnFocusChangeListener { v, f ->
            if (h.banner.visibility != View.VISIBLE) {
                v.background = ColorDrawable(if (f) Color.BLACK else bg)
                h.label.setTextColor(if (f) Color.WHITE else fg)
            }
            v.animate().scaleX(if (f) 1.32f else 1f).scaleY(if (f) 1.32f else 1f)
                .translationY(if (f) -8f * v.resources.displayMetrics.density else 0f)
                .translationZ(if (f) 24f else 0f).setDuration(170).start()
        }
    }

    private fun avg(d: Drawable?): Int {
        if (d == null) return 0xFF2A2F3A.toInt()
        return try {
            val b = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, 12, 12); d.draw(c)
            var r = 0L; var g = 0L; var bl = 0L; var n = 0
            for (x in 0 until 12) for (y in 0 until 12) {
                val p = b.getPixel(x, y)
                if (Color.alpha(p) < 180) continue
                r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++
            }
            if (n == 0) 0xFF2A2F3A.toInt()
            else Color.rgb((r / n).toInt(), (g / n).toInt(), (bl / n).toInt())
        } catch (_: Throwable) { 0xFF2A2F3A.toInt() }
    }

    private fun lum(c: Int) = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
}
