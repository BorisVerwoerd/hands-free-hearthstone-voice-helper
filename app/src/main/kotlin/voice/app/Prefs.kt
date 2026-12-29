package voice.app

import android.content.Context
import voice.core.Layout

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("voice", Context.MODE_PRIVATE)
    fun layout(c: Context) = Layout.decode(p(c).getString("layout", null))
    fun saveLayout(c: Context, l: Layout) = p(c).edit().putString("layout", l.encode()).apply()
    fun confirmEndTurn(c: Context) = p(c).getBoolean("confirmEnd", true)
    fun setConfirmEndTurn(c: Context, on: Boolean) = p(c).edit().putBoolean("confirmEnd", on).apply()
}
