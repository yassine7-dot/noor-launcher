package ma.noor.launcher.radio


import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import ma.noor.launcher.Prefs
import ma.noor.launcher.quran.Quran
import java.util.concurrent.CopyOnWriteArraySet

/** حالة التشغيل المشتركة بين الواجهة والخدمة. */
object RadioState {
    enum class Status { IDLE, LOADING, PLAYING, PAUSED, ERROR }

    var station: Station? = null; private set
    var status = Status.IDLE; private set
    var message = ""; private set
    /** تفاصيل إضافية (مثلاً اسم السورة الحالية) */
    @Volatile var detail = ""
    @Volatile var requested: Station? = null

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    val isActive get() = status == Status.LOADING || status == Status.PLAYING || status == Status.PAUSED

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    fun set(st: Station?, s: Status, msg: String = "") {
        main.post {
            station = st; status = s; message = msg
            if (st == null) detail = ""
            listeners.forEach { it() }
        }
    }

    fun play(ctx: Context, st0: Station) {
        // عنصر حزب من القائمة → محطة باسم القارئ
        val st = Quran.parse(st0.url)?.let { (r, h) -> Quran.station(r, h) } ?: st0
        val p = Prefs(ctx)
        p.lastStation = st.toJson().toString()
        if (st.kind == Kind.QURAN || st.name.contains("قرآن") || st.name.contains("Quran", true)) {
            p.lastQuranStation = st.toJson().toString()
        }
        requested = st
        detail = ""
        set(st, Status.LOADING)
        ContextCompat.startForegroundService(
            ctx, Intent(ctx, RadioService::class.java).setAction(RadioService.ACTION_PLAY)
        )
    }

    private fun send(ctx: Context, action: String) {
        try { ctx.startService(Intent(ctx, RadioService::class.java).setAction(action)) } catch (_: Exception) { }
    }

    fun togglePause(ctx: Context) { if (isActive) send(ctx, RadioService.ACTION_TOGGLE) }

    /** التالي/السابق: الحزب الموالي، أو الإذاعة الموالية في نفس القائمة */
    fun skip(ctx: Context, dir: Int) {
        val st = station ?: return
        if (Quran.parse(st.url) != null) { send(ctx, if (dir > 0) RadioService.ACTION_NEXT else RadioService.ACTION_PREV); return }
        val lists = listOf(StationRepo.QURAN, StationRepo.MOROCCO, StationRepo.custom(Prefs(ctx)),
            StationRepo.onlineMorocco ?: emptyList(), StationRepo.onlineQuran ?: emptyList())
        val list = lists.firstOrNull { l -> l.any { it.id == st.id } } ?: return
        val i = list.indexOfFirst { it.id == st.id }
        play(ctx, list[(i + dir + list.size) % list.size])
    }

    fun stop(ctx: Context) {
        if (status == Status.IDLE || status == Status.ERROR) { set(null, Status.IDLE); return }
        send(ctx, RadioService.ACTION_STOP)
        set(null, Status.IDLE)
    }
}
