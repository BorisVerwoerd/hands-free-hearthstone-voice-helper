package voice.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import voice.core.*
import voice.core.Target
import kotlin.math.hypot

@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class OverlayView(context: Context, private val moved: (Layout.Key, Float, Float) -> Unit, private val done: () -> Unit) : View(context) {
    class State(
        val planner: Planner, val layout: Layout, val labels: Boolean, val grid: Grid?, val dragFrom: Pt?,
        val adjusting: AdjustGroup?, val message: String,
    )

    var state: State? = null
        set(v) { field = v; invalidate() }

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp; color = 0xB0FFFFFF.toInt() }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE }
    private val origin = IntArray(2)
    private val doneBox = RectF()
    private var dragging: Layout.Key? = null

    override fun onDraw(c: Canvas) {
        val s = state ?: return
        // Gestures use whole-screen pixels; the overlay may start below a cutout.
        getLocationOnScreen(origin)
        c.translate(-origin[0].toFloat(), -origin[1].toFloat())
        when {
            s.adjusting != null -> drawAdjust(c, s, s.adjusting)
            s.grid != null -> drawGrid(c, s.grid)
            s.labels -> drawLabels(c, s)
        }
        s.dragFrom?.let { badge(c, it, "from", 0xFFC0392B.toInt(), 11f) }
        pill(c, s.message)
    }

    private fun drawLabels(c: Canvas, s: State) {
        val size = 11f
        for (n in 1..Layout.ROW) {
            badge(c, s.planner.at(Target.Enemy(n)), "$n", ENEMY, size)
            badge(c, s.planner.at(Target.Mine(n)), "$n", MINE, size)
        }
        for (n in 1..Layout.HAND) badge(c, s.planner.at(Target.Hand(n)), "$n", HAND, size)
    }

    private fun drawAdjust(c: Canvas, s: State, group: AdjustGroup) {
        when (group) {
            AdjustGroup.BOARD -> for (n in 1..Layout.ROW) { badge(c, s.planner.at(Target.Enemy(n)), "$n", ENEMY, 10f); badge(c, s.planner.at(Target.Mine(n)), "$n", MINE, 10f) }
            AdjustGroup.HAND -> for (n in 1..Layout.HAND) badge(c, s.planner.at(Target.Hand(n)), "$n", HAND, 10f)
            AdjustGroup.CHOICES -> for (n in 1..Layout.CHOICE) badge(c, s.planner.at(Target.Choice(n)), "$n", HAND, 10f)
            AdjustGroup.BUTTONS -> {}
        }
        for (k in Layout.Key.entries.filter { it.group == group }) {
            val p = s.planner.px(s.layout[k])
            fill.color = 0x60F1C40F; c.drawCircle(p.x, p.y, 22 * dp, fill)
            c.drawCircle(p.x, p.y, 22 * dp, line)
            ink.textSize = 11 * dp; ink.setShadowLayer(3 * dp, 0f, 0f, Color.BLACK)
            c.drawText(k.label, p.x, p.y - 26 * dp, ink)
            ink.clearShadowLayer()
        }
        doneBox.set(16 * dp, 60 * dp, 116 * dp, 108 * dp)
        fill.color = 0xFF1E8449.toInt(); c.drawRoundRect(doneBox, 10 * dp, 10 * dp, fill)
        ink.textSize = 15 * dp; c.drawText("FINISHED", doneBox.centerX(), doneBox.centerY() + 6 * dp, ink)
    }

    private fun drawGrid(c: Canvas, g: Grid) {
        val w = g.width / g.cols; val h = g.height / g.rows
        for (i in 0..g.cols) c.drawLine(g.left + i * w, g.top, g.left + i * w, g.top + g.height, line)
        for (i in 0..g.rows) c.drawLine(g.left, g.top + i * h, g.left + g.width, g.top + i * h, line)
        val size = (minOf(w, h) / dp * .45f).coerceIn(5f, 13f)
        for (n in 1..g.count) g.cell(n)?.let { badge(c, it.centre, "$n", GRID, size) }
        if (g.refined) { fill.color = Color.RED; c.drawCircle(g.centre.x, g.centre.y, 2 * dp, fill) }
    }

    private fun badge(c: Canvas, p: Pt, text: String, color: Int, size: Float) {
        ink.textSize = size * dp
        val r = maxOf(ink.measureText(text) / 2 + 3 * dp, size * .8f * dp)
        fill.color = color
        c.drawRoundRect(p.x - r, p.y - size * .8f * dp, p.x + r, p.y + size * .8f * dp, 6 * dp, 6 * dp, fill)
        c.drawText(text, p.x, p.y + size * .36f * dp, ink)
    }

    private fun pill(c: Canvas, text: String) {
        ink.textSize = 13 * dp
        val w = ink.measureText(text) + 24 * dp
        val left = 16 * dp
        fill.color = 0xC0101820.toInt()
        c.drawRoundRect(left, 16 * dp, left + w, 44 * dp, 14 * dp, 14 * dp, fill)
        c.drawText(text, left + w / 2, 35 * dp, ink)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val s = state ?: return false
        val group = s.adjusting ?: return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (doneBox.contains(e.rawX, e.rawY)) { done(); return true }
                dragging = Layout.Key.entries.filter { it.group == group }
                    .map { it to s.planner.px(s.layout[it]).let { p -> hypot(p.x - e.rawX, p.y - e.rawY) } }
                    .minBy { it.second }.takeIf { it.second < 48 * dp }?.first
            }
            MotionEvent.ACTION_MOVE -> dragging?.let { moved(it, e.rawX, e.rawY) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = null
        }
        return true
    }

    private companion object {
        val ENEMY = 0xD0A93226.toInt(); val MINE = 0xD01F5FA8.toInt(); val HAND = 0xD06C3483.toInt(); val GRID = 0xA0101820.toInt()
    }
}
