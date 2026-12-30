package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.AssistantLanguage
import com.example.data.model.PersonalityMode
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("rahul_ai_user_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserSettings {
        val themeStr = prefs.getString(KEY_THEME, AppThemeMode.DARK.name) ?: AppThemeMode.DARK.name
        val theme = try { AppThemeMode.valueOf(themeStr) } catch (_: Exception) { AppThemeMode.DARK }

        val cosmicThemeStr = prefs.getString(KEY_COSMIC_THEME, com.example.data.model.CosmicTheme.COSMIC_ROSE.name) ?: com.example.data.model.CosmicTheme.COSMIC_ROSE.name
        val cosmicTheme = try { com.example.data.model.CosmicTheme.valueOf(cosmicThemeStr) } catch (_: Exception) { com.example.data.model.CosmicTheme.COSMIC_ROSE }

        val langCode = prefs.getString(KEY_LANGUAGE, AssistantLanguage.BENGALI.code) ?: AssistantLanguage.BENGALI.code
        val lang = AssistantLanguage.entries.find { it.code == langCode } ?: AssistantLanguage.BENGALI

        val personalityStr = prefs.getString(KEY_PERSONALITY, PersonalityMode.NATURAL.name) ?: PersonalityMode.NATURAL.name
        val personality = try { PersonalityMode.valueOf(personalityStr) } catch (_: Exception) { PersonalityMode.NATURAL }

        val autoVoice = prefs.getBoolean(KEY_AUTO_VOICE, true)
        val continuousVoice = prefs.getBoolean(KEY_CONTINUOUS_VOICE, true)
        val useNeuralVoice = prefs.getBoolean(KEY_USE_NEURAL_VOICE, true)
        val proactiveAutoTalk = prefs.getBoolean(KEY_PROACTIVE_AUTO_TALK, true)
        val proactiveInterval = prefs.getInt(KEY_PROACTIVE_INTERVAL, 45)
        val autonomousActions = prefs.getBoolean(KEY_AUTONOMOUS_ACTIONS, true)
        val voiceName = prefs.getString(KEY_VOICE_NAME, "Aoede (Warm Human)") ?: "Aoede (Warm Human)"
        val rate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f)
        val pitch = prefs.getFloat(KEY_SPEECH_PITCH, 1.0f)
        val webSearch = prefs.getBoolean(KEY_WEB_SEARCH, false)
        val heartParticles = prefs.getBoolean(KEY_HEART_PARTICLES, true)
        val geminiKey = prefs.getString(KEY_GEMINI_API_KEY, "") ?: ""
        val groqKey = prefs.getString(KEY_GROQ_API_KEY, "") ?: ""

        return UserSettings(
            themeMode = theme,
            cosmicTheme = cosmicTheme,
            preferredLanguage = lang,
            personalityMode = personality,
            isAutoVoiceEnabled = autoVoice,
            continuousVoiceMode = continuousVoice,
            useNeuralVoice = useNeuralVoice,
            proactiveAutoTalkEnabled = proactiveAutoTalk,
            proactiveIntervalSeconds = proactiveInterval,
            autonomousPhoneActionsEnabled = autonomousActions,
            voiceName = voiceName,
            speechRate = rate,
            speechPitch = pitch,
            isWebSearchGroundingDefault = webSearch,
            isHeartParticlesEnabled = heartParticles,
            geminiApiKey = geminiKey,
            groqApiKey = groqKey
        )
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setLanguage(language: AssistantLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _settings.value = _settings.value.copy(preferredLanguage = language)
    }

    fun setPersonalityMode(personality: PersonalityMode) {
        prefs.edit().putString(KEY_PERSONALITY, personality.name).apply()
        _settings.value = _settings.value.copy(personalityMode = personality)
    }

    fun setAutoVoice(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_VOICE, enabled).apply()
        _settings.value = _settings.value.copy(isAutoVoiceEnabled = enabled)
    }

    fun setSpeechRate(rate: Float) {
        prefs.edit().putFloat(KEY_SPEECH_RATE, rate).apply()
        _settings.value = _settings.value.copy(speechRate = rate)
    }

    fun setSpeechPitch(pitch: Float) {
        prefs.edit().putFloat(KEY_SPEECH_PITCH, pitch).apply()
        _settings.value = _settings.value.copy(speechPitch = pitch)
    }

    fun setWebSearchDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEB_SEARCH, enabled).apply()
        _settings.value = _settings.value.copy(isWebSearchGroundingDefault = enabled)
    }

    fun setHeartParticlesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HEART_PARTICLES, enabled).apply()
        _settings.value = _settings.value.copy(isHeartParticlesEnabled = enabled)
    }

    fun setGeminiApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
        _settings.value = _settings.value.copy(geminiApiKey = key.trim())
    }

    fun setGroqApiKey(key: String) {
        prefs.edit().putString(KEY_GROQ_API_KEY, key.trim()).apply()
        _settings.value = _settings.value.copy(groqApiKey = key.trim())
    }

    fun setCosmicTheme(theme: com.example.data.model.CosmicTheme) {
        prefs.edit().putString(KEY_COSMIC_THEME, theme.name).apply()
        _settings.value = _settings.value.copy(cosmicTheme = theme)
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONTINUOUS_VOICE, enabled).apply()
        _settings.value = _settings.value.copy(continuousVoiceMode = enabled)
    }

    fun setVoiceName(name: String) {
        prefs.edit().putString(KEY_VOICE_NAME, name).apply()
        _settings.value = _settings.value.copy(voiceName = name)
    }

    fun setUseNeuralVoice(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_NEURAL_VOICE, enabled).apply()
        _settings.value = _settings.value.copy(useNeuralVoice = enabled)
    }

    fun setProactiveAutoTalk(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PROACTIVE_AUTO_TALK, enabled).apply()
        _settings.value = _settings.value.copy(proactiveAutoTalkEnabled = enabled)
    }

    fun setProactiveIntervalSeconds(seconds: Int) {
        val safe = seconds.coerceIn(20, 300)
        prefs.edit().putInt(KEY_PROACTIVE_INTERVAL, safe).apply()
        _settings.value = _settings.value.copy(proactiveIntervalSeconds = safe)
    }

    fun setAutonomousPhoneActions(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTONOMOUS_ACTIONS, enabled).apply()
        _settings.value = _settings.value.copy(autonomousPhoneActionsEnabled = enabled)
    }

    fun applyCloudSettings(cloud: UserSettings) {
        val current = _settings.value
        val merged = cloud.copy(
            geminiApiKey = current.geminiApiKey,
            groqApiKey = current.groqApiKey
        )
        prefs.edit()
            .putString(KEY_LANGUAGE, merged.preferredLanguage.code)
            .putString(KEY_PERSONALITY, merged.personalityMode.name)
            .putString(KEY_COSMIC_THEME, merged.cosmicTheme.name)
            .putString(KEY_VOICE_NAME, merged.voiceName)
            .putFloat(KEY_SPEECH_RATE, merged.speechRate)
            .putFloat(KEY_SPEECH_PITCH, merged.speechPitch)
            .putBoolean(KEY_USE_NEURAL_VOICE, merged.useNeuralVoice)
            .putBoolean(KEY_CONTINUOUS_VOICE, merged.continuousVoiceMode)
            .putBoolean(KEY_PROACTIVE_AUTO_TALK, merged.proactiveAutoTalkEnabled)
            .putInt(KEY_PROACTIVE_INTERVAL, merged.proactiveIntervalSeconds)
            .putBoolean(KEY_AUTONOMOUS_ACTIONS, merged.autonomousPhoneActionsEnabled)
            .putBoolean(KEY_AUTO_VOICE, merged.isAutoVoiceEnabled)
            .apply()
        _settings.value = merged
    }

    fun getGeminiApiKey(): String {
        return _settings.value.geminiApiKey
    }

    fun getGroqApiKey(): String {
        return _settings.value.groqApiKey
    }

    companion object {
        private const val KEY_THEME = "key_theme_mode"
        private const val KEY_COSMIC_THEME = "key_cosmic_theme"
        private const val KEY_LANGUAGE = "key_language"
        private const val KEY_PERSONALITY = "key_personality_mode"
        private const val KEY_AUTO_VOICE = "key_auto_voice"
        private const val KEY_CONTINUOUS_VOICE = "key_continuous_voice"
        private const val KEY_USE_NEURAL_VOICE = "key_use_neural_voice"
        private const val KEY_PROACTIVE_AUTO_TALK = "key_proactive_auto_talk"
        private const val KEY_PROACTIVE_INTERVAL = "key_proactive_interval_sec"
        private const val KEY_AUTONOMOUS_ACTIONS = "key_autonomous_actions"
        private const val KEY_VOICE_NAME = "key_voice_name"
        private const val KEY_SPEECH_RATE = "key_speech_rate"
        private const val KEY_SPEECH_PITCH = "key_speech_pitch"
        private const val KEY_WEB_SEARCH = "key_web_search"
        private const val KEY_HEART_PARTICLES = "key_heart_particles"
        private const val KEY_GEMINI_API_KEY = "key_gemini_api_key"
        private const val KEY_GROQ_API_KEY = "key_groq_api_key"
    }
}
