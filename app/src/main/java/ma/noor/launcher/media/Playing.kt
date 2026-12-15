package ma.noor.launcher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import ma.noor.launcher.L
import ma.noor.launcher.quran.Quran
import ma.noor.launcher.radio.RadioState

/** أي شيء يعمل الآن: إذاعاتنا/القرآن، أو تطبيق خارجي (Spotify، YouTube…) مع أزرار التحكم. */
object Playing {
    data class Item(
        val title: String,
        val sub: String,
        val app: String,
        val art: Bitmap?,
        val playing: Boolean,
        val ours: Boolean,
        val isQuran: Boolean,
        val controller: MediaController?,
    ) {
        val key get() = "$ours|$title|$sub|$playing"
    }

    private var lastArtKey = ""
    private var lastArt: Bitmap? = null

    fun current(ctx: Context): Item? {
        val st = RadioState.station
        if (RadioState.isActive && st != null) {
            val quran = Quran.parse(st.url) != null
            val sub = if (quran) RadioState.detail else st.subtitle
            return Item(st.name, sub, if (quran) L.t("القرآن الكريم", "Saint Coran", "Holy Quran") else L.t("الإذاعة", "Radio", "Radio"),
                if (quran) Quran.art(ctx, Quran.reciter(Quran.parse(st.url)!!.first)) else monogram(st.name, st.color), RadioState.status != RadioState.Status.PAUSED, true, quran, null)
        }
        val c = external(ctx) ?: return null
        val md = c.metadata ?: return null
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val app = try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
        } catch (_: Exception) { c.packageName }
        return Item(title, artist, app, art ?: monogram(app, 0xFF2A2A31.toInt()),
            c.playbackState?.state == PlaybackState.STATE_PLAYING, false, false, c)
    }

    /** جلسة تطبيق خارجي: التي تعمل أولاً، ثم آخر جلسة متوقفة مؤقتاً */
    private fun external(ctx: Context): MediaController? {
        if (!NowPlaying.hasAccess(ctx)) return null
        return try {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val list = msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java))
                .filter { it.packageName != ctx.packageName && it.metadata != null }
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        } catch (_: Exception) { null }
    }

    fun toggle(ctx: Context, it: Item) {
        if (it.ours) { RadioState.togglePause(ctx); return }
        val t = it.controller?.transportControls ?: return
        if (it.playing) t.pause() else t.play()
    }

    fun next(ctx: Context, it: Item) { if (it.ours) RadioState.skip(ctx, 1) else it.controller?.transportControls?.skipToNext() }
    fun prev(ctx: Context, it: Item) { if (it.ours) RadioState.skip(ctx, -1) else it.controller?.transportControls?.skipToPrevious() }

    fun stop(ctx: Context, it: Item) {
        if (it.ours) { RadioState.stop(ctx); return }
        val c = it.controller ?: return
        c.transportControls.pause()
        c.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP))
        c.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP))
    }

    /** صورة بالحرف الأول (للقارئ أو الإذاعة) */
    fun monogram(name: String, color: Int): Bitmap {
        val k = "$name|$color"
        if (k == lastArtKey) lastArt?.let { return it }
        val n = 160
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, n.toFloat(), n.toFloat(),
            lighten(color), color, android.graphics.Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, n.toFloat(), n.toFloat(), 26f, 26f, p)
        p.shader = null
        p.color = Color.WHITE
        p.textSize = 78f
        p.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        var t = name.trim()
        if (t.startsWith("ال") && t.length > 2) t = t.substring(2)
        val ch = t.firstOrNull { it.isLetterOrDigit() }?.toString() ?: "♪"
        val y = n / 2f - (p.descent() + p.ascent()) / 2f
        c.drawText(ch, n / 2f, y, p)
        lastArtKey = k; lastArt = b
        return b
    }

    private fun lighten(c: Int): Int {
        val r = (Color.red(c) + 255) / 2; val g = (Color.green(c) + 255) / 2; val bl = (Color.blue(c) + 255) / 2
        return Color.argb(255, (Color.red(c) * 0.5 + r * 0.5).toInt(), (Color.green(c) * 0.5 + g * 0.5).toInt(), (Color.blue(c) * 0.5 + bl * 0.5).toInt())
    }
}
