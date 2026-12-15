package ma.noor.launcher

import android.app.Activity
import android.graphics.Outline
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.quran.Quran
import ma.noor.launcher.radio.RadioState
import kotlin.concurrent.thread

/** القرآن الكريم: القرّاء ← لائحة السور مع بطاقة القارئ والتحكم. */
class QuranActivity : Activity() {
    private val dark by lazy { Prefs(this).themeDark }
    private val cText by lazy { androidx.core.content.ContextCompat.getColor(this, R.color.text) }
    private val cText2 by lazy { androidx.core.content.ContextCompat.getColor(this, R.color.text2) }
    private val cAccent by lazy { androidx.core.content.ContextCompat.getColor(this, R.color.accent2) }
    private val cGold by lazy { if (dark) 0xFFEBC77A.toInt() else 0xFFA8761F.toInt() }
    private val cBox by lazy { if (dark) 0x66000000 else 0xE6FFFFFF.toInt() }
    private val main = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private var reciter: Quran.Reciter? = null
    private var surahAdapter: SurahAdapter? = null
    private var reciterAdapter: ReciterAdapter? = null

    // بطاقة القارئ الجانبية
    private var sideArt: ImageView? = null
    private var sideNow: TextView? = null
    private var sidePlay: ImageView? = null

    private val listener: () -> Unit = { refresh() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        root = FrameLayout(this).apply { setBackgroundResource(R.drawable.bg_quran); layoutDirection = L.dir() }
        setContentView(root)
        val playingId = Quran.parse(RadioState.station?.url)?.first
        val start = intent.getStringExtra("reciter") ?: if (RadioState.isActive) playingId else null
        if (start != null) showSurahs(Quran.reciter(start)) else showReciters()
    }

    override fun onResume() {
        super.onResume()
        RadioState.addListener(listener)
        refresh()
    }

    override fun onPause() {
        RadioState.removeListener(listener)
        super.onPause()
    }

    @Deprecated("back")
    override fun onBackPressed() {
        if (reciter != null) showReciters() else super.onBackPressed()
    }

    private fun rounded(v: View, r: Int) {
        v.clipToOutline = true
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, o: Outline) { o.setRoundRect(0, 0, view.width, view.height, dp(r).toFloat()) }
        }
    }

    private fun header(title: String, sub: String, back: String?): LinearLayout {
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(34), dp(18), dp(34), dp(6))
        }
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        t.addView(TextView(this).apply {
            text = title; textSize = 26f; setTextColor(cText)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        t.addView(TextView(this).apply { text = sub; textSize = 13f; setTextColor(cAccent) })
        h.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        if (back != null) h.addView(TextView(this).apply {
            text = "‹ $back"; textSize = 13f; setTextColor(cText2)
            setBackgroundResource(R.drawable.dock_bg); setPadding(dp(14), dp(6), dp(14), dp(6))
            isFocusable = true; isClickable = true
            setOnClickListener { onBackPressed() }
        })
        return h
    }

    // ---------------- القرّاء ----------------
    private fun showReciters() {
        reciter = null; surahAdapter = null; sideArt = null; sideNow = null; sidePlay = null
        root.removeAllViews()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(header(L.t("القرآن الكريم", "Saint Coran", "Holy Quran"), L.t("اختر القارئ", "Choisissez le récitateur", "Choose a reciter"), null))
        val rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@QuranActivity, 3)
            setPadding(dp(26), dp(8), dp(26), dp(20)); clipToPadding = false; clipChildren = false
            itemAnimator = null
        }
        reciterAdapter = ReciterAdapter()
        rv.adapter = reciterAdapter
        col.addView(rv, LinearLayout.LayoutParams(-1, -1))
        root.addView(col)
        rv.post { rv.getChildAt(0)?.requestFocus() }
    }

    inner class ReciterAdapter : RecyclerView.Adapter<ReciterAdapter.VH>() {
        inner class VH(v: View, val art: ImageView, val name: TextView, val sub: TextView, val now: TextView) : RecyclerView.ViewHolder(v)

        override fun getItemCount() = Quran.RECITERS.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val card = LinearLayout(this@QuranActivity).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.card_reciter)
                isFocusable = true; isClickable = true
            }
            rounded(card, 18)
            val art = ImageView(this@QuranActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            card.addView(art, LinearLayout.LayoutParams(-1, dp(132)))
            val box = LinearLayout(this@QuranActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(10)); setBackgroundColor(cBox)
            }
            val name = TextView(this@QuranActivity).apply {
                textSize = 17f; setTextColor(cText); maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            val sub = TextView(this@QuranActivity).apply { textSize = 12f; setTextColor(cAccent) }
            val now = TextView(this@QuranActivity).apply { textSize = 11f; setTextColor(cGold); visibility = View.GONE }
            box.addView(name); box.addView(sub); box.addView(now)
            card.addView(box)
            Ui.zoom(card, 1.05f)
            card.layoutParams = RecyclerView.LayoutParams(-1, -2).apply { setMargins(dp(9), dp(9), dp(9), dp(9)) }
            return VH(card, art, name, sub, now)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val r = Quran.RECITERS[position]
            h.art.setImageBitmap(Quran.art(this@QuranActivity, r))
            h.name.text = r.name
            h.sub.text = L.t("رواية ", "Riwaya ", "Riwaya ") + r.riwaya + L.t(" • 114 سورة", " • 114 sourates", " • 114 surahs")
            val playing = RadioState.isActive && Quran.parse(RadioState.station?.url)?.first == r.id
            h.now.visibility = if (playing) View.VISIBLE else View.GONE
            h.now.text = "● " + RadioState.detail
            h.itemView.setOnClickListener { showSurahs(r) }
            h.itemView.setOnLongClickListener { photoMenu(r); true }
            h.itemView.setOnKeyListener { _, k, e ->
                if (k == KeyEvent.KEYCODE_MENU && e.action == KeyEvent.ACTION_UP) { photoMenu(r); true } else false
            }
        }
    }

    /** صورة القارئ: يضيفها المستخدم برابط */
    private fun photoMenu(r: Quran.Reciter) {
        val items = mutableListOf(L.t("إضافة صورة من رابط", "Ajouter une photo (lien)", "Add photo from link"))
        if (Quran.hasPhoto(this, r)) items += L.t("حذف الصورة", "Supprimer la photo", "Remove photo")
        Ui.dialog(this).setTitle(r.name).setItems(items.toTypedArray()) { _, i ->
            if (i == 0) askLink(r) else { Quran.removePhoto(this, r); redraw() }
        }.show()
    }

    private fun askLink(r: Quran.Reciter) {
        val e = EditText(this).apply {
            hint = "https://…/photo.jpg"; setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val box = FrameLayout(this).apply { setPadding(dp(24), dp(8), dp(24), 0); addView(e) }
        Ui.dialog(this).setTitle(L.t("رابط صورة ", "Lien de la photo : ", "Photo link: ") + r.name).setView(box)
            .setPositiveButton(L.t("حفظ", "Enregistrer", "Save")) { _, _ ->
                val link = e.text.toString().trim()
                if (!link.startsWith("http")) return@setPositiveButton
                Toast.makeText(this, L.t("جارٍ تحميل الصورة…", "Téléchargement…", "Downloading…"), Toast.LENGTH_SHORT).show()
                thread {
                    val ok = Quran.downloadPhoto(this, r, link)
                    main.post {
                        Toast.makeText(this, if (ok) L.t("تمت إضافة الصورة", "Photo ajoutée", "Photo added") else L.t("تعذّر تحميل الصورة", "Échec du téléchargement", "Download failed"), Toast.LENGTH_SHORT).show()
                        redraw()
                    }
                }
            }
            .setNegativeButton(L.t("إلغاء", "Annuler", "Cancel"), null).show()
    }

    private fun redraw() {
        reciterAdapter?.notifyDataSetChanged()
        reciter?.let { sideArt?.setImageBitmap(Quran.art(this, it)) }
    }

    // ---------------- السور ----------------
    private fun showSurahs(r: Quran.Reciter) {
        reciter = r
        reciterAdapter = null
        root.removeAllViews()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(header(L.t("القرآن الكريم", "Saint Coran", "Holy Quran"), L.t("اختر السورة", "Choisissez la sourate", "Choose a surah"), L.t("القرّاء", "Récitateurs", "Reciters")))
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(34), dp(6), dp(34), dp(18))
        }
        // اللائحة
        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@QuranActivity)
            itemAnimator = null; clipToPadding = false
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val ad = SurahAdapter(r)
        surahAdapter = ad
        rv.adapter = ad
        body.addView(rv, LinearLayout.LayoutParams(0, -1, 1f))

        // بطاقة القارئ
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.card_reciter)
        }
        rounded(side, 18)
        val art = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(Quran.art(this@QuranActivity, r)) }
        side.addView(art, LinearLayout.LayoutParams(-1, 0, 1f))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(14)); setBackgroundColor(cBox) }
        info.addView(TextView(this).apply {
            text = r.name; textSize = 21f; setTextColor(cText)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        info.addView(TextView(this).apply {
            text = L.t("رواية ", "Riwaya ", "Riwaya ") + r.riwaya + L.t(" • 114 سورة", " • 114 sourates", " • 114 surahs")
            textSize = 13f; setTextColor(cAccent)
        })
        val now = TextView(this).apply { textSize = 14f; setTextColor(cText); setPadding(0, dp(10), 0, 0) }
        info.addView(now)
        val ctl = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(0, dp(10), 0, 0)
        }
        fun btn(icon: Int, size: Int, act: () -> Unit) = ImageView(this).apply {
            setImageResource(icon); setBackgroundResource(R.drawable.dock_bg)
            isFocusable = true; isClickable = true
            val p = size / 4; setPadding(dp(p), dp(p), dp(p), dp(p))
            setOnClickListener { act() }
            Ui.zoom(this, 1.12f)
            ctl.addView(this, LinearLayout.LayoutParams(dp(size), dp(size)).apply { marginEnd = dp(10) })
        }
        btn(R.drawable.ic_prev, 38) { RadioState.skip(this, -1) }
        val play = btn(R.drawable.ic_pause, 46) {
            if (RadioState.isActive && isThisReciter()) RadioState.togglePause(this) else playSurah(1)
        }
        btn(R.drawable.ic_next, 38) { RadioState.skip(this, 1) }
        btn(R.drawable.ic_stop, 38) { RadioState.stop(this) }
        info.addView(ctl)
        side.addView(info)
        body.addView(side, LinearLayout.LayoutParams(dp(290), -1).apply { marginStart = dp(20) })

        col.addView(body, LinearLayout.LayoutParams(-1, -1))
        root.addView(col)
        sideArt = art; sideNow = now; sidePlay = play
        refresh()
        val cur = currentSurah()
        rv.scrollToPosition(((cur ?: 1) - 1).coerceAtLeast(0))
        rv.post { (rv.findViewHolderForAdapterPosition(((cur ?: 1) - 1))?.itemView ?: rv.getChildAt(0))?.requestFocus() }
    }

    private fun isThisReciter() = Quran.parse(RadioState.station?.url)?.first == reciter?.id

    private fun currentSurah(): Int? = if (RadioState.isActive && isThisReciter()) Quran.parse(RadioState.station?.url)?.second else null

    private fun playSurah(n: Int) {
        val r = reciter ?: return
        RadioState.play(this, Quran.station(r.id, n))
    }

    private fun refresh() {
        reciterAdapter?.notifyDataSetChanged()
        surahAdapter?.let { it.playing = currentSurah(); it.notifyItemRangeChanged(0, 114, "p") }
        val now = sideNow ?: return
        val cur = currentSurah()
        if (cur != null) {
            now.text = (if (RadioState.status == RadioState.Status.PAUSED) L.t("متوقف مؤقتاً", "En pause", "Paused") else L.t("يُشغَّل الآن", "En lecture", "Now playing")) +
                "\n" + Quran.surahName(cur)
            sidePlay?.setImageResource(if (RadioState.status == RadioState.Status.PAUSED) R.drawable.ic_play else R.drawable.ic_pause)
        } else {
            now.text = L.t("اختر سورة للاستماع", "Choisissez une sourate", "Choose a surah")
            sidePlay?.setImageResource(R.drawable.ic_play)
        }
    }

    inner class SurahAdapter(val r: Quran.Reciter) : RecyclerView.Adapter<SurahAdapter.VH>() {
        var playing: Int? = null
        inner class VH(v: View, val num: TextView, val name: TextView, val meta: TextView, val state: TextView) : RecyclerView.ViewHolder(v)

        override fun getItemCount() = 114

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val row = LinearLayout(this@QuranActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.row_surah)
                isFocusable = true; isClickable = true
                setPadding(dp(14), 0, dp(16), 0)
                layoutParams = RecyclerView.LayoutParams(-1, dp(56)).apply { setMargins(0, dp(4), 0, dp(4)) }
            }
            val num = TextView(this@QuranActivity).apply {
                setBackgroundResource(R.drawable.star_badge); gravity = Gravity.CENTER
                textSize = 12f; setTextColor(cGold)
            }
            row.addView(num, LinearLayout.LayoutParams(dp(40), dp(40)))
            val texts = LinearLayout(this@QuranActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
            val name = TextView(this@QuranActivity).apply {
                textSize = 19f; setTextColor(cText)
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val meta = TextView(this@QuranActivity).apply { textSize = 11f; setTextColor(cText2) }
            texts.addView(name); texts.addView(meta)
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            val state = TextView(this@QuranActivity).apply { textSize = 12f }
            row.addView(state)
            Ui.zoom(row, 1.02f)
            return VH(row, num, name, meta, state)
        }

        override fun onBindViewHolder(h: VH, position: Int, payloads: MutableList<Any>) {
            if (payloads.isNotEmpty()) bindState(h, position + 1) else onBindViewHolder(h, position)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val n = position + 1
            h.num.text = n.toString()
            h.name.text = Quran.surahName(n)
            h.meta.text = Quran.meta(n)
            h.itemView.setOnClickListener {
                if (playing == n) RadioState.togglePause(this@QuranActivity) else playSurah(n)
            }
            bindState(h, n)
        }

        private fun bindState(h: VH, n: Int) {
            val on = playing == n
            h.itemView.isSelected = on
            if (on) {
                val paused = RadioState.status == RadioState.Status.PAUSED
                h.state.text = if (paused) "▶ " + L.t("متوقف", "Pause", "Paused") else "❚❚ " + L.t("يُشغَّل الآن", "En lecture", "Now playing")
                h.state.setTextColor(cAccent)
            } else {
                h.state.text = "▶"
                h.state.setTextColor(cText2)
            }
        }
    }
}
