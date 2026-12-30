package com.example.voice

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
import com.example.data.model.PersonalityMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "VoiceManager"
private const val MAX_CONSECUTIVE_ERRORS = 6

sealed interface SpeechInputState {
    data object Idle : SpeechInputState
    data object Listening : SpeechInputState
    data class Success(val recognizedText: String) : SpeechInputState
    data class Error(val message: String) : SpeechInputState
}

enum class ActiveVoiceEngine(val label: String) {
    GEMINI_NEURAL("Gemini 3.1 Neural"),
    DEVICE_FALLBACK("Device Voice")
}

class VoiceManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val geminiTtsEngine = GeminiTtsEngine()
    private var activeSpeechJob: Job? = null

    private var currentLanguageCode: String = "bn-BD"
    private var consecutiveErrors = 0

    val isContinuousActive = MutableStateFlow(true)
    val isPaused = MutableStateFlow(false)

    private val _speechInputState = MutableStateFlow<SpeechInputState>(SpeechInputState.Idle)
    val speechInputState: StateFlow<SpeechInputState> = _speechInputState.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isSynthesizingVoice = MutableStateFlow(false)
    val isSynthesizingVoice: StateFlow<Boolean> = _isSynthesizingVoice.asStateFlow()

    private val _activeVoiceEngine = MutableStateFlow(ActiveVoiceEngine.GEMINI_NEURAL)
    val activeVoiceEngine: StateFlow<ActiveVoiceEngine> = _activeVoiceEngine.asStateFlow()

    private val _ttsPlaybackCompleted = MutableStateFlow(0L)
    val ttsPlaybackCompleted: StateFlow<Long> = _ttsPlaybackCompleted.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to instantiate fallback TextToSpeech", e)
            _ttsError.value = "Fallback voice engine could not be initialized."
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsInitialized = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    _ttsPlaybackCompleted.value = System.currentTimeMillis()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    _ttsPlaybackCompleted.value = System.currentTimeMillis()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                    _ttsPlaybackCompleted.value = System.currentTimeMillis()
                    Log.w(TAG, "Fallback TTS utterance error code: $errorCode")
                }
            })
            Log.d(TAG, "Fallback TTS initialized successfully.")
        } else {
            isTtsInitialized = false
            Log.e(TAG, "Fallback TTS initialization failed with status: $status")
        }
    }

    fun startListening(languageCode: String = currentLanguageCode) {
        currentLanguageCode = languageCode

        if (isPaused.value) {
            Log.d(TAG, "Voice conversation is paused, skipping startListening.")
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechInputState.value = SpeechInputState.Error(
                "Speech recognition service is not available on this device."
            )
            return
        }

        stopListening()

        mainHandler.post {
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            consecutiveErrors = 0
                            _speechInputState.value = SpeechInputState.Listening
                        }

                        override fun onBeginningOfSpeech() {
                            // Barge-in support: interrupt AI speaking immediately when user talks
                            if (_isSpeaking.value || _isSynthesizingVoice.value) {
                                Log.d(TAG, "User interrupted AI speech; stopping playback.")
                                stopSpeaking()
                            }
                            _speechInputState.value = SpeechInputState.Listening
                        }

                        override fun onRmsChanged(rmsdB: Float) {}

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {}

                        override fun onError(error: Int) {
                            val isTimeoutOrNoMatch = error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

                            if (isContinuousActive.value && !isPaused.value &&
                                !_isSpeaking.value && !_isSynthesizingVoice.value && isTimeoutOrNoMatch
                            ) {
                                mainHandler.postDelayed({
                                    if (isContinuousActive.value && !isPaused.value &&
                                        !_isSpeaking.value && !_isSynthesizingVoice.value
                                    ) {
                                        startListening(currentLanguageCode)
                                    }
                                }, 400)
                                return
                            }

                            consecutiveErrors++
                            val message = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue"
                                SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error"
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                                SpeechRecognizer.ERROR_NETWORK -> "Network issue during speech recognition"
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network timeout"
                                SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service is busy, retrying..."
                                SpeechRecognizer.ERROR_SERVER -> "Speech server issue"
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out"
                                else -> "Recognition issue ($error)"
                            }

                            Log.w(TAG, "SpeechRecognizer error: $message (code $error)")

                            val canRetry = isContinuousActive.value && !isPaused.value &&
                                error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                                consecutiveErrors <= MAX_CONSECUTIVE_ERRORS

                            if (canRetry) {
                                mainHandler.postDelayed({
                                    if (isContinuousActive.value && !isPaused.value &&
                                        !_isSpeaking.value && !_isSynthesizingVoice.value
                                    ) {
                                        startListening(currentLanguageCode)
                                    }
                                }, 700)
                            } else {
                                _speechInputState.value = SpeechInputState.Error(message)
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            consecutiveErrors = 0
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            if (!matches.isNullOrEmpty() && matches[0].isNotBlank()) {
                                _speechInputState.value = SpeechInputState.Success(matches[0])
                            } else if (isContinuousActive.value && !isPaused.value &&
                                !_isSpeaking.value && !_isSynthesizingVoice.value
                            ) {
                                mainHandler.postDelayed({
                                    startListening(currentLanguageCode)
                                }, 350)
                            } else {
                                _speechInputState.value = SpeechInputState.Error("Could not recognize speech.")
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {}

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageCode)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }

                speechRecognizer?.startListening(intent)
                _speechInputState.value = SpeechInputState.Listening
            } catch (e: Exception) {
                Log.e(TAG, "Error starting speech recognition", e)
                _speechInputState.value = SpeechInputState.Error(e.localizedMessage ?: "Failed to start listening")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping SpeechRecognizer", e)
            }
            if (_speechInputState.value is SpeechInputState.Listening) {
                _speechInputState.value = SpeechInputState.Idle
            }
        }
    }

    fun pauseConversation() {
        isPaused.value = true
        stopListening()
        stopSpeaking()
    }

    fun resumeConversation(languageCode: String = currentLanguageCode) {
        isPaused.value = false
        startListening(languageCode)
    }

    fun resetSpeechState() {
        _speechInputState.value = SpeechInputState.Idle
    }

    /**
     * Speaks text with Gemini 3.1 Neural Human Voice when enabled, automatically falling back
     * to the highest-quality local Android neural voice if offline or unavailable.
     */
    fun speak(
        text: String,
        languageCode: String = "bn",
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
        useNeuralVoice: Boolean = true,
        voiceName: String = "Aoede (Warm Human)",
        personalityMode: PersonalityMode = PersonalityMode.NATURAL
    ) {
        val cleanedText = geminiTtsEngine.cleanTextForSpeech(text)
        if (cleanedText.isBlank()) {
            _isSpeaking.value = false
            _isSynthesizingVoice.value = false
            _ttsPlaybackCompleted.value = System.currentTimeMillis()
            return
        }

        // Stop any active playback and pause recognizer briefly to avoid feedback echo
        stopSpeaking()
        if (_speechInputState.value is SpeechInputState.Listening) {
            stopListening()
        }

        if (useNeuralVoice) {
            activeSpeechJob = scope.launch {
                _activeVoiceEngine.value = ActiveVoiceEngine.GEMINI_NEURAL
                val success = geminiTtsEngine.synthesizeAndPlay(
                    cacheDir = context.cacheDir,
                    text = cleanedText,
                    languageCode = languageCode,
                    voiceDisplayName = voiceName,
                    personalityMode = personalityMode,
                    speechRate = speechRate,
                    onSynthesisStart = {
                        _isSynthesizingVoice.value = true
                    },
                    onPlaybackStart = {
                        _isSynthesizingVoice.value = false
                        _isSpeaking.value = true
                    },
                    onPlaybackComplete = {
                        _isSynthesizingVoice.value = false
                        _isSpeaking.value = false
                        _ttsPlaybackCompleted.value = System.currentTimeMillis()
                    }
                )

                if (!success) {
                    _isSynthesizingVoice.value = false
                    Log.w(TAG, "Gemini neural TTS unavailable; falling back to best local device voice.")
                    _activeVoiceEngine.value = ActiveVoiceEngine.DEVICE_FALLBACK
                    _ttsError.value = "Neural voice unavailable right now — using device voice."
                    speakWithDeviceTts(cleanedText, languageCode, pitch, speechRate)
                }
            }
        } else {
            _activeVoiceEngine.value = ActiveVoiceEngine.DEVICE_FALLBACK
            speakWithDeviceTts(cleanedText, languageCode, pitch, speechRate)
        }
    }

    private fun speakWithDeviceTts(
        cleanedText: String,
        languageCode: String,
        pitch: Float,
        speechRate: Float
    ) {
        if (!isTtsInitialized || tts == null) {
            _ttsError.value = "Text-to-speech engine is not ready."
            _isSpeaking.value = false
            _ttsPlaybackCompleted.value = System.currentTimeMillis()
            return
        }

        val locale = when (languageCode) {
            "bn" -> Locale("bn", "IN")
            "hi" -> Locale("hi", "IN")
            else -> Locale.US
        }

        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val altLocale = if (languageCode == "bn") Locale("bn", "BD") else Locale.US
            val altResult = tts?.setLanguage(altLocale)
            if (altResult == TextToSpeech.LANG_MISSING_DATA || altResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
        }

        // Prefer highest quality network/neural voice installed for that language
        try {
            val matchingVoices = tts?.voices?.filter {
                it.locale.language.equals(locale.language, ignoreCase = true)
            }.orEmpty()
            val bestVoice = matchingVoices
                .sortedWith(
                    compareByDescending<android.speech.tts.Voice> { it.quality }
                        .thenByDescending { it.isNetworkConnectionRequired }
                )
                .firstOrNull()
            if (bestVoice != null) {
                tts?.voice = bestVoice
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not select enhanced local voice", e)
        }

        // Natural slight human-like tuning
        tts?.setPitch(pitch.coerceIn(0.85f, 1.2f))
        tts?.setSpeechRate(speechRate.coerceIn(0.8f, 1.35f))

        val utteranceId = "rahul_utterance_${System.currentTimeMillis()}"
        _isSpeaking.value = true
        tts?.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        geminiTtsEngine.stop()
        _isSynthesizingVoice.value = false
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping fallback TTS", e)
        }
        _isSpeaking.value = false
    }

    fun clearTtsError() {
        _ttsError.value = null
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        stopListening()
        stopSpeaking()
        scope.cancel()
        try {
            tts?.shutdown()
            tts = null
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down fallback TTS", e)
        }
    }
}
