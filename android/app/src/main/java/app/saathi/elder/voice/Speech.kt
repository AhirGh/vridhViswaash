package app.saathi.elder.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.saathi.elder.data.Lang
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The phone's own speech recognizer and voice (free, no key).
 * Bangla/Hindi quality depends on the phone; the typed box is always available as a fallback.
 * Call [shutdown] when the screen is destroyed. All calls must be made on the main thread.
 */
class Speech(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val pending = mutableListOf<() -> Unit>()

    init {
        tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) pending.toList().forEach { it() }
            pending.clear()
        }
    }

    fun canListen(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /** Listens for one sentence. Callbacks: partial text, final text, error code (SpeechRecognizer.ERROR_*). */
    fun listen(lang: Lang, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (Int) -> Unit) {
        stopListening()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) onError(SpeechRecognizer.ERROR_NO_MATCH) else onFinal(text)
            }
            override fun onPartialResults(partial: Bundle?) {
                partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
            }
            override fun onError(error: Int) = onError(error)
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.speechTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        r.startListening(intent)
    }

    fun stopListening() {
        recognizer?.apply { cancel(); destroy() }
        recognizer = null
    }

    /** Speaks [text] and returns when finished (or immediately if no voice is available). */
    suspend fun speak(text: String, lang: Lang, rate: Float = 0.95f) {
        if (text.isBlank()) return
        suspendCancellableCoroutine { cont ->
            val run: () -> Unit = {
                val engine = tts
                if (engine == null) {
                    if (cont.isActive) cont.resume(Unit)
                } else {
                    val result = engine.setLanguage(Locale.forLanguageTag(lang.speechTag))
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        // Voice for this language is not installed; the text is still on screen.
                        if (cont.isActive) cont.resume(Unit)
                    } else {
                        val id = UUID.randomUUID().toString()
                        engine.setSpeechRate(rate)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) { if (cont.isActive) cont.resume(Unit) }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) { if (cont.isActive) cont.resume(Unit) }
                        })
                        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
                    }
                }
            }
            if (ttsReady) run() else pending.add(run)
            cont.invokeOnCancellation { tts?.stop() }
        }
    }

    fun stopSpeaking() { tts?.stop() }

    fun shutdown() {
        stopListening()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
