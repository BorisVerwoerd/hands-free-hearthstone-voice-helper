package fake

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View

class Game : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); setContentView(View(this).apply { setBackgroundColor(0xFF6B4F2A.toInt()) }) }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        val a = MotionEvent.actionToString(e.actionMasked)
        if (e.actionMasked != MotionEvent.ACTION_MOVE) Log.i("TOUCH", "$a ${e.rawX.toInt()},${e.rawY.toInt()} held=${e.eventTime - e.downTime}")
        else Log.d("TOUCH", "move ${e.rawX.toInt()},${e.rawY.toInt()}")
        return true
    }
}
