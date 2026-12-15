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
    val DAYS = arrayOf(L.t("الأحد", "Dimanche", "Sunday"), L.t("الإثنين", "Lundi", "Monday"), L.t("الثلاثاء", "Mardi", "Tuesday"), L.t("الأربعاء", "Mercredi", "Wednesday"), L.t("الخميس", "Jeudi", "Thursday"), L.t("الجمعة", "Vendredi", "Friday"), L.t("السبت", "Samedi", "Saturday"))
    // أسماء الشهور كما تُستعمل في المغرب
    val MONTHS = arrayOf(
        L.t("يناير", "janvier", "January"), L.t("فبراير", "février", "February"), L.t("مارس", "mars", "March"), L.t("أبريل", "avril", "April"), L.t("ماي", "mai", "May"), L.t("يونيو", "juin", "June"),
        L.t("يوليوز", "juillet", "July"), L.t("غشت", "août", "August"), L.t("شتنبر", "septembre", "September"), L.t("أكتوبر", "octobre", "October"), L.t("نونبر", "novembre", "November"), L.t("دجنبر", "décembre", "December")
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
        AlertDialog.Builder(ctx, if (Prefs(ctx).themeDark) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)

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
            Toast.makeText(a, L.t("تعذر فتح التطبيق", "Impossible d'ouvrir l'application", "Couldn't open the app"), Toast.LENGTH_SHORT).show()
        }
    }

    /** قائمة خيارات التطبيق (إضافة/إزالة من الرئيسية، معلومات، إلغاء التثبيت) */
    fun appMenu(a: Activity, e: AppEntry, onChanged: () -> Unit) {
        val prefs = Prefs(a)
        val favs = prefs.favorites.toMutableList()
        val isFav = favs.contains(e.pkg)
        val items = mutableListOf(
            if (isFav) L.t("إزالة من الشاشة الرئيسية", "Retirer de l'accueil", "Remove from home screen") else L.t("إضافة إلى الشاشة الرئيسية", "Ajouter à l'accueil", "Add to home screen")
        )
        if (isFav) { items += L.t("تحريك لليمين", "Déplacer à droite", "Move right"); items += L.t("تحريك لليسار", "Déplacer à gauche", "Move left") }
        items += L.t("معلومات التطبيق", "Infos de l'application", "App info")
        items += L.t("إلغاء التثبيت", "Désinstaller", "Uninstall")
        dialog(a).setTitle(e.label).setItems(items.toTypedArray()) { _, which ->
            when (items[which]) {
                L.t("إضافة إلى الشاشة الرئيسية", "Ajouter à l'accueil", "Add to home screen") -> { favs += e.pkg; prefs.favorites = favs; onChanged() }
                L.t("إزالة من الشاشة الرئيسية", "Retirer de l'accueil", "Remove from home screen") -> { favs -= e.pkg; prefs.favorites = favs; onChanged() }
                L.t("تحريك لليمين", "Déplacer à droite", "Move right"), L.t("تحريك لليسار", "Déplacer à gauche", "Move left") -> {
                    val i = favs.indexOf(e.pkg)
                    val j = if (items[which] == L.t("تحريك لليمين", "Déplacer à droite", "Move right")) i - 1 else i + 1
                    if (j in favs.indices) { favs[i] = favs[j]; favs[j] = e.pkg; prefs.favorites = favs; onChanged() }
                }
                L.t("معلومات التطبيق", "Infos de l'application", "App info") -> safeStart(a, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.pkg}")))
                L.t("إلغاء التثبيت", "Désinstaller", "Uninstall") -> safeStart(a, Intent(Intent.ACTION_DELETE, Uri.parse("package:${e.pkg}")))
            }
        }.show()
    }

    fun safeStart(a: Activity, i: Intent) {
        try { a.startActivity(i) } catch (ex: Exception) {
            Toast.makeText(a, L.t("غير متاح على هذا الجهاز", "Non disponible sur cet appareil", "Not available on this device"), Toast.LENGTH_SHORT).show()
        }
    }
}
