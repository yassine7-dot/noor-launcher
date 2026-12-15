package ma.noor.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import java.util.Locale

/** لغة الواجهة: العربية، الفرنسية أو الإنجليزية. */
object L {
    @Volatile var lang: String = "ar"
        private set

    val CODES = arrayOf("ar", "fr", "en")
    val NAMES = arrayOf("العربية", "Français", "English")

    fun init(ctx: Context) {
        lang = Prefs(ctx).language
        Locale.setDefault(locale())
    }

    /** ar-MA يستعمل الأرقام العادية 0-9 */
    fun locale(): Locale = when (lang) {
        "fr" -> Locale("fr", "MA")
        "en" -> Locale("en")
        else -> Locale("ar", "MA")
    }

    fun t(ar: String, fr: String, en: String): String = when (lang) {
        "fr" -> fr
        "en" -> en
        else -> ar
    }

    val isRtl get() = lang == "ar"
    fun dir() = if (isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

    /** يطبّق اللغة واتجاه الكتابة على شاشة (يُستدعى قبل setContentView). */
    @Suppress("DEPRECATION")
    fun apply(a: Activity) {
        val locale = locale()
        Locale.setDefault(locale)
        val res = a.resources
        val cfg = Configuration(res.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        // لون الواجهة: داكن (night) أو فاتح
        val night = Prefs(a).themeDark
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        res.updateConfiguration(cfg, res.displayMetrics)
        // الشاشات التي تستعمل AppTheme فقط (الشاشة الهادئة والأذان لها مظهرها الخاص)
        val th = try { a.packageManager.getActivityInfo(a.componentName, 0).themeResource } catch (_: Exception) { -1 }
        if (th == 0 || th == R.style.AppTheme) {
            a.setTheme(R.style.AppTheme)
            a.window.setBackgroundDrawable(androidx.core.content.ContextCompat.getDrawable(a, R.drawable.bg_main))
        }
        // اتجاه الكتابة: من اليمين لليسار للعربية، ومن اليسار لليمين للفرنسية والإنجليزية
        a.window.decorView.layoutDirection = dir()
    }

    /** تغيير اللغة يعيد تشغيل الواجهة حتى تتغير كل النصوص. */
    fun change(a: Activity, code: String) {
        if (code == lang) return
        Prefs(a).language = code
        a.startActivity(
            Intent(a, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        a.finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    /** أسماء المدن بالحروف اللاتينية */
    private val CITY = mapOf(
        "الدار البيضاء" to "Casablanca", "الرباط" to "Rabat", "سلا" to "Salé", "تمارة" to "Témara", "فاس" to "Fès",
        "مكناس" to "Meknès", "مراكش" to "Marrakech", "طنجة" to "Tanger", "تطوان" to "Tétouan", "أكادير" to "Agadir",
        "إنزكان" to "Inezgane", "وجدة" to "Oujda", "القنيطرة" to "Kénitra", "المحمدية" to "Mohammedia", "الجديدة" to "El Jadida",
        "آسفي" to "Safi", "الصويرة" to "Essaouira", "بني ملال" to "Béni Mellal", "خريبكة" to "Khouribga", "سطات" to "Settat",
        "برشيد" to "Berrechid", "الخميسات" to "Khémisset", "سيدي قاسم" to "Sidi Kacem", "سيدي سليمان" to "Sidi Slimane",
        "العرائش" to "Larache", "القصر الكبير" to "Ksar El Kébir", "أصيلة" to "Asilah", "شفشاون" to "Chefchaouen",
        "وزان" to "Ouezzane", "الحسيمة" to "Al Hoceïma", "الناظور" to "Nador", "بركان" to "Berkane", "تاوريرت" to "Taourirt",
        "تازة" to "Taza", "صفرو" to "Sefrou", "إفران" to "Ifrane", "أزرو" to "Azrou", "خنيفرة" to "Khénifra",
        "الفقيه بن صالح" to "Fquih Ben Salah", "قلعة السراغنة" to "El Kelâa des Sraghna", "ورزازات" to "Ouarzazate",
        "زاكورة" to "Zagora", "الراشيدية" to "Errachidia", "الريصاني" to "Rissani", "ميدلت" to "Midelt", "فكيك" to "Figuig",
        "بوعرفة" to "Bouarfa", "تارودانت" to "Taroudant", "تيزنيت" to "Tiznit", "سيدي إفني" to "Sidi Ifni", "كلميم" to "Guelmim",
        "طانطان" to "Tan-Tan", "طرفاية" to "Tarfaya", "العيون" to "Laâyoune", "بوجدور" to "Boujdour", "السمارة" to "Smara",
        "الداخلة" to "Dakhla", "مكة المكرمة" to "Mecca", "المدينة المنورة" to "Medina", "القدس" to "Jerusalem",
        "باريس" to "Paris", "بروكسل" to "Brussels", "أمستردام" to "Amsterdam", "مدريد" to "Madrid", "برشلونة" to "Barcelona",
        "ميلانو" to "Milan", "فرانكفورت" to "Frankfurt", "لندن" to "London", "مونتريال" to "Montréal", "الجزائر" to "Algiers",
        "تونس" to "Tunis", "القاهرة" to "Cairo", "دبي" to "Dubai", "الرياض" to "Riyadh", "الدوحة" to "Doha", "نواكشوط" to "Nouakchott",
        "موقعي" to "My location"
    )

    fun city(name: String): String = if (isRtl) name else CITY[name] ?: name
}
