package voice.core

import kotlin.math.abs
import kotlin.test.*

class CoreTest {
    private fun check(s: String, c: Command?) = assertEquals(c, Parser.parse(s), s)

    @Test fun playing() {
        check("play three", Command.Play(3, null))
        check("play three on five", Command.Play(3, Target.Mine(5)))
        check("play twelve on enemy two", Command.Play(12, Target.Enemy(2)))
        check("play three one enemy two", Command.Play(3, Target.Enemy(2)))
        check("play one on one", Command.Play(1, Target.Mine(1)))
        check("play four face", Command.Play(4, Target.Face))
        check("play four on me", Command.Play(4, Target.Me))
        check("play sixteen", null)
        check("play three on", null)
        check("play three on enemy", null)
        check("play", null)
    }

    @Test fun attacking() {
        val a = Command.Attack(Target.Mine(5), Target.Enemy(3))
        for (s in listOf("five attacks enemy three", "five attack three", "attack five enemy three", "my five attacks three", "attack five on three")) check(s, a)
        check("seven attacks face", Command.Attack(Target.Mine(7), Target.Face))
        check("hero attacks face", Command.Attack(Target.Me, Target.Face))
        check("attack five", null)
        check("five attacks my three", null)
        check("twenty attacks face", null)
    }

    @Test fun others() {
        check("hero power", Command.HeroPower(null))
        check("hero power on enemy six", Command.HeroPower(Target.Enemy(6)))
        check("hero power face", Command.HeroPower(Target.Face))
        check("read four", Command.Read(Target.Hand(4)))
        check("read enemy thirteen", Command.Read(Target.Enemy(13)))
        check("read hero power", Command.Read(Target.Power))
        check("tap my six", Command.Tap(Target.Mine(6)))
        check("choose two", Command.Tap(Target.Choice(2)))
        check("end turn", Command.Do(Simple.END_TURN))
        check("tap", Command.Do(Simple.TAP_POINT))
        check("cards", Command.Do(Simple.OPEN_HAND))
        check("adjust cards", Command.Adjust(AdjustGroup.HAND))
        check("forty two", Command.Number(42))
        check("fifty one", null)
        check("adjust board", Command.Adjust(AdjustGroup.BOARD))
    }

    @Test fun chatterIsIgnored() {
        for (s in listOf("", "[unk]", "end", "turn", "end turn [unk]", "play three please", "end turn yes", "one two three", "on", "hello baby")) check(s, null)
    }

    @Test fun everyMinionCountLandsOnALabel() {
        val l = Layout()
        val left = l.at(Target.Mine(1)).x
        val gap = (l.at(Target.Mine(13)).x - left) / 6
        for (count in 1..7) for (i in 0 until count) {
            val x = l.boardMiddle.x + (i - (count - 1) / 2f) * gap
            assertTrue((1..13).any { abs(l.at(Target.Mine(it)).x - x) < 1e-4 }, "$i of $count")
        }
    }

    @Test fun layoutRoundTripAndFan() {
        val l = Layout().with(Layout.Key.HAND_M, Pt(.1f, .8f))
        assertEquals(l, Layout.decode(l.encode()))
        assertEquals(Layout(), Layout.decode(null))
        assertEquals(Layout(), Layout.decode("junk;END=x,y;FOO=1,2"))
        assertEquals(l[Layout.Key.HAND_L], l.at(Target.Hand(1)))
        assertEquals(Pt(.1f, .8f), l.at(Target.Hand(8)))
        assertEquals(l[Layout.Key.HAND_R], l.at(Target.Hand(15)))
    }

    @Test fun gestures() {
        val p = Planner(Layout(), 2400, 1080)
        val d = p.plan(Command.Play(1, Target.Enemy(13))) as Move.Drag
        assertEquals(d.path[0].x, d.path[1].x)
        assertTrue(d.path[1].y < d.path[0].y)
        assertEquals(p.at(Target.Enemy(13)), d.path[2])
        assertTrue(p.plan(Command.Read(Target.Hand(2))) is Move.Hold)
        val back = p.fromPx(p.px(Pt(.3f, .4f)).x, p.px(Pt(.3f, .4f)).y)
        assertTrue(abs(back.x - .3f) < 1e-4 && abs(back.y - .4f) < 1e-4)
    }

    @Test fun grid() {
        val g = Grid(0f, 0f, 1000f, 500f)
        val c = g.cell(12)!!
        assertEquals(Pt(150f, 150f), c.centre)
        assertEquals(c.centre, c.cell(5)!!.centre.let { Pt(Math.round(it.x).toFloat(), Math.round(it.y).toFloat()) })
        assertNull(g.cell(51)); assertNull(c.cell(10))
    }

    @Test fun writesGrammarForSpeechCheck() {
        java.io.File("build/grammar.json").writeText(Parser.grammar.joinToString(",", "[", "]") { "\"$it\"" })
    }
}
