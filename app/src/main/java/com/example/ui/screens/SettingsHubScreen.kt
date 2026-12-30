package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AssistantLanguage
import com.example.data.model.CosmicTheme
import com.example.data.model.PersonalityMode
import com.example.ui.components.BottomNavDock
import com.example.ui.components.NavTab
import com.example.ui.theme.CosmicCardBg
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicCardBorderGlow
import com.example.ui.theme.CosmicDarkBg
import com.example.ui.theme.CosmicRose
import com.example.ui.theme.CosmicRoseGlow
import com.example.ui.theme.CosmicTextMuted
import com.example.ui.theme.CosmicTextPrimary
import com.example.ui.theme.CosmicTextSubtle
import com.example.ui.theme.CosmicVerifiedGreen
import com.example.ui.viewmodel.MyraViewModel

/**
 * Screen 3: "Settings" screen matching Screenshot 3 (download__2__f1e00f63.jpeg) 1:1.
 * Features AI Connection (Gemini Verified), Language dropdown, Voice with audio preview & speed slider,
 * 5 Conversation Style chips, Continuous Mode switch, 5 Theme preview cards, Microphone Permission,
 * Privacy, and Clear Conversation History.
 */
@Composable
fun SettingsHubScreen(
    viewModel: MyraViewModel,
    onBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToChats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    val settings by viewModel.settings.collectAsState()

    var showManageAiDialog by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showVoiceMenu by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    val isCloudSynced by viewModel.isCloudSynced.collectAsState()

    var localGeminiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var localSpeechRate by remember(settings.speechRate) { mutableFloatStateOf(settings.speechRate) }

    val hasMicPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    var isMicAllowed by remember { mutableStateOf(hasMicPermission) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        isMicAllowed = granted
        if (granted) {
            Toast.makeText(context, "Microphone access granted!", Toast.LENGTH_SHORT).show()
        }
    }

    val isOverlayRunning by com.example.overlay.AiOverlayService.isRunning.collectAsState()
    val overlayLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (android.provider.Settings.canDrawOverlays(context)) {
            com.example.overlay.AiOverlayService.start(context)
            Toast.makeText(context, "Floating Display Overlay enabled!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Overlay permission is needed to show the floating shortcut.", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CosmicDarkBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 86.dp) // clearance for BottomNavDock
        ) {
            // Top Bar: RAHUL AI ♡ | Settings | Mascot Cat on Stardust
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "RAHUL AI",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = 1.sp,
                            color = CosmicTextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "♡",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Light,
                            color = CosmicRoseGlow
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Settings",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextPrimary
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Make it yours — smarter, kinder, always with you.",
                        fontSize = 12.sp,
                        color = CosmicTextMuted
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.cosmic_cat_mascot),
                    contentDescription = "Cosmic Cat Mascot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 82.dp, height = 66.dp)
                )
            }

            // 1. AI Connection Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showManageAiDialog = true }
                    .testTag("settings_ai_connection_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBox(icon = Icons.Default.AutoAwesome)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "AI Connection",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CosmicTextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFF60A5FA),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Gemini",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CosmicTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Connected",
                                        tint = CosmicRoseGlow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "Connected and ready",
                                    fontSize = 11.sp,
                                    color = CosmicTextMuted
                                )
                            }
                        }

                        // Verified Pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF10281F),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1F523D))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(CosmicVerifiedGreen)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Verified",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CosmicVerifiedGreen
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = CosmicVerifiedGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Model: Gemini 4 Hydrogen | Fast • Reliable • Multimodal",
                            fontSize = 10.5.sp,
                            color = CosmicTextSubtle
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showManageAiDialog = true }
                        ) {
                            Text(
                                text = "Manage",
                                fontSize = 11.sp,
                                color = CosmicTextMuted
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = CosmicTextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1B. Account & Cloud Sync Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_account_card")
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        SettingsIconBox(icon = Icons.Default.CloudDone)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = viewModel.cloudUserDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = viewModel.cloudUserEmail?.takeIf { it.isNotBlank() }
                                    ?: "Signed in with Firebase Auth",
                                fontSize = 11.sp,
                                color = CosmicTextMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isCloudSynced) "Firestore Cloud Sync active" else "Syncing with Firestore...",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicVerifiedGreen
                            )
                        }
                    }

                    TextButton(
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = CosmicRoseGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sign Out",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CosmicRoseGlow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Language Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguageMenu = true }
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.Default.Language)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Language",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Choose your preferred language",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    // Dropdown Pill
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E0E32),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF381852)),
                            modifier = Modifier.clickable { showLanguageMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (settings.preferredLanguage) {
                                        AssistantLanguage.BENGALI -> "বাংলা (Bengali)"
                                        AssistantLanguage.HINDI -> "हिंदी (Hindi)"
                                        else -> "English"
                                    },
                                    fontSize = 12.sp,
                                    color = CosmicTextPrimary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = CosmicTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showLanguageMenu,
                            onDismissRequest = { showLanguageMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("বাংলা (Bengali)") },
                                onClick = {
                                    viewModel.updateLanguage(AssistantLanguage.BENGALI)
                                    showLanguageMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("हिंदी (Hindi)") },
                                onClick = {
                                    viewModel.updateLanguage(AssistantLanguage.HINDI)
                                    showLanguageMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("English") },
                                onClick = {
                                    viewModel.updateLanguage(AssistantLanguage.ENGLISH)
                                    showLanguageMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Voice Card with Audio Waveform Preview & Speed Slider (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBox(icon = Icons.Default.Mic)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Voice",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CosmicTextPrimary
                                )
                                Text(
                                    text = "Choose how Rahul speaks",
                                    fontSize = 11.5.sp,
                                    color = CosmicTextMuted
                                )
                            }
                        }

                        // Voice Selector Dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF1E0E32),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF381852)),
                                modifier = Modifier.clickable { showVoiceMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = settings.voiceName,
                                        fontSize = 12.sp,
                                        color = CosmicTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = CosmicTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showVoiceMenu,
                                onDismissRequest = { showVoiceMenu = false }
                            ) {
                                com.example.voice.GeminiVoices.ALL_VOICES.forEach { (display, _) ->
                                    DropdownMenuItem(
                                        text = { Text(display) },
                                        onClick = {
                                            viewModel.updateVoiceName(display)
                                            showVoiceMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Audio Waveform Preview Bar & Speed Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Left: Play Button + Waveform bars
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF200F33))
                                .border(1.dp, Color(0xFF3B1954), RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clickable {
                                    val previewText = when (settings.preferredLanguage) {
                                        AssistantLanguage.BENGALI -> "নমস্কার! আমি রাহুল, আপনার ব্যক্তিগত সহকারী।"
                                        AssistantLanguage.HINDI -> "नमस्ते! मैं राहुल हूँ, आपकी सेवा में उपस्थित।"
                                        else -> "Hello! I am Rahul, your personal assistant."
                                    }
                                    viewModel.speakMessage("preview", previewText)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(CosmicRose, CosmicRoseGlow)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play Preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            WaveformPreviewBars(tint = CosmicRoseGlow)
                        }

                        // Right: Speech Speed Slider
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Speech Speed",
                                    fontSize = 11.sp,
                                    color = CosmicTextMuted
                                )
                                Text(
                                    text = when {
                                        localSpeechRate < 0.9f -> "Slow"
                                        localSpeechRate > 1.15f -> "Fast"
                                        else -> "Normal"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CosmicTextPrimary
                                )
                            }

                            Slider(
                                value = localSpeechRate,
                                onValueChange = {
                                    localSpeechRate = it
                                    viewModel.updateSpeechRate(it)
                                },
                                valueRange = 0.75f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = CosmicRose,
                                    inactiveTrackColor = Color(0xFF28133E)
                                ),
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Conversation Style Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.AutoMirrored.Filled.Chat)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Conversation Style",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Set Rahul's personality",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Style Chips: [🍃 Natural] [😊 Friendly] [🪷 Calm] [✦ Expressive] [❤️ Romantic]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            PersonalityMode.NATURAL to "🍃 Natural",
                            PersonalityMode.FRIENDLY to "😊 Friendly",
                            PersonalityMode.CALM to "🪷 Calm",
                            PersonalityMode.EXPRESSIVE to "✦ Expressive",
                            PersonalityMode.ROMANTIC to "❤️ Romantic"
                        ).forEach { (mode, label) ->
                            val isSelected = settings.personalityMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) Color(0xFF381228) else Color(0xFF1E0E32)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) CosmicRoseGlow else Color(0xFF381852),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable { viewModel.updatePersonalityMode(mode) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else CosmicTextMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Description of active style
                    Column {
                        Text(
                            text = settings.personalityMode.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CosmicTextPrimary
                        )
                        Text(
                            text = settings.personalityMode.description,
                            fontSize = 11.sp,
                            color = CosmicTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5. Continuous Mode Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBox(icon = Icons.Default.AllInclusive)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Continuous Mode",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CosmicTextPrimary
                                )
                                Text(
                                    text = "Keep the conversation flowing",
                                    fontSize = 11.5.sp,
                                    color = CosmicTextMuted
                                )
                            }
                        }

                        Switch(
                            checked = settings.continuousVoiceMode,
                            onCheckedChange = { checked ->
                                viewModel.toggleContinuousVoice(checked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CosmicRose,
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E0E32),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF381852)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "•|||•",
                                fontSize = 12.sp,
                                color = CosmicRoseGlow,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (settings.continuousVoiceMode) "Default: ON" else "Manual Mode",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CosmicTextPrimary
                                )
                                Text(
                                    text = "Rahul will keep listening until you stop.",
                                    fontSize = 10.5.sp,
                                    color = CosmicTextMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5B. 2050 Autonomy, Human Neural Voice & Floating Overlay Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorderGlow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.Default.AutoAwesome)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "2050 Autonomous AI",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Human voice, proactive talk & floating overlay",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Gemini 3.1 Neural Human Voice toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Human Neural Voice (Gemini 3.1)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Expressive human speech in Bengali, Hindi & English",
                                fontSize = 10.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                        Switch(
                            checked = settings.useNeuralVoice,
                            onCheckedChange = { viewModel.toggleUseNeuralVoice(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF0EA5E9),
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Proactive Auto-Talk toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Proactive Auto-Talk",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Starts chatting on its own when you are quiet",
                                fontSize = 10.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                        Switch(
                            checked = settings.proactiveAutoTalkEnabled,
                            onCheckedChange = { viewModel.toggleProactiveAutoTalk(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CosmicRose,
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(25 to "25s", 45 to "45s", 90 to "90s", 180 to "3m").forEach { (sec, label) ->
                            val selected = settings.proactiveIntervalSeconds == sec
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0xFF381228) else Color(0xFF1E0E32))
                                    .border(
                                        1.dp,
                                        if (selected) CosmicRoseGlow else Color(0xFF381852),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { viewModel.updateProactiveIntervalSeconds(sec) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color.White else CosmicTextMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(onClick = { viewModel.triggerProactiveTalkNow() }) {
                            Text("Speak Now", fontSize = 11.5.sp, color = CosmicRoseGlow)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Autonomous Phone Actions toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Autonomous Phone Actions",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Apps, torch, volume, alarms, reminders & memories",
                                fontSize = 10.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                        Switch(
                            checked = settings.autonomousPhoneActionsEnabled,
                            onCheckedChange = { viewModel.toggleAutonomousPhoneActions(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CosmicRose,
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Floating Display Overlay toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Floating Display Overlay",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = if (isOverlayRunning) "Active on screen • draggable shortcut" else "Quick bubble over any app",
                                fontSize = 10.5.sp,
                                color = if (isOverlayRunning) CosmicVerifiedGreen else CosmicTextMuted
                            )
                        }
                        Switch(
                            checked = isOverlayRunning,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (android.provider.Settings.canDrawOverlays(context)) {
                                        com.example.overlay.AiOverlayService.start(context)
                                    } else {
                                        overlayLauncher.launch(
                                            android.content.Intent(
                                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                android.net.Uri.parse("package:${context.packageName}")
                                            )
                                        )
                                    }
                                } else {
                                    com.example.overlay.AiOverlayService.stop(context)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CosmicVerifiedGreen,
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            ),
                            modifier = Modifier.testTag("settings_overlay_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 6. Theme Card (Matching Screenshot 3 with 5 theme preview cards)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBox(icon = Icons.Default.ColorLens)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Theme",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CosmicTextPrimary
                                )
                                Text(
                                    text = "Choose the look you love",
                                    fontSize = 11.5.sp,
                                    color = CosmicTextMuted
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = settings.cosmicTheme.displayName,
                                fontSize = 12.sp,
                                color = CosmicTextMuted
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = CosmicTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 5 Theme Preview Cards Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val themeItems = listOf(
                            Triple(CosmicTheme.COSMIC_ROSE, "Cosmic Rose", R.drawable.theme_cosmic_rose),
                            Triple(CosmicTheme.MIDNIGHT, "Midnight", R.drawable.theme_midnight),
                            Triple(CosmicTheme.AURORA, "Aurora", R.drawable.theme_aurora),
                            Triple(CosmicTheme.SUNSET, "Sunset", R.drawable.theme_sunset),
                            Triple(CosmicTheme.LAVENDER, "Lavender", R.drawable.theme_lavender)
                        )

                        themeItems.forEach { (theme, name, drawableRes) ->
                            val isSelected = settings.cosmicTheme == theme
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { viewModel.updateCosmicTheme(theme) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            if (isSelected) 2.dp else 1.dp,
                                            if (isSelected) CosmicRoseGlow else Color(0xFF381852),
                                            RoundedCornerShape(12.dp)
                                        )
                                ) {
                                    Image(
                                        painter = painterResource(id = drawableRes),
                                        contentDescription = name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(3.dp)
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(CosmicRose),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = name,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) CosmicTextPrimary else CosmicTextMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 7. Microphone Permission Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (!isMicAllowed) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.Default.Mic)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Microphone Permission",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Needed for voice conversations",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    // Allowed / Request Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMicAllowed) Color(0xFF10281F) else Color(0xFF28133E),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isMicAllowed) Color(0xFF1F523D) else Color(0xFF381852)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isMicAllowed) CosmicVerifiedGreen else CosmicRoseGlow)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isMicAllowed) "Allowed" else "Request",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMicAllowed) CosmicVerifiedGreen else CosmicRoseGlow
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = if (isMicAllowed) CosmicVerifiedGreen else CosmicRoseGlow,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 8. Privacy Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPrivacyDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.Default.Security)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Privacy",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Your data stays private and secure",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = CosmicTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 9. Clear Conversation History Card (Matching Screenshot 3)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CosmicCardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showClearHistoryDialog = true }
                    .testTag("settings_clear_history_card")
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBox(icon = Icons.Default.Delete)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Clear Conversation History",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "Delete all your chats with Rahul",
                                fontSize = 11.5.sp,
                                color = CosmicTextMuted
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = CosmicTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Floating Bottom Navigation Dock (Tab 3: Settings Active)
        BottomNavDock(
            currentTab = NavTab.SETTINGS,
            onTabSelected = { tab ->
                when (tab) {
                    NavTab.HOME -> onNavigateToHome()
                    NavTab.CHATS, NavTab.CHAT, NavTab.HISTORY -> onNavigateToChats()
                    NavTab.SETTINGS -> {}
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // Manage AI / API Keys Dialog
    if (showManageAiDialog) {
        AlertDialog(
            onDismissRequest = { showManageAiDialog = false },
            title = { Text("AI Connection Management", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Configure your Gemini or Groq API key. If left blank, the app uses verified Google AI Studio Gemini API logic directly.",
                        fontSize = 12.sp,
                        color = CosmicTextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = localGeminiKey,
                        onValueChange = { localGeminiKey = it },
                        label = { Text("Google AI Studio Gemini API Key") },
                        placeholder = { Text("AIzaSy...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveGeminiApiKey(localGeminiKey)
                        showManageAiDialog = false
                        Toast.makeText(context, "API Key updated successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicRose)
                ) {
                    Text("Save & Verify")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManageAiDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Clear History Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear All Chats?", fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently delete all your conversation history and messages with Rahul AI.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllConversations()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "All chats cleared.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicRose)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Sign Out Confirmation Dialog
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Your conversations, memories, and reminders remain safely backed up to your Google account in Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicRose)
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Privacy Dialog
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Security", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your conversations, memories, reminders, and preferences are isolated to your signed-in Google account in Firebase Firestore under strict per-user security rules. API keys you enter stay strictly on this device and are never uploaded.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CosmicRose)
                ) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun SettingsIconBox(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF5B1736), Color(0xFF380E21))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CosmicRoseGlow,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun WaveformPreviewBars(tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val heights = listOf(4, 10, 16, 8, 14, 20, 12, 6, 18, 10, 4)
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(h.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint)
            )
        }
    }
}
