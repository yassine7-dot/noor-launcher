package ma.noor.launcher.boot

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import ma.noor.launcher.MainActivity
import ma.noor.launcher.Prefs

/**
 * على الأجهزة التي لا تسمح بتغيير الواجهة الرئيسية (مثل Android TV 13):
 * كلما ظهرت واجهة النظام الأصلية (عند تشغيل التلفاز أو الضغط على زر Home)
 * نفتح نور لانشر مكانها مباشرة.
 */
class HomeRedirectService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var homePackages: Set<String> = emptySet()
    private var lastLaunch = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        homePackages = findOtherHomes(this)
        // عند تفعيل الخدمة أو إقلاع الجهاز: افتح الواجهة مباشرة
        if (Prefs(this).autoStart) launch(1200)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) { main.removeCallbacksAndMessages(null); return }
        if (!Prefs(this).autoStart) return
        if (homePackages.isEmpty()) homePackages = findOtherHomes(this)
        if (pkg in homePackages) launch(250)
    }

    private fun launch(delay: Long) {
        main.removeCallbacksAndMessages(null)
        main.postDelayed({
            val now = SystemClock.elapsedRealtime()
            if (now - lastLaunch < 700) return@postDelayed
            lastLaunch = now
            try {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                )
            } catch (_: Exception) {
            }
        }, delay)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        /** كل تطبيقات الواجهة الرئيسية الموجودة في الجهاز ما عدا نور لانشر */
        fun findOtherHomes(ctx: Context): Set<String> {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val list = try {
                ctx.packageManager.queryIntentActivities(i, PackageManager.MATCH_ALL)
            } catch (_: Exception) {
                emptyList()
            }
            val known = setOf(
                "com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx",
                "com.google.android.tungsten.setupwraith", "com.android.launcher3",
                "com.android.tv.launcher", "com.google.android.leanbacklauncher",
                "com.droidlogic.launcher", "com.droidlogic.mboxlauncher", "com.amlogic.launcher",
                "com.mbox.launcher", "com.android.mbox.launcher", "com.rockchip.tvlauncher",
                "com.allwinner.launcher", "com.softwinner.launcher", "com.hisilicon.launcher",
                "com.mitv.tvhome", "com.tcl.tvhome", "com.android.launcher", "com.android.launcher2"
            )
            // الواجهة الافتراضية الحالية (التي يفتحها زر Home)
            val def = try {
                ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            } catch (_: Exception) { null }
            return (list.map { it.activityInfo.packageName } + known + listOfNotNull(def))
                .filter { it != ctx.packageName && it != "android" && it != "com.android.settings" && it != "com.android.tv.settings" }
                .toSet()
        }

        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, HomeRedirectService::class.java).flattenToString()
            val all = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            return all.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }
}
