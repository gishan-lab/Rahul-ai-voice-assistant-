package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.ActionResult
import com.example.actions.PhoneActionManager
import com.example.ai.GeminiAiService
import com.example.auth.AuthHelper
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.model.ActionType
import com.example.data.model.AppThemeMode
import com.example.data.model.AssistantLanguage
import com.example.data.model.CosmicTheme
import com.example.data.model.PersonalityMode
import com.example.data.model.PhoneAction
import com.example.data.model.QuickActionCategory
import com.example.data.model.UserSettings
import com.example.data.remote.FirestoreChatRepository
import com.example.data.remote.FirestoreErrorHandler
import com.example.data.remote.OperationType
import com.example.data.repository.PreferencesRepository
import com.example.voice.VoiceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "RahulViewModel"

class MyraViewModel(
    application: Application,
    val userId: String = Firebase.auth.currentUser?.uid.orEmpty()
) : AndroidViewModel(application) {

    private val firestoreRepo = FirestoreChatRepository(application)
    private val aiService = GeminiAiService()
    private val prefRepo = PreferencesRepository(application)
    val voiceManager = VoiceManager(application)
    val phoneActionManager = PhoneActionManager(application)

    val cloudUserEmail: String?
        get() = Firebase.auth.currentUser?.email

    val cloudUserDisplayName: String?
        get() = Firebase.auth.currentUser?.displayName

    private val _isCloudSynced = MutableStateFlow(false)
    val isCloudSynced: StateFlow<Boolean> = _isCloudSynced.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> =
        if (userId.isNotBlank()) {
            firestoreRepo.observeConversations(userId)
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "users/$userId/conversations")
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        } else {
            MutableStateFlow<List<ConversationEntity>>(emptyList()).asStateFlow()
        }

    val memories: StateFlow<List<MemoryEntity>> =
        if (userId.isNotBlank()) {
            firestoreRepo.observeMemories(userId)
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "users/$userId/memories")
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        } else {
            MutableStateFlow<List<MemoryEntity>>(emptyList()).asStateFlow()
        }

    val reminders: StateFlow<List<ReminderEntity>> =
        if (userId.isNotBlank()) {
            firestoreRepo.observeReminders(userId)
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "users/$userId/reminders")
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        } else {
            MutableStateFlow<List<ReminderEntity>>(emptyList()).asStateFlow()
        }

    val settings: StateFlow<UserSettings> = prefRepo.settings

    private val _currentConversationId = MutableStateFlow<String?>(null)
    val currentConversationId: StateFlow<String?> = _currentConversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    val messages: StateFlow<List<ChatMessageEntity>> = _messages.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isWebSearchEnabled = MutableStateFlow(false)
    val isWebSearchEnabled: StateFlow<Boolean> = _isWebSearchEnabled.asStateFlow()

    private val _selectedCategory = MutableStateFlow<QuickActionCategory?>(null)
    val selectedCategory: StateFlow<QuickActionCategory?> = _selectedCategory.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _lastAutoActionBanner = MutableStateFlow<String?>(null)
    val lastAutoActionBanner: StateFlow<String?> = _lastAutoActionBanner.asStateFlow()

    private val _isProactiveThinking = MutableStateFlow(false)
    val isProactiveThinking: StateFlow<Boolean> = _isProactiveThinking.asStateFlow()

    private var profileObserverJob: Job? = null
    private var messagesObserverJob: Job? = null
    private var generationJob: Job? = null
    private var proactiveLoopJob: Job? = null
    private var lastActivityTimestampMs: Long = System.currentTimeMillis()
    private var proactiveSpeakingInProgress = false
    private var isSigningOut = false

    init {
        voiceManager.isContinuousActive.value = settings.value.continuousVoiceMode

        if (userId.isNotBlank()) {
            viewModelScope.launch {
                val initRes = firestoreRepo.ensureUserProfile(prefRepo.settings.value)
                initRes.onSuccess {
                    _isCloudSynced.value = true
                }.onFailure { err ->
                    if (!isSigningOut) _errorBanner.value = err.message
                }
            }

            profileObserverJob = viewModelScope.launch {
                firestoreRepo.observeUserProfile(userId)
                    .catch { error ->
                        handleFlowError(error, OperationType.GET, "users/$userId")
                    }
                    .collect { profile ->
                        if (profile != null) {
                            _isCloudSynced.value = true
                            val merged = profile.mergeIntoSettings(prefRepo.settings.value)
                            prefRepo.applyCloudSettings(merged)
                            voiceManager.isContinuousActive.value = merged.continuousVoiceMode
                        }
                    }
            }
        }

        viewModelScope.launch {
            voiceManager.isSpeaking.collect { isSpeaking ->
                if (!isSpeaking) {
                    _speakingMessageId.value = null
                    proactiveSpeakingInProgress = false
                }
            }
        }

        // Surface voice errors transparently when neural TTS falls back
        viewModelScope.launch {
            voiceManager.ttsError.collect { err ->
                if (!err.isNullOrBlank()) {
                    _errorBanner.value = err
                    voiceManager.clearTtsError()
                }
            }
        }

        viewModelScope.launch {
            conversations.collect { list ->
                if (_currentConversationId.value == null && list.isNotEmpty()) {
                    selectConversation(list.first().id)
                }
            }
        }

        // Continuous turn-taking coordinator: auto-resume listening after AI finishes speaking
        viewModelScope.launch {
            voiceManager.ttsPlaybackCompleted.collect { timestamp ->
                if (timestamp > 0L) {
                    lastActivityTimestampMs = System.currentTimeMillis()
                    if (voiceManager.isContinuousActive.value && !voiceManager.isPaused.value) {
                        delay(450L)
                        if (voiceManager.isContinuousActive.value &&
                            !voiceManager.isPaused.value &&
                            !voiceManager.isSpeaking.value &&
                            !voiceManager.isSynthesizingVoice.value
                        ) {
                            startVoiceInput()
                        }
                    }
                }
            }
        }

        // 2050 Proactive Auto-Talk Loop: initiates spontaneous conversation when user is silent
        proactiveLoopJob = viewModelScope.launch {
            delay(10_000L) // Brief grace period on cold app start
            while (!isSigningOut) {
                delay(5_000L)
                val currentSettings = settings.value
                if (!currentSettings.proactiveAutoTalkEnabled || voiceManager.isPaused.value) {
                    continue
                }
                val isBusy = _isLoading.value ||
                    _isProactiveThinking.value ||
                    proactiveSpeakingInProgress ||
                    voiceManager.isSpeaking.value ||
                    voiceManager.isSynthesizingVoice.value
                if (isBusy) continue

                val idleMs = System.currentTimeMillis() - lastActivityTimestampMs
                val targetMs = currentSettings.proactiveIntervalSeconds * 1000L
                if (idleMs >= targetMs) {
                    triggerProactiveTalkInternal()
                }
            }
        }
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String) {
        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreEx == null && error is CancellationException) {
            throw error
        }
        if (isSigningOut) return
        val message = FirestoreErrorHandler.handleFirestoreError(error, op, path)
        _errorBanner.value = message
    }

    private fun syncPrefsToCloud() {
        if (userId.isBlank() || isSigningOut) return
        viewModelScope.launch {
            firestoreRepo.syncPreferences(prefRepo.settings.value)
        }
    }

    private fun markUserActivity() {
        lastActivityTimestampMs = System.currentTimeMillis()
    }

    private fun buildLiveContext(): String {
        val device = phoneActionManager.getDeviceContextSummary()
        val memSummary = memories.value.take(5).joinToString("; ") { "${it.title}: ${it.content}" }
        val remSummary = reminders.value.filter { !it.isCompleted }.take(5)
            .joinToString("; ") { "${it.title} (${it.timeLabel})" }
        return buildString {
            append(device)
            if (memSummary.isNotBlank()) append(" User memories: [$memSummary].")
            if (remSummary.isNotBlank()) append(" Active reminders: [$remSummary].")
        }
    }

    fun triggerProactiveTalkNow() {
        viewModelScope.launch {
            triggerProactiveTalkInternal()
        }
    }

    private suspend fun triggerProactiveTalkInternal() {
        if (_isLoading.value || _isProactiveThinking.value || voiceManager.isSpeaking.value || isSigningOut) return
        _isProactiveThinking.value = true
        lastActivityTimestampMs = System.currentTimeMillis()

        try {
            var activeId = _currentConversationId.value
            if (activeId == null) {
                val created = firestoreRepo.createConversation(
                    title = "RAHUL 2050",
                    languageCode = settings.value.preferredLanguage.code
                ).getOrElse {
                    _errorBanner.value = it.message
                    return
                }
                activeId = created.id
                selectConversation(activeId)
            }

            val recentHistory = firestoreRepo.getRecentMessages(activeId).getOrDefault(emptyList())
            val thought = aiService.generateProactiveThought(
                conversationHistory = recentHistory,
                language = settings.value.preferredLanguage,
                personalityMode = settings.value.personalityMode,
                liveContext = buildLiveContext()
            )

            if (!thought.isNullOrBlank()) {
                val parsed = phoneActionManager.extractAiActions(thought)
                val clean = parsed.cleanText.ifBlank { thought }
                val savedMsg = firestoreRepo.addMessage(
                    conversationId = activeId,
                    role = "assistant",
                    content = clean,
                    isWebSearchUsed = false
                ).getOrElse {
                    _errorBanner.value = it.message
                    return
                }

                if (settings.value.autonomousPhoneActionsEnabled && parsed.actions.isNotEmpty()) {
                    parsed.actions.forEach { executePhoneAction(it) }
                }

                proactiveSpeakingInProgress = true
                speakMessage(savedMsg.id, clean)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Proactive companion talk failed", e)
        } finally {
            _isProactiveThinking.value = false
            lastActivityTimestampMs = System.currentTimeMillis()
        }
    }

    fun selectConversation(conversationId: String) {
        _currentConversationId.value = conversationId
        _streamingText.value = null
        _selectedCategory.value = null

        messagesObserverJob?.cancel()
        if (userId.isBlank()) return
        messagesObserverJob = viewModelScope.launch {
            firestoreRepo.observeMessages(userId, conversationId)
                .catch { error ->
                    handleFlowError(
                        error,
                        OperationType.LIST,
                        "users/$userId/conversations/$conversationId/messages"
                    )
                    emit(emptyList())
                }
                .collect { msgList ->
                    _messages.value = msgList
                }
        }
    }

    fun startNewConversation() {
        generationJob?.cancel()
        _isLoading.value = false
        _streamingText.value = null
        _selectedCategory.value = null
        markUserActivity()

        viewModelScope.launch {
            firestoreRepo.createConversation(
                title = "New Conversation",
                languageCode = settings.value.preferredLanguage.code
            ).onSuccess { newConv ->
                selectConversation(newConv.id)
            }.onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        viewModelScope.launch {
            firestoreRepo.renameConversation(id, newTitle).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteConversation(id).onSuccess {
                if (_currentConversationId.value == id) {
                    _currentConversationId.value = null
                    _messages.value = emptyList()
                }
            }.onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            firestoreRepo.clearAllConversations().onSuccess {
                _currentConversationId.value = null
                _messages.value = emptyList()
            }.onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun toggleWebSearch() {
        _isWebSearchEnabled.value = !_isWebSearchEnabled.value
    }

    fun selectCategory(category: QuickActionCategory?) {
        _selectedCategory.value = if (_selectedCategory.value?.id == category?.id) null else category
    }

    fun sendMessage(promptText: String, isFromVoiceCall: Boolean = false) {
        if (promptText.isBlank() || _isLoading.value || isSigningOut) return
        markUserActivity()

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            var activeId = _currentConversationId.value
            if (activeId == null) {
                val newConv = firestoreRepo.createConversation(
                    title = "New Conversation",
                    languageCode = settings.value.preferredLanguage.code
                ).getOrElse {
                    _errorBanner.value = it.message
                    return@launch
                }
                activeId = newConv.id
                selectConversation(activeId)
            }

            val isSearch = _isWebSearchEnabled.value
            firestoreRepo.addMessage(
                conversationId = activeId,
                role = "user",
                content = promptText,
                isWebSearchUsed = isSearch
            ).onFailure { err ->
                _errorBanner.value = err.message
            }

            _isLoading.value = true
            _streamingText.value = ""
            val accumulated = StringBuilder()

            try {
                val recentHistory = firestoreRepo.getRecentMessages(activeId).getOrDefault(_messages.value)

                aiService.generateStream(
                    conversationHistory = recentHistory,
                    newPrompt = promptText,
                    isWebSearchEnabled = isSearch,
                    personalityMode = settings.value.personalityMode,
                    geminiApiKey = settings.value.geminiApiKey,
                    groqApiKey = settings.value.groqApiKey,
                    liveContext = buildLiveContext()
                ).collect { chunk ->
                    accumulated.append(chunk)
                    _streamingText.value = accumulated.toString()
                        .replace(Regex("""\[\[ACTION:[^\]]*]]?"""), "")
                }

                val rawFinal = accumulated.toString().trim()
                if (rawFinal.isNotEmpty()) {
                    val parsed = phoneActionManager.extractAiActions(rawFinal)
                    val cleanFinal = parsed.cleanText.ifBlank { rawFinal }
                    val savedMsg = firestoreRepo.addMessage(
                        conversationId = activeId,
                        role = "assistant",
                        content = cleanFinal,
                        isWebSearchUsed = isSearch
                    ).getOrNull()
                    _streamingText.value = null

                    if (settings.value.autonomousPhoneActionsEnabled && parsed.actions.isNotEmpty()) {
                        parsed.actions.forEach { executePhoneAction(it) }
                    }

                    if (isFromVoiceCall || settings.value.isAutoVoiceEnabled) {
                        speakMessage(savedMsg?.id ?: UUID.randomUUID().toString(), cleanFinal)
                    }
                } else {
                    firestoreRepo.addMessage(
                        conversationId = activeId,
                        role = "error",
                        content = "Received an empty response from the AI model. Please try asking again.",
                        isWebSearchUsed = isSearch
                    )
                    _streamingText.value = null
                }
            } catch (e: CancellationException) {
                _streamingText.value = null
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Generation error", e)
                val errorMsg = e.localizedMessage ?: "Could not complete the request. Please check connectivity and retry."
                firestoreRepo.addMessage(
                    conversationId = activeId,
                    role = "error",
                    content = errorMsg,
                    isWebSearchUsed = isSearch
                )
                _streamingText.value = null
                _errorBanner.value = errorMsg
            } finally {
                _isLoading.value = false
                markUserActivity()
            }
        }
    }

    fun retryLastMessage() {
        val lastUserMessage = _messages.value.lastOrNull { it.role == "user" }
        if (lastUserMessage != null) sendMessage(lastUserMessage.content)
    }

    fun startVoiceInput() {
        markUserActivity()
        val langCode = when (settings.value.preferredLanguage) {
            AssistantLanguage.BENGALI -> "bn-BD"
            AssistantLanguage.HINDI -> "hi-IN"
            else -> "en-US"
        }
        voiceManager.startListening(langCode)
    }

    fun stopVoiceInput() {
        voiceManager.stopListening()
    }

    fun resetSpeechState() {
        voiceManager.resetSpeechState()
    }

    fun speakMessage(messageId: String, text: String) {
        _speakingMessageId.value = messageId
        val s = settings.value
        val langCode = when (s.preferredLanguage) {
            AssistantLanguage.BENGALI -> "bn"
            AssistantLanguage.HINDI -> "hi"
            else -> "en"
        }
        voiceManager.speak(
            text = text,
            languageCode = langCode,
            pitch = s.speechPitch,
            speechRate = s.speechRate,
            useNeuralVoice = s.useNeuralVoice,
            voiceName = s.voiceName,
            personalityMode = s.personalityMode
        )
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
        _speakingMessageId.value = null
    }

    fun executePhoneAction(action: PhoneAction) {
        when (action.type) {
            ActionType.SAVE_MEMORY -> {
                addMemory(
                    title = action.extraText ?: "Memory",
                    content = action.secondaryText ?: action.description
                )
                _lastAutoActionBanner.value = "Saved memory: ${action.extraText ?: action.title}"
            }
            ActionType.ADD_REMINDER -> {
                addReminder(
                    title = action.extraText ?: action.title,
                    timeLabel = action.secondaryText ?: "Today",
                    description = "Added autonomously by RAHUL AI"
                )
                _lastAutoActionBanner.value = "Reminder added: ${action.extraText ?: action.title}"
            }
            else -> {
                when (val result = phoneActionManager.executeAction(action)) {
                    is ActionResult.Success -> _lastAutoActionBanner.value = result.message
                    is ActionResult.Error -> _errorBanner.value = result.message
                }
            }
        }
    }

    fun detectPhoneAction(text: String): PhoneAction? = phoneActionManager.detectPhoneAction(text)

    fun updateTheme(mode: AppThemeMode) {
        prefRepo.setThemeMode(mode)
    }

    fun updateLanguage(language: AssistantLanguage) {
        prefRepo.setLanguage(language)
        syncPrefsToCloud()
    }

    fun updatePersonalityMode(personality: PersonalityMode) {
        prefRepo.setPersonalityMode(personality)
        syncPrefsToCloud()
    }

    fun updateCosmicTheme(theme: CosmicTheme) {
        prefRepo.setCosmicTheme(theme)
        syncPrefsToCloud()
    }

    fun toggleContinuousVoice(enabled: Boolean) {
        prefRepo.setContinuousVoiceMode(enabled)
        voiceManager.isContinuousActive.value = enabled
        markUserActivity()
        syncPrefsToCloud()
    }

    fun toggleUseNeuralVoice(enabled: Boolean) {
        prefRepo.setUseNeuralVoice(enabled)
        syncPrefsToCloud()
    }

    fun toggleProactiveAutoTalk(enabled: Boolean) {
        prefRepo.setProactiveAutoTalk(enabled)
        markUserActivity()
        syncPrefsToCloud()
    }

    fun updateProactiveIntervalSeconds(seconds: Int) {
        prefRepo.setProactiveIntervalSeconds(seconds)
        markUserActivity()
        syncPrefsToCloud()
    }

    fun toggleAutonomousPhoneActions(enabled: Boolean) {
        prefRepo.setAutonomousPhoneActions(enabled)
        syncPrefsToCloud()
    }

    fun updateVoiceName(name: String) {
        prefRepo.setVoiceName(name)
        syncPrefsToCloud()
    }

    fun toggleAutoVoice(enabled: Boolean) {
        prefRepo.setAutoVoice(enabled)
        syncPrefsToCloud()
    }

    fun updateSpeechRate(rate: Float) {
        prefRepo.setSpeechRate(rate)
        syncPrefsToCloud()
    }

    fun updateSpeechPitch(pitch: Float) {
        prefRepo.setSpeechPitch(pitch)
        syncPrefsToCloud()
    }

    fun updateHeartParticles(enabled: Boolean) = prefRepo.setHeartParticlesEnabled(enabled)
    fun clearErrorBanner() { _errorBanner.value = null }
    fun clearAutoActionBanner() { _lastAutoActionBanner.value = null }

    // Memory Management (Firestore-backed)
    fun addMemory(title: String, content: String) {
        viewModelScope.launch {
            firestoreRepo.addMemory(title, content).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteMemory(id).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            firestoreRepo.clearAllMemories().onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    // Reminders & Timers Management (Firestore-backed)
    fun addReminder(title: String, timeLabel: String, description: String = "") {
        viewModelScope.launch {
            firestoreRepo.addReminder(title, timeLabel, description).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun toggleReminder(id: String, completed: Boolean) {
        viewModelScope.launch {
            firestoreRepo.toggleReminder(id, completed).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteReminder(id).onFailure { err ->
                _errorBanner.value = err.message
            }
        }
    }

    fun launchNativeTimer(seconds: Int) {
        executePhoneAction(
            PhoneAction(
                id = UUID.randomUUID().toString(),
                type = ActionType.SET_TIMER,
                title = "Timer: ${seconds / 60}m",
                description = "Native Android countdown timer",
                timerSeconds = seconds
            )
        )
    }

    // API keys remain strictly local in SharedPreferences (never synced to Firestore)
    fun saveGeminiApiKey(key: String) = prefRepo.setGeminiApiKey(key)
    fun saveGroqApiKey(key: String) = prefRepo.setGroqApiKey(key)

    fun pauseVoiceCall() = voiceManager.pauseConversation()

    fun resumeVoiceCall() {
        val langCode = when (settings.value.preferredLanguage) {
            AssistantLanguage.BENGALI -> "bn-BD"
            AssistantLanguage.HINDI -> "hi-IN"
            else -> "en-US"
        }
        voiceManager.resumeConversation(langCode)
        markUserActivity()
    }

    fun togglePauseVoiceCall() {
        if (voiceManager.isPaused.value) resumeVoiceCall() else pauseVoiceCall()
    }

    fun signOut(context: Context) {
        if (isSigningOut) return
        isSigningOut = true
        viewModelScope.launch {
            withContext(NonCancellable) {
                proactiveLoopJob?.cancel()
                profileObserverJob?.cancel()
                messagesObserverJob?.cancel()
                generationJob?.cancel()
                voiceManager.stopSpeaking()
                voiceManager.stopListening()
                AuthHelper.signOutSafely(context)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        proactiveLoopJob?.cancel()
        profileObserverJob?.cancel()
        messagesObserverJob?.cancel()
        generationJob?.cancel()
        voiceManager.release()
    }
}
