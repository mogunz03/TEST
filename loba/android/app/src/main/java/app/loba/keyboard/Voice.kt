package app.loba.keyboard

import android.content.Context
import android.content.Intent
import android.os.Build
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
    }

    private var recognizer: SpeechRecognizer? = null
    private var lastPartial = ""
    var active = false
        private set

    private fun intentFor(lang: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        // Give people time to think between phrases before it stops itself.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
    }

    fun start(lang: String) {
        if (active) return
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            events.onProblem(context.getString(R.string.no_offline, langOf(lang).name))
            return
        }
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        lastPartial = ""
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = events.onListening()
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    lastPartial = text
                    events.onPartial(text)
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .ifBlank { lastPartial }
                finish()
                if (text.isNotBlank()) events.onFinal(text)
                else events.onProblem(context.getString(R.string.no_speech))
            }

            override fun onError(error: Int) {
                val partial = lastPartial
                finish()
                // Stopped early but something was heard: keep it.
                if (partial.isNotBlank() &&
                    (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_CLIENT)
                ) {
                    events.onFinal(partial)
                    return
                }
                events.onProblem(messageFor(error, lang))
            }
        })
        active = true
        r.startListening(intentFor(lang))
    }

    /** Stop listening and deliver what was said. */
    fun stop() {
        recognizer?.stopListening()
    }

    /** Stop listening and throw it away. */
    fun cancel() {
        recognizer?.cancel()
        finish()
    }

    private fun finish() {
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
