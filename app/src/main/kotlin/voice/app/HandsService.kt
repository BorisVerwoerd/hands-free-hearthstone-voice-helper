package voice.app

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import voice.core.*

/** Turns recognised commands into labels and finger movements. Does nothing unless Hearthstone is in front. */
class HandsService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private lateinit var view: OverlayView
    private lateinit var params: LayoutParams
    private lateinit var finger: Finger
    private val main = Handler(Looper.getMainLooper())

    private var layout = Layout()
    private var size = Point()
    private var front: String? = null
    private var paused = false
    private var labels = true
    private var grid: Grid? = null
    private var dragFrom: Pt? = null
    private var adjusting: AdjustGroup? = null
    private var endTurnUntil = 0L
    private var message = ""

    private val recheck = Runnable { refresh() }

    private val planner get() = Planner(layout, size.x, size.y)

    override fun onServiceConnected() {
        wm = getSystemService(WindowManager::class.java)
        finger = Finger(this) { say("Move interrupted") }
        layout = Prefs.layout(this)
        measure()
        view = OverlayView(this, { key, x, y -> layout = layout.with(key, planner.fromPx(x, y)); refresh() }, ::doneAdjusting)
        params = LayoutParams(
            LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 30) { layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; fitInsetsTypes = 0 }
            else if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(view, params)
        instance = this
        ListenService.onChange?.invoke()
        refresh()
    }

    private fun measure() {
        if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { size = Point(it.width(), it.height()) }
        else @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(size)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        val ownOverlay = pkg == packageName && e.className != MainActivity::class.java.name
        if (ownOverlay || pkg == "com.android.systemui" || pkg == "android") {
            // A pop-up came or went: check again whether the game is still in front.
            main.removeCallbacks(recheck); main.postDelayed(recheck, 400)
            return
        }
        front = pkg
        if (pkg != GAME) { finger.release(); grid = null; dragFrom = null; endTurnUntil = 0; if (adjusting != null) doneAdjusting() }
        refresh()
    }

    override fun onInterrupt() {}

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        measure(); grid = null; dragFrom = null; refresh()
    }

    override fun onDestroy() {
        instance = null
        main.removeCallbacksAndMessages(null)
        if (::view.isInitialized) wm.removeView(view)
        super.onDestroy()
    }

    private fun gameInFront() = (rootInActiveWindow?.packageName?.toString() ?: front) == GAME && size.x > size.y

    fun reloadLayout() { layout = Prefs.layout(this); refresh() }

    fun say(s: String) { message = s; refresh() }

    fun heard(text: String, sure: Boolean) = main.post {
        val c = Parser.parse(text)
        when {
            c == Command.Do(Simple.RESUME) -> { paused = false; say("Listening") }
            paused || !gameInFront() -> {}
            c == null -> { if ("[unk]" !in text) say("? $text") }
            !sure -> say("Not sure I heard: $text")
            else -> { say(text); run(c) }
        }
    }.let {}

    private fun run(c: Command) {
        val what = (c as? Command.Do)?.what
        val endPending = System.currentTimeMillis() < endTurnUntil
        endTurnUntil = 0

        // While something is held open, "close" lets go. Any other command waits for that.
        if (finger.isHolding) {
            if (what == Simple.CLOSE) finger.release() else say("Say \"close\" first")
            return
        }
        if (adjusting != null && c !is Command.Adjust) {
            if (what == Simple.DONE || what == Simple.CLOSE) doneAdjusting() else say("Say \"finished\" when the dots are right")
            return
        }
        when (what) {
            Simple.PAUSE -> { paused = true; grid = null; dragFrom = null; return say("Paused – say \"start listening\"") }
            Simple.SHOW -> { labels = true; return refresh() }
            Simple.HIDE -> { labels = false; return refresh() }
            Simple.GRID -> { dragFrom = null; grid = fullGrid(); return refresh() }
            Simple.TAP_POINT -> return point { Move.Tap(it) }
            Simple.HOLD_POINT -> return point { Move.Hold(it) }
            Simple.DRAG_POINT -> return dragPoint()
            Simple.DONE -> { grid = null; dragFrom = null; return refresh() }
            Simple.YES -> return if (endPending) act(Command.Do(Simple.END_TURN)) else say("Nothing to confirm")
            Simple.CLOSE -> if (grid != null || endPending) { grid = null; dragFrom = null; return say("Cancelled") }
            Simple.END_TURN -> if (Prefs.confirmEndTurn(this)) {
                endTurnUntil = System.currentTimeMillis() + 8000
                return say("End turn? Say \"yes\"")
            }
            else -> {}
        }
        when (c) {
            is Command.Number -> {
                val g = grid ?: return say("Say \"squares\" first")
                grid = g.cell(c.n) ?: return say("No square ${c.n}")
                refresh()
            }
            is Command.Adjust -> { adjusting = c.group; grid = null; touchable(true); say("Drag the dots, then say \"finished\"") }
            else -> { grid = null; dragFrom = null; act(c) }
        }
    }

    private fun act(c: Command) { planner.plan(c)?.let(::move) }

    private fun move(m: Move) { if (!finger.perform(m)) say("Still busy, say it again"); refresh() }

    private fun fullGrid() = Grid(0f, 0f, size.x.toFloat(), size.y.toFloat())

    private fun point(make: (Pt) -> Move) {
        val g = grid?.takeIf { it.refined } ?: return say("Say \"squares\" and a number first")
        val from = dragFrom
        grid = null; dragFrom = null
        move(if (from != null) Move.Drag(listOf(from, g.centre)) else make(g.centre))
    }

    private fun dragPoint() {
        val g = grid?.takeIf { it.refined } ?: return say("Say \"squares\" and a number first")
        if (dragFrom != null) return point { Move.Tap(it) }
        dragFrom = g.centre
        grid = fullGrid()
        say("Drag to where? Say a number, then \"drag\"")
    }

    private fun doneAdjusting() {
        adjusting = null
        Prefs.saveLayout(this, layout)
        touchable(false)
        say("Saved")
    }

    private fun touchable(on: Boolean) {
        params.flags = if (on) params.flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv() else params.flags or LayoutParams.FLAG_NOT_TOUCHABLE
        wm.updateViewLayout(view, params)
    }

    fun refresh() {
        if (!::view.isInitialized) return
        view.state = if (!gameInFront()) null else OverlayView.State(
            planner, layout, labels && !paused, grid, dragFrom, adjusting,
            if (!ListenService.running) "Not listening – start it in the app" else message.ifEmpty { "Listening" },
        )
    }

    companion object {
        const val GAME = "com.blizzard.wtcg.hearthstone"
        var instance: HandsService? = null; private set
    }
}
