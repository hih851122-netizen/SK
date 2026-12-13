package com.example.system

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.core.LanguageCapabilities
import com.example.core.LanguageSpeechTestResult
import com.example.core.SkAiLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

class VoiceController(context: Context) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _phase = MutableStateFlow(VoicePhase.IDLE)
    val phase: StateFlow<VoicePhase> = _phase.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<String>>(listOf("Default"))
    val availableVoices: StateFlow<List<String>> = _availableVoices.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var currentSpeed: Float = 1.0f
    private var currentVoiceName: String = "Default"
    private var onFinalTranscriptCallback: ((String) -> Unit)? = null
    private var onSpeakCompletedCallback: (() -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val voices = runCatching {
                    tts?.voices?.map { it.name }?.distinct()?.sorted()?.take(25).orEmpty()
                }.getOrDefault(emptyList())
                _availableVoices.value = listOf("Default") + voices
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _phase.value = VoicePhase.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_phase.value == VoicePhase.SPEAKING) {
                            _phase.value = VoicePhase.IDLE
                        }
                        onSpeakCompletedCallback?.invoke()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_phase.value == VoicePhase.SPEAKING) {
                            _phase.value = VoicePhase.IDLE
                        }
                    }
                })
            } else {
                Log.w("VoiceController", "TextToSpeech init failed with status $status")
            }
        }
    }

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun setThinking(isThinking: Boolean) {
        if (isThinking) {
            _phase.value = VoicePhase.THINKING
        } else if (_phase.value == VoicePhase.THINKING) {
            _phase.value = VoicePhase.IDLE
        }
    }

    fun updateSettings(speed: Float, voiceName: String) {
        currentSpeed = speed.coerceIn(0.5f, 2.5f)
        currentVoiceName = voiceName
        tts?.setSpeechRate(currentSpeed)
        if (voiceName != "Default") {
            val match: Voice? = tts?.voices?.firstOrNull { it.name == voiceName }
            if (match != null) tts?.voice = match
        }
    }

    fun startListening(
        language: SkAiLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        // Interruption: stop TTS immediately when user taps mic
        stopSpeaking()
        _lastError.value = null
        _partialTranscript.value = ""
        onFinalTranscriptCallback = onResult

        if (!isRecognitionAvailable()) {
            val msg = "Speech recognition service is not available on this device/emulator."
            _lastError.value = msg
            onError(msg)
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _phase.value = VoicePhase.LISTENING
                }

                override fun onBeginningOfSpeech() {
                    _phase.value = VoicePhase.LISTENING
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _rmsLevel.value = 0f
                    _phase.value = VoicePhase.IDLE
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that clearly — try speaking again"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out due to silence"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech recognizer network unavailable"
                        else -> "Speech recognition error ($error)"
                    }
                    _lastError.value = message
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    _rmsLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    _partialTranscript.value = best
                    if (best.isNotEmpty()) {
                        _phase.value = VoicePhase.THINKING
                        onFinalTranscriptCallback?.invoke(best)
                    } else {
                        _phase.value = VoicePhase.IDLE
                        onError("No speech recognized.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        _phase.value = VoicePhase.LISTENING
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _rmsLevel.value = 0f
        if (_phase.value == VoicePhase.LISTENING) {
            _phase.value = VoicePhase.IDLE
        }
    }

    fun speak(
        text: String,
        language: SkAiLanguage,
        onComplete: (() -> Unit)? = null
    ) {
        if (!ttsReady || text.isBlank()) {
            onComplete?.invoke()
            return
        }
        onSpeakCompletedCallback = onComplete
        val engine = tts ?: return
        val primaryLocale = language.toSpeechLocale()
        val support = engine.isLanguageAvailable(primaryLocale)
        if (support >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = primaryLocale
        } else {
            val fallback = Locale.forLanguageTag(language.ttsFallbackTag)
            if (engine.isLanguageAvailable(fallback) >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = fallback
            } else {
                engine.language = Locale.US
            }
        }
        engine.setSpeechRate(currentSpeed)
        _phase.value = VoicePhase.SPEAKING
        val cleanText = text
            .replace(Regex("[*#`_]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        if (_phase.value == VoicePhase.SPEAKING) {
            _phase.value = VoicePhase.IDLE
        }
    }

    fun testLanguageCapabilities(language: SkAiLanguage): LanguageSpeechTestResult {
        val sttOk = isRecognitionAvailable()
        val ttsStatus = if (ttsReady) {
            tts?.isLanguageAvailable(language.toSpeechLocale()) ?: TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            -99
        }
        return LanguageCapabilities.buildHonestSpeechReport(language, sttOk, ttsStatus)
    }

    fun release() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
