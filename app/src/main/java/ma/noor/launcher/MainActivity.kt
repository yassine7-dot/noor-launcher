package ma.noor.launcher

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.adhan.AdhanScheduler
import ma.noor.launcher.apps.AppAdapter
import ma.noor.launcher.apps.AppEntry
import ma.noor.launcher.apps.AppsRepo
import ma.noor.launcher.boot.AutoStart
import ma.noor.launcher.prayer.Hijri
import ma.noor.launcher.prayer.Prayer
import ma.noor.launcher.prayer.PrayerRepo
import ma.noor.launcher.radio.RadioState
import ma.noor.launcher.radio.StationRepo
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var clock: TextView
    private lateinit var seconds: TextView
    private lateinit var ampm: TextView
    private lateinit var dayName: TextView
    private lateinit var dateHijri: TextView
    private lateinit var dateGreg: TextView
    private lateinit var btnCity: TextView
    private lateinit var nextName: TextView
    private lateinit var nextCountdown: TextView
    private lateinit var npText: TextView
    private lateinit var btnPlayStop: ImageView
    private lateinit var liveBadge: TextView
    private lateinit var appsAdapter: AppAdapter

    private val prayerCards = ArrayList<View>()
    private var times = LongArray(6)
    private var tomorrowFajr = 0L
    private var timesKey = ""
    private var highlighted = -2

    private val handler = Handler(Looper.getMainLooper())
    private val radioListener: () -> Unit = { updateNowPlaying() }
    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000L - System.currentTimeMillis() % 1000L + 10)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        clock = findViewById(R.id.clock)
        seconds = findViewById(R.id.seconds)
        ampm = findViewById(R.id.ampm)
        dayName = findViewById(R.id.dayName)
        dateHijri = findViewById(R.id.dateHijri)
        dateGreg = findViewById(R.id.dateGreg)
        btnCity = findViewById(R.id.btnCity)
        nextName = findViewById(R.id.nextName)
        nextCountdown = findViewById(R.id.nextCountdown)
        npText = findViewById(R.id.npText)
        btnPlayStop = findViewById(R.id.btnPlayStop)
        liveBadge = findViewById(R.id.liveBadge)

        val navHome = findViewById<View>(R.id.navHome)
        val navRadio = findViewById<View>(R.id.navRadio)
        val navApps = findViewById<View>(R.id.navApps)
        navHome.isSelected = true
        navRadio.setOnClickListener { startActivity(Intent(this, RadioActivity::class.java)) }
        navApps.setOnClickListener { startActivity(Intent(this, AppsActivity::class.java)) }

        val row = findViewById<LinearLayout>(R.id.prayerRow)
        for (i in 0 until 6) {
            val v = layoutInflater.inflate(R.layout.item_prayer, row, false)
            v.findViewById<TextView>(R.id.pName).text = Prayer.NAMES[i]
            row.addView(v)
            prayerCards += v
        }

        val btnSettings = findViewById<View>(R.id.btnSettings)
        val btnQuran = findViewById<View>(R.id.btnQuran)
        val btnRadios = findViewById<View>(R.id.btnRadios)
        listOf(btnCity, btnSettings, btnPlayStop).forEach { Ui.zoom(it, 1.1f) }
        val btnSleep = findViewById<View>(R.id.btnSleep)
        listOf(btnQuran, btnRadios, btnSleep).forEach { Ui.zoom(it, 1.06f) }
        findViewById<TextView>(R.id.sleepLabel).text = L.t("مؤقّت النوم", "Minuterie", "Sleep timer")
        btnSleep.setOnClickListener { pickSleep() }
        btnSleep.setOnLongClickListener { ma.noor.launcher.sleep.SleepTimer.cancel(this); updateSleep(); true }

        btnCity.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        btnQuran.setOnClickListener { RadioState.play(this, StationRepo.defaultQuran(prefs)) }
        btnRadios.setOnClickListener { startActivity(Intent(this, RadioActivity::class.java)) }
        btnPlayStop.setOnClickListener {
            if (RadioState.isActive) RadioState.stop(this)
            else {
                val st = StationRepo.last(prefs)
                if (st != null) RadioState.play(this, st)
                else startActivity(Intent(this, RadioActivity::class.java))
            }
        }

        val rv = findViewById<RecyclerView>(R.id.appsRow)
        rv.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rv.setHasFixedSize(true)
        rv.itemAnimator = null
        appsAdapter = AppAdapter(false, { Ui.launch(this, it) }, { Ui.appMenu(this, it) { showApps(AppsRepo.cache) } })
        val actions = ma.noor.launcher.apps.ActionAdapter(listOf(
            Triple(R.drawable.ic_add, getString(R.string.add)) { AppsActivity.pick(this) },
            Triple(R.drawable.ic_apps, getString(R.string.all)) { startActivity(Intent(this, AppsActivity::class.java)) },
        ))
        rv.adapter = androidx.recyclerview.widget.ConcatAdapter(appsAdapter, actions)
        showApps(AppsRepo.cache)

        btnQuran.requestFocus()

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
        timesKey = "" // إعادة الحساب في حال تغيرت الإعدادات
        btnCity.text = L.city(prefs.cityName)
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        RadioState.addListener(radioListener)
        updateNowPlaying()
        AppsRepo.loadAsync(this) { showApps(it) }
        AdhanScheduler.schedule(this)
        ma.noor.launcher.update.Updater.autoCheck(this)
    }

    /** الشاشة الهادئة: تبدأ بعد مدة بدون أي ضغطة في الريموت */
    private val idle = Runnable {
        if (!isFinishing && prefs.ambientMinutes > 0) startActivity(Intent(this, AmbientActivity::class.java))
    }

    private val weatherTick = object : Runnable {
        override fun run() {
            refreshWeather()
            handler.postDelayed(this, 30 * 60 * 1000L)
        }
    }

    private fun refreshWeather(force: Boolean = false) {
        Weather.update(this, force) { w -> bindWeather(w) }
    }

    private fun bindWeather(w: Weather.Now?) {
        val box = findViewById<View>(R.id.weatherBox)
        if (w == null) { box.visibility = View.GONE; return }
        box.visibility = View.VISIBLE
        findViewById<ImageView>(R.id.weatherIcon).setImageResource(Weather.icon(w))
        findViewById<TextView>(R.id.weatherTemp).text = "${w.temp}°"
        findViewById<TextView>(R.id.weatherInfo).text = Weather.label(w.code) + "  •  ${w.max}° / ${w.min}°"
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
        RadioState.removeListener(radioListener)
        super.onPause()
    }

    @Deprecated("Launcher: زر الرجوع لا يغلق الشاشة الرئيسية")
    override fun onBackPressed() { /* لا شيء */ }

    private fun showApps(all: List<AppEntry>) {
        val favs = prefs.favorites
        val list = if (favs.isEmpty()) all.take(14)
        else favs.mapNotNull { f -> all.firstOrNull { it.pkg == f } }
        appsAdapter.items = list
    }

    private fun recompute(now: Calendar) {
        times = PrayerRepo.timesFor(prefs, now)
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        tomorrowFajr = PrayerRepo.timesFor(prefs, tomorrow)[Prayer.FAJR]
        for (i in 0 until 6) {
            prayerCards[i].findViewById<TextView>(R.id.pTime).text = Ui.fmtTime(times[i], prefs.use24h)
        }
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH)
        val d = now.get(Calendar.DAY_OF_MONTH)
        val h = Hijri.fromGregorian(y, m + 1, d, prefs.hijriAdjust)
        dateHijri.text = "${h[2]} ${Hijri.MONTHS[(h[1] - 1).coerceIn(0, 11)]} ${h[0]} " + L.t("هـ", "H", "AH")
        dateGreg.text = "$d ${Ui.MONTHS[m]} $y"
        dayName.text = Ui.DAYS[now.get(Calendar.DAY_OF_WEEK) - 1]

        highlighted = -2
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
        seconds.text = String.format(Locale.US, ":%02d", now.get(Calendar.SECOND))

        val ms = now.timeInMillis
        var idx = -1
        for (i in Prayer.FIVE) if (times[i] > ms) { idx = i; break }
        val target = if (idx >= 0) times[idx] else tomorrowFajr
        if (idx < 0) idx = Prayer.FAJR
        nextName.text = Prayer.NAMES[idx] + "  " + Ui.fmtTime(target, prefs.use24h)
        nextCountdown.text = Ui.fmtDuration(target - ms)
        updateSleep()
        if (idx != highlighted) highlight(idx)
    }

    private fun highlight(idx: Int) {
        highlighted = idx
        for (i in 0 until 6) {
            val v = prayerCards[i]
            val on = i == idx
            v.setBackgroundResource(if (on) R.drawable.prayer_next_bg else R.drawable.chip_clear)
            v.findViewById<TextView>(R.id.pName).setTextColor(ContextCompat.getColor(this, if (on) R.color.ink else R.color.text2))
            v.findViewById<TextView>(R.id.pTime).setTextColor(ContextCompat.getColor(this, if (on) R.color.ink else R.color.text))
            v.animate().scaleX(if (on) 1.04f else 1f).scaleY(if (on) 1.04f else 1f).setDuration(250).start()
        }
    }

    private fun updateSleep() {
        val r = ma.noor.launcher.sleep.SleepTimer.remaining(this)
        findViewById<TextView>(R.id.sleepTime).text =
            if (r == 0L) L.t("متوقف", "Désactivée", "Off") else Ui.fmtDuration(r)
    }

    private fun pickSleep() {
        val labels = ma.noor.launcher.sleep.SleepTimer.CHOICES.map { "$it " + L.t("دقيقة", "min", "min") } +
            L.t("إلغاء المؤقّت", "Annuler la minuterie", "Cancel timer")
        Ui.dialog(this).setTitle(L.t("مؤقّت النوم", "Minuterie de sommeil", "Sleep timer"))
            .setItems(labels.toTypedArray()) { _, i ->
                val ch = ma.noor.launcher.sleep.SleepTimer.CHOICES
                if (i < ch.size) ma.noor.launcher.sleep.SleepTimer.start(this, ch[i])
                else ma.noor.launcher.sleep.SleepTimer.cancel(this)
                updateSleep()
            }.show()
    }

    private fun updateNowPlaying() {
        val st = RadioState.station
        npText.text = when (RadioState.status) {
            RadioState.Status.IDLE -> StationRepo.last(prefs)?.let { L.t("آخر إذاعة: ", "Dernière radio : ", "Last radio: ") + it.name } ?: "لا يوجد تشغيل حالياً"
            RadioState.Status.LOADING -> L.t("جارٍ التحميل: ", "Chargement : ", "Loading: ") + (st?.name ?: "")
            RadioState.Status.PLAYING -> st?.name ?: ""
            RadioState.Status.ERROR -> RadioState.message
        }
        btnPlayStop.setImageResource(if (RadioState.isActive) R.drawable.ic_stop else R.drawable.ic_play)
        liveBadge.visibility = if (RadioState.status == RadioState.Status.PLAYING) View.VISIBLE else View.GONE
    }
}
