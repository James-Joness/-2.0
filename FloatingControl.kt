package app.olenemer.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Small independent touch targets; the full-screen statistics layer remains non-touchable. */
class FloatingControl(
    context: Context,
    initialType: Type,
    private val onTap: () -> Unit
) : View(context) {
    enum class Type { PEOPLE, EYE }

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private var type: Type = initialType
    private var active = true

    init {
        isClickable = true
        contentDescription = if (type == Type.PEOPLE) "Показать или скрыть команды" else "Скрыть или показать оверлей"
        setOnClickListener { onTap() }
    }

    fun setActive(value: Boolean) { active = value; invalidate() }
    fun setType(value: Type) { type = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = width.coerceAtMost(height) * 0.48f
        paint.style = Paint.Style.FILL
        paint.color = if (active) 0xFF07111F.toInt() else 0xFF26313F.toInt()
        canvas.drawCircle(cx, cy, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.color = android.graphics.Color.WHITE
        paint.strokeWidth = 2.3f * density
        if (type == Type.PEOPLE) drawPeople(canvas, cx, cy) else drawEye(canvas, cx, cy)
    }

    private fun drawPeople(c: Canvas, x: Float, y: Float) {
        val d = density
        paint.style = Paint.Style.FILL
        c.drawCircle(x, y - 7*d, 4.2f*d, paint)
        c.drawCircle(x - 10*d, y - 4*d, 3.2f*d, paint)
        c.drawCircle(x + 10*d, y - 4*d, 3.2f*d, paint)
        paint.style = Paint.Style.STROKE
        val p = Path().apply {
            moveTo(x - 11*d, y + 10*d); quadTo(x - 11*d, y + 1*d, x, y + 1*d); quadTo(x + 11*d, y + 1*d, x + 11*d, y + 10*d)
            moveTo(x - 21*d, y + 8*d); quadTo(x - 21*d, y, x - 12*d, y + 1*d)
            moveTo(x + 21*d, y + 8*d); quadTo(x + 21*d, y, x + 12*d, y + 1*d)
        }
        c.drawPath(p, paint)
    }

    private fun drawEye(c: Canvas, x: Float, y: Float) {
        val d = density
        val eye = Path().apply {
            moveTo(x - 17*d, y)
            quadTo(x, y - 17*d, x + 17*d, y)
            quadTo(x, y + 17*d, x - 17*d, y)
            close()
        }
        c.drawPath(eye, paint)
        c.drawCircle(x, y, 5*d, paint)
        if (!active) {
            paint.strokeWidth = 3*d
            c.drawLine(x - 17*d, y + 17*d, x + 17*d, y - 17*d, paint)
        }
    }
}
