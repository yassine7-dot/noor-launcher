package ma.noor.launcher.radio


import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import ma.noor.launcher.Prefs
import java.util.concurrent.CopyOnWriteArraySet

/** حالة التشغيل المشتركة بين الواجهة والخدمة. */
object RadioState {
    enum class Status { IDLE, LOADING, PLAYING, ERROR }

    var station: Station? = null; private set
    var status = Status.IDLE; private set
    var message = ""; private set
    @Volatile var requested: Station? = null

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    val isActive get() = status == Status.LOADING || status == Status.PLAYING

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    fun set(st: Station?, s: Status, msg: String = "") {
        main.post {
            station = st; status = s; message = msg
            listeners.forEach { it() }
        }
    }

    fun play(ctx: Context, st: Station) {
        val p = Prefs(ctx)
        p.lastStation = st.toJson().toString()
        if (st.kind == Kind.QURAN || st.name.contains("قرآن") || st.name.contains("Quran", true)) {
            p.lastQuranStation = st.toJson().toString()
        }
        requested = st
        set(st, Status.LOADING)
        ContextCompat.startForegroundService(
            ctx, Intent(ctx, RadioService::class.java).setAction(RadioService.ACTION_PLAY)
        )
    }

    fun stop(ctx: Context) {
        if (status == Status.IDLE || status == Status.ERROR) { set(null, Status.IDLE); return }
        try {
            ctx.startService(Intent(ctx, RadioService::class.java).setAction(RadioService.ACTION_STOP))
        } catch (e: Exception) { }
        set(null, Status.IDLE)
    }
}
