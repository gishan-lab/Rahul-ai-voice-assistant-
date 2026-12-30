package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import com.example.data.model.AppThemeMode
import com.example.ui.components.NavTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveVoiceCallScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ScreenAutomationAccessScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VoiceLanguageScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MyraViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class Screen {
    SPLASH,
    HOME,
    CHATS_LIST,
    LIVE_VOICE_CALL,
    CHAT,
    SETTINGS_HUB,
    SETTINGS_CONNECTIONS,
    SETTINGS_VOICE_LANG,
    SETTINGS_PHONE_CONTROL,
    SETTINGS_PERMISSIONS,
    SCREEN_AUTOMATION,
    MEMORY,
    REMINDERS
}

class MainActivity : ComponentActivity() {
    private val openVoiceCallTrigger = mutableStateOf(0L)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(com.example.overlay.EXTRA_OPEN_VOICE_CALL, false)) {
            openVoiceCallTrigger.value = System.currentTimeMillis()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before Compose UI or Firebase calls
        configureAppCheck(this, intent)

        val launchedForVoiceCall = intent?.getBooleanExtra(com.example.overlay.EXTRA_OPEN_VOICE_CALL, false) == true

        // Enable edge-to-edge system insets
        enableEdgeToEdge()

        setContent {
            val auth = remember { Firebase.auth }
            var currentUser by remember { mutableStateOf(auth.currentUser) }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose {
                    auth.removeAuthStateListener(listener)
                }
            }

            val user = currentUser
            if (user == null) {
                MyApplicationTheme(darkTheme = true) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        AuthScreen(
                            onSignedIn = { signedInUser ->
                                currentUser = signedInUser
                            }
                        )
                    }
                }
            } else {
                key(user.uid) {
                    val myraViewModel: MyraViewModel = viewModel(
                        key = user.uid,
                        factory = viewModelFactory {
                            initializer { MyraViewModel(application, user.uid) }
                        }
                    )
                    val userSettings by myraViewModel.settings.collectAsState()
                    val conversations by myraViewModel.conversations.collectAsState()
                    val memories by myraViewModel.memories.collectAsState()
                    val reminders by myraViewModel.reminders.collectAsState()

                    val isDarkTheme = when (userSettings.themeMode) {
                        AppThemeMode.DARK -> true
                        AppThemeMode.LIGHT -> false
                        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }

                    MyApplicationTheme(darkTheme = isDarkTheme) {
                        Surface(modifier = Modifier.fillMaxSize()) {
                            var currentScreen by remember {
                                mutableStateOf(if (launchedForVoiceCall) Screen.LIVE_VOICE_CALL else Screen.SPLASH)
                            }
                            val trigger by openVoiceCallTrigger
                            androidx.compose.runtime.LaunchedEffect(trigger) {
                                if (trigger > 0L) {
                                    currentScreen = Screen.LIVE_VOICE_CALL
                                }
                            }

                    // Hardware back navigation handler
                    BackHandler(enabled = currentScreen != Screen.HOME && currentScreen != Screen.SPLASH) {
                        when (currentScreen) {
                            Screen.CHAT -> currentScreen = Screen.CHATS_LIST
                            Screen.CHATS_LIST, Screen.SETTINGS_HUB, Screen.LIVE_VOICE_CALL -> currentScreen = Screen.HOME
                            Screen.SCREEN_AUTOMATION -> currentScreen = Screen.SETTINGS_PERMISSIONS
                            Screen.SETTINGS_CONNECTIONS,
                            Screen.SETTINGS_VOICE_LANG,
                            Screen.SETTINGS_PHONE_CONTROL,
                            Screen.SETTINGS_PERMISSIONS -> currentScreen = Screen.SETTINGS_HUB
                            Screen.MEMORY, Screen.REMINDERS -> currentScreen = Screen.CHATS_LIST
                            else -> currentScreen = Screen.HOME
                        }
                    }

                    fun navigateToTab(tab: NavTab) {
                        currentScreen = when (tab) {
                            NavTab.HOME -> Screen.HOME
                            NavTab.CHATS, NavTab.CHAT, NavTab.HISTORY -> Screen.CHATS_LIST
                            NavTab.SETTINGS -> Screen.SETTINGS_HUB
                        }
                    }

                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_transition"
                    ) { screen ->
                        when (screen) {
                            Screen.SPLASH -> {
                                SplashScreen(
                                    onFinishSplash = { currentScreen = Screen.HOME }
                                )
                            }
                            Screen.HOME -> {
                                HomeScreen(
                                    viewModel = myraViewModel,
                                    onNavigateToSettings = { currentScreen = Screen.SETTINGS_HUB },
                                    onNavigateToChat = { currentScreen = Screen.CHATS_LIST },
                                    onNavigateToHistory = { currentScreen = Screen.CHATS_LIST },
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL },
                                    onSelectQuickPrompt = { prompt ->
                                        myraViewModel.sendMessage(prompt)
                                        currentScreen = Screen.CHAT
                                    }
                                )
                            }
                            Screen.CHATS_LIST -> {
                                ChatsListScreen(
                                    viewModel = myraViewModel,
                                    onOpenConversation = { id ->
                                        myraViewModel.selectConversation(id)
                                        currentScreen = Screen.CHAT
                                    },
                                    onNewChat = {
                                        myraViewModel.startNewConversation()
                                        currentScreen = Screen.CHAT
                                    },
                                    onNavigateToHome = { currentScreen = Screen.HOME },
                                    onNavigateToSettings = { currentScreen = Screen.SETTINGS_HUB }
                                )
                            }
                            Screen.LIVE_VOICE_CALL -> {
                                LiveVoiceCallScreen(
                                    viewModel = myraViewModel,
                                    onMinimize = { currentScreen = Screen.HOME },
                                    onEndCall = { currentScreen = Screen.HOME }
                                )
                            }
                            Screen.CHAT -> {
                                ChatScreen(
                                    viewModel = myraViewModel,
                                    onBack = { currentScreen = Screen.CHATS_LIST },
                                    onTabSelected = ::navigateToTab,
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL }
                                )
                            }
                            Screen.SETTINGS_HUB -> {
                                SettingsHubScreen(
                                    viewModel = myraViewModel,
                                    onBack = { currentScreen = Screen.HOME },
                                    onNavigateToHome = { currentScreen = Screen.HOME },
                                    onNavigateToChats = { currentScreen = Screen.CHATS_LIST }
                                )
                            }
                            Screen.SETTINGS_CONNECTIONS -> {
                                ConnectionsScreen(
                                    viewModel = myraViewModel,
                                    onBack = { currentScreen = Screen.SETTINGS_HUB },
                                    onTabSelected = ::navigateToTab,
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL }
                                )
                            }
                            Screen.SETTINGS_VOICE_LANG -> {
                                VoiceLanguageScreen(
                                    settings = userSettings,
                                    onUpdateLanguage = { myraViewModel.updateLanguage(it) },
                                    onUpdatePersonality = { myraViewModel.updatePersonalityMode(it) },
                                    onUpdateSpeechRate = { myraViewModel.updateSpeechRate(it) },
                                    onToggleAutoVoice = { myraViewModel.toggleAutoVoice(it) },
                                    onBack = { currentScreen = Screen.SETTINGS_HUB },
                                    onTabSelected = ::navigateToTab,
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL }
                                )
                            }
                            Screen.SETTINGS_PHONE_CONTROL -> {
                                PhoneControlScreen(
                                    onNavigateToPermissions = { currentScreen = Screen.SETTINGS_PERMISSIONS },
                                    onNavigateToAutomation = { currentScreen = Screen.SCREEN_AUTOMATION },
                                    onBack = { currentScreen = Screen.SETTINGS_HUB },
                                    onTabSelected = ::navigateToTab,
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL }
                                )
                            }
                            Screen.SETTINGS_PERMISSIONS -> {
                                PermissionsScreen(
                                    onNavigateToAutomation = { currentScreen = Screen.SCREEN_AUTOMATION },
                                    onBack = { currentScreen = Screen.SETTINGS_HUB },
                                    onTabSelected = ::navigateToTab,
                                    onOpenVoiceCall = { currentScreen = Screen.LIVE_VOICE_CALL }
                                )
                            }
                            Screen.SCREEN_AUTOMATION -> {
                                ScreenAutomationAccessScreen(
                                    onBack = { currentScreen = Screen.SETTINGS_PERMISSIONS }
                                )
                            }
                            Screen.MEMORY -> {
                                MemoryScreen(
                                    memories = memories,
                                    onAddMemory = { title, content -> myraViewModel.addMemory(title, content) },
                                    onDeleteMemory = { id -> myraViewModel.deleteMemory(id) },
                                    onClearAllMemories = { myraViewModel.clearAllMemories() },
                                    onBack = { currentScreen = Screen.CHATS_LIST }
                                )
                            }
                            Screen.REMINDERS -> {
                                RemindersScreen(
                                    reminders = reminders,
                                    onAddReminder = { title, timeLabel, desc -> myraViewModel.addReminder(title, timeLabel, desc) },
                                    onToggleReminder = { id, completed -> myraViewModel.toggleReminder(id, completed) },
                                    onDeleteReminder = { id -> myraViewModel.deleteReminder(id) },
                                    onLaunchNativeTimer = { seconds -> myraViewModel.launchNativeTimer(seconds) },
                                    onBack = { currentScreen = Screen.CHATS_LIST }
                                )
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
