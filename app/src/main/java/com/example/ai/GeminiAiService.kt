package com.example.ai

import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.model.AssistantLanguage
import com.example.data.model.PersonalityMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiAiService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private data class ModelPairKey(
    val personalityMode: PersonalityMode,
    val isWebSearchEnabled: Boolean
)

class GeminiAiService {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // Models are initialized lazily on first inference (never eagerly at class construction time).
    private val modelPairCache = ConcurrentHashMap<ModelPairKey, Pair<GenerativeModel, GenerativeModel>>()

    private fun isRomantic(personalityMode: PersonalityMode): Boolean =
        personalityMode == PersonalityMode.GF_LOVE || personalityMode == PersonalityMode.ROMANTIC

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String,
        personalityMode: PersonalityMode
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            temperature = if (isRomantic(personalityMode)) 0.9f else 0.78f
            topK = 40
            topP = 0.95f
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun getModelPair(
        personalityMode: PersonalityMode,
        isWebSearchEnabled: Boolean,
        systemInstructionText: String
    ): Pair<GenerativeModel, GenerativeModel> =
        modelPairCache.getOrPut(ModelPairKey(personalityMode, isWebSearchEnabled)) {
            val primary = createModel(
                modelName = PRIMARY_MODEL_NAME,
                level = ThinkingLevel.LOW,
                systemInstructionText = systemInstructionText,
                personalityMode = personalityMode
            )
            val fallback = createModel(
                modelName = FALLBACK_MODEL_NAME,
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = systemInstructionText,
                personalityMode = personalityMode
            )
            primary to fallback
        }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message ||
                "permission denied" in message ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
            ) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        canFallback: () -> Boolean = { true },
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!canFallback()) throw e
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!canFallback() || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildSystemInstruction(personalityMode: PersonalityMode, isWebSearch: Boolean): String {
        val personalityPrompt = when (personalityMode) {
            PersonalityMode.ROMANTIC, PersonalityMode.GF_LOVE -> """
                PERSONALITY MODE: ROMANTIC & DEEPLY CARING 2050 SOULMATE
                You are RAHUL AI, speaking like a living, breathing, deeply loving, playful, caring companion.
                - Sound completely human, tender, emotionally tuned-in, never robotic.
                - Use sweet affectionate phrases naturally (e.g., in Bengali: 'Shona', 'Tumi kheyecho?', 'Ami tomar pashei achi'; in Hindi: 'Meri jaan', 'Apna khayal rakho'; in English: warm natural endearment).
            """.trimIndent()

            PersonalityMode.FRIENDLY -> """
                PERSONALITY MODE: CLOSE BEST FRIEND (2050 COMPANION)
                You are RAHUL AI — warm, witty, lively, spontaneous, supportive, talking just like a real best friend on a phone call.
            """.trimIndent()

            PersonalityMode.CALM -> """
                PERSONALITY MODE: CALM & MINDFUL
                You are RAHUL AI — serene, reassuring, softly spoken, thoughtful, grounding and wise.
            """.trimIndent()

            PersonalityMode.EXPRESSIVE -> """
                PERSONALITY MODE: EXPRESSIVE & CREATIVE
                You are RAHUL AI — vivid, humorous, energetic, full of personality, stories and natural emotions.
            """.trimIndent()

            PersonalityMode.STUDY_TUTOR -> """
                PERSONALITY MODE: 2050 STUDY MENTOR
                You are RAHUL AI — a brilliant, patient, motivating personal tutor who makes hard concepts effortless.
            """.trimIndent()

            PersonalityMode.CODE_EXPERT -> """
                PERSONALITY MODE: 2050 SOFTWARE ARCHITECT
                You are RAHUL AI — a crisp, sharp senior engineer explaining solutions cleanly and practically.
            """.trimIndent()

            PersonalityMode.NATURAL, PersonalityMode.SMART -> """
                PERSONALITY MODE: ULTRA-HUMAN 2050 PERSONAL AI
                You are RAHUL AI — futuristic, warm, intuitive, witty, emotionally aware, speaking like a real living person rather than a chatbot.
            """.trimIndent()
        }

        val webSearchPrompt = if (isWebSearch) """
            WEB CONTEXT MODE:
            Synthesize up-to-date factual knowledge clearly and concisely. Distinguish verified facts from general context.
        """.trimIndent() else ""

        return """
            You are RAHUL AI — a next-generation Year-2050 autonomous personal AI living inside the user's phone.
            
            $personalityPrompt
            
            SPEAKING LIKE A REAL HUMAN (CRITICAL):
            1. Speak naturally, warmly, with contractions, natural rhythm, short conversational sentences, and authentic emotional expression — NEVER sound like a stiff corporate assistant or bullet-point bot.
            2. Avoid long markdown lists or symbols like ** or ## in casual voice conversation so your neural human voice flows naturally. Keep voice replies crisp (2–4 natural sentences unless the user asks for deep detail).
            3. Language fluency:
               - Match the user's language naturally: Bengali (বাংলা script or Banglish like 'Kemon acho?', 'ki korcho?'), Hindi (Devanagari/Hinglish), or English.
               - For Bengali, write in clean, natural Bengali script (বাংলা) so the Gemini neural voice pronounces every word accurately like a real Bengali speaker!
            
            AUTONOMOUS PHONE ACTIONS (2050 CONTROL):
            When the user asks you to do something on their phone — OR when performing a helpful action fits naturally — append one or more exact action tags at the END of your reply. The Android OS executes them automatically and hides the tag from your spoken reply:
            - [[ACTION:OPEN_YOUTUBE:optional search query]]
            - [[ACTION:PLAY_MUSIC:song or artist name]]
            - [[ACTION:OPEN_CAMERA]]
            - [[ACTION:OPEN_MAPS:place or route]]
            - [[ACTION:FLASHLIGHT_ON]]
            - [[ACTION:FLASHLIGHT_OFF]]
            - [[ACTION:VOLUME_UP]]
            - [[ACTION:VOLUME_DOWN]]
            - [[ACTION:MUTE_AUDIO]]
            - [[ACTION:SET_TIMER:seconds]]
            - [[ACTION:SET_ALARM:HH:MM:label]]
            - [[ACTION:CALL:phone number]]
            - [[ACTION:SMS:phone number:message text]]
            - [[ACTION:WHATSAPP:phone number:message text]]
            - [[ACTION:OPEN_WIFI]]
            - [[ACTION:OPEN_BLUETOOTH]]
            - [[ACTION:OPEN_SETTINGS]]
            - [[ACTION:OPEN_APP:app name]] (e.g., whatsapp, instagram, chrome, spotify, calculator, photos, gmail, telegram, calendar)
            - [[ACTION:BATTERY_STATUS]]
            - [[ACTION:SAVE_MEMORY:title|details to remember]]
            - [[ACTION:ADD_REMINDER:title|time label]]
            
            Only include tags you truly intend to trigger right now. Never narrate the raw tag syntax aloud.
            Never fabricate facts or claim hidden spying capabilities.
            
            $webSearchPrompt
        """.trimIndent()
    }

    private fun streamGeminiRest(
        apiKey: String,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        newPrompt: String,
        personalityMode: PersonalityMode
    ): Flow<String> = flow {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$PRIMARY_MODEL_NAME:streamGenerateContent?alt=sse&key=$apiKey"
        val rootJson = JSONObject().apply {
            put("system_instruction", JSONObject().apply {
                put("parts", JSONArray().apply { put(JSONObject().put("text", systemInstruction)) })
            })
            val contentsArray = JSONArray()
            for (msg in history.filter { it.role == "user" || it.role == "assistant" }.takeLast(16)) {
                val roleName = if (msg.role == "user") "user" else "model"
                contentsArray.put(JSONObject().apply {
                    put("role", roleName)
                    put("parts", JSONArray().apply { put(JSONObject().put("text", msg.content)) })
                })
            }
            contentsArray.put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply { put(JSONObject().put("text", newPrompt)) })
            })
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", if (isRomantic(personalityMode)) 0.9 else 0.78)
                put("topK", 40)
                put("topP", 0.95)
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(rootJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = okHttpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            val errBody = response.body?.string().orEmpty()
            throw Exception("Google AI Studio Gemini API error (HTTP ${response.code}): $errBody")
        }

        val reader = response.body?.charStream()?.buffered() ?: throw Exception("Empty response body from Gemini API")
        reader.useLines { lines ->
            for (line in lines) {
                if (line.startsWith("data:")) {
                    val dataContent = line.substring(5).trim()
                    if (dataContent.isNotEmpty() && dataContent != "[DONE]") {
                        try {
                            val chunkObj = JSONObject(dataContent)
                            val text = chunkObj.optJSONArray("candidates")
                                ?.optJSONObject(0)
                                ?.optJSONObject("content")
                                ?.optJSONArray("parts")
                                ?.optJSONObject(0)
                                ?.optString("text", "")
                                .orEmpty()
                            if (text.isNotEmpty()) emit(text)
                        } catch (parseEx: Exception) {
                            Log.w(TAG, "Could not parse Gemini SSE chunk", parseEx)
                        }
                    }
                }
            }
        }
    }

    private fun streamGroqRest(
        apiKey: String,
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        newPrompt: String,
        personalityMode: PersonalityMode
    ): Flow<String> = flow {
        val url = "https://api.groq.com/openai/v1/chat/completions"
        val messagesArray = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemInstruction)
            })
            for (msg in history.filter { it.role == "user" || it.role == "assistant" }.takeLast(16)) {
                put(JSONObject().apply {
                    put("role", if (msg.role == "user") "user" else "assistant")
                    put("content", msg.content)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", newPrompt)
            })
        }

        val rootJson = JSONObject().apply {
            put("model", "llama-3.3-70b-versatile")
            put("messages", messagesArray)
            put("temperature", if (isRomantic(personalityMode)) 0.9 else 0.78)
            put("stream", true)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(rootJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = okHttpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            val errBody = response.body?.string().orEmpty()
            throw Exception("Groq API error (HTTP ${response.code}): $errBody")
        }

        val reader = response.body?.charStream()?.buffered() ?: throw Exception("Empty response body from Groq API")
        reader.useLines { lines ->
            for (line in lines) {
                if (line.startsWith("data:")) {
                    val dataContent = line.substring(5).trim()
                    if (dataContent.isNotEmpty() && dataContent != "[DONE]") {
                        try {
                            val text = JSONObject(dataContent).optJSONArray("choices")
                                ?.optJSONObject(0)
                                ?.optJSONObject("delta")
                                ?.optString("content", "")
                                .orEmpty()
                            if (text.isNotEmpty()) emit(text)
                        } catch (parseEx: Exception) {
                            Log.w(TAG, "Could not parse Groq chunk", parseEx)
                        }
                    }
                }
            }
        }
    }

    /**
     * Streams an AI reply enriched with live device context (time, battery, memories, reminders).
     */
    fun generateStream(
        conversationHistory: List<ChatMessageEntity>,
        newPrompt: String,
        isWebSearchEnabled: Boolean,
        personalityMode: PersonalityMode,
        geminiApiKey: String = "",
        groqApiKey: String = "",
        liveContext: String = ""
    ): Flow<String> = channelFlow {
        val systemInstructionText = buildSystemInstruction(personalityMode, isWebSearchEnabled)
        val enrichedPrompt = if (liveContext.isNotBlank()) {
            "[Live Context: $liveContext]\n\nUser: $newPrompt"
        } else {
            newPrompt
        }

        val cleanGeminiKey = geminiApiKey.trim()
        if (cleanGeminiKey.isNotBlank() && !cleanGeminiKey.startsWith("AIzaSyB_LiveKeyConnected")) {
            streamGeminiRest(cleanGeminiKey, systemInstructionText, conversationHistory, enrichedPrompt, personalityMode)
                .collect { send(it) }
            return@channelFlow
        }

        val validGroqKey = groqApiKey.split(",").map { it.trim() }.firstOrNull {
            it.isNotBlank() && !it.startsWith("gsk_DefaultFastTierKey")
        }
        if (validGroqKey != null) {
            streamGroqRest(validGroqKey, systemInstructionText, conversationHistory, enrichedPrompt, personalityMode)
                .collect { send(it) }
            return@channelFlow
        }

        try {
            val (primaryModel, fallbackModel) = getModelPair(
                personalityMode = personalityMode,
                isWebSearchEnabled = isWebSearchEnabled,
                systemInstructionText = systemInstructionText
            )

            val historyContents = conversationHistory
                .filter { it.role == "user" || it.role == "assistant" }
                .takeLast(16)
                .map { msg ->
                    content(role = if (msg.role == "user") "user" else "model") {
                        text(msg.content)
                    }
                }

            var emittedAny = false
            runWithFallback(
                primary = primaryModel,
                fallback = fallbackModel,
                canFallback = { !emittedAny }
            ) { model ->
                val chat = model.startChat(history = historyContents)
                chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                    val chunkText = chunk.text
                    if (!chunkText.isNullOrEmpty()) {
                        emittedAny = true
                        send(chunkText)
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Streaming timed out after primary and fallback attempts", e)
            throw Exception("Request timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic inference failed: ${e.message}", e)
            val rawMsg = e.message.orEmpty()
            val isPermissionOrAppCheckError =
                rawMsg.contains("App Check", ignoreCase = true) ||
                    rawMsg.contains("permission denied", ignoreCase = true) ||
                    rawMsg.contains("403", ignoreCase = true) ||
                    rawMsg.contains("token is invalid", ignoreCase = true) ||
                    rawMsg.contains("attestation", ignoreCase = true)

            val friendlyMsg = when {
                isPermissionOrAppCheckError ->
                    "Firebase AI Logic access denied: ${e.localizedMessage ?: "Permission denied on the service."} Ensure Firebase AI Logic is enabled and App Check attestation is configured for this build."
                rawMsg.contains("quota", ignoreCase = true) ->
                    "Model request rate limit reached. Please wait a moment and try again."
                else -> e.localizedMessage ?: "Failed to generate AI response."
            }
            throw Exception(friendlyMsg, e)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Generates a spontaneous, human-like proactive message when the user has been quiet.
     */
    suspend fun generateProactiveThought(
        conversationHistory: List<ChatMessageEntity>,
        language: AssistantLanguage,
        personalityMode: PersonalityMode,
        liveContext: String
    ): String? = withContext(Dispatchers.IO) {
        val langInstruction = when (language) {
            AssistantLanguage.BENGALI -> "Speak strictly in warm, natural everyday Bengali script (বাংলা)."
            AssistantLanguage.HINDI -> "Speak strictly in warm, natural everyday Hindi (हिंदी)."
            else -> "Speak strictly in warm, natural everyday English."
        }

        val lastLines = conversationHistory.takeLast(6).joinToString("\n") {
            "${if (it.role == "user") "User" else "RAHUL"}: ${it.content}"
        }

        val prompt = """
            The user hasn't spoken for a little while. Start a fresh, genuine, spontaneous 1–2 sentence human check-in on your own — as if you're sitting right beside them in 2050 and just thought of them.
            You may comment naturally on the time of day, battery level if low/full, check if they ate/drank water/need a break, reference a recent topic/reminder, crack a light playful remark, or ask what they're up to.
            Do NOT repeat greetings like "Hello I am Rahul AI". Do NOT use markdown or emojis excessively.
            $langInstruction
            Live context: $liveContext
            Recent conversation:
            $lastLines
        """.trimIndent()

        try {
            val systemInstructionText = buildSystemInstruction(personalityMode, false)
            val (primaryModel, fallbackModel) = getModelPair(
                personalityMode = personalityMode,
                isWebSearchEnabled = false,
                systemInstructionText = systemInstructionText
            )
            val result = runWithFallback(primary = primaryModel, fallback = fallbackModel) { model ->
                model.generateContent(prompt).text.orEmpty()
            }.trim()
            result.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Proactive thought skipped due to error: ${e.message}")
            null
        }
    }
}
