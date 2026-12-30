package app.loba.keyboard

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Speech to text, on the phone.
 *
 * Uses Android's on-device recogniser (Android 12+), so audio never leaves
 * the phone. If the phone has no offline model for the language yet, it asks
 * Android to fetch it (Android 13+) and says so, rather than quietly sending
 * the audio to a server instead.
 */
class Voice(private val context: Context, private val events: Events) {

    interface Events {
        fun onListening()
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onProblem(message: String)
        fun onIdle()
        /** How loud the voice is, 0 (silent) to 1 (loud). Default: ignored. */
        fun onLevel(level: Float) {}
    }

    private var recognizer: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())
    private var currentLang = ""

    /** The user is still in a session: tap to stop, not the pause in their speech. */
    private var wanted = false
    /** The recogniser is listening right now. */
    private var listening = false
    /** Phrases finished so far in this session, joined with spaces. */
    private val done = StringBuilder()
    /** The phrase being heard now. */
    private var partial = ""
    private var stopGuard: Runnable? = null

    var active = false
        private set

    private fun intentFor(lang: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        // Long pauses are fine: the session keeps going until the user taps stop.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10000L)
    }

    fun start(lang: String) {
        if (active) return
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            events.onProblem(context.getString(R.string.no_offline, langOf(lang).name))
            return
        }
        currentLang = lang
        done.clear()
        partial = ""
        wanted = true
        active = true
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listening = true
                events.onListening()
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // Typical speech sits between about 0 and 10 dB.
                events.onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    partial = text
                    events.onPartial(joined())
                }
            }

            override fun onResults(results: Bundle?) {
                listening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .ifBlank { partial }
                commitPhrase(text)
                afterPhrase()
            }

            override fun onError(error: Int) {
                listening = false
                val heard = partial
                partial = ""
                if (heard.isNotBlank()) commitPhrase(heard)
                // Silence or no match just ends this phrase. Keep going while the user is in the session.
                if (wanted && (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
                ) {
                    afterPhrase(delayMs = 250L)
                    return
                }
                wanted = false
                val text = joined()
                if (text.isNotBlank()) events.onFinal(text) else events.onProblem(messageFor(error, currentLang))
                finish()
            }
        })
        listen()
    }

    private fun listen() {
        recognizer?.startListening(intentFor(currentLang))
    }

    private fun commitPhrase(text: String) {
        if (text.isNotBlank()) {
            if (done.isNotEmpty()) done.append(' ')
            done.append(text.trim())
        }
        partial = ""
    }

    private fun joined(): String = done.toString().trim()

    /** Start the next phrase while the session is open; otherwise deliver and finish. */
    private fun afterPhrase(delayMs: Long = 0L) {
        stopGuard?.let { main.removeCallbacks(it) }
        stopGuard = null
        if (wanted) {
            events.onPartial(joined())
            main.postDelayed({ if (wanted) listen() }, delayMs)
        } else {
            deliver()
        }
    }

    private fun deliver() {
        val text = joined()
        if (text.isNotBlank()) events.onFinal(text)
        else events.onProblem(context.getString(R.string.no_speech))
        finish()
    }

    /** Tap to stop: finish the phrase being heard, then deliver everything. */
    fun stop() {
        if (!active) return
        wanted = false
        if (listening) {
            recognizer?.stopListening()
            // Safety net: if Android never answers, deliver what we have.
            val guard = Runnable { if (active) deliver() }
            stopGuard = guard
            main.postDelayed(guard, 1200L)
        } else {
            deliver()
        }
    }

    /** Stop listening and throw it away. */
    fun cancel() {
        wanted = false
        recognizer?.cancel()
        finish()
    }

    private fun finish() {
        stopGuard?.let { main.removeCallbacks(it) }
        stopGuard = null
        wanted = false
        listening = false
        active = false
        recognizer?.destroy()
        recognizer = null
        events.onIdle()
    }

    private fun messageFor(error: Int, lang: String): String = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> context.getString(R.string.no_mic)
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            context.getString(R.string.no_speech)
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
            if (fetchModel(lang)) context.getString(R.string.downloading_lang, langOf(lang).name)
            else context.getString(R.string.no_offline, langOf(lang).name)
        }
        else -> context.getString(R.string.voice_failed)
    }

    /** Ask Android to download the offline model for [lang] (Android 13+). */
    fun fetchModel(lang: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return false
        return try {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            r.triggerModelDownload(intentFor(lang))
            r.destroy()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun release() = cancel()
}
