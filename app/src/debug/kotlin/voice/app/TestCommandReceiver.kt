package voice.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Debug builds only: feed a command as text, to test without speaking. */
class TestCommandReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { HandsService.instance?.heard(i.getStringExtra("say").orEmpty().replace('_', ' '), true) }
}
