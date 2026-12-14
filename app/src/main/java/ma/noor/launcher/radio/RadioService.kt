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
                    notifyFg(st.name, L.t("يُذاع الآن", "En direct", "Now playing"))
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                val st = current ?: return
                if (state == Player.STATE_BUFFERING) RadioState.set(st, RadioState.Status.LOADING)
                if (state == Player.STATE_ENDED) tryNext() // بث انقطع → إعادة المحاولة
            }

            override fun onPlayerError(error: PlaybackException) { tryNext() }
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
            else -> stopAll()
        }
        return START_NOT_STICKY
    }

    private fun play(st: Station) {
        token++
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
