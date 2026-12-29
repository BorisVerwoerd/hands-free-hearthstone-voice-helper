package voice.app

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import voice.core.Parser

/** Listens on the phone itself, and only for the words in Parser.grammar. */
class ListenService : Service(), RecognitionListener {
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var speech: SpeechService? = null
    private var destroyed = false

    override fun onBind(i: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("listen", "Listening", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "listen").setSmallIcon(R.drawable.ic_app)
            .setContentTitle("Listening for Hearthstone commands")
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(1, n)
        running = true
        set("Loading speech (first time takes a moment)…")
        StorageService.unpack(this, "model-en-us", "model", { m -> if (destroyed) m.close() else begin(m) }, { e -> fail(e) })
    }

    private fun begin(m: Model) {
        try {
            model = m
            val words = JSONArray(Parser.grammar).toString()
            val r = Recognizer(m, RATE, words).apply { setWords(true) }
            recognizer = r
            speech = SpeechService(r, RATE).also { it.startListening(this) }
            set("Listening")
        } catch (e: Exception) { fail(e) }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int) = START_NOT_STICKY

    override fun onResult(hypothesis: String) {
        val json = JSONObject(hypothesis)
        val text = json.optString("text")
        if (text.isBlank()) return
        val words = json.optJSONArray("result")
        val sure = words == null || (0 until words.length()).all { words.getJSONObject(it).optDouble("conf", 1.0) >= MIN_CONFIDENCE }
        set("Heard: ${text.replace("[unk]", "…")}")
        HandsService.instance?.heard(text, sure)
    }

    override fun onPartialResult(h: String) {}
    override fun onFinalResult(h: String) {}
    override fun onTimeout() {}
    override fun onError(e: Exception) = fail(e)

    private fun fail(e: Exception) {
        Log.e("Voice", "speech failed", e)
        set("Speech error: ${e.message}")
        HandsService.instance?.say("Speech error – restart listening in the app")
    }

    override fun onDestroy() {
        destroyed = true
        speech?.let { it.stop(); it.shutdown() }
        recognizer?.close(); model?.close()
        running = false
        set("Not listening")
        HandsService.instance?.refresh()
        super.onDestroy()
    }

    private fun set(s: String) { state = s; onChange?.invoke() }

    companion object {
        private const val RATE = 16000f
        private const val MIN_CONFIDENCE = 0.45
        @Volatile var running = false; private set
        @Volatile var state = "Not listening"; private set
        var onChange: (() -> Unit)? = null
    }
}
