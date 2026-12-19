package ma.noor.launcher

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.adhan.AdhanScheduler
import ma.noor.launcher.apps.DockAdapter
import ma.noor.launcher.apps.AppEntry
import ma.noor.launcher.apps.AppsRepo
import ma.noor.launcher.boot.AutoStart
import ma.noor.launcher.media.Posters
import ma.noor.launcher.prayer.Prayer
import ma.noor.launcher.prayer.PrayerRepo
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var clock: TextView
    private lateinit var ampm: TextView
    private lateinit var infoText: TextView
    private lateinit var weatherIcon: ImageView
    private lateinit var prayerPill: View
    private lateinit var prayerRing: RingView
    private lateinit var nextName: TextView
    private lateinit var nextTime: TextView
    private lateinit var nextCountdown: TextView
    private lateinit var watchBox: View
    private lateinit var watchRow: RecyclerView
    private lateinit var quickPanel: LinearLayout
    private lateinit var quickRow: LinearLayout
    private lateinit var appsRow: RecyclerView
    private lateinit var moveHint: TextView
    private lateinit var page: android.widget.ScrollView
    private lateinit var tabHome: TextView
    private lateinit var tabApps: TextView
    private lateinit var tabSettings: TextView
    private lateinit var hero: LinearLayout
    private lateinit var appsAdapter: DockAdapter
    private val watchAdapter = WatchAdapter()

    private var times = LongArray(6)
    private var tomorrowFajr = 0L
    private var yesterdayIsha = 0L
    private var timesKey = ""
    private var dateText = ""
    private var weather: Weather.Now? = null
    private var posters: List<Posters.Item> = emptyList()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000L - System.currentTimeMillis() % 1000L + 10)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        clock = findViewById(R.id.clock)
        ampm = findViewById(R.id.ampm)
        infoText = findViewById(R.id.infoText)
        weatherIcon = findViewById(R.id.weatherIcon)
        prayerPill = findViewById(R.id.prayerPill)
        prayerRing = findViewById(R.id.prayerRing)
        nextName = findViewById(R.id.nextName)
        nextTime = findViewById(R.id.nextTime)
        nextCountdown = findViewById(R.id.nextCountdown)
        watchBox = findViewById(R.id.watchBox)
        watchRow = findViewById(R.id.watchRow)
        quickPanel = findViewById(R.id.quickPanel)
        quickRow = findViewById(R.id.quickRow)
        appsRow = findViewById(R.id.appsRow)
        moveHint = findViewById(R.id.moveHint)

        page = findViewById(R.id.page)
        hero = findViewById(R.id.hero)
        tabHome = findViewById(R.id.tabHome)
        tabApps = findViewById(R.id.tabApps)
        tabSettings = findViewById(R.id.tabSettings)
        listOf<View>(findViewById<View>(R.id.topBar), page, quickPanel).forEach { it.layoutDirection = L.dir() }

        findViewById<TextView>(R.id.watchTitle).text = L.t("شاهد الآن", "À regarder", "Watch now")
        findViewById<TextView>(R.id.quickTitle).text = L.t("الإعدادات السريعة", "Paramètres rapides", "Quick settings")

        // الألسنة: لك • التطبيقات • الإعدادات
        tabHome.text = L.t("لك", "Pour vous", "For you")
        tabApps.text = L.t("التطبيقات", "Applications", "Apps")
        tabSettings.text = L.t("الإعدادات", "Paramètres", "Settings")
        tabHome.isSelected = true
        tabHome.setOnClickListener { hideQuick(); page.smoothScrollTo(0, 0); findViewById<View>(R.id.heroPrimary).requestFocus() }
        tabApps.setOnClickListener { togglePanel(Panel.APPS) }
        tabSettings.setOnClickListener { togglePanel(Panel.QUICK) }

        // المحتوى البارز
        findViewById<View>(R.id.heroPrimary).setOnClickListener { feature?.onPrimary?.invoke() }
        findViewById<View>(R.id.heroSecondary).setOnClickListener { feature?.onSecondary?.invoke() }
        findViewById<ImageView>(R.id.heroAvatar).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF) }
            clipToOutline = true
        }
        val heroFocus = View.OnFocusChangeListener { v, f ->
            v.animate().scaleX(if (f) 1.06f else 1f).scaleY(if (f) 1.06f else 1f).setDuration(140).start()
            if (f) page.smoothScrollTo(0, 0)
        }
        findViewById<View>(R.id.heroPrimary).onFocusChangeListener = heroFocus
        findViewById<View>(R.id.heroSecondary).onFocusChangeListener = heroFocus

        // شريط التطبيقات
        appsRow.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        appsRow.itemAnimator = null
        appsAdapter = DockAdapter({ e ->
            if (appsAdapter.moving != null) endMove()
            else if (Extras.isPlaceholder(e)) Extras.install(this, e.pkg)
            else { hideQuick(); Ui.launch(this, e) }
        }, { if (Extras.isPlaceholder(it)) extraMenu(it) else appMenu(it) }, { AppsActivity.pick(this) })
        appsAdapter.onKey = { e, k, ev -> moveKey(e, k, ev) }
        appsAdapter.wide = true; appsAdapter.showAdd = true
        if (BuildConfig.LITE) {
            // صف واحد بستايل Google TV: بطاقات عريضة 16:9، 6 في العرض والسابعة تبان شوية
            val wDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
            val w = ((wDp - 76) / 6.25f - 12).toInt().coerceIn(120, 280)
            appsAdapter.cardW = w; appsAdapter.cardH = w * 9 / 16
            appsRow.layoutParams = appsRow.layoutParams.apply { height = dp(appsAdapter.cardH + 10 + 24) }
            findViewById<View>(R.id.liteSpacer).visibility = View.VISIBLE
        }
        appsRow.adapter = appsAdapter
        appsRow.setHasFixedSize(true)
        appsRow.setItemViewCacheSize(24)
        (findViewById<View>(R.id.root) as ViewGroup).clipChildren = false
        showApps(AppsRepo.cache)

        // شاهد الآن
        watchRow.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        watchRow.itemAnimator = null
        watchRow.adapter = watchAdapter

        appsRow.post { appsRow.getChildAt(0)?.requestFocus() }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        AutoStart.startWatcher(this)
        askDefaultHomeOnce()
    }

    /** في أول تشغيل: اقتراح جعل التطبيق الواجهة الرئيسية حتى يظهر مباشرة عند تشغيل التلفاز. */
    private fun askDefaultHomeOnce() {
        if (AutoStart.isDefaultHome(this) || ma.noor.launcher.boot.HomeRedirectService.isEnabled(this)) return
        if (prefs.askedDefaultHome) {
            // المحاولة الأولى لم تنجح (الجهاز لا يسمح بتغيير الواجهة): نقترح طريقة «إمكانية الوصول»
            if (prefs.askedAccessibility) return
            prefs.askedAccessibility = true
            handler.postDelayed({
                if (isFinishing) return@postDelayed
                Ui.dialog(this).setTitle(L.t("اجعل نور لانشر تظهر دائماً", "Afficher Noor Launcher en permanence", "Always show Noor Launcher"))
                    .setMessage(L.t("جهازك لا يسمح بتغيير الواجهة من الإعدادات.\n\nفي الصفحة التالية اختر «نور لانشر - الواجهة الرئيسية» ثم فعّلها (On)، وستظهر نور لانشر عند تشغيل التلفاز وعند الضغط على زر Home.", "Votre appareil ne permet pas de changer l'écran d'accueil dans les paramètres.\n\nSur la page suivante, choisissez « نور لانشر - الواجهة الرئيسية » puis activez-le (On). Noor Launcher s'affichera à l'allumage de la TV et avec la touche Home.", "Your device doesn't let you change the home screen in settings.\n\nOn the next page, choose \"نور لانشر - الواجهة الرئيسية\" and turn it On. Noor Launcher will then appear when the TV turns on and when you press Home."))
                    .setPositiveButton(L.t("متابعة", "Continuer", "Continue")) { _, _ -> AutoStart.openAccessibility(this) }
                    .setNegativeButton(L.t("لاحقاً", "Plus tard", "Later"), null)
                    .show()
            }, 1500)
            return
        }
        prefs.askedDefaultHome = true
        handler.postDelayed({
            if (isFinishing) return@postDelayed
            Ui.dialog(this).setTitle(L.t("اجعلها الواجهة الرئيسية", "Définir comme écran d'accueil", "Set as home screen"))
                .setMessage(L.t("حتى تظهر نور لانشر مباشرة عند تشغيل التلفاز، اختر «نور لانشر» ثم «دائماً» في النافذة التالية.", "Pour afficher Noor Launcher dès l'allumage de la TV, choisissez « نور لانشر » puis « Toujours » dans la fenêtre suivante.", "To show Noor Launcher as soon as the TV turns on, choose \"نور لانشر\" then \"Always\" in the next window."))
                .setPositiveButton(L.t("متابعة", "Continuer", "Continue")) { _, _ -> AutoStart.requestDefaultHome(this) }
                .setNegativeButton(L.t("لاحقاً", "Plus tard", "Later"), null)
                .show()
        }, 1500)
    }

    override fun onResume() {
        super.onResume()
        AppClock.apply(this)
        Wallpaper.show(this, findViewById(R.id.wallpaper), findViewById(R.id.wallScrim))
        resetIdle()
        handler.removeCallbacks(weatherTick)
        handler.post(weatherTick)
        timesKey = ""
        prayerPill.visibility = if (prefs.showPrayer) View.VISIBLE else View.GONE
        applyTheme()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        AppsRepo.loadAsync(this) { showApps(it); loadPosters() }
        loadPosters()
        if (quickPanel.visibility == View.VISIBLE) buildQuick()
        AdhanScheduler.schedule(this)
        ma.noor.launcher.update.Updater.autoCheck(this)
        ma.noor.launcher.radio.RadioState.addListener(radioListener)
        showFeature(featureIdx)
        handler.removeCallbacks(rotate); handler.postDelayed(rotate, ROTATE_MS)
    }

    private val idle = Runnable {
        if (!isFinishing && prefs.ambientMinutes > 0) startActivity(Intent(this, AmbientActivity::class.java))
    }

    private val weatherTick = object : Runnable {
        override fun run() {
            Weather.update(this@MainActivity, false) { w -> weather = w; bindInfo() }
            handler.postDelayed(this, 30 * 60 * 1000L)
        }
    }

    private fun bindInfo() {
        val w = weather
        val parts = ArrayList<String>()
        if (w != null) {
            weatherIcon.setImageResource(Weather.icon(w)); weatherIcon.visibility = View.VISIBLE
            parts += "${w.temp}°"
        } else weatherIcon.visibility = View.GONE
        parts += L.city(prefs.cityName)
        infoText.text = parts.joinToString(" ")
    }

    private fun resetIdle() {
        handler.removeCallbacks(idle)
        val m = prefs.ambientMinutes
        if (m > 0) handler.postDelayed(idle, m * 60_000L)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        resetIdle()
    }

    override fun onPause() {
        handler.removeCallbacks(idle)
        handler.removeCallbacks(weatherTick)
        handler.removeCallbacks(ticker)
        handler.removeCallbacks(rotate)
        ma.noor.launcher.radio.RadioState.removeListener(radioListener)
        if (appsAdapter.moving != null) endMove()
        super.onPause()
    }

    @Deprecated("Launcher: زر الرجوع لا يغلق الشاشة الرئيسية")
    override fun onBackPressed() {
        if (appsAdapter.moving != null) { endMove(); return }
        if (quickPanel.visibility == View.VISIBLE) {
            val t = if (panel == Panel.APPS) tabApps else tabSettings
            hideQuick(); t.requestFocus()
        }
    }

    /** الخلفية (نهار/ليل) والتظليل حسب لون الواجهة واتجاه اللغة */
    private fun applyTheme() {
        val dark = prefs.themeDark
        Scene.show(this, findViewById(R.id.scene), dark)
        val rtl = L.dir() == View.LAYOUT_DIRECTION_RTL
        findViewById<View>(R.id.scrimSide).background = GradientDrawable(
            if (rtl) GradientDrawable.Orientation.RIGHT_LEFT else GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(if (dark) 0x99080712.toInt() else 0x8C0B1A33.toInt(), if (dark) 0x40080712 else 0x330B1A33, 0x00000000, 0x00000000))
        findViewById<View>(R.id.scrimBottom).background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            if (dark) intArrayOf(0x80080712.toInt(), 0x00080712, 0x00080712, 0xE6080712.toInt(), 0xFF080712.toInt())
            else intArrayOf(0x660B1A33, 0x000B1A33, 0x000B1A33, 0xCC0B1A33.toInt(), 0xF20B1A33.toInt()))
        if (appsAdapter.dark != dark) { appsAdapter.dark = dark; appsAdapter.notifyDataSetChanged() }
    }

    // ---------------- التطبيقات ----------------
    private fun showApps(all: List<AppEntry>) {
        if (!prefs.dockV2 && all.isNotEmpty()) {
            // الترقية: القرآن والإذاعات كتطبيقات في الشريط
            val old = prefs.favorites.ifEmpty { all.filter { !it.pkg.startsWith("noor.") }.take(8).map { it.pkg } }
            prefs.favorites = listOf(AppsRepo.QURAN, AppsRepo.RADIO) + old.filter { it != AppsRepo.QURAN && it != AppsRepo.RADIO }
            prefs.dockV2 = true
        }
        // نور لايت: CloudStream وDownloader جزء من «تطبيقاتك»
        if (BuildConfig.LITE && all.isNotEmpty()) {
            val added = prefs.extrasAdded.toMutableSet()
            var favs = prefs.favorites
            for (x in Extras.ALL) {
                val real = all.firstOrNull { it.pkg in x.pkgs } ?: continue
                if (x.id !in added) {
                    if (favs.isNotEmpty() && real.pkg !in favs) favs = favs + real.pkg
                    added += x.id
                }
            }
            prefs.favorites = favs; prefs.extrasAdded = added
        }
        val favs = prefs.favorites
        val list = (if (favs.isEmpty()) all.take(10) else favs.mapNotNull { f -> all.firstOrNull { it.pkg == f } }).toMutableList()
        if (BuildConfig.LITE && all.isNotEmpty()) {
            // غير المثبّت يظهر كبطاقة «تثبيت»
            val hidden = prefs.extrasHidden
            for (x in Extras.ALL) if (x.id !in hidden && all.none { it.pkg in x.pkgs }) list += Extras.placeholder(this, x)
        }
        appsAdapter.items = list
        findViewById<TextView>(R.id.appsTitle).text = L.t("تطبيقاتك", "Vos applis", "Your apps") + "  ·  " + list.size
    }

    private fun extraMenu(e: AppEntry) {
        Ui.dialog(this).setTitle(e.label).setItems(arrayOf(
            L.t("تثبيت", "Installer", "Install"),
            L.t("إخفاء من الشاشة الرئيسية", "Masquer de l'accueil", "Hide from home"),
        )) { _, i ->
            if (i == 0) Extras.install(this, e.pkg)
            else { prefs.extrasHidden = prefs.extrasHidden + e.pkg; showApps(AppsRepo.cache) }
        }.show()
    }

    private fun appMenu(e: AppEntry) {
        val special = e.pkg.startsWith("noor.")
        val items = mutableListOf(
            L.t("تحريك", "Déplacer", "Move"),
            L.t("إزالة من الشاشة الرئيسية", "Retirer de l'accueil", "Remove from home"),
        )
        if (!special) {
            items += L.t("إلغاء التثبيت", "Désinstaller", "Uninstall")
            items += L.t("معلومات التطبيق", "Infos sur l'appli", "App info")
        }
        Ui.dialog(this).setTitle(e.label).setItems(items.toTypedArray()) { _, i ->
            when (i) {
                0 -> startMove(e)
                1 -> { prefs.favorites = prefs.favorites.filter { it != e.pkg }; showApps(AppsRepo.cache) }
                2 -> Ui.safeStart(this, Intent(Intent.ACTION_DELETE, Uri.parse("package:${e.pkg}")))
                3 -> Ui.safeStart(this, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.pkg}")))
            }
        }.show()
    }

    private fun startMove(e: AppEntry) {
        if (!prefs.favorites.contains(e.pkg)) prefs.favorites = appsAdapter.items.map { it.pkg }
        appsAdapter.moving = e.pkg
        appsAdapter.notifyDataSetChanged()
        moveHint.text = L.t("◀ ▶ حرّك التطبيق • OK للتأكيد", "◀ ▶ Déplacer l'appli • OK pour valider", "◀ ▶ Move the app • OK to confirm")
        moveHint.visibility = View.VISIBLE
        focusApp(e.pkg)
    }

    private fun endMove() {
        val p = appsAdapter.moving
        appsAdapter.moving = null
        appsAdapter.notifyDataSetChanged()
        moveHint.visibility = View.GONE
        if (p != null) focusApp(p)
    }

    private fun moveKey(e: AppEntry, k: Int, ev: KeyEvent): Boolean {
        if (appsAdapter.moving != e.pkg) return false
        val vertical = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
        if (vertical) return true
        if (!vertical && k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return false
        if (ev.action != KeyEvent.ACTION_DOWN) return true
        val favs = prefs.favorites.toMutableList()
        val i = favs.indexOf(e.pkg)
        val rtl = appsRow.layoutDirection == View.LAYOUT_DIRECTION_RTL
        // في صفّين: يمين/يسار = عمود (±2)، فوق/تحت = نفس العمود
        val step = when {
            vertical -> 0
            else -> if ((k == KeyEvent.KEYCODE_DPAD_RIGHT) != rtl) 1 else -1
        }
        if (step == 0) return true
        val j = i + step
        if (i < 0 || j !in favs.indices) return true
        favs[i] = favs[j]; favs[j] = e.pkg
        prefs.favorites = favs
        showApps(AppsRepo.cache)
        focusApp(e.pkg)
        return true
    }

    private fun focusApp(pkg: String) {
        val pos = appsAdapter.items.indexOfFirst { it.pkg == pkg }
        if (pos < 0) return
        appsRow.scrollToPosition(pos)
        appsRow.post { appsRow.findViewHolderForAdapterPosition(pos)?.itemView?.requestFocus() }
    }

    // ---------------- القائمة ----------------
    private fun openMenu() {
        val items = arrayOf(
            L.t("مؤقت النوم", "Minuterie de sommeil", "Sleep timer"),
            L.t("الشاشة الهادئة", "Écran ambiant", "Ambient screen"),
            L.t("اختيار الخلفية", "Choisir le fond d'écran", "Choose wallpaper"),
        )
        Ui.dialog(this).setItems(items) { _, i ->
            when (i) {
                0 -> pickSleep()
                1 -> startActivity(Intent(this, AmbientActivity::class.java))
                2 -> startActivity(Intent(this, WallpaperPickerActivity::class.java))
            }
        }.show()
    }

    private fun pickSleep() {
        val r = ma.noor.launcher.sleep.SleepTimer.remaining(this)
        val labels = ma.noor.launcher.sleep.SleepTimer.CHOICES.map { "$it " + L.t("دقيقة", "min", "min") } +
            L.t("إلغاء المؤقّت", "Annuler la minuterie", "Cancel timer")
        val title = L.t("مؤقّت النوم", "Minuterie de sommeil", "Sleep timer") +
            if (r > 0) " • " + L.t("باقي ", "reste ", "left ") + fmtLeft(r) else ""
        Ui.dialog(this).setTitle(title)
            .setItems(labels.toTypedArray()) { _, i ->
                val ch = ma.noor.launcher.sleep.SleepTimer.CHOICES
                if (i < ch.size) ma.noor.launcher.sleep.SleepTimer.start(this, ch[i])
                else ma.noor.launcher.sleep.SleepTimer.cancel(this)
                if (quickPanel.visibility == View.VISIBLE) buildQuick()
            }.show()
    }

    // ---------------- الألواح (الإعدادات السريعة، القائمة، المؤقت، التطبيقات) ----------------
    private enum class Panel { QUICK, MENU, SLEEP, APPS }
    private var panel: Panel? = null
    private var gridAdapter: DockAdapter? = null

    private fun showQuick() = showPanel(Panel.QUICK)

    private fun showPanel(p: Panel) {
        panel = p
        buildPanel()
        quickPanel.visibility = View.VISIBLE
        tabHome.isSelected = false
        tabApps.isSelected = p == Panel.APPS
        tabSettings.isSelected = p != Panel.APPS
        if (p == Panel.APPS) findViewById<RecyclerView>(R.id.panelGrid).post { findViewById<RecyclerView>(R.id.panelGrid).getChildAt(0)?.requestFocus() }
        else quickRow.post { quickRow.getChildAt(0)?.requestFocus() }
    }

    private fun dev(section: String) = startActivity(Intent(this, DeviceActivity::class.java).putExtra(DeviceActivity.EXTRA_SECTION, section))

    private fun togglePanel(p: Panel) { if (quickPanel.visibility == View.VISIBLE && panel == p) hideQuick() else showPanel(p) }

    private fun hideQuick() {
        if (quickPanel.visibility != View.VISIBLE) return
        quickPanel.visibility = View.GONE
        panel = null
        tabHome.isSelected = true; tabApps.isSelected = false; tabSettings.isSelected = false
        updateWatchVisibility()
    }

    private fun buildQuick() = buildPanel()

    private fun buildPanel() {
        val p = panel ?: return
        val dark = prefs.themeDark
        quickPanel.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            if (dark) intArrayOf(0xE6101722.toInt(), 0xE00A0F18.toInt()) else intArrayOf(0xD9EEF1F5.toInt(), 0xCCE2E7ED.toInt()))
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B2330.toInt()
        val title = findViewById<TextView>(R.id.quickTitle)
        title.setTextColor(ink)
        val grid = findViewById<RecyclerView>(R.id.panelGrid)
        val lp = quickPanel.layoutParams
        lp.height = dp(if (p == Panel.APPS) 340 else 170)
        quickPanel.layoutParams = lp
        if (p == Panel.APPS) {
            title.text = L.t("التطبيقات", "Applications", "Apps")
            quickRow.visibility = View.GONE
            grid.visibility = View.VISIBLE
            if (gridAdapter == null) {
                val ga = DockAdapter({ e -> hideQuick(); Ui.launch(this, e) }, { e -> Ui.appMenu(this, e) { showApps(AppsRepo.cache) } }, {})
                ga.showAdd = false; ga.vGap = 5
                gridAdapter = ga
                val cols = ((resources.displayMetrics.widthPixels - dp(52)) / dp(72)).coerceAtLeast(6)
                grid.layoutManager = androidx.recyclerview.widget.GridLayoutManager(this, cols)
                grid.itemAnimator = null
                grid.adapter = ga
            }
            gridAdapter?.let { it.dark = dark; it.items = AppsRepo.cache }
            return
        }
        quickRow.visibility = View.VISIBLE
        grid.visibility = View.GONE
        val st = { a: String -> SysSettings.open(this, a) }
        val items: List<Pair<Triple<Int, String, Boolean>, () -> Unit>> = when (p) {
            Panel.QUICK -> {
                title.text = L.t("الإعدادات السريعة", "Paramètres rapides", "Quick settings") +
                    (SysSettings.ip()?.let { "   ·   IP  $it" } ?: "")
                listOf(
                    Triple(R.drawable.qs_wifi, L.t("الويفي", "Wi-Fi", "Wi-Fi"), wifiOn()) to { if (BuildConfig.LITE) startActivity(Intent(this, WifiActivity::class.java)) else SysSettings.openNetwork(this) },
                    Triple(R.drawable.qs_bt, L.t("البلوتوث", "Bluetooth", "Bluetooth"), btOn()) to { if (BuildConfig.LITE) dev(DeviceActivity.BT) else st(Settings.ACTION_BLUETOOTH_SETTINGS) },
                    Triple(R.drawable.qs_apps, L.t("التطبيقات", "Applications", "Apps"), false) to { if (BuildConfig.LITE) dev(DeviceActivity.APPS) else st(Settings.ACTION_APPLICATION_SETTINGS) },
                    Triple(R.drawable.qs_storage, L.t("التخزين", "Stockage", "Storage"), false) to { if (BuildConfig.LITE) dev(DeviceActivity.STORAGE) else st(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
                    Triple(R.drawable.qs_tv, L.t("إعدادات الجهاز", "Paramètres TV", "Device settings"), false) to { st(Settings.ACTION_SETTINGS) },
                    Triple(R.drawable.qs_sleep, L.t("مؤقت النوم", "Mise en veille", "Sleep timer"), false) to { showPanel(Panel.SLEEP) },
                    Triple(R.drawable.qs_ambient, L.t("الشاشة الهادئة", "Écran ambiant", "Ambient"), false) to { hideQuick(); startActivity(Intent(this, AmbientActivity::class.java)) },
                    Triple(R.drawable.qs_wallpaper, L.t("الخلفية", "Fond d'écran", "Wallpaper"), false) to { hideQuick(); startActivity(Intent(this, WallpaperPickerActivity::class.java)) },
                    Triple(R.drawable.qs_more, L.t("باقي الإعدادات", "Autres paramètres", "More settings"), false) to { if (BuildConfig.LITE) dev(DeviceActivity.SOUND) else startActivity(Intent(this, SettingsActivity::class.java)) },
                ).filter { !BuildConfig.LITE || it.first.first != R.drawable.qs_tv }
            }
            Panel.MENU -> {
                title.text = L.t("القائمة", "Menu", "Menu")
                listOf(
                    Triple(R.drawable.qs_sleep, L.t("مؤقت النوم", "Mise en veille", "Sleep timer"), false) to { showPanel(Panel.SLEEP) },
                    Triple(R.drawable.qs_ambient, L.t("الشاشة الهادئة", "Écran ambiant", "Ambient screen"), false) to { hideQuick(); startActivity(Intent(this, AmbientActivity::class.java)) },
                    Triple(R.drawable.qs_wallpaper, L.t("اختيار الخلفية", "Fond d'écran", "Wallpaper"), false) to { hideQuick(); startActivity(Intent(this, WallpaperPickerActivity::class.java)) },
                )
            }
            else -> {
                val r = ma.noor.launcher.sleep.SleepTimer.remaining(this)
                title.text = L.t("مؤقت النوم", "Mise en veille", "Sleep timer") + if (r > 0) " • " + L.t("باقي ", "reste ", "left ") + fmtLeft(r) else ""
                ma.noor.launcher.sleep.SleepTimer.CHOICES.map { m ->
                    Triple(R.drawable.qs_sleep, "$m " + L.t("دقيقة", "min", "min"), false) to {
                        ma.noor.launcher.sleep.SleepTimer.start(this, m); hideQuick()
                    }
                } + listOf(Triple(R.drawable.qs_cancel, L.t("إلغاء", "Annuler", "Cancel"), false) to {
                    ma.noor.launcher.sleep.SleepTimer.cancel(this); hideQuick()
                })
            }
        }
        circles(items, dark, ink, p != Panel.QUICK)
    }

    private fun circles(items: List<Pair<Triple<Int, String, Boolean>, () -> Unit>>, dark: Boolean, ink: Int, compact: Boolean) {
        val focusedIdx = (0 until quickRow.childCount).firstOrNull { quickRow.getChildAt(it).hasFocus() }
        quickRow.removeAllViews()
        quickRow.gravity = if (compact) Gravity.CENTER_VERTICAL or Gravity.START else Gravity.CENTER_VERTICAL
        for ((info, action) in items) {
            val (icon, label, on) = info
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                isFocusable = true; isClickable = true
                setOnClickListener { action() }
            }
            val circle = ImageView(this).apply {
                setImageResource(icon)
                val pad = dp(14); setPadding(pad, pad, pad, pad)
                val ringBg = { f: Boolean ->
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        when {
                            on -> { setColor(0xFF1E7BD8.toInt()); setStroke(dp(if (f) 3 else 0), if (dark) 0xFFFFFFFF.toInt() else 0xFF1B2330.toInt()) }
                            f -> { setColor(0xFFFFFFFF.toInt()); setStroke(dp(3), if (dark) 0xFF5FE3A6.toInt() else 0xFF1E7BD8.toInt()) }
                            else -> { setColor(if (dark) 0x1FFFFFFF else 0xCCFFFFFF.toInt()); setStroke(dp(1), if (dark) 0x33FFFFFF else 0xFFC3CAD4.toInt()) }
                        }
                    }
                }
                background = ringBg(false)
                imageTintList = android.content.res.ColorStateList.valueOf(if (on) 0xFFFFFFFF.toInt() else if (dark) 0xE6FFFFFF.toInt() else 0xFF3A4250.toInt())
                col.setOnFocusChangeListener { v, f ->
                    background = ringBg(f)
                    if (!on) imageTintList = android.content.res.ColorStateList.valueOf(
                        if (f) 0xFF1E7BD8.toInt() else if (dark) 0xE6FFFFFF.toInt() else 0xFF3A4250.toInt())
                    v.animate().scaleX(if (f) 1.1f else 1f).scaleY(if (f) 1.1f else 1f).setDuration(150).start()
                }
            }
            col.addView(circle, LinearLayout.LayoutParams(dp(54), dp(54)))
            col.addView(TextView(this).apply {
                text = label; textSize = 12f; setTextColor(ink); gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, dp(8), 0, 0); maxLines = 1
            })
            val lp = if (compact) LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT)
                     else LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            quickRow.addView(col, lp)
        }
        focusedIdx?.let { i -> quickRow.post { quickRow.getChildAt(i.coerceAtMost(quickRow.childCount - 1))?.requestFocus() } }
    }

    private fun wifiOn(): Boolean = try {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        if (Build.VERSION.SDK_INT >= 23) {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        } else {
            cm.activeNetworkInfo?.type == android.net.ConnectivityManager.TYPE_WIFI
        }
    } catch (_: Exception) { false }

    private fun btOn(): Boolean = try {
        android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
    } catch (_: Throwable) { false }

    // ---------------- شاهد الآن ----------------
    private fun loadPosters() {
        if (BuildConfig.LITE || !prefs.showWatch) { posters = emptyList(); updateWatchVisibility(); return }
        Posters.load(this) { list -> posters = list; watchAdapter.notifyDataSetChanged(); updateWatchVisibility() }
    }

    private fun updateWatchVisibility() {
        watchBox.visibility = if (!BuildConfig.LITE && prefs.showWatch && posters.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun openPoster(p: Posters.Item) {
        val uri = p.intentUri
        if (uri != null) try {
            startActivity(Intent.parseUri(uri, Intent.URI_INTENT_SCHEME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
        } catch (_: Exception) { }
        val pkg = Posters.netflyPackage()
        val e = AppsRepo.cache.firstOrNull { it.pkg == pkg }
        if (e != null) Ui.launch(this, e)
        else android.widget.Toast.makeText(this, L.t("ثبّت تطبيق Netfly أولاً", "Installez d'abord l'appli Netfly", "Install the Netfly app first"), android.widget.Toast.LENGTH_SHORT).show()
    }

    inner class WatchAdapter : RecyclerView.Adapter<WatchAdapter.VH>() {
        inner class VH(v: View, val img: ImageView, val title: TextView) : RecyclerView.ViewHolder(v)

        override fun getItemCount() = posters.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val box = FrameLayout(this@MainActivity).apply {
                isFocusable = true; isClickable = true
                foreground = androidx.core.content.ContextCompat.getDrawable(this@MainActivity, R.drawable.poster_focus_round)
                layoutParams = RecyclerView.LayoutParams(dp(196), dp(112)).apply { setMargins(dp(6), dp(10), dp(6), 0) }
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(0xFF15181F.toInt()) }
            }
            val img = ImageView(this@MainActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            box.addView(img, FrameLayout.LayoutParams(-1, -1))
            box.addView(View(this@MainActivity).apply {
                background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xCC000000.toInt(), 0x00000000))
            }, FrameLayout.LayoutParams(-1, -1))
            box.addView(TextView(this@MainActivity).apply {
                text = "N"; textSize = 15f; setTextColor(0xFFE5303A.toInt())
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(8), dp(5), dp(8), 0) })
            val title = TextView(this@MainActivity).apply {
                textSize = 15f; setTextColor(0xFFFFFFFF.toInt()); maxLines = 2
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                setShadowLayer(8f, 0f, 2f, 0xFF000000.toInt())
            }
            box.addView(title, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(10), 0, dp(10), dp(8)) })
            box.setOnFocusChangeListener { v, f ->
                v.animate().scaleX(if (f) 1.12f else 1f).scaleY(if (f) 1.12f else 1f).translationZ(if (f) 20f else 0f).setDuration(160).start()
            }
            return VH(box, img, title)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val p = posters[position]
            h.title.text = p.title
            h.title.visibility = View.GONE // البوستر فقط بدون اسم
            Posters.into(this@MainActivity, p.image, h.img)
            h.itemView.setOnClickListener { openPoster(p) }
        }
    }

    // ---------------- المحتوى البارز (يتبدل تلقائياً) ----------------
    private class Feature(
        val badge: String, val kicker: String, val title: String, val meta: String, val desc: String,
        val avatar: android.graphics.Bitmap?, val avatarColor: Int?,
        val primary: String, val onPrimary: () -> Unit,
        val secondary: String?, val onSecondary: (() -> Unit)?,
    )

    private var feature: Feature? = null
    private var featureIdx = 0
    private var featureCount = 1
    private val ROTATE_MS = 12_000L
    private val rotate = object : Runnable {
        override fun run() {
            val heroFocused = findViewById<View>(R.id.heroBtns).hasFocus()
            if (!heroFocused && quickPanel.visibility != View.VISIBLE) {
                hero.animate().alpha(0f).setDuration(200).withLayer().withEndAction {
                    showFeature(featureIdx + 1)
                    hero.animate().alpha(1f).setDuration(260).withLayer().start()
                }.start()
            }
            handler.postDelayed(this, ROTATE_MS)
        }
    }
    private val radioListener: () -> Unit = { if (!isFinishing) showFeature(featureIdx) }

    /** صور القراء محفوظة في الذاكرة حتى لا تُفك في كل تبديل */
    private val artCache = HashMap<String, android.graphics.Bitmap?>()
    private fun art(r: ma.noor.launcher.quran.Quran.Reciter) = artCache.getOrPut(r.id) {
        try { ma.noor.launcher.quran.Quran.art(this, r) } catch (_: Throwable) { null }
    }

    private fun features(): List<Feature> {
        val RS = ma.noor.launcher.radio.RadioState
        val Q = ma.noor.launcher.quran.Quran
        val st = RS.station
        val quranActive = RS.isActive && st != null && Q.parse(st.url) != null
        val radioActive = RS.isActive && st != null && Q.parse(st.url) == null
        val paused = RS.status == ma.noor.launcher.radio.RadioState.Status.PAUSED
        val pauseLabel = if (paused) L.t("▶  استئناف", "▶  Reprendre", "▶  Resume") else L.t("❚❚  إيقاف مؤقت", "❚❚  Pause", "❚❚  Pause")

        // القرآن
        val last = prefs.lastQuranStation?.let { try { ma.noor.launcher.radio.Station.fromJson(org.json.JSONObject(it)) } catch (_: Exception) { null } }
        val parsed = (if (quranActive) Q.parse(st!!.url) else null) ?: Q.parse(last?.url)
        val friday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val rid = parsed?.first ?: "dosari"
        val n = parsed?.second ?: if (friday) 18 else 67
        val r = Q.reciter(rid)
        val quran = if (quranActive) Feature(
            L.t("يُتلى الآن", "En lecture", "Now playing"), L.t("القرآن الكريم", "Saint Coran", "Holy Quran"),
            RS.detail.ifEmpty { Q.surahName(n) }, r.name + "  ·  " + L.t("رواية ", "", "") + r.riwaya,
            L.t("تتابع السور تلقائياً بصوت القارئ.", "Les sourates s'enchaînent automatiquement.", "Surahs continue automatically."),
            art(r), null,
            pauseLabel, { RS.togglePause(this) },
            L.t("السورة التالية", "Sourate suivante", "Next surah"), { RS.skip(this, 1) },
        ) else Feature(
            L.t("استمع الآن", "Écouter", "Listen now"), L.t("القرآن الكريم", "Saint Coran", "Holy Quran") + "  ·  " + r.riwaya,
            Q.surahName(n), r.name + "  ·  " + Q.meta(n),
            if (friday && n == 18) L.t("سورة الكهف ليوم الجمعة.", "Sourate Al-Kahf pour le vendredi.", "Surah Al-Kahf for Friday.")
            else L.t("تلاوة هادئة، وتتابع السور بعدها تلقائياً.", "Récitation paisible, les sourates s'enchaînent.", "Calm recitation, surahs continue automatically."),
            art(r), null,
            L.t("▶  استمع", "▶  Écouter", "▶  Listen"), { RS.play(this, Q.station(rid, n)) },
            L.t("كل القراء", "Tous les récitateurs", "All reciters"), { startActivity(Intent(this, QuranActivity::class.java)) },
        )

        // الإذاعات
        val lastSt = prefs.lastStation?.let { try { ma.noor.launcher.radio.Station.fromJson(org.json.JSONObject(it)) } catch (_: Exception) { null } }
            ?.takeIf { Q.parse(it.url) == null && it.kind != ma.noor.launcher.radio.Kind.QURAN }
        val rst = if (radioActive) st else lastSt
        val radio = if (rst != null) Feature(
            if (radioActive) L.t("على الهواء", "En direct", "Live") else L.t("إذاعة", "Radio", "Radio"),
            L.t("الإذاعات المغربية", "Radios marocaines", "Moroccan radios"),
            rst.name, rst.subtitle.ifEmpty { L.t("بث مباشر", "En direct", "Live") },
            L.t("آخر إذاعة استمعت إليها، بضغطة واحدة.", "Votre dernière radio, en un clic.", "Your last radio, one click away."),
            null, rst.color,
            if (radioActive) pauseLabel else L.t("▶  استمع", "▶  Écouter", "▶  Listen"),
            { if (radioActive) RS.togglePause(this) else RS.play(this, rst) },
            L.t("كل الإذاعات", "Toutes les radios", "All radios"), { startActivity(Intent(this, RadioActivity::class.java)) },
        ) else Feature(
            L.t("إذاعة", "Radio", "Radio"), L.t("مباشر", "En direct", "Live"),
            L.t("الإذاعات المغربية", "Radios marocaines", "Moroccan radios"), L.t("بث مباشر", "En direct", "Live"),
            L.t("ميدي 1، هيت راديو، مارس، شذى… كلها في مكان واحد.", "Médi 1, Hit Radio, Mars, Chada… au même endroit.", "Medi 1, Hit Radio, Mars, Chada… all in one place."),
            null, 0xFFC94B2D.toInt(),
            L.t("تصفح الإذاعات", "Parcourir", "Browse"), { startActivity(Intent(this, RadioActivity::class.java)) },
            null, null,
        )

        val list = ArrayList<Feature>()
        if (radioActive) { list += radio; list += quran } else { list += quran; list += radio }

        // الصلاة القادمة
        if (prefs.showPrayer && times[Prayer.FAJR] > 0) {
            val now = System.currentTimeMillis()
            var idx = -1
            for (i in Prayer.FIVE) if (times[i] > now) { idx = i; break }
            val target = if (idx >= 0) times[idx] else tomorrowFajr
            if (idx < 0) idx = Prayer.FAJR
            list += Feature(
                L.t("الصلاة القادمة", "Prochaine prière", "Next prayer"), dateText,
                Prayer.NAMES[idx] + "  " + Ui.fmtTime(target, prefs.use24h),
                L.t("بعد ", "dans ", "in ") + fmtLeft(target - now) + "  ·  " + L.city(prefs.cityName),
                Prayer.FIVE.joinToString("   ") { Prayer.NAMES[it] + " " + Ui.fmtTime(times[it], prefs.use24h) },
                null, 0xFF2F6F5A.toInt(),
                L.t("الشاشة الهادئة", "Écran ambiant", "Ambient screen"), { startActivity(Intent(this, AmbientActivity::class.java)) },
                L.t("الإعدادات", "Paramètres", "Settings"), { startActivity(Intent(this, SettingsActivity::class.java)) },
            )
        }
        return list
    }

    private fun showFeature(i: Int) {
        val list = try { features() } catch (_: Exception) { return }
        if (list.isEmpty()) return
        featureCount = list.size
        featureIdx = ((i % list.size) + list.size) % list.size
        val f = list[featureIdx]
        feature = f
        findViewById<TextView>(R.id.heroBadge).text = f.badge
        findViewById<TextView>(R.id.heroKicker).text = f.kicker
        findViewById<TextView>(R.id.heroTitle).text = f.title
        findViewById<TextView>(R.id.heroMeta).text = f.meta
        findViewById<TextView>(R.id.heroDesc).text = f.desc
        val av = findViewById<ImageView>(R.id.heroAvatar)
        when {
            f.avatar != null -> { av.setImageBitmap(f.avatar); av.visibility = View.VISIBLE }
            f.avatarColor != null -> {
                av.setImageDrawable(null)
                av.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(f.avatarColor); setStroke(dp(1), 0x66FFFFFF) }
                av.visibility = View.VISIBLE
            }
            else -> av.visibility = View.GONE
        }
        if (f.avatar != null) av.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF); setStroke(dp(1), 0xFFF3D38B.toInt()) }
        findViewById<TextView>(R.id.heroPrimary).text = f.primary
        val sec = findViewById<TextView>(R.id.heroSecondary)
        if (f.secondary != null) { sec.text = f.secondary; sec.visibility = View.VISIBLE } else sec.visibility = View.GONE
        val dots = findViewById<LinearLayout>(R.id.heroDots)
        dots.removeAllViews()
        for (k in 0 until list.size) {
            dots.addView(View(this).apply {
                background = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(if (k == featureIdx) 0xFFFFFFFF.toInt() else 0x66FFFFFF) }
            }, LinearLayout.LayoutParams(dp(if (k == featureIdx) 18 else 6), dp(6)).apply { marginEnd = dp(5) })
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) { togglePanel(Panel.QUICK); return true }
        return super.onKeyUp(keyCode, event)
    }

    // ---------------- الوقت والصلاة ----------------
    private fun recompute(now: Calendar) {
        times = PrayerRepo.timesFor(prefs, now)
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        tomorrowFajr = PrayerRepo.timesFor(prefs, tomorrow)[Prayer.FAJR]
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        yesterdayIsha = PrayerRepo.timesFor(prefs, yesterday)[Prayer.ISHA]
        val m = now.get(Calendar.MONTH)
        dateText = Ui.DAYS[now.get(Calendar.DAY_OF_WEEK) - 1] + " " + now.get(Calendar.DAY_OF_MONTH) + " " + Ui.MONTHS[m]
        bindInfo()
    }

    private var stripKey = ""

    /** نور لايت: بطاقات الصلوات الخمس فوق التطبيقات، والصلاة القادمة بارزة */
    private fun updatePrayerStrip(ms: Long) {
        val strip = findViewById<LinearLayout>(R.id.prayerStrip) ?: return
        if (!BuildConfig.LITE || !prefs.showPrayer || times[Prayer.FAJR] <= 0) { strip.visibility = View.GONE; return }
        var idx = -1
        for (i in Prayer.FIVE) if (times[i] > ms) { idx = i; break }
        val target = if (idx >= 0) times[idx] else tomorrowFajr
        if (idx < 0) idx = Prayer.FAJR
        val key = "$timesKey|$idx|${(target - ms + 59_999) / 60_000}|${prefs.use24h}|${L.dir()}"
        if (key == stripKey && strip.visibility == View.VISIBLE) return
        stripKey = key
        strip.visibility = View.VISIBLE
        strip.removeAllViews()
        strip.layoutDirection = L.dir()
        strip.addView(TextView(this).apply {
            text = L.t("أوقات الصلاة", "Horaires de prière", "Prayer times") + "  ·  " + L.city(prefs.cityName)
            textSize = 14f; setTextColor(0xE6FFFFFF.toInt()); typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setShadowLayer(6f, 0f, 0f, 0x99000000.toInt())
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(4)) }
        for ((n, i) in Prayer.FIVE.withIndex()) {
            val next = i == idx
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(8), dp(16), dp(8), dp(16))
                background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(if (next) Color.WHITE else 0x26FFFFFF) }
            }
            val fg = if (next) 0xFF111111.toInt() else Color.WHITE
            card.addView(TextView(this).apply { text = Prayer.NAMES[i]; textSize = 15f; setTextColor(if (next) 0xFF333333.toInt() else 0xCCFFFFFF.toInt()); gravity = Gravity.CENTER })
            card.addView(TextView(this).apply {
                text = Ui.fmtTime(if (next) target else times[i], prefs.use24h); textSize = 30f; setTextColor(fg); gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            })
            if (next) card.addView(TextView(this).apply {
                text = L.t("بعد ", "dans ", "in ") + fmtLeft(target - ms); textSize = 11f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                setPadding(dp(8), dp(1), dp(8), dp(2))
                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(0xFF1D8A4E.toInt()) }
            }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(3) })
            row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply { if (n > 0) marginStart = dp(12) })
        }
        strip.addView(row)
    }

    private fun fmtLeft(ms: Long): String {
        val mins = ((ms + 59_999) / 60_000).toInt()
        return if (mins < 60) "$mins " + L.t("دقيقة", "min", "min")
        else String.format(Locale.US, "%d", mins / 60) + L.t(" س ", " h ", " h ") + String.format(Locale.US, "%02d", mins % 60) + L.t(" د", " min", " min")
    }

    private fun tick() {
        val now = Calendar.getInstance()
        val key = "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}"
        if (key != timesKey) { recompute(now); timesKey = key }

        val h = now.get(Calendar.HOUR_OF_DAY)
        val mi = now.get(Calendar.MINUTE)
        if (prefs.use24h) {
            clock.text = String.format(Locale.US, "%02d:%02d", h, mi)
            ampm.visibility = View.GONE
        } else {
            clock.text = String.format(Locale.US, "%d:%02d", if (h % 12 == 0) 12 else h % 12, mi)
            ampm.text = if (h < 12) L.t("ص", "AM", "AM") else L.t("م", "PM", "PM")
            ampm.visibility = View.VISIBLE
        }

        updatePrayerStrip(now.timeInMillis)
        if (!prefs.showPrayer) return
        val ms = now.timeInMillis
        var idx = -1
        for (i in Prayer.FIVE) if (times[i] > ms) { idx = i; break }
        val target = if (idx >= 0) times[idx] else tomorrowFajr
        var prev = yesterdayIsha
        for (i in Prayer.FIVE) if (times[i] <= ms) prev = times[i]
        if (idx < 0) idx = Prayer.FAJR
        nextName.text = Prayer.NAMES[idx]
        nextTime.text = Ui.fmtTime(target, prefs.use24h)
        nextCountdown.text = "· " + L.t("بعد ", "dans ", "in ") + fmtLeft(target - ms)
        val span = (target - prev).coerceAtLeast(1)
        prayerRing.progress = (ms - prev).toFloat() / span
    }
}
