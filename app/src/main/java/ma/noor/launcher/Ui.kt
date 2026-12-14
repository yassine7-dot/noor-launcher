package ma.noor.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.Toast
import ma.noor.launcher.apps.AppEntry
import java.util.Calendar
import java.util.Locale

object Ui {
    val DAYS = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    // أسماء الشهور كما تُستعمل في المغرب
    val MONTHS = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "ماي", "يونيو",
        "يوليوز", "غشت", "شتنبر", "أكتوبر", "نونبر", "دجنبر"
    )

    /** تكبير سلس للعنصر عند التركيز عليه بالريموت */
    fun zoom(v: View, scale: Float = 1.07f) {
        v.setOnFocusChangeListener { view, has ->
            view.animate().scaleX(if (has) scale else 1f).scaleY(if (has) scale else 1f)
                .translationZ(if (has) 18f else 0f).setDuration(160)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
    }

    fun dialog(ctx: Context): AlertDialog.Builder =
        AlertDialog.Builder(ctx, android.R.style.Theme_Material_Dialog_Alert)

    fun fmtTime(ms: Long, use24h: Boolean): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        val h = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        return if (use24h) String.format(Locale.US, "%02d:%02d", h, m)
        else String.format(Locale.US, "%d:%02d", if (h % 12 == 0) 12 else h % 12, m)
    }

    fun fmtDuration(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
    }

    fun launch(a: Activity, e: AppEntry) {
        try {
            a.startActivity(e.intent)
        } catch (ex: Exception) {
            Toast.makeText(a, "تعذر فتح التطبيق", Toast.LENGTH_SHORT).show()
        }
    }

    /** قائمة خيارات التطبيق (إضافة/إزالة من الرئيسية، معلومات، إلغاء التثبيت) */
    fun appMenu(a: Activity, e: AppEntry, onChanged: () -> Unit) {
        val prefs = Prefs(a)
        val favs = prefs.favorites.toMutableList()
        val isFav = favs.contains(e.pkg)
        val items = mutableListOf(
            if (isFav) "إزالة من الشاشة الرئيسية" else "إضافة إلى الشاشة الرئيسية"
        )
        if (isFav) { items += "تحريك لليمين"; items += "تحريك لليسار" }
        items += "معلومات التطبيق"
        items += "إلغاء التثبيت"
        dialog(a).setTitle(e.label).setItems(items.toTypedArray()) { _, which ->
            when (items[which]) {
                "إضافة إلى الشاشة الرئيسية" -> { favs += e.pkg; prefs.favorites = favs; onChanged() }
                "إزالة من الشاشة الرئيسية" -> { favs -= e.pkg; prefs.favorites = favs; onChanged() }
                "تحريك لليمين", "تحريك لليسار" -> {
                    val i = favs.indexOf(e.pkg)
                    val j = if (items[which] == "تحريك لليمين") i - 1 else i + 1
                    if (j in favs.indices) { favs[i] = favs[j]; favs[j] = e.pkg; prefs.favorites = favs; onChanged() }
                }
                "معلومات التطبيق" -> safeStart(a, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.pkg}")))
                "إلغاء التثبيت" -> safeStart(a, Intent(Intent.ACTION_DELETE, Uri.parse("package:${e.pkg}")))
            }
        }.show()
    }

    fun safeStart(a: Activity, i: Intent) {
        try { a.startActivity(i) } catch (ex: Exception) {
            Toast.makeText(a, "غير متاح على هذا الجهاز", Toast.LENGTH_SHORT).show()
        }
    }
}
