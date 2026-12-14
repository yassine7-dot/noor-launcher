package ma.noor.launcher.adhan

import ma.noor.launcher.L

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import ma.noor.launcher.Prefs
import ma.noor.launcher.R
import ma.noor.launcher.Ui
import ma.noor.launcher.prayer.Prayer
import ma.noor.launcher.prayer.PrayerRepo
import kotlin.math.abs

object AdhanScheduler {
    const val ACTION_ADHAN = "ma.noor.launcher.ADHAN"

    private fun pending(ctx: Context, idx: Int, time: Long): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, 100,
            Intent(ctx, AdhanReceiver::class.java).setAction(ACTION_ADHAN).putExtra("idx", idx).putExtra("time", time),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** جدولة تنبيه الصلاة القادمة. */
    fun schedule(ctx: Context) {
        val prefs = Prefs(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!prefs.adhanAlert) { am.cancel(pending(ctx, -1, 0)); return }
        val (idx, time) = PrayerRepo.nextPrayer(prefs, System.currentTimeMillis() + 30_000)
        val pi = pending(ctx, idx, time)
        try {
            when {
                Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms() ->
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
                Build.VERSION.SDK_INT >= 23 -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
                else -> am.setExact(AlarmManager.RTC_WAKEUP, time, pi)
            }
        } catch (e: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }
}

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) ma.noor.launcher.AppClock.onSystemTimeZoneChanged(ctx)
        if (intent.action == AdhanScheduler.ACTION_ADHAN) {
            val idx = intent.getIntExtra("idx", -1)
            val time = intent.getLongExtra("time", 0)
            if (idx >= 0 && abs(System.currentTimeMillis() - time) < 10 * 60_000L) show(ctx, idx, time)
        }
        AdhanScheduler.schedule(ctx)
    }

    private fun show(ctx: Context, idx: Int, time: Long) {
        val i = Intent(ctx, AdhanActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("idx", idx).putExtra("time", time)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel("adhan") == null) {
            nm.createNotificationChannel(NotificationChannel("adhan", L.t("تنبيه الأذان", "Alerte de l'adhan", "Adhan alert"), NotificationManager.IMPORTANCE_HIGH))
        }
        val pi = PendingIntent.getActivity(ctx, 3, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, "adhan")
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(L.t("حان الآن موعد أذان ", "C'est l'heure de l'adhan : ", "It's time for the adhan: ") + Prayer.NAMES[idx])
            .setContentText(L.city(Prefs(ctx).cityName) + " • " + Ui.fmtTime(time, Prefs(ctx).use24h))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { nm.notify(2, n) } catch (e: Exception) { }
        try { ctx.startActivity(i) } catch (e: Exception) { }
    }
}

/** شاشة تنبيه الأذان: تظهر فوق أي تطبيق وتُغلق تلقائياً. */
class AdhanActivity : Activity() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ma.noor.launcher.L.apply(this)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        setContentView(R.layout.activity_adhan)
        bind(intent)
        val ok = findViewById<TextView>(R.id.aOk)
        Ui.zoom(ok)
        ok.setOnClickListener { finish() }
        ok.requestFocus()
        playSound()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bind(intent)
    }

    private fun bind(i: Intent) {
        val idx = i.getIntExtra("idx", 0).coerceIn(0, 5)
        val time = i.getLongExtra("time", System.currentTimeMillis())
        val p = Prefs(this)
        findViewById<TextView>(R.id.aName).text = Prayer.NAMES[idx]
        findViewById<TextView>(R.id.aInfo).text = "${L.city(p.cityName)} • ${Ui.fmtTime(time, p.use24h)}"
    }

    private fun playSound() {
        // ضع ملف الأذان في app/src/main/res/raw/adhan.mp3 ليُشغَّل تلقائياً، وإلا يُستعمل صوت التنبيه الافتراضي
        val raw = resources.getIdentifier("adhan", "raw", packageName)
        var duration = 60_000L
        try {
            val mp = if (raw != 0) MediaPlayer.create(this, raw).also { duration = 6 * 60_000L } else {
                MediaPlayer().apply {
                    setDataSource(this@AdhanActivity, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
                    prepare()
                }
            }
            mp.setOnCompletionListener { if (raw == 0) handler.postDelayed({ finish() }, 30_000) else finish() }
            mp.start()
            player = mp
        } catch (e: Exception) { }
        handler.postDelayed({ finish() }, duration)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { player?.release() } catch (e: Exception) { }
        super.onDestroy()
    }
}
