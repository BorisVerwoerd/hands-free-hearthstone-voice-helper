package voice.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.graphics.Path
import voice.core.Move
import voice.core.Pt

/** One virtual finger. Long movements are sent as a chain of strokes that continue each other, so the finger never lifts in between. */
class Finger(private val service: AccessibilityService, private val failed: () -> Unit) {
    private class Step(val from: Pt, val to: Pt, val ms: Long)

    var busy = false; private set
    private var holding: Pt? = null
    private var releaseWanted = false
    private var heldMs = 0L
    val isHolding get() = holding != null

    fun perform(m: Move): Boolean {
        if (busy) return false
        when (m) {
            is Move.Tap -> run(listOf(Step(m.at, m.at, 70)))
            is Move.Drag -> {
                val steps = mutableListOf(Step(m.path[0], m.path[0], 150))
                m.path.zipWithNext { a, b -> steps += Step(a, b, 260) }
                steps += Step(m.path.last(), m.path.last(), 150)
                run(steps)
            }
            is Move.Hold -> { holding = m.at; releaseWanted = false; heldMs = 0; run(listOf(Step(m.at, m.at, HOLD_STEP))) }
        }
        return true
    }

    fun release() { releaseWanted = true }

    private fun run(steps: List<Step>) { busy = true; next(steps, 0, null) }

    private fun next(steps: List<Step>, i: Int, previous: StrokeDescription?) {
        val hold = holding
        val step: Step
        val last: Boolean
        if (hold != null) {
            // Android cancels a continued stroke that produces no movement at all, so wiggle one pixel to and fro.
            val near = Pt(hold.x + 1, hold.y)
            step = if (i % 2 == 0) Step(hold, near, HOLD_STEP) else Step(near, hold, HOLD_STEP)
            heldMs += HOLD_STEP
            last = releaseWanted || heldMs >= HOLD_MAX
        } else {
            step = steps.getOrNull(i) ?: return finish()
            last = i == steps.lastIndex
        }
        val path = Path().apply { moveTo(step.from.x, step.from.y); if (step.to != step.from) lineTo(step.to.x, step.to.y) }
        val stroke = previous?.continueStroke(path, 0, step.ms, !last) ?: StrokeDescription(path, 0, step.ms, !last)
        val ok = service.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { if (last) finish() else next(steps, i + 1, stroke) }
            // Happens when a real finger touches the screen: the person takes over.
            override fun onCancelled(g: GestureDescription?) { finish(); failed() }
        }, null)
        if (!ok) { finish(); failed() }
    }

    private fun finish() { busy = false; holding = null }

    private companion object { const val HOLD_STEP = 300L; const val HOLD_MAX = 45_000L }
}
