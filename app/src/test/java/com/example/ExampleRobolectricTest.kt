package com.example

import com.example.data.model.AppThemeMode
import com.example.data.model.AssistantLanguage
import com.example.data.model.CosmicTheme
import com.example.data.model.PersonalityMode
import com.example.data.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fast JVM unit tests verifying RAHUL AI models, themes, conversation styles, and language configuration.
 */
class ExampleRobolectricTest {

    @Test
    fun testDefaultUserSettings() {
        val settings = UserSettings()
        assertEquals(AppThemeMode.DARK, settings.themeMode)
        assertEquals(CosmicTheme.COSMIC_ROSE, settings.cosmicTheme)
        assertEquals(AssistantLanguage.BENGALI, settings.preferredLanguage)
        assertEquals(PersonalityMode.NATURAL, settings.personalityMode)
        assertTrue(settings.continuousVoiceMode)
        assertEquals("Aoede (Warm Human)", settings.voiceName)
    }

    @Test
    fun testCosmicThemeColors() {
        assertEquals("Cosmic Rose", CosmicTheme.COSMIC_ROSE.displayName)
        assertEquals("Midnight", CosmicTheme.MIDNIGHT.displayName)
        assertEquals("Aurora", CosmicTheme.AURORA.displayName)
        assertEquals("Sunset", CosmicTheme.SUNSET.displayName)
        assertEquals("Lavender", CosmicTheme.LAVENDER.displayName)
        assertEquals(5, CosmicTheme.entries.size)
    }

    @Test
    fun testPersonalityModes() {
        assertEquals("Natural", PersonalityMode.NATURAL.displayName)
        assertEquals("Friendly", PersonalityMode.FRIENDLY.displayName)
        assertEquals("Calm", PersonalityMode.CALM.displayName)
        assertEquals("Expressive", PersonalityMode.EXPRESSIVE.displayName)
        assertEquals("Romantic", PersonalityMode.ROMANTIC.displayName)
    }

    @Test
    fun testAssistantLanguages() {
        assertEquals("bn", AssistantLanguage.BENGALI.code)
        assertEquals("hi", AssistantLanguage.HINDI.code)
        assertEquals("en", AssistantLanguage.ENGLISH.code)
        assertNotNull(AssistantLanguage.BENGALI.greeting)
        assertTrue(AssistantLanguage.BENGALI.greeting.contains("রাহুল"))
    }
}
