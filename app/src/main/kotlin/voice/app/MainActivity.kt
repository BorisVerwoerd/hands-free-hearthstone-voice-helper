package voice.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var start: Button

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        fun text(s: String, size: Float = 16f) = TextView(this).apply { text = s; textSize = size; setPadding(0, pad / 2, 0, pad / 2); column.addView(this) }
        fun button(s: String, click: () -> Unit) = Button(this).apply { text = s; setOnClickListener { click() }; column.addView(this) }

        text("Hearthstone Voice", 26f)
        status = text("")
        button("1. Allow microphone") {
            val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
            requestPermissions(wanted.toTypedArray(), 1)
        }
        button("2. Turn on screen control") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        text("If Android blocks step 2: open Settings > Apps > Hearthstone Voice, tap the three dots, choose \"Allow restricted settings\", then try again.", 13f)
        start = button("") {
            if (ListenService.running) stopService(Intent(this, ListenService::class.java))
            else if (micAllowed()) startForegroundService(Intent(this, ListenService::class.java))
            else Toast.makeText(this, "Allow the microphone first", Toast.LENGTH_LONG).show()
            status.postDelayed(::refresh, 300)
        }
        button("4. Open Hearthstone") {
            packageManager.getLaunchIntentForPackage(HandsService.GAME)?.let(::startActivity)
                ?: Toast.makeText(this, "Hearthstone is not installed", Toast.LENGTH_LONG).show()
        }
        column.addView(CheckBox(this).apply {
            text = "Ask \"yes\" before ending my turn"
            isChecked = Prefs.confirmEndTurn(this@MainActivity)
            setOnCheckedChangeListener { _, on -> Prefs.setConfirmEndTurn(this@MainActivity, on) }
        })
        button("Reset label positions") {
            Prefs.saveLayout(this, voice.core.Layout()); HandsService.instance?.reloadLayout()
            Toast.makeText(this, "Positions reset", Toast.LENGTH_SHORT).show()
        }
        text(COMMANDS, 15f)
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(column as View) })
    }

    override fun onResume() { super.onResume(); ListenService.onChange = { runOnUiThread(::refresh) }; refresh() }
    override fun onPause() { ListenService.onChange = null; super.onPause() }
    override fun onRequestPermissionsResult(code: Int, p: Array<String>, r: IntArray) = refresh()

    private fun micAllowed() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        start.text = if (ListenService.running) "3. Stop listening" else "3. Start listening"
        status.text = listOf(
            (if (micAllowed()) "✓" else "✗") + " Microphone",
            (if (HandsService.instance != null) "✓" else "✗") + " Screen control",
            (if (ListenService.running) "✓ " else "✗ ") + ListenService.state,
        ).joinToString("\n")
    }

    private companion object {
        const val COMMANDS = """SAY THE NUMBER THAT IS ON THE CARD

cards – open your hand
play 3 – play card 3
play 3 on 5 – on your own spot 5 (also for placing a minion)
play 3 on enemy 2 / on face / on me
5 attacks enemy 3 · 5 attacks face · hero attacks face
hero power · hero power on enemy 2
end turn, then yes
read 3 / read my 5 / read enemy 2 – hold it open to read
close – let go, or go back
choose 2 – pick an offered card
confirm – the confirm button
tap 3 / tap my 5 / tap enemy 2

ANYTHING ELSE ON SCREEN
squares – then say a number, and another to zoom in; then tap, press (long press), or drag (drag asks for a second spot)

SETUP
adjust board / adjust cards / adjust buttons / adjust choices – drag the dots into place, then say finished
hide labels · show labels
stop listening · start listening"""
    }
}
