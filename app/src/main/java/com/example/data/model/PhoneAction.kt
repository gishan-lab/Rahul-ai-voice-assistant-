package com.example.data.model

enum class ActionType {
    OPEN_YOUTUBE,
    OPEN_CAMERA,
    OPEN_MAPS,
    OPEN_DIALER,
    SEND_SMS,
    OPEN_SETTINGS,
    SET_TIMER,
    SET_ALARM,
    OPEN_URL,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE_AUDIO,
    OPEN_WIFI,
    OPEN_BLUETOOTH,
    OPEN_APP,
    PLAY_MUSIC,
    OPEN_WHATSAPP,
    BATTERY_STATUS,
    SAVE_MEMORY,
    ADD_REMINDER
}

data class PhoneAction(
    val id: String,
    val type: ActionType,
    val title: String,
    val description: String,
    val intentUri: String? = null,
    val packageName: String? = null,
    val extraText: String? = null,
    val timerSeconds: Int? = null,
    val phoneNumber: String? = null,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    val secondaryText: String? = null
)

enum class PersonalityMode(val id: String, val displayName: String, val description: String) {
    NATURAL("natural", "Natural", "Balanced, thoughtful and adapts to your tone."),
    FRIENDLY("friendly", "Friendly", "Warm, energetic and conversational."),
    CALM("calm", "Calm", "Peaceful, reassuring and mindful."),
    EXPRESSIVE("expressive", "Expressive", "Enthusiastic, creative and vivid."),
    ROMANTIC("romantic", "Romantic", "Affectionate, caring and emotionally sweet."),

    // Aliases for compatibility
    SMART("smart", "Natural", "Balanced, thoughtful and adapts to your tone."),
    GF_LOVE("gf_love", "Romantic", "Affectionate, caring and emotionally sweet."),
    STUDY_TUTOR("study", "Study Tutor", "Patient academic mentor with clear step-by-step guidance"),
    CODE_EXPERT("coder", "Code & Tech Expert", "Software engineer explaining algorithms, syntax & architectures")
}

data class DynamicPrompt(
    val text: String,
    val category: String,
    val iconName: String = "auto_awesome"
)
