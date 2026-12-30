package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.example.data.model.PersonalityMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiTtsEngine"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 25_000L
private const val DEFAULT_PCM_SAMPLE_RATE = 24_000

/**
 * Available expressive Gemini human neural voices supported by gemini-3.1-flash-tts-preview.
 */
object GeminiVoices {
    val ALL_VOICES = listOf(
        "Aoede (Warm Human)" to "Aoede",
        "Kore (Soft Natural)" to "Kore",
        "Puck (Playful Bright)" to "Puck",
        "Charon (Deep Calm)" to "Charon",
        "Fenrir (Bold Expressive)" to "Fenrir"
    )

    fun resolveVoiceId(displayName: String): String {
        return when {
            displayName.contains("Aoede", ignoreCase = true) ||
                displayName.contains("Nova", ignoreCase = true) -> "Aoede"
            displayName.contains("Kore", ignoreCase = true) ||
                displayName.contains("Shimmer", ignoreCase = true) -> "Kore"
            displayName.contains("Puck", ignoreCase = true) -> "Puck"
            displayName.contains("Charon", ignoreCase = true) ||
                displayName.contains("Onyx", ignoreCase = true) -> "Charon"
            displayName.contains("Fenrir", ignoreCase = true) ||
                displayName.contains("Echo", ignoreCase = true) -> "Fenrir"
            else -> "Aoede"
        }
    }
}

/**
 * Synthesizes ultra-natural, human-like expressive speech using Firebase AI Logic's
 * gemini-3.1-flash-tts-preview model and streams/plays PCM or encoded audio directly.
 */
class GeminiTtsEngine {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null
    @Volatile
    private var isStopped = false

    @OptIn(PublicPreviewAPI::class)
    private fun getModel(voiceId: String): GenerativeModel {
        return modelCache.getOrPut(voiceId) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL_NAME,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(voiceId))
                }
            )
        }
    }

    /**
     * Generates and plays expressive human speech. Returns true if audio played successfully,
     * throws or returns false if unavailable so caller can gracefully surface status or fall back.
     */
    suspend fun synthesizeAndPlay(
        cacheDir: File,
        text: String,
        languageCode: String,
        voiceDisplayName: String,
        personalityMode: PersonalityMode,
        speechRate: Float = 1.0f,
        onSynthesisStart: () -> Unit = {},
        onPlaybackStart: () -> Unit = {},
        onPlaybackComplete: () -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        isStopped = false
        val cleaned = cleanTextForSpeech(text)
        if (cleaned.isBlank()) {
            onPlaybackComplete()
            return@withContext true
        }

        val voiceId = GeminiVoices.resolveVoiceId(voiceDisplayName)
        val styleDirection = buildStyleDirection(languageCode, personalityMode, speechRate)
        val styledPrompt = "$styleDirection\n$cleaned"
        val plainPrompt = cleaned

        onSynthesisStart()

        val model = getModel(voiceId)
        val attempts = listOf(
            "styled" to styledPrompt,
            "plain" to plainPrompt
        )

        for ((attemptLabel, prompt) in attempts) {
            if (isStopped) return@withContext true

            val pcmAccumulator = ByteArrayOutputStream()
            var detectedMimeType = "audio/L16;codec=pcm;rate=$DEFAULT_PCM_SAMPLE_RATE"
            var sampleRate = DEFAULT_PCM_SAMPLE_RATE
            var audioTrack: AudioTrack? = null
            var startedPlayback = false

            try {
                withTimeout(TTS_TIMEOUT_MS) {
                    model.generateContentStream(prompt).collect { chunk ->
                        currentCoroutineContext().ensureActive()
                        if (isStopped) return@collect

                        val parts = chunk.candidates
                            .firstOrNull()
                            ?.content
                            ?.parts
                            .orEmpty()

                        for (part in parts) {
                            if (part is InlineDataPart && part.mimeType.startsWith("audio/", ignoreCase = true)) {
                                val bytes = part.inlineData
                                if (bytes.isEmpty()) continue

                                detectedMimeType = part.mimeType
                                val parsedRate = parseSampleRate(part.mimeType)
                                if (parsedRate != null) sampleRate = parsedRate

                                val isPcm = part.mimeType.contains("pcm", ignoreCase = true) ||
                                    part.mimeType.contains("l16", ignoreCase = true)

                                if (isPcm) {
                                    if (audioTrack == null) {
                                        audioTrack = createPcmAudioTrack(sampleRate)
                                        activeAudioTrack = audioTrack
                                        audioTrack?.play()
                                        if (!startedPlayback) {
                                            startedPlayback = true
                                            onPlaybackStart()
                                        }
                                    }
                                    writePcmBytes(audioTrack!!, bytes)
                                } else {
                                    pcmAccumulator.write(bytes)
                                }
                            }
                        }
                    }
                }

                if (isStopped) return@withContext true

                val bufferedBytes = pcmAccumulator.toByteArray()
                if (bufferedBytes.isNotEmpty()) {
                    val extension = when {
                        detectedMimeType.contains("wav", ignoreCase = true) -> "wav"
                        detectedMimeType.contains("mpeg", ignoreCase = true) ||
                            detectedMimeType.contains("mp3", ignoreCase = true) -> "mp3"
                        detectedMimeType.contains("ogg", ignoreCase = true) -> "ogg"
                        else -> "wav"
                    }
                    val tempFile = File(cacheDir, "rahul_tts_${System.currentTimeMillis()}.$extension")
                    FileOutputStream(tempFile).use { it.write(bufferedBytes) }

                    if (!startedPlayback) {
                        startedPlayback = true
                        onPlaybackStart()
                    }
                    playMediaFileAndWait(tempFile)
                    runCatching { tempFile.delete() }
                    onPlaybackComplete()
                    return@withContext true
                }

                audioTrack?.let { track ->
                    runCatching {
                        track.stop()
                        Thread.sleep(260L)
                    }
                }

                if (startedPlayback) {
                    onPlaybackComplete()
                    return@withContext true
                }

                Log.w(TAG, "Gemini TTS ($attemptLabel) completed without audio bytes.")
            } catch (e: ResponseStoppedException) {
                Log.w(TAG, "Gemini TTS ($attemptLabel) stopped: ${e.message}")
                if (attemptLabel == "styled" && !startedPlayback && !isStopped) {
                    // Retry once with plain text (no style wrapper)
                    continue
                }
                return@withContext false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini neural TTS ($attemptLabel) failed: ${e.message}", e)
                if (attemptLabel == "styled" && !startedPlayback && !isStopped) {
                    continue
                }
                return@withContext false
            } finally {
                releaseAudioResources(audioTrack)
            }
        }
        return@withContext false
    }

    fun stop() {
        isStopped = true
        try {
            activeAudioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
                track.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping AudioTrack", e)
        } finally {
            activeAudioTrack = null
        }

        try {
            activeMediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping MediaPlayer", e)
        } finally {
            activeMediaPlayer = null
        }
    }

    private fun releaseAudioResources(track: AudioTrack?) {
        try {
            track?.stop()
            track?.release()
        } catch (_: Exception) {
        }
        if (activeAudioTrack === track) {
            activeAudioTrack = null
        }
    }

    private fun createPcmAudioTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 2)

        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun writePcmBytes(track: AudioTrack, data: ByteArray) {
        var offset = 0
        while (offset < data.size && !isStopped) {
            val written = track.write(data, offset, data.size - offset, AudioTrack.WRITE_BLOCKING)
            if (written <= 0) break
            offset += written
        }
    }

    private suspend fun playMediaFileAndWait(file: File) {
        withContext(Dispatchers.IO) {
            val lock = Object()
            var finished = false
            val player = MediaPlayer()
            activeMediaPlayer = player
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player.setDataSource(file.absolutePath)
                player.setOnCompletionListener {
                    synchronized(lock) {
                        finished = true
                        lock.notifyAll()
                    }
                }
                player.setOnErrorListener { _, _, _ ->
                    synchronized(lock) {
                        finished = true
                        lock.notifyAll()
                    }
                    true
                }
                player.prepare()
                if (!isStopped) {
                    player.start()
                    synchronized(lock) {
                        while (!finished && !isStopped) {
                            lock.wait(200L)
                        }
                    }
                }
            } finally {
                runCatching {
                    if (player.isPlaying) player.stop()
                    player.release()
                }
                if (activeMediaPlayer === player) {
                    activeMediaPlayer = null
                }
            }
        }
    }

    private fun parseSampleRate(mimeType: String): Int? {
        val match = Regex("""rate=(\d+)""", RegexOption.IGNORE_CASE).find(mimeType)
        return match?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 8_000..48_000 }
    }

    private fun buildStyleDirection(
        languageCode: String,
        personalityMode: PersonalityMode,
        speechRate: Float
    ): String {
        val languageName = when (languageCode) {
            "bn" -> "Bengali"
            "hi" -> "Hindi"
            else -> "English"
        }

        val tone = when (personalityMode) {
            PersonalityMode.ROMANTIC, PersonalityMode.GF_LOVE ->
                "warm, kind, and gentle"
            PersonalityMode.FRIENDLY ->
                "friendly and cheerful"
            PersonalityMode.CALM ->
                "calm and peaceful"
            PersonalityMode.EXPRESSIVE ->
                "lively and expressive"
            PersonalityMode.STUDY_TUTOR ->
                "clear and encouraging"
            PersonalityMode.CODE_EXPERT ->
                "clear and confident"
            else ->
                "natural and conversational"
        }

        val pace = when {
            speechRate < 0.9f -> "relaxed pace"
            speechRate > 1.15f -> "brisk pace"
            else -> "normal pace"
        }

        return "Say in a $tone tone in $languageName at a $pace:"
    }

    fun cleanTextForSpeech(text: String): String {
        val cleaned = text
            .replace(Regex("""\[\[ACTION:[^\]]+]]"""), "")
            .replace(Regex("""```[\s\S]*?```"""), "")
            .replace(Regex("""`([^`]+)`"""), "$1")
            .replace(Regex("""[*#_~>|\[\]]"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        return if (cleaned.length > 1200) cleaned.take(1200) else cleaned
    }
}
