package ma.noor.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ma.noor.launcher.apps.AppAdapter
import ma.noor.launcher.apps.AppEntry
import ma.noor.launcher.apps.AppsRepo

/** شاشة كل التطبيقات، أو (في وضع الاختيار) اختيار تطبيقات الشاشة الرئيسية. */
class AppsActivity : Activity() {
    companion object {
        private const val EXTRA_PICK = "pick"
        fun pick(ctx: Context) = ctx.startActivity(Intent(ctx, AppsActivity::class.java).putExtra(EXTRA_PICK, true))
    }

    private lateinit var adapter: AppAdapter
    private lateinit var prefs: Prefs
    private lateinit var hint: TextView
    private var pickMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.apply(this)
        setContentView(R.layout.activity_apps)
        prefs = Prefs(this)
        pickMode = intent.getBooleanExtra(EXTRA_PICK, false)
        hint = findViewById(R.id.hint)

        val rv = findViewById<RecyclerView>(R.id.grid)
        rv.layoutManager = GridLayoutManager(this, 6)
        rv.setHasFixedSize(true)
        rv.itemAnimator = null

        adapter = if (pickMode) {
            findViewById<TextView>(R.id.title).text = L.t("اختر تطبيقات الشاشة الرئيسية", "Choisir les applications de l'accueil", "Choose home screen apps")
            // أول مرة: نبدأ من التطبيقات المعروضة حالياً
            if (prefs.favorites.isEmpty()) prefs.favorites = AppsRepo.cache.take(14).map { it.pkg }
            AppAdapter(true, ::toggle, { Ui.appMenu(this, it) { refresh() } }, { prefs.favorites.contains(it.pkg) })
        } else {
            AppAdapter(true, { Ui.launch(this, it) }, { Ui.appMenu(this, it) { refresh() } })
        }
        rv.adapter = adapter
        adapter.items = sorted(AppsRepo.cache)
        updateHint()
        rv.post { rv.getChildAt(0)?.requestFocus() }
    }

    override fun onResume() {
        super.onResume()
        AppsRepo.loadAsync(this) { if (it.size != adapter.items.size) adapter.items = sorted(it) }
    }

    /** في وضع الاختيار: التطبيقات المختارة أولاً بنفس ترتيب الشاشة الرئيسية */
    private fun sorted(all: List<AppEntry>): List<AppEntry> {
        if (!pickMode) return all
        val favs = prefs.favorites
        return favs.mapNotNull { f -> all.firstOrNull { it.pkg == f } } + all.filter { it.pkg !in favs }
    }

    private fun toggle(e: AppEntry) {
        val favs = prefs.favorites.toMutableList()
        if (!favs.remove(e.pkg)) favs += e.pkg
        prefs.favorites = favs
        refresh()
    }

    private fun refresh() {
        adapter.notifyItemRangeChanged(0, adapter.itemCount)
        updateHint()
    }

    private fun updateHint() {
        hint.text = if (pickMode)
            L.t("اضغط OK لإضافة ✓ أو إزالة التطبيق • المختار: ", "OK pour ajouter ✓ ou retirer • Choisies : ", "Press OK to add ✓ or remove • Selected: ") + prefs.favorites.size + L.t(" • زر الرجوع للانتهاء", " • Retour pour terminer", " • Back when done")
        else L.t("اضغط مطوّلاً على OK أو زر القائمة لإضافة تطبيق إلى الشاشة الرئيسية", "Appui long sur OK ou touche Menu pour ajouter une application à l'accueil", "Long-press OK or the Menu key to add an app to the home screen")
    }
}
