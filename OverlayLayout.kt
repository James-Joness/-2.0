package app.olenemer.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import app.olenemer.data.OverlayConfig
import app.olenemer.data.Palette
import app.olenemer.data.PlayerStats
import app.olenemer.data.RosterEntry

enum class OverlayMode { HIDDEN, LOADING, BATTLE }

/**
 * Полноэкранный прозрачный слой. Все позиции заданы долями экрана (замерено по скриншотам
 * 2404x1080), поэтому масштабируется на любое разрешение.
 */
class OverlayLayout(context: Context) : ViewGroup(context) {

    private class Slot(
        val root: View,
        val nick: TextView?,
        val stats: TextView,
        val left: Boolean,
        val index: Int
    )

    private val slots = mutableListOf<Slot>()
    private var mode = OverlayMode.LOADING
    private var withNick = false
    private var currentConfig: OverlayConfig = OverlayConfig(OverlayConfig.defaultItems())

    fun render(
        mode: OverlayMode,
        allies: List<RosterEntry>,
        enemies: List<RosterEntry>,
        cfg: OverlayConfig
    ) {
        removeAllViews()
        slots.clear()
        this.mode = mode
        currentConfig = cfg
        withNick = if (mode == OverlayMode.BATTLE) cfg.nickInBattle else cfg.nickOnLoading
        allies.forEachIndexed { i, e -> addSlot(e, true, i, cfg) }
        enemies.forEachIndexed { i, e -> addSlot(e, false, i, cfg) }
        requestLayout()
    }

    private fun addSlot(e: RosterEntry, left: Boolean, index: Int, cfg: OverlayConfig) {
        val d = resources.displayMetrics.density

        val nick = if (withNick) TextView(context).apply {
            text = if (cfg.clanTag && e.clan != null) "[${e.clan}] ${e.nick}" else e.nick
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        } else null

        val stats = TextView(context).apply {
            text = buildStats(e.stats, cfg)
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            setHorizontallyScrolling(true)
        }

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            nick?.let { addView(it) }
            addView(stats)
        }

        val bar = View(context).apply {
            setBackgroundColor(if (left) 0xFF1685FF.toInt() else 0xFFFF626D.toInt())
        }
        val barLp = LinearLayout.LayoutParams((3 * d).toInt(), LayoutParams.MATCH_PARENT).apply {
            topMargin = (7 * d).toInt(); bottomMargin = (7 * d).toInt()
        }
        val colLp = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
            leftMargin = (8 * d).toInt(); rightMargin = (8 * d).toInt()
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(0xE6101722.toInt())
                cornerRadius = 14 * d
            }
            setPadding((6 * d).toInt(), 0, (6 * d).toInt(), 0)
            if (left) { addView(bar, barLp); addView(column, colLp) }
            else { addView(column, colLp); addView(bar, barLp) }
        }

        addView(root)
        slots.add(Slot(root, nick, stats, left, index))
    }

    private fun pillW(w: Int) =
        if (mode == OverlayMode.LOADING) (0.140f * w).toInt() else (0.122f * w).toInt()

    private fun pillH(h: Int) = when {
        mode == OverlayMode.LOADING && !withNick -> (0.050f * h).toInt()
        mode == OverlayMode.LOADING -> (0.062f * h).toInt()
        withNick -> (0.062f * h).toInt()
        else -> (0.050f * h).toInt()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val pw = pillW(w)
        val ph = pillH(h)
        for (s in slots) {
            s.stats.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * 0.027f)
            s.nick?.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * 0.025f)
            s.root.measure(
                MeasureSpec.makeMeasureSpec(pw, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(ph, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        val pw = pillW(w)
        val ph = pillH(h)
        val cfg = currentConfig
        for (s in slots) {
            val x: Int
            val y: Int
            if (mode == OverlayMode.LOADING) {
                // Напротив строк таблицы на экране загрузки (фото 3)
                x = if (s.left) (0.006f * w).toInt() else w - (0.006f * w).toInt() - pw
                y = ((0.4065f + 0.0653f * s.index) * h - ph / 2f).toInt()
            } else {
                // Пользовательские позиции команд; значения по умолчанию — левый и правый края.
                val teamX = if (s.left) cfg.alliesX else cfg.enemiesX
                val teamY = if (s.left) cfg.alliesY else cfg.enemiesY
                x = ((w - pw).coerceAtLeast(0) * teamX.coerceIn(0f, 1f)).toInt()
                val maxY = (h - (ph + 0.0667f * h * 6f)).coerceAtLeast(0f)
                y = (maxY * teamY.coerceIn(0f, 1f)).toInt() + (0.0667f * h * s.index).toInt()
            }
            s.root.layout(x, y, x + pw, y + ph)
        }
    }
}

internal fun buildStats(p: PlayerStats?, cfg: OverlayConfig): CharSequence {
    val sb = SpannableStringBuilder()
    if (p == null) {
        sb.append("?")
        sb.setSpan(ForegroundColorSpan(Palette.GRAY), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb
    }
    for (m in cfg.enabledMetrics) {
        if (sb.isNotEmpty()) sb.append("\u2002")
        if (cfg.labels) {
            val s0 = sb.length
            sb.append(m.label).append(' ')
            sb.setSpan(ForegroundColorSpan(Palette.GRAY), s0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val s1 = sb.length
        sb.append(m.format(p))
        val color = if (cfg.colors && m.scale != null) m.scale.color(m.value(p)) else Palette.WHITE
        sb.setSpan(ForegroundColorSpan(color), s1, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return sb
}
