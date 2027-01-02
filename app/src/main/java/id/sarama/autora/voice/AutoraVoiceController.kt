package id.sarama.autora.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import java.util.UUID

/**
 * Pengendali SpeechRecognizer (Bahasa Indonesia offline-first dengan fallback otomatis)
 * dan TextToSpeech lokal (`id-ID`) untuk Asisten Suara AUTORA.
 */
@Stable
class AutoraVoiceController internal constructor(
    private val context: Context,
    private val ttsEnabledProvider: () -> Boolean,
    private val onTranscriptRecognized: (String) -> Unit
) {
    var isListening by mutableStateOf(false)
        private set
    var isSpeaking by mutableStateOf(false)
        private set
    var partialTranscript by mutableStateOf("")
        private set
    var rmsDb by mutableFloatStateOf(0f)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    val isSpeechRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    private var speechRecognizer: SpeechRecognizer? = null
    private var triedOnlineFallback = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var isDisposed = false

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun ensureTtsInitialized() {
        if (tts != null || isDisposed) return
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (isDisposed) return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val idLocale = Locale.forLanguageTag("id-ID")
                    val langResult = engine.setLanguage(idLocale)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.language = Locale.getDefault()
                    }
                    engine.setSpeechRate(1.04f)
                    engine.setPitch(1.0f)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { if (!isDisposed) isSpeaking = true }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post { if (!isDisposed) isSpeaking = false }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post { if (!isDisposed) isSpeaking = false }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post { if (!isDisposed) isSpeaking = false }
                        }
                    })
                    ttsReady = true
                    val queued = pendingSpeech
                    pendingSpeech = null
                    if (!queued.isNullOrBlank() && ttsEnabledProvider()) {
                        speak(queued, force = false)
                    }
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun startListening() {
        if (isDisposed) return
        ensureTtsInitialized()
        stopSpeaking()
        errorMessage = null
        partialTranscript = ""
        if (!isSpeechRecognitionAvailable) {
            errorMessage = "Layanan pengenalan suara tidak tersedia di ponsel ini."
            return
        }
        triedOnlineFallback = false
        launchRecognizer(preferOffline = true)
    }

    private fun launchRecognizer(preferOffline: Boolean) {
        try {
            ensureRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            if (isListening) {
                speechRecognizer?.cancel()
            }
            speechRecognizer?.startListening(intent)
            isListening = true
        } catch (_: Exception) {
            isListening = false
            errorMessage = "Tidak dapat memulai mikrofon saat ini."
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            // Aman diabaikan saat recognizer belum aktif
        }
        isListening = false
        rmsDb = 0f
    }

    fun cancelAll() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
            // Aman diabaikan
        }
        isListening = false
        rmsDb = 0f
        partialTranscript = ""
        stopSpeaking()
    }

    fun speak(text: String, force: Boolean = false) {
        if (isDisposed) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!force && !ttsEnabledProvider()) return
        ensureTtsInitialized()
        if (!ttsReady) {
            pendingSpeech = clean
            return
        }
        try {
            val id = UUID.randomUUID().toString()
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, id)
            }
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, id)
        } catch (_: Exception) {
            isSpeaking = false
        }
    }

    fun stopSpeaking() {
        pendingSpeech = null
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Aman diabaikan
        }
        isSpeaking = false
    }

    fun clearError() {
        errorMessage = null
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    mainHandler.post {
                        if (!isDisposed) {
                            isListening = true
                            errorMessage = null
                        }
                    }
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    mainHandler.post {
                        if (!isDisposed) {
                            rmsDb = rmsdB.coerceIn(0f, 12f)
                        }
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    mainHandler.post {
                        if (!isDisposed) {
                            isListening = false
                            rmsDb = 0f
                        }
                    }
                }

                override fun onError(error: Int) {
                    mainHandler.post {
                        if (isDisposed) return@post
                        if (error == SpeechRecognizer.ERROR_CLIENT) {
                            return@post
                        }
                        isListening = false
                        rmsDb = 0f
                        val shouldRetryOnline = !triedOnlineFallback && error in setOf(
                            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                        )
                        if (shouldRetryOnline) {
                            triedOnlineFallback = true
                            launchRecognizer(preferOffline = false)
                            return@post
                        }
                        errorMessage = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                "Suara belum tertangkap jelas. Coba ucapkan lagi."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Belum ada suara terdengar. Ketuk mikrofon untuk mencoba lagi."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Izin mikrofon belum aktif. Izinkan mikrofon untuk memakai perintah suara."
                            SpeechRecognizer.ERROR_AUDIO ->
                                "Mikrofon sedang dipakai aplikasi lain atau tidak tersedia."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            SpeechRecognizer.ERROR_SERVER,
                            SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                                "Paket suara offline Indonesia belum tersedia atau koneksi internet diperlukan."
                            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                                "Paket Bahasa Indonesia belum terpasang di Pengaturan Suara ponsel."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                "Pengenalan suara sedang sibuk. Coba sebentar lagi."
                            else ->
                                "Terjadi kendala saat mendengarkan. Ketuk mikrofon untuk mencoba lagi."
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    mainHandler.post {
                        if (isDisposed) return@post
                        isListening = false
                        rmsDb = 0f
                        partialTranscript = best
                        if (best.isNotEmpty()) {
                            errorMessage = null
                            onTranscriptRecognized(best)
                        } else {
                            errorMessage = "Suara belum tertangkap jelas. Coba ucapkan lagi."
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    mainHandler.post {
                        if (!isDisposed && partial.isNotEmpty()) {
                            partialTranscript = partial
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }

    fun release() {
        isDisposed = true
        pendingSpeech = null
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Aman diabaikan
        }
        speechRecognizer = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
            // Aman diabaikan
        }
        tts = null
    }
}

@Composable
fun rememberAutoraVoiceController(
    ttsEnabled: Boolean,
    onTranscriptRecognized: (String) -> Unit
): AutoraVoiceController {
    val context = LocalContext.current
    val latestTtsEnabled by rememberUpdatedState(ttsEnabled)
    val latestOnTranscript by rememberUpdatedState(onTranscriptRecognized)
    val controller = remember(context) {
        AutoraVoiceController(
            context = context,
            ttsEnabledProvider = { latestTtsEnabled },
            onTranscriptRecognized = { latestOnTranscript(it) }
        )
    }
    DisposableEffect(controller) {
        onDispose {
            controller.release()
        }
    }
    return controller
}
