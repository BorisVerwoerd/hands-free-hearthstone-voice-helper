package voice.core

/** Finger movements in pixels. */
sealed interface Move {
    data class Tap(val at: Pt) : Move
    /** Finger stays down until told to stop. */
    data class Hold(val at: Pt) : Move
    data class Drag(val path: List<Pt>) : Move
}

/** One spoken command gives exactly one finger movement. Nothing here decides what to play. */
class Planner(private val layout: Layout, private val width: Int, private val height: Int) {
    fun px(p: Pt) = Pt(
        (width / 2f + p.x * height).coerceIn(1f, width - 2f),
        (p.y * height).coerceIn(1f, height - 2f),
    )
    fun fromPx(x: Float, y: Float) = Pt((x - width / 2f) / height, y / height)
    fun at(t: Target) = px(layout.at(t))

    fun plan(c: Command): Move? = when (c) {
        is Command.Play -> {
            val from = at(Target.Hand(c.hand))
            // Straight up first: moving sideways inside the hand would slide on to another card.
            val lifted = Pt(from.x, px(Pt(0f, layout.at(Target.Mine(1)).y)).y)
            Move.Drag(listOf(from, lifted, c.on?.let(::at) ?: px(layout.boardMiddle)))
        }
        is Command.Attack -> Move.Drag(listOf(at(c.from), at(c.to)))
        is Command.HeroPower -> if (c.on == null) Move.Tap(at(Target.Power)) else Move.Drag(listOf(at(Target.Power), at(c.on)))
        is Command.Tap -> Move.Tap(at(c.target))
        is Command.Read -> Move.Hold(at(c.target))
        is Command.Do -> when (c.what) {
            Simple.END_TURN -> tap(Layout.Key.END)
            Simple.OPEN_HAND -> tap(Layout.Key.OPEN)
            Simple.CONFIRM -> tap(Layout.Key.CONFIRM)
            Simple.CLOSE -> tap(Layout.Key.EMPTY)
            else -> null
        }
        is Command.Number, is Command.Adjust -> null
    }

    private fun tap(k: Layout.Key) = Move.Tap(px(layout[k]))
}
