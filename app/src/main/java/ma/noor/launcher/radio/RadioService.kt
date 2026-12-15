package ma.noor.launcher.radio

import ma.noor.launcher.L

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import ma.noor.launcher.MainActivity
import ma.noor.launcher.Prefs
import ma.noor.launcher.R
import java.util.concurrent.Executors

/** خدمة تشغيل الإذاعة في الخلفية (تستمر حتى عند فتح تطبيقات أخرى). */
@OptIn(UnstableApi::class)
class RadioService : Service() {
    companion object {
        const val ACTION_PLAY = "ma.noor.launcher.PLAY"
        const val ACTION_STOP = "ma.noor.launcher.STOP"
        const val ACTION_TOGGLE = "ma.noor.launcher.TOGGLE"
        const val ACTION_NEXT = "ma.noor.launcher.NEXT"
        const val ACTION_PREV = "ma.noor.launcher.PREV"
        private const val CHANNEL = "radio"
        private const val NOTIF_ID = 7
    }

    private lateinit var player: ExoPlayer
    private lateinit var prefs: Prefs
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var current: Station? = null
    private var candidates = ArrayList<String>()
    private var candidateIndex = 0
    private var searched = false
    private var token = 0

    // وضع الأحزاب (قائمة سور متتالية)
    private var hizbReciter: String? = null
    private var hizbNow = 1
    private var baseIndex = 0
    private var pendingFraction = -1f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("NoorTvLauncher/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val st = current ?: return
                if (isPlaying) {
                    RadioState.set(st, RadioState.Status.PLAYING)
                    notifyFg(st.name, RadioState.detail.ifBlank { L.t("يُذاع الآن", "En direct", "Now playing") })
                } else if (!player.playWhenReady) {
                    RadioState.set(st, RadioState.Status.PAUSED)
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                val st = current ?: return
                if (state == Player.STATE_BUFFERING && player.playWhenReady) RadioState.set(st, RadioState.Status.LOADING)
                if (state == Player.STATE_READY && pendingFraction > 0f && player.duration > 0) {
                    val f = pendingFraction; pendingFraction = -1f
                    player.seekTo(player.currentMediaItemIndex, (player.duration * f).toLong())
                }
                if (state == Player.STATE_ENDED) {
                    if (hizbReciter != null) stopAll() // انتهى المصحف
                    else tryNext() // بث انقطع → إعادة المحاولة
                }
            }

            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                if (hizbReciter == null || item == null) return
                val surah = item.mediaId.toIntOrNull() ?: return
                val h = ma.noor.launcher.quran.Quran.hizbOfSurah(surah)
                if (h > hizbNow) hizbNow = h
                updateHizbState(surah)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (hizbReciter != null) hizbError() else tryNext()
            }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val st = RadioState.requested
                if (st == null) { stopAll(); return START_NOT_STICKY }
                notifyFg(st.name, L.t("جارٍ التحميل…", "Chargement…", "Loading…"))
                play(st)
            }
            ACTION_STOP -> stopAll()
            ACTION_TOGGLE -> if (current != null) {
                player.playWhenReady = !player.playWhenReady
                if (!player.playWhenReady) current?.let { RadioState.set(it, RadioState.Status.PAUSED) }
            }
            ACTION_NEXT -> hizbReciter?.let { startHizb(it, if (hizbNow >= 60) 1 else hizbNow + 1, 0) }
            ACTION_PREV -> hizbReciter?.let { startHizb(it, if (hizbNow <= 1) 60 else hizbNow - 1, 0) }
            else -> stopAll()
        }
        return START_NOT_STICKY
    }

    private fun play(st: Station) {
        token++
        hizbReciter = null
        val hz = ma.noor.launcher.quran.Quran.parse(st.url)
        if (hz != null) { startHizb(hz.first, hz.second, 0); return }
        current = st
        searched = false
        candidates = ArrayList(listOfNotNull(prefs.resolvedUrl(st.id), st.url).distinct())
        candidateIndex = -1
        RadioState.set(st, RadioState.Status.LOADING)
        tryNext()
    }

    /** يجرب الرابط التالي، ثم يبحث عن رابط محدّث في الدليل، ثم يعلن الفشل. */
    private fun tryNext() {
        val st = current ?: return
        candidateIndex++
        if (candidateIndex < candidates.size) { startUrl(candidates[candidateIndex]); return }
        if (!searched && st.search != null) {
            searched = true
            val tk = token
            RadioState.set(st, RadioState.Status.LOADING, L.t("جارٍ البحث عن رابط البث…", "Recherche du flux…", "Looking for the stream…"))
            io.execute {
                val u = RadioBrowser.findUrl(st)
                main.post {
                    if (tk != token) return@post
                    if (u == null || candidates.contains(u)) fail(st)
                    else {
                        prefs.setResolvedUrl(st.id, u)
                        candidates.add(u)
                        candidateIndex = candidates.size - 1
                        startUrl(u)
                    }
                }
            }
            return
        }
        fail(st)
    }

    /** تشغيل المصحف ابتداءً من بداية الحزب h ثم المتابعة سورةً بعد سورة */
    private fun startHizb(reciterId: String, h: Int, base: Int) {
        val Q = ma.noor.launcher.quran.Quran
        val r = Q.reciter(reciterId)
        token++
        hizbReciter = r.id
        hizbNow = h
        baseIndex = base
        val st = Q.station(r.id, h)
        current = st
        prefs.lastStation = st.toJson().toString()
        prefs.lastQuranStation = st.toJson().toString()
        val first = Q.HIZB[h - 1].first
        val items = (first..114).map { s ->
            MediaItem.Builder().setUri(Q.url(r.bases[base], s)).setMediaId(s.toString()).build()
        }
        pendingFraction = Q.startFraction(h)
        RadioState.set(st, RadioState.Status.LOADING)
        updateHizbState(first)
        player.stop()
        player.setMediaItems(items)
        player.prepare()
        player.playWhenReady = true
    }

    private fun updateHizbState(surah: Int) {
        val Q = ma.noor.launcher.quran.Quran
        val r = Q.reciter(hizbReciter ?: return)
        RadioState.detail = L.t("سورة ", "Sourate ", "Surah ") + Q.SURAH[(surah - 1).coerceIn(0, 113)]
        val st = Q.station(r.id, hizbNow)
        current = st
        prefs.lastStation = st.toJson().toString()
        RadioState.set(st, if (player.isPlaying) RadioState.Status.PLAYING else RadioState.Status.LOADING)
        if (player.isPlaying) notifyFg(st.name, RadioState.detail)
    }

    private fun hizbError() {
        val Q = ma.noor.launcher.quran.Quran
        val id = hizbReciter ?: return
        val r = Q.reciter(id)
        if (baseIndex + 1 < r.bases.size) startHizb(id, hizbNow, baseIndex + 1)
        else {
            hizbReciter = null
            current?.let { fail(it) }
        }
    }

    private fun startUrl(url: String) {
        player.stop()
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    private fun fail(st: Station) {
        prefs.setResolvedUrl(st.id, null)
        player.stop()
        RadioState.set(st, RadioState.Status.ERROR, L.t("تعذر تشغيل «", "Lecture impossible « ", "Couldn't play \"") + st.name + L.t("» — تحقق من الإنترنت أو جرّب إذاعة أخرى", " » — vérifiez Internet ou essayez une autre radio", "\" — check the Internet or try another radio"))
        current = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopAll() {
        token++
        current = null
        hizbReciter = null
        player.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notifyFg(title: String, text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, L.t("الإذاعة", "Radio", "Radio"), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, RadioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_radio)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(R.drawable.ic_stop, L.t("إيقاف", "Arrêter", "Stop"), stop)
            .build()
        ServiceCompat.startForeground(
            this, NOTIF_ID, n,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        )
    }

    override fun onDestroy() {
        token++
        player.release()
        io.shutdownNow()
        if (RadioState.isActive) RadioState.set(null, RadioState.Status.IDLE)
        super.onDestroy()
    }
}
