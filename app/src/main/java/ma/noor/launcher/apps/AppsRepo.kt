package ma.noor.launcher.apps

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

class AppEntry(
    val pkg: String,
    val label: String,
    val intent: Intent,
    val icon: Drawable?,
    val banner: Drawable?,
)

object AppsRepo {
    @Volatile
    var cache: List<AppEntry> = emptyList()
        private set
    private val exec = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun loadAsync(ctx: Context, cb: (List<AppEntry>) -> Unit) {
        val app = ctx.applicationContext
        exec.execute {
            val list = try { load(app) } catch (e: Exception) { cache }
            cache = list
            main.post { cb(list) }
        }
    }

    private fun load(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val map = LinkedHashMap<String, AppEntry>()
        fun add(category: String) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(query, 0)) {
                val ai = ri.activityInfo ?: continue
                val pkg = ai.packageName
                if (pkg == ctx.packageName || map.containsKey(pkg)) continue
                val launch = Intent(Intent.ACTION_MAIN).addCategory(category)
                    .setClassName(pkg, ai.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                val banner = try { ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm) } catch (e: Exception) { null }
                val icon = try { ri.loadIcon(pm) } catch (e: Exception) { null }
                map[pkg] = AppEntry(pkg, ri.loadLabel(pm).toString(), launch, icon, banner)
            }
        }
        add(Intent.CATEGORY_LEANBACK_LAUNCHER)
        add(Intent.CATEGORY_LAUNCHER)
        return map.values.sortedBy { it.label.lowercase() }
    }
}
