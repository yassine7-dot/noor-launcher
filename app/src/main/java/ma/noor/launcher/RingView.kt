package ma.noor.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/** حلقة تقدّم رقيقة (الوقت المتبقي للصلاة القادمة) */
class RingView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var progress = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val d = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d; color = 0x2BFFFFFF }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d; color = 0xFFF3D38B.toInt(); strokeCap = Paint.Cap.ROUND }
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val p = bar.strokeWidth
        r.set(p, p, width - p, height - p)
        c.drawOval(r, track)
        c.drawArc(r, -90f, 360f * progress, false, bar)
    }
}
