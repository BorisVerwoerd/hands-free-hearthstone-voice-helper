package voice.core

/** Something on the game screen. Numbers are the labels drawn on the overlay. */
sealed interface Target {
    data class Hand(val n: Int) : Target
    data class Mine(val n: Int) : Target
    data class Enemy(val n: Int) : Target
    data class Choice(val n: Int) : Target
    data object Face : Target
    data object Me : Target
    data object Power : Target
}

enum class Simple { END_TURN, YES, CLOSE, OPEN_HAND, CONFIRM, SHOW, HIDE, GRID, TAP_POINT, HOLD_POINT, DRAG_POINT, DONE, PAUSE, RESUME }
enum class AdjustGroup { BOARD, HAND, BUTTONS, CHOICES }

sealed interface Command {
    data class Play(val hand: Int, val on: Target?) : Command
    data class Attack(val from: Target, val to: Target) : Command
    data class HeroPower(val on: Target?) : Command
    data class Tap(val target: Target) : Command
    data class Read(val target: Target) : Command
    data class Number(val n: Int) : Command
    data class Adjust(val group: AdjustGroup) : Command
    data class Do(val what: Simple) : Command
}

/** Strict: the whole phrase must be a command, otherwise null. Chatter is ignored rather than guessed at. */
object Parser {
    private val units = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
    private val teens = listOf("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val tens = listOf("twenty", "thirty", "forty", "fifty")

    private val phrases = mapOf(
        "end turn" to Simple.END_TURN, "yes" to Simple.YES,
        "close" to Simple.CLOSE, "cancel" to Simple.CLOSE,
        "cards" to Simple.OPEN_HAND, "open cards" to Simple.OPEN_HAND, "confirm" to Simple.CONFIRM,
        "show labels" to Simple.SHOW, "hide labels" to Simple.HIDE,
        "squares" to Simple.GRID, "show squares" to Simple.GRID,
        "tap" to Simple.TAP_POINT, "press" to Simple.HOLD_POINT, "drag" to Simple.DRAG_POINT,
        "finished" to Simple.DONE, "stop listening" to Simple.PAUSE, "start listening" to Simple.RESUME,
    )

    /** The only words the speech recogniser is allowed to hear. */
    val vocabulary: List<String> = (units + teens + tens + phrases.keys.flatMap { it.split(" ") } + listOf(
        "play", "on", "enemy", "my", "face", "me", "hero", "power", "attack", "attacks",
        "read", "choose", "adjust", "board", "buttons", "choices",
    )).distinct()

    /**
     * What the recogniser is given. Fixed phrases are listed whole, which makes "end turn" far more reliable.
     * Wording was picked with tools/speech_check.py: "hand", "grid", "hold" and "done" were often misheard.
     */
    val grammar: List<String> = vocabulary + phrases.keys.filter { " " in it } + "hero power" + "[unk]"

    fun parse(text: String): Command? {
        val words = text.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.any { it !in vocabulary }) return null
        phrases[words.joinToString(" ")]?.let { return Command.Do(it) }
        val c = Cursor(words)
        val result = c.command()
        return if (c.atEnd) result else null
    }

    private class Cursor(val w: List<String>) {
        var i = 0
        val atEnd get() = i >= w.size
        fun peek(k: Int = 0) = w.getOrNull(i + k)
        fun eat(vararg s: String) = if (peek() in s) { i++; true } else false

        fun number(max: Int): Int? {
            val word = peek() ?: return null
            units.indexOf(word).let { if (it >= 0) { i++; return (it + 1).takeIf { n -> n <= max } } }
            teens.indexOf(word).let { if (it >= 0) { i++; return (it + 10).takeIf { n -> n <= max } } }
            val t = tens.indexOf(word)
            if (t < 0) return null
            i++
            val u = units.indexOf(peek() ?: "")
            if (u >= 0) i++
            return ((t + 2) * 10 + u + 1).takeIf { it <= max }
        }

        /** "on" sounds like "one", so a "one" right before a named target counts as "on". */
        fun skipOn() {
            if (eat("on")) return
            if (peek() == "one" && peek(1) in setOf("enemy", "my", "face", "me")) i++
        }

        fun named(): Target? = when {
            eat("face") -> Target.Face
            eat("me") -> Target.Me
            eat("enemy") -> if (eat("hero")) Target.Face else number(Layout.ROW)?.let { Target.Enemy(it) }
            eat("my") -> if (eat("hero")) Target.Me else number(Layout.ROW)?.let { Target.Mine(it) }
            else -> null
        }

        fun command(): Command? {
            if (eat("play")) {
                val card = number(Layout.HAND) ?: return null
                if (atEnd) return Command.Play(card, null)
                skipOn()
                val on = named() ?: number(Layout.ROW)?.let { Target.Mine(it) } ?: return null
                return Command.Play(card, on)
            }
            if (peek() == "hero" && peek(1) == "power") {
                i += 2
                if (atEnd) return Command.HeroPower(null)
                skipOn()
                return named()?.let { Command.HeroPower(it) }
            }
            if (eat("read")) return readable()?.let { Command.Read(it) }
            if (eat("tap")) return readable()?.let { Command.Tap(it) }
            if (eat("choose")) return number(Layout.CHOICE)?.let { Command.Tap(Target.Choice(it)) }
            if (eat("adjust")) return when {
                eat("board") -> Command.Adjust(AdjustGroup.BOARD)
                eat("cards") -> Command.Adjust(AdjustGroup.HAND)
                eat("buttons") -> Command.Adjust(AdjustGroup.BUTTONS)
                eat("choices") -> Command.Adjust(AdjustGroup.CHOICES)
                else -> null
            }
            // "attack five enemy three" or "five attacks enemy three"
            val verbFirst = eat("attack", "attacks")
            val from = if (eat("hero", "me")) Target.Me else {
                eat("my")
                val n = number(if (verbFirst) Layout.ROW else Grid.CELLS) ?: return null
                if (atEnd) return if (verbFirst) null else Command.Number(n)
                if (n > Layout.ROW) return null
                Target.Mine(n)
            }
            if (!verbFirst && !eat("attack", "attacks")) return null
            skipOn()
            val to = when {
                peek() == "my" || peek() == "me" -> null
                else -> named() ?: number(Layout.ROW)?.let { Target.Enemy(it) }
            } ?: return null
            return Command.Attack(from, to)
        }

        /** A bare number means a card in hand. */
        fun readable(): Target? = when {
            eat("hero") -> if (eat("power")) Target.Power else Target.Me
            eat("cards") -> number(Layout.HAND)?.let { Target.Hand(it) }
            eat("choose") -> number(Layout.CHOICE)?.let { Target.Choice(it) }
            else -> named() ?: number(Layout.HAND)?.let { Target.Hand(it) }
        }
    }
}
