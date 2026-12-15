package ma.noor.launcher.sleep

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import ma.noor.launcher.Prefs
import ma.noor.launcher.radio.RadioState

/** مؤقّت النوم: بعد المدة المختارة تتوقف الإذاعة والموسيقى، وينام الجهاز إن كان الإذن مفعّلاً. */
object SleepTimer {
    val CHOICES = intArrayOf(30, 60, 90, 120, 240)
    const val ADB = "dpm set-active-admin ma.noor.launcher/.sleep.SleepAdmin"

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 900, Intent(ctx, SleepReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun start(ctx: Context, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        Prefs(ctx).sleepAt = at
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(ctx))
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi(ctx))
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi(ctx))
        }
    }

    fun cancel(ctx: Context) {
        Prefs(ctx).sleepAt = 0L
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(ctx))
    }

    /** الوقت المتبقي بالمللي ثانية (0 = متوقف) */
    fun remaining(ctx: Context): Long {
        val at = Prefs(ctx).sleepAt
        if (at == 0L) return 0L
        val r = at - System.currentTimeMillis()
        if (r <= 0) { Prefs(ctx).sleepAt = 0L; return 0L }
        return r
    }

    fun canSleepDevice(ctx: Context): Boolean {
        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        return dpm.isAdminActive(ComponentName(ctx, SleepAdmin::class.java))
    }

    fun fire(ctx: Context) {
        Prefs(ctx).sleepAt = 0L
        try { RadioState.stop(ctx) } catch (_: Exception) {}
        // إيقاف الموسيقى في Spotify وغيره
        try {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val t = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
            am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
        } catch (_: Exception) {}
        // إطفاء الشاشة (ينام الجهاز، وينطفئ التلفاز عبر HDMI-CEC)
        try {
            if (canSleepDevice(ctx)) {
                (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).lockNow()
            }
        } catch (_: Exception) {}
    }
}

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (Prefs(ctx).sleepAt != 0L) SleepTimer.fire(ctx)
    }
}

class SleepAdmin : DeviceAdminReceiver()
