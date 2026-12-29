package voice.core

data class Pt(val x: Float, val y: Float)

/**
 * Where things are. Units are screen heights: x is measured from the middle of the screen, y from the top.
 * Hearthstone scales with screen height, so this carries over between phones reasonably well.
 *
 * Minions are centred and evenly spaced, so for ANY number of minions they stand on one of 13 fixed spots
 * (7 whole positions plus the 6 halfway ones). That is why no image recognition is needed.
 */
data class Layout(val points: Map<Key, Pt> = defaults) {
    enum class Key(val label: String, val group: AdjustGroup) {
        ENEMY_L("enemy left", AdjustGroup.BOARD), ENEMY_R("enemy right", AdjustGroup.BOARD),
        MINE_L("mine left", AdjustGroup.BOARD), MINE_R("mine right", AdjustGroup.BOARD),
        HAND_L("hand left", AdjustGroup.HAND), HAND_M("hand middle", AdjustGroup.HAND), HAND_R("hand right", AdjustGroup.HAND),
        FACE("enemy hero", AdjustGroup.BUTTONS), ME("my hero", AdjustGroup.BUTTONS), POWER("hero power", AdjustGroup.BUTTONS),
        END("end turn", AdjustGroup.BUTTONS), OPEN("closed hand", AdjustGroup.BUTTONS), EMPTY("empty spot", AdjustGroup.BUTTONS),
        CHOICE_L("choice left", AdjustGroup.CHOICES), CHOICE_R("choice right", AdjustGroup.CHOICES), CONFIRM("confirm", AdjustGroup.CHOICES),
    }

    operator fun get(k: Key): Pt = points[k] ?: defaults.getValue(k)
    fun with(k: Key, p: Pt) = Layout(points + (k to p))

    fun at(t: Target): Pt = when (t) {
        is Target.Hand -> hand(t.n)
        is Target.Mine -> line(Key.MINE_L, Key.MINE_R, t.n, ROW)
        is Target.Enemy -> line(Key.ENEMY_L, Key.ENEMY_R, t.n, ROW)
        is Target.Choice -> line(Key.CHOICE_L, Key.CHOICE_R, t.n, CHOICE)
        Target.Face -> get(Key.FACE)
        Target.Me -> get(Key.ME)
        Target.Power -> get(Key.POWER)
    }

    val boardMiddle: Pt get() = at(Target.Mine(ROW / 2 + 1))

    private fun line(l: Key, r: Key, n: Int, count: Int): Pt {
        val t = (n - 1f) / (count - 1)
        val a = get(l); val b = get(r)
        return Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    }

    /** Curve through the left, middle and right handles: the hand is a fan. */
    private fun hand(n: Int): Pt {
        val t = (n - 1f) / (HAND - 1)
        val a = get(Key.HAND_L); val m = get(Key.HAND_M); val b = get(Key.HAND_R)
        val wa = 2 * (t - .5f) * (t - 1); val wm = 4 * t * (1 - t); val wb = 2 * t * (t - .5f)
        return Pt(a.x * wa + m.x * wm + b.x * wb, a.y * wa + m.y * wm + b.y * wb)
    }

    fun encode() = Key.entries.joinToString(";") { "${it.name}=${get(it).x},${get(it).y}" }

    companion object {
        const val ROW = 13
        const val HAND = 15
        const val CHOICE = 9

        /** Rough guesses, meant to be corrected once with the "adjust" screens. */
        val defaults = mapOf(
            Key.ENEMY_L to Pt(-.50f, .37f), Key.ENEMY_R to Pt(.50f, .37f),
            Key.MINE_L to Pt(-.50f, .56f), Key.MINE_R to Pt(.50f, .56f),
            Key.HAND_L to Pt(-.55f, .90f), Key.HAND_M to Pt(0f, .84f), Key.HAND_R to Pt(.55f, .90f),
            Key.FACE to Pt(0f, .17f), Key.ME to Pt(0f, .76f), Key.POWER to Pt(.20f, .77f),
            Key.END to Pt(.72f, .46f), Key.OPEN to Pt(.55f, .94f), Key.EMPTY to Pt(-.70f, .68f),
            Key.CHOICE_L to Pt(-.60f, .48f), Key.CHOICE_R to Pt(.60f, .48f), Key.CONFIRM to Pt(0f, .82f),
        )

        fun decode(s: String?): Layout = Layout(defaults + s.orEmpty().split(";").mapNotNull { e ->
            val (k, v) = e.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
            val key = Key.entries.find { it.name == k } ?: return@mapNotNull null
            val xy = v.split(",").mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
            key to Pt(xy[0], xy[1])
        })
    }
}

/** Point picker for menus: 50 cells, then the chosen cell splits into 9, as often as needed. In pixels. */
data class Grid(val left: Float, val top: Float, val width: Float, val height: Float, val cols: Int = 10, val rows: Int = 5) {
    val count get() = cols * rows
    val centre get() = Pt(left + width / 2, top + height / 2)
    val refined get() = cols == 3

    fun cell(n: Int): Grid? {
        if (n !in 1..count) return null
        val w = width / cols; val h = height / rows
        return Grid(left + (n - 1) % cols * w, top + (n - 1) / cols * h, w, h, 3, 3)
    }

    companion object { const val CELLS = 50 }
}
