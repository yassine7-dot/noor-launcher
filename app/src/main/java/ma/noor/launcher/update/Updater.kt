package ma.noor.launcher.update

import ma.noor.launcher.L

import android.app.Activity
import android.app.ProgressDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import ma.noor.launcher.Prefs
import ma.noor.launcher.Ui
import ma.noor.launcher.radio.RadioBrowser
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * تحديث تلقائي من GitHub Releases:
 * يبحث عن نسخة أحدث، يحمّلها، ثم يفتح شاشة التثبيت (يكفي الضغط على Install).
 */
object Updater {
    // النسخة الكاملة: آخر إصدار؛ النسخة الخفيفة: آخر إصدار يبدأ بـ lite-
    private val API = if (ma.noor.launcher.BuildConfig.LITE) "https://api.github.com/repos/yassine7-dot/noor-launcher/releases?per_page=20"
        else "https://api.github.com/repos/yassine7-dot/noor-launcher/releases/latest"
    private const val EVERY = 6 * 60 * 60 * 1000L
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false

    private class Release(val build: Int, val name: String, val apkUrl: String)

    fun currentBuild(a: Activity): Int = parseBuild(currentVersion(a))

    fun currentVersion(a: Activity): String = try {
        a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "0"
    } catch (_: Exception) { "0" }

    /** آخر رقم في النسخة: 1.1.7 → 7 */
    private fun parseBuild(v: String): Int =
        v.trim().removePrefix("v").split('.').lastOrNull()?.toIntOrNull() ?: 0

    /** فحص تلقائي (مرة كل 6 ساعات) عند فتح الواجهة. */
    fun autoCheck(a: Activity) {
        val p = Prefs(a)
        val now = System.currentTimeMillis()
        if (now - p.lastUpdateCheck < EVERY) return
        p.lastUpdateCheck = now
        check(a, manual = false)
    }

    fun check(a: Activity, manual: Boolean) {
        if (busy) return
        busy = true
        if (manual) Toast.makeText(a, L.t("جارٍ البحث عن تحديث…", "Recherche de mise à jour…", "Checking for updates…"), Toast.LENGTH_SHORT).show()
        thread {
            val rel = try {
                RadioBrowser.httpGet(API, 10000)?.let { txt ->
                    val o = if (!ma.noor.launcher.BuildConfig.LITE) JSONObject(txt) else {
                        val arr = org.json.JSONArray(txt)
                        (0 until arr.length()).map { arr.getJSONObject(it) }
                            .firstOrNull { it.optString("tag_name").startsWith("lite-") && !it.optBoolean("draft") }
                            ?: return@let null
                    }
                    val assets = o.optJSONArray("assets")
                    var url = ""
                    if (assets != null) for (i in 0 until assets.length()) {
                        val as_ = assets.getJSONObject(i)
                        if (as_.optString("name").endsWith(".apk")) { url = as_.optString("browser_download_url"); break }
                    }
                    val tag = o.optString("tag_name")
                    if (url.isEmpty()) null else Release(parseBuild(tag), tag, url)
                }
            } catch (_: Exception) { null }
            main.post {
                busy = false
                if (a.isFinishing) return@post
                when {
                    rel == null -> if (manual) Toast.makeText(a, L.t("تعذّر الاتصال بخادم التحديثات", "Serveur de mise à jour injoignable", "Couldn't reach the update server"), Toast.LENGTH_LONG).show()
                    rel.build > currentBuild(a) -> offer(a, rel)
                    manual -> Toast.makeText(a, L.t("لديك آخر نسخة", "Vous avez la dernière version", "You have the latest version") + " (${currentVersion(a)})", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun offer(a: Activity, rel: Release) {
        Ui.dialog(a).setTitle(L.t("تحديث جديد متوفر", "Nouvelle mise à jour disponible", "New update available"))
            .setMessage(L.t("النسخة الجديدة: ", "Nouvelle version : ", "New version: ") + rel.name.removePrefix("v") + "\n" + L.t("نسختك الحالية: ", "Votre version : ", "Your version: ") + currentVersion(a) + "\n\n" + L.t("سيتم التحميل ثم اضغط «Install» لإتمام التثبيت.", "Téléchargement puis appuyez sur « Install » pour terminer.", "It will download, then press \"Install\" to finish."))
            .setPositiveButton(L.t("تحديث الآن", "Mettre à jour", "Update now")) { _, _ ->
                downloadApk(a, rel.apkUrl, "NoorTvLauncher.apk", L.t("جارٍ تحميل التحديث…", "Téléchargement de la mise à jour…", "Downloading the update…"))
            }
            .setNegativeButton(L.t("لاحقاً", "Plus tard", "Later"), null)
            .show()
    }

    @Suppress("DEPRECATION")
    /** يحمّل ملف APK من رابط ثم يفتح شاشة التثبيت (للتحديث ولتطبيقات «جهّز جهازك»). */
    fun downloadApk(a: Activity, apkUrl: String, fileName: String, title: String, onDone: (() -> Unit)? = null) {
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(a, L.t("فعّل «السماح بتثبيت التطبيقات» لنور لانشر ثم ارجع واضغط تحديث", "Autorisez « Installer des applis » pour Noor Launcher puis revenez et appuyez sur Mettre à jour", "Allow \"Install apps\" for Noor Launcher, then come back and press Update"), Toast.LENGTH_LONG).show()
            try {
                a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.packageName)))
            } catch (_: Exception) { }
            return
        }
        val pd = ProgressDialog(a, android.R.style.Theme_Material_Dialog_Alert).apply {
            setTitle(title)
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            max = 100
            setCancelable(false)
            show()
        }
        thread {
            val dir = File(a.cacheDir, "updates").apply { mkdirs() }
            val out = File(dir, fileName)
            var ok = false
            try {
                var url = URL(apkUrl)
                var c: HttpURLConnection
                var hops = 0
                while (true) {
                    c = url.openConnection() as HttpURLConnection
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 15000
                    c.readTimeout = 30000
                    c.setRequestProperty("User-Agent", "NoorTvLauncher")
                    val code = c.responseCode
                    if (code in 300..399 && hops < 6) {
                        url = URL(url, c.getHeaderField("Location")); c.disconnect(); hops++; continue
                    }
                    break
                }
                if (c.responseCode in 200..299) {
                    val total = c.contentLength
                    c.inputStream.use { input ->
                        out.outputStream().use { o ->
                            val buf = ByteArray(32 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                o.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val pct = (done * 100 / total).toInt()
                                    main.post { pd.progress = pct }
                                }
                            }
                        }
                    }
                    ok = out.length() > 100_000
                }
                c.disconnect()
            } catch (_: Exception) { }
            main.post {
                try { pd.dismiss() } catch (_: Exception) { }
                if (!ok) {
                    Toast.makeText(a, L.t("فشل تحميل التحديث، حاول لاحقاً", "Échec du téléchargement, réessayez plus tard", "Download failed, try again later"), Toast.LENGTH_LONG).show()
                } else { install(a, out); onDone?.invoke() }
            }
        }
    }

    private fun install(a: Activity, apk: File) {
        try {
            val uri = FileProvider.getUriForFile(a, a.packageName + ".updates", apk)
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            a.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(a, L.t("تعذّر فتح شاشة التثبيت", "Impossible d'ouvrir l'installation", "Couldn't open the installer"), Toast.LENGTH_LONG).show()
        }
    }
}
