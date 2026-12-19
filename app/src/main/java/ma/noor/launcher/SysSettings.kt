package ma.noor.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * فتح صفحات إعدادات الجهاز بأكثر من طريقة: أجهزة TV Box تختلف كثيراً
 * (com.android.settings أو com.android.tv.settings)، وبعضها لا يستجيب للطريقة العادية.
 */
object SysSettings {
    private val SETTINGS_PKGS = listOf("com.android.tv.settings", "com.android.settings")

    private fun ok(a: Activity, i: Intent) = i.resolveActivity(a.packageManager) != null

    private fun tryStart(a: Activity, list: List<Intent>): Boolean {
        for (i in list) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!ok(a, i)) continue
            try { a.startActivity(i); return true } catch (_: Exception) { }
        }
        return false
    }

    private fun comp(pkg: String, cls: String) = Intent(Intent.ACTION_MAIN).setComponent(ComponentName(pkg, cls))

    /** الويفي / الشبكة والإنترنت */
    fun openNetwork(a: Activity) {
        val list = ArrayList<Intent>()
        list += Intent(Settings.ACTION_WIFI_SETTINGS)
        if (Build.VERSION.SDK_INT >= 29) list += Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        list += Intent(Settings.ACTION_WIRELESS_SETTINGS)
        list += comp("com.android.tv.settings", "com.android.tv.settings.connectivity.NetworkActivity")
        list += comp("com.android.settings", "com.android.settings.Settings\$WifiSettingsActivity")
        list += comp("com.android.settings", "com.android.settings.Settings\$NetworkDashboardActivity")
        list += comp("com.android.settings", "com.android.settings.Settings\$WirelessSettingsActivity")
        list += Intent(Settings.ACTION_SETTINGS)
        if (!tryStart(a, list)) explain(a)
    }

    fun open(a: Activity, action: String) {
        if (!tryStart(a, listOf(Intent(action), Intent(Settings.ACTION_SETTINGS)))) explain(a)
    }

    /** إذا كان تطبيق الإعدادات معطّلاً، نقول للمستعمل بالضبط كيف يرجعه */
    private fun explain(a: Activity) {
        val pm = a.packageManager
        val disabled = SETTINGS_PKGS.filter { p ->
            try {
                @Suppress("DEPRECATION") pm.getApplicationInfo(p, PackageManager.GET_DISABLED_COMPONENTS).let { !it.enabled }
            } catch (_: Exception) { false }
        }
        val msg = if (disabled.isNotEmpty())
            L.t("تطبيق إعدادات الجهاز معطّل. شغّله بالـ ADB:\n", "L'appli Paramètres est désactivée. Réactivez-la via ADB :\n", "The Settings app is disabled. Re-enable it with ADB:\n") +
                disabled.joinToString("\n") { "pm enable $it" }
        else L.t("صفحة الإعدادات غير موجودة في هذا الجهاز", "Page de paramètres introuvable sur cet appareil", "Settings page not found on this device")
        Ui.dialog(a).setMessage(msg).setPositiveButton("OK", null).show()
    }

    /** عنوان IP المحلي للجهاز (للاتصال بالـ ADB) */
    fun ip(): String? = try {
        // الأولوية: wlan0 ثم eth0 ثم أي واجهة محلية (192.168.x / 10.x)
        val ifs = NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
        val ordered = ifs.sortedBy { when { it.name.startsWith("wlan") -> 0; it.name.startsWith("eth") -> 1; else -> 2 } }
        ordered.flatMap { it.inetAddresses.toList() }
            .filter { it is Inet4Address && !it.isLoopbackAddress }
            .let { a -> a.firstOrNull { it.isSiteLocalAddress } ?: a.firstOrNull() }
            ?.hostAddress
    } catch (_: Exception) { null }
}
