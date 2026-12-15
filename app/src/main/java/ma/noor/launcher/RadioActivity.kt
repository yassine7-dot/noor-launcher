package ma.noor.launcher

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.radio.Kind
import ma.noor.launcher.radio.RadioBrowser
import ma.noor.launcher.radio.RadioState
import ma.noor.launcher.radio.Station
import ma.noor.launcher.radio.StationAdapter
import ma.noor.launcher.radio.StationRepo
import java.util.concurrent.Executors

class RadioActivity : Activity() {
    private val reciters = ma.noor.launcher.quran.Quran.RECITERS
    private val tabNames = listOf(L.t("القرآن الكريم", "Saint Coran", "Holy Quran")) +
        reciters.map { it.name + L.t(" • 60 حزباً", " • 60 hizb", " • 60 hizb") } + listOf(L.t("الإذاعات المغربية", "Radios marocaines", "Moroccan radios"), L.t("كل إذاعات المغرب", "Toutes les radios du Maroc", "All Moroccan radios"), L.t("قرآن من العالم", "Coran du monde", "Quran worldwide"), L.t("إذاعاتي", "Mes radios", "My radios"))
    private val tabViews = ArrayList<TextView>()
    private var currentTab = -1
    private var loadToken = 0

    private lateinit var prefs: Prefs
    private lateinit var adapter: StationAdapter
    private lateinit var status: TextView
    private lateinit var npText: TextView
    private lateinit var liveBadge: TextView
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val radioListener: () -> Unit = { updateNowPlaying(); adapter.refreshPlaying() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_radio)
        prefs = Prefs(this)
        status = findViewById(R.id.status)
        npText = findViewById(R.id.npText)
        liveBadge = findViewById(R.id.liveBadge)

        val tabs = findViewById<LinearLayout>(R.id.tabs)
        val dp = resources.displayMetrics.density
        tabNames.forEachIndexed { i, name ->
            val t = TextView(this).apply {
                text = name
                textSize = 16f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding((20 * dp).toInt(), 0, (20 * dp).toInt(), 0)
                setBackgroundResource(R.drawable.tab_bg)
                setTextColor(ContextCompat.getColorStateList(this@RadioActivity, R.color.tab_text))
                isFocusable = true
                isClickable = true
                setOnFocusChangeListener { _, has -> if (has) selectTab(i) }
                setOnClickListener { selectTab(i) }
            }
            tabs.addView(t, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
                .apply { marginEnd = (8 * dp).toInt() })
            tabViews += t
        }

        val rv = findViewById<RecyclerView>(R.id.grid)
        rv.layoutManager = GridLayoutManager(this, 3)
        rv.itemAnimator = null
        adapter = StationAdapter(::onStation, ::onStationMenu)
        rv.adapter = adapter

        val btnStop = findViewById<View>(R.id.btnStop)
        Ui.zoom(btnStop)
        btnStop.setOnClickListener { RadioState.stop(this) }

        val start = intent.getIntExtra("tab", 0).let { if (it == 1) reciters.size + 1 else it }.coerceIn(0, tabViews.size - 1)
        selectTab(start)
        tabViews[start].requestFocus()
    }

    override fun onResume() {
        super.onResume()
        RadioState.addListener(radioListener)
        updateNowPlaying()
        adapter.refreshPlaying()
    }

    override fun onPause() {
        RadioState.removeListener(radioListener)
        super.onPause()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    private fun selectTab(i: Int) {
        if (i == currentTab) return
        currentTab = i
        tabViews.forEachIndexed { j, t -> t.isSelected = j == i }
        loadToken++
        when (i) {
            0 -> show(StationRepo.QURAN)
            in 1..reciters.size -> show((1..60).map { ma.noor.launcher.quran.Quran.listItem(reciters[i - 1].id, it) })
            reciters.size + 1 -> show(StationRepo.MOROCCO)
            reciters.size + 2 -> loadOnline({ StationRepo.onlineMorocco }, { RadioBrowser.morocco().also { l -> StationRepo.onlineMorocco = l.ifEmpty { null } } })
            reciters.size + 3 -> loadOnline({ StationRepo.onlineQuran }, { RadioBrowser.quran().also { l -> StationRepo.onlineQuran = l.ifEmpty { null } } })
            reciters.size + 4 -> show(listOf(StationRepo.ADD_ITEM) + StationRepo.custom(prefs))
        }
    }

    private fun show(list: List<Station>, emptyMsg: String? = null) {
        adapter.items = list
        if (list.isEmpty() && emptyMsg != null) { status.text = emptyMsg; status.visibility = View.VISIBLE }
        else status.visibility = View.GONE
    }

    private fun loadOnline(cached: () -> List<Station>?, fetch: () -> List<Station>) {
        cached()?.let { show(it); return }
        adapter.items = emptyList()
        status.text = L.t("جارٍ جلب قائمة الإذاعات من الإنترنت…", "Chargement de la liste des radios…", "Loading the radio list…")
        status.visibility = View.VISIBLE
        val tk = loadToken
        io.execute {
            val l = fetch()
            main.post { if (tk == loadToken) show(l, L.t("تعذر جلب القائمة. تحقق من اتصال الإنترنت.", "Impossible de charger la liste. Vérifiez Internet.", "Couldn't load the list. Check your Internet connection.")) }
        }
    }

    private fun onStation(s: Station) {
        if (s.kind == Kind.ADD) { addDialog(); return }
        RadioState.play(this, s)
    }

    private fun onStationMenu(s: Station) {
        if (s.kind != Kind.CUSTOM) return
        Ui.dialog(this).setTitle(s.name).setItems(arrayOf(L.t("حذف الإذاعة", "Supprimer la radio", "Delete radio"))) { _, _ ->
            StationRepo.removeCustom(prefs, s.id)
            show(listOf(StationRepo.ADD_ITEM) + StationRepo.custom(prefs))
        }.show()
    }

    private fun addDialog() {
        val dp = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
        }
        val name = EditText(this).apply { hint = L.t("اسم الإذاعة", "Nom de la radio", "Radio name"); setSingleLine() }
        val url = EditText(this).apply {
            hint = L.t("رابط البث (http://...)", "Lien du flux (http://...)", "Stream link (http://...)")
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        box.addView(name); box.addView(url)
        Ui.dialog(this).setTitle(L.t("إضافة إذاعة", "Ajouter une radio", "Add radio")).setView(box)
            .setPositiveButton(L.t("حفظ", "Enregistrer", "Save")) { _, _ ->
                val n = name.text.toString().trim()
                val u = url.text.toString().trim()
                if (n.isEmpty() || !(u.startsWith("http://") || u.startsWith("https://"))) {
                    Toast.makeText(this, L.t("أدخل اسماً ورابطاً صحيحاً", "Saisissez un nom et un lien valides", "Enter a valid name and link"), Toast.LENGTH_SHORT).show()
                } else {
                    StationRepo.addCustom(prefs, n, u)
                    show(listOf(StationRepo.ADD_ITEM) + StationRepo.custom(prefs))
                }
            }
            .setNegativeButton(L.t("إلغاء", "Annuler", "Cancel"), null)
            .show()
    }

    private fun updateNowPlaying() {
        val st = RadioState.station
        npText.text = when (RadioState.status) {
            RadioState.Status.IDLE -> L.t("لا يوجد تشغيل حالياً — اختر إذاعة", "Rien en lecture — choisissez une radio", "Nothing playing — choose a radio")
            RadioState.Status.LOADING -> L.t("جارٍ التحميل: ", "Chargement : ", "Loading: ") + (st?.name ?: "") + "  " + RadioState.message
            RadioState.Status.PLAYING -> (st?.name ?: "") + RadioState.detail.let { if (it.isBlank()) "" else "  •  $it" }
            RadioState.Status.PAUSED -> L.t("متوقف مؤقتاً: ", "En pause : ", "Paused: ") + (st?.name ?: "")
            RadioState.Status.ERROR -> RadioState.message
        }
        liveBadge.visibility = if (RadioState.status == RadioState.Status.PLAYING) View.VISIBLE else View.GONE
    }
}
