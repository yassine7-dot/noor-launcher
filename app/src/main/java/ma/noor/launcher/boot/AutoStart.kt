package ma.noor.launcher.boot

import ma.noor.launcher.L

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import ma.noor.launcher.MainActivity
import ma.noor.launcher.Prefs
import ma.noor.launcher.R
import ma.noor.launcher.Ui

/**
 * كل ما يخص ظهور الواجهة تلقائياً عند تشغيل التلفاز:
 * 1) جعل التطبيق الواجهة الرئيسية الافتراضية (Home).
 * 2) فتح الواجهة بعد إقلاع الجهاز (Boot) وعند استيقاظه من وضع السكون (تشغيل التلفاز).
 */
object AutoStart {
    const val ADB_OVERLAY = "adb shell appops set ma.noor.launcher SYSTEM_ALERT_WINDOW allow"

    fun isDefaultHome(ctx: Context): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == ctx.packageName
    }

    /** إذن «الظهور فوق التطبيقات» ضروري في أندرويد 10+ لفتح الواجهة من الخلفية. */
    fun canOpenFromBackground(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx)

    /** يطلب من النظام جعل التطبيق الواجهة الرئيسية، بأفضل طريقة متاحة على الجهاز. */
    fun requestDefaultHome(a: Activity) {
        if (isDefaultHome(a)) return
        // 1) طريقة أندرويد 10+ الرسمية
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                val rm = a.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 77)
                    return
                }
            } catch (_: Exception) {
            }
        }
        // 2) إظهار قائمة اختيار الواجهة (نفعّل واجهة وهمية مؤقتاً حتى ينسى النظام الاختيار القديم)
        try {
            val pm = a.packageManager
            val fake = ComponentName(a, FakeHomeActivity::class.java)
            pm.setComponentEnabledSetting(fake, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            a.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            pm.setComponentEnabledSetting(fake, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            return
        } catch (_: Exception) {
        }
        // 3) صفحة إعدادات الواجهة الرئيسية إن وُجدت
        try {
            a.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            Ui.safeStart(a, Intent(Settings.ACTION_SETTINGS))
        }
    }

    /** يفتح صفحة إذن الظهور فوق التطبيقات، أو يشرح أمر adb إن لم تكن الصفحة موجودة (بعض أجهزة Android TV). */
    fun requestOverlay(a: Activity) {
        if (canOpenFromBackground(a)) return
        val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))
        val ok = try {
            a.startActivity(i); true
        } catch (_: Exception) {
            false
        }
        if (!ok) {
            Ui.dialog(a).setTitle(L.t("إذن الظهور فوق التطبيقات", "Superposition sur d'autres apps", "Display over other apps"))
                .setMessage(
                    L.t("هذا الجهاز لا يعرض صفحة هذا الإذن.\n\nيمكن تفعيله مرة واحدة من حاسوب متصل بنفس الشبكة عبر الأمر:\n\n", "Cet appareil n'affiche pas cette autorisation.\n\nActivez-la une fois depuis un ordinateur sur le même réseau avec :\n\n", "This device doesn't show this permission page.\n\nEnable it once from a computer on the same network with:\n\n") + ADB_OVERLAY
                )
                .setPositiveButton(L.t("حسناً", "OK", "OK"), null).show()
        }
    }

    /** يفتح صفحة «إمكانية الوصول» لتفعيل خدمة نور لانشر (تعمل على كل الأجهزة، بدون adb). */
    fun openAccessibility(a: Activity) {
        try {
            a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(a, L.t("اختر «نور لانشر - الواجهة الرئيسية» ثم فعّلها", "Choisissez « نور لانشر - الواجهة الرئيسية » puis activez-le", "Choose \"نور لانشر - الواجهة الرئيسية\" and turn it on"), Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Ui.dialog(a).setTitle(L.t("إمكانية الوصول", "Accessibilité", "Accessibility"))
                .setMessage(L.t("افتح: Settings ← Device Preferences ← Accessibility ← نور لانشر - الواجهة الرئيسية ← On", "Ouvrez : Settings → Device Preferences → Accessibility → نور لانشر - الواجهة الرئيسية → On", "Open: Settings → Device Preferences → Accessibility → نور لانشر - الواجهة الرئيسية → On"))
                .setPositiveButton(L.t("حسناً", "OK", "OK"), null).show()
        }
    }

    /** يفتح الواجهة الرئيسية (من الخلفية إن سمح النظام). */
    fun bringToFront(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(ctx, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        } catch (_: Exception) {
        }
    }

    fun startWatcher(ctx: Context) {
        if (!Prefs(ctx).autoStart) {
            ctx.stopService(Intent(ctx, WakeService::class.java)); return
        }
        try {
            val i = Intent(ctx, WakeService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (_: Exception) {
        }
    }
}

/** بعد إقلاع الجهاز: تشغيل المراقب وفتح الواجهة. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val prefs = Prefs(ctx)
        if (!prefs.autoStart) return
        AutoStart.startWatcher(ctx)
        // إن كان التطبيق هو الواجهة الافتراضية فالنظام يفتحه بنفسه
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED && !AutoStart.isDefaultHome(ctx)) {
            Handler(Looper.getMainLooper()).postDelayed({ AutoStart.bringToFront(ctx) }, 2500)
        }
    }
}

/**
 * خدمة خفيفة تراقب تشغيل الشاشة: عندما يُشعل التلفاز (ويستيقظ الجهاز عبر HDMI-CEC أو زر التشغيل)
 * تُفتح الواجهة مباشرة.
 */
class WakeService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var lastScreenOff = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> lastScreenOff = SystemClock.elapsedRealtime()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    if (!Prefs(ctx).autoStart) return
                    // نفتح الواجهة فقط بعد إطفاء حقيقي للشاشة (وليس عند إيقاف حافظ الشاشة)
                    if (lastScreenOff == 0L) return
                    lastScreenOff = 0L
                    main.removeCallbacksAndMessages(null)
                    main.postDelayed({ AutoStart.bringToFront(ctx) }, 800)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, L.t("تشغيل الواجهة تلقائياً", "Ouverture automatique", "Auto open"), NotificationManager.IMPORTANCE_MIN))
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(L.t("تُفتح الواجهة تلقائياً عند تشغيل التلفاز", "S'ouvre automatiquement à l'allumage de la TV", "Opens automatically when the TV turns on"))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, 11, n, type)
        } catch (_: Exception) {
        }
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) lastScreenOff = SystemClock.elapsedRealtime()
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, f)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Prefs(this).autoStart) {
            stopSelf(); return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object { private const val CHANNEL = "autostart" }
}

/** واجهة وهمية تُستعمل فقط لإظهار قائمة اختيار الواجهة الرئيسية؛ تحوّل مباشرة إلى الواجهة الحقيقية. */
class FakeHomeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
