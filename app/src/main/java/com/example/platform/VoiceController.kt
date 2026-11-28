package com.example.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.model.AssistantLanguage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceController(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var activeLanguage = AssistantLanguage.AUTO
    private var muted = false
    private var volume = 0.85f
    private var speechRate = 1.0f

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsNormalized = MutableStateFlow(0f)
    val rmsNormalized: StateFlow<Float> = _rmsNormalized.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _finalTranscripts = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val finalTranscripts: SharedFlow<String> = _finalTranscripts.asSharedFlow()

    private val _voiceErrors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val voiceErrors: SharedFlow<String> = _voiceErrors.asSharedFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status $status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to initialize TTS", e)
        }
    }

    fun updateAudioConfig(isMuted: Boolean, volumeLevel: Float, rate: Float) {
        muted = isMuted
        volume = volumeLevel.coerceIn(0f, 1f)
        speechRate = rate.coerceIn(0.6f, 1.8f)
        if (muted) {
            stopSpeaking()
        }
    }

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(language: AssistantLanguage) {
        activeLanguage = language
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceErrors.tryEmit("Speech recognition service is unavailable on this device. You can use text chat.")
                return@post
            }
            stopSpeaking()
            _partialTranscript.value = ""
            _rmsNormalized.value = 0f

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createRecognitionListener())
                }
                val intent = buildRecognizerIntent(language.speechLocaleTag)
                _isListening.value = true
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start speech recognizer", e)
                _isListening.value = false
                _voiceErrors.tryEmit("Could not access microphone recognition: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening ignored", e)
            }
            _isListening.value = false
            _rmsNormalized.value = 0f
        }
    }

    fun cancelListening() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "cancelListening ignored", e)
            }
            _isListening.value = false
            _rmsNormalized.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun speak(text: String, language: AssistantLanguage) {
        if (muted || volume <= 0.01f || !ttsReady) return
        val cleanText = text
            .replace("[Preview Mode]", "")
            .replace("•", "")
            .trim()
        if (cleanText.isEmpty()) return

        mainHandler.post {
            try {
                val engine = tts ?: return@post
                val targetLocale = language.toLocale()
                val res = engine.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag("en-IN"))
                }
                engine.setSpeechRate(speechRate)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
                }
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
            } catch (e: Exception) {
                Log.e(TAG, "TTS speak failed", e)
                _isSpeaking.value = false
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            try {
                tts?.stop()
            } catch (e: Exception) {
                Log.w(TAG, "TTS stop failed", e)
            }
            _isSpeaking.value = false
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
        }
    }

    private fun buildRecognizerIntent(localeTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // Typical SpeechRecognizer RMS ranges roughly -2..10 dB
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _rmsNormalized.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _rmsNormalized.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsNormalized.value = 0f

                // Graceful fallback if or-IN isn't installed on device for Sambalpuri
                if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED &&
                    activeLanguage == AssistantLanguage.SAMBALPURI
                ) {
                    mainHandler.post {
                        try {
                            _isListening.value = true
                            speechRecognizer?.startListening(buildRecognizerIntent("hi-IN"))
                        } catch (_: Exception) {
                            _isListening.value = false
                            _voiceErrors.tryEmit("Voice language pack unavailable. Please type or switch to Hindi/English.")
                        }
                    }
                    return
                }

                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        "Didn't catch that clearly—try speaking closer to the mic or reduce background noise."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "No speech detected. Tap the mic when you're ready to speak."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Microphone audio capture error. Check if another app is using the mic."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required for voice input."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice recognition network timeout. Check connection or type in Chat."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "Voice engine is resetting—please tap mic again."
                    else ->
                        "Voice recognition paused (code $error). Try again or type your message."
                }
                _voiceErrors.tryEmit(message)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsNormalized.value = 0f
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                _partialTranscript.value = ""
                if (!spoken.isNullOrBlank()) {
                    _finalTranscripts.tryEmit(spoken)
                } else {
                    _voiceErrors.tryEmit("No clear words recognized. Please try again.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    companion object {
        private const val TAG = "VoiceController"
    }
}
