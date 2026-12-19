package ma.noor.launcher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
import ma.noor.launcher.apps.AppEntry
import ma.noor.launcher.radio.RadioBrowser
import ma.noor.launcher.update.Updater
import org.json.JSONObject
import kotlin.concurrent.thread

/**
 * تطبيقات مدمجة في «تطبيقاتك» (نور لايت): إذا لم تكن مثبّتة تظهر بطاقة «تثبيت»،
 * وبعد التثبيت تحل محلها بطاقة التطبيق الحقيقي.
 */
object Extras {
    class Extra(val id: String, val pkgs: List<String>, val name: String, val icon: Int)

    val ALL = listOf(
        Extra("get.cloudstream", listOf("com.lagradost.cloudstream3", "com.lagradost.cloudstream3.prerelease"), "CloudStream", R.drawable.ic_get_cloudstream),
        Extra("get.downloader", listOf("com.esaba.downloader"), "Downloader", R.drawable.ic_get_downloader),
    )

    private val main = Handler(Looper.getMainLooper())

    fun isPlaceholder(e: AppEntry) = e.pkg.startsWith("get.")

    fun placeholder(a: Activity, x: Extra) = AppEntry(
        x.id, x.name + " · " + L.t("تثبيت", "Installer", "Install"),
        Intent(), ContextCompat.getDrawable(a, x.icon), null,
    )

    fun install(a: Activity, id: String) {
        when (id) {
            "get.cloudstream" -> cloudStream(a)
            "get.downloader" -> store(a, "com.esaba.downloader")
        }
    }

    /** آخر إصدار رسمي من GitHub (recloudstream/cloudstream) */
    private fun cloudStream(a: Activity) {
        Toast.makeText(a, L.t("جارٍ البحث عن آخر نسخة من CloudStream…", "Recherche de la dernière version de CloudStream…", "Looking for the latest CloudStream…"), Toast.LENGTH_SHORT).show()
        thread {
            val url = try {
                RadioBrowser.httpGet("https://api.github.com/repos/recloudstream/cloudstream/releases/latest", 12000)?.let { txt ->
                    val arr = JSONObject(txt).optJSONArray("assets") ?: return@let null
                    val apks = (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optString("name").endsWith(".apk") }
                    (apks.firstOrNull { !it.optString("name").contains("debug", true) } ?: apks.firstOrNull())
                        ?.optString("browser_download_url")
                }
            } catch (_: Exception) { null }
            main.post {
                if (a.isFinishing) return@post
                if (url.isNullOrEmpty()) Toast.makeText(a, L.t("تعذّر الوصول إلى الخادم، تحقق من الإنترنت", "Serveur injoignable, vérifiez Internet", "Couldn't reach the server, check the Internet"), Toast.LENGTH_LONG).show()
                else Updater.downloadApk(a, url, "CloudStream.apk", L.t("جارٍ تحميل CloudStream…", "Téléchargement de CloudStream…", "Downloading CloudStream…"))
            }
        }
    }

    /** Downloader ليس له ملف APK رسمي مباشر: نفتحه في Google Play */
    private fun store(a: Activity, pkg: String) {
        for (u in listOf("market://details?id=$pkg", "https://play.google.com/store/apps/details?id=$pkg")) {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (i.resolveActivity(a.packageManager) != null) { a.startActivity(i); return }
        }
        Toast.makeText(a, L.t("متجر Google Play غير موجود في هذا الجهاز", "Google Play n'est pas disponible sur cet appareil", "Google Play isn't available on this device"), Toast.LENGTH_LONG).show()
    }
}
