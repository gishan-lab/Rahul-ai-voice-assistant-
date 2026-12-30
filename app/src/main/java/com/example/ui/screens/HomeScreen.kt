package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AssistantLanguage
import com.example.ui.components.BottomNavDock
import com.example.ui.components.NavTab
import com.example.ui.theme.CosmicCardBg
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicCardBorderGlow
import com.example.ui.theme.CosmicDarkBg
import com.example.ui.theme.CosmicPillBg
import com.example.ui.theme.CosmicRose
import com.example.ui.theme.CosmicRoseGlow
import com.example.ui.theme.CosmicRoseSoft
import com.example.ui.theme.CosmicTextMuted
import com.example.ui.theme.CosmicTextPrimary
import com.example.ui.theme.CosmicTextSubtle
import com.example.ui.viewmodel.MyraViewModel
import com.example.voice.SpeechInputState
import kotlinx.coroutines.launch

/**
 * Screen 1: "RAHUL AI" conversation + live cosmic orb voice interface + Today's focus pill +
 * continuous mode pill + Bengali/Hindi/English switcher + Stop/Mic button + text input +
 * "Today's Tasks" interactive checklist.
 * Matches Screenshot 1 (download_24a98412.jpeg) 1:1.
 */
@Composable
fun HomeScreen(
    viewModel: MyraViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onOpenVoiceCall: () -> Unit,
    onSelectQuickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val streamingText by viewModel.streamingText.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSpeaking by viewModel.voiceManager.isSpeaking.collectAsState()
    val isSynthesizingVoice by viewModel.voiceManager.isSynthesizingVoice.collectAsState()
    val activeVoiceEngine by viewModel.voiceManager.activeVoiceEngine.collectAsState()
    val isProactiveThinking by viewModel.isProactiveThinking.collectAsState()
    val lastAutoActionBanner by viewModel.lastAutoActionBanner.collectAsState()
    val errorBanner by viewModel.errorBanner.collectAsState()
    val isOverlayRunning by com.example.overlay.AiOverlayService.isRunning.collectAsState()
    val speechInputState by viewModel.voiceManager.speechInputState.collectAsState()
    val isContinuousActive by viewModel.voiceManager.isContinuousActive.collectAsState()

    var inputMessage by remember { mutableStateOf("") }

    // Interactive state for Today's Study Tasks
    val tasksCompleted = remember {
        mutableStateMapOf(
            "maths" to true,
            "english" to true,
            "law" to false,
            "physics" to false,
            "coding" to true
        )
    }

    val totalCompletedCount = tasksCompleted.values.count { it }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startVoiceInput()
        } else {
            Toast.makeText(context, "Microphone permission is required for voice interaction.", Toast.LENGTH_SHORT).show()
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (android.provider.Settings.canDrawOverlays(context)) {
            com.example.overlay.AiOverlayService.start(context)
            Toast.makeText(context, "RAHUL AI Display Overlay ON!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Display Over Other Apps permission is needed for the floating shortcut.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(lastAutoActionBanner) {
        lastAutoActionBanner?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearAutoActionBanner()
        }
    }

    LaunchedEffect(errorBanner) {
        errorBanner?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearErrorBanner()
        }
    }

    // Intercept speech recognition results into input field and optionally send
    LaunchedEffect(speechInputState) {
        when (val state = speechInputState) {
            is SpeechInputState.Success -> {
                if (state.recognizedText.isNotBlank()) {
                    inputMessage = state.recognizedText
                    viewModel.sendMessage(state.recognizedText)
                    inputMessage = ""
                    viewModel.resetSpeechState()
                }
            }
            else -> {}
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
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 86.dp) // Clearance for BottomNavDock
        ) {
            // Top App Bar: "RAHUL AI ♡" + Today's focus pill (Left) | Mascot Cat (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    // Title: RAHUL AI ♡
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

                    Spacer(modifier = Modifier.height(4.dp))

                    // Pill: •|||• Today's focus • 5 tasks >
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CosmicPillBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                        modifier = Modifier
                            .clickable {
                                coroutineScope.launch {
                                    scrollState.animateScrollTo(scrollState.maxValue)
                                }
                            }
                            .testTag("today_focus_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiveWaveformMini(tint = CosmicRoseGlow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Today's focus • 5 tasks",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = CosmicTextPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = CosmicTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Mascot Cat on Stardust with glowing heart line
                Image(
                    painter = painterResource(id = R.drawable.cosmic_cat_mascot),
                    contentDescription = "Cosmic Cat Mascot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = 82.dp, height = 66.dp)
                        .testTag("top_cat_mascot")
                )
            }

            // Message Bubble Snippet Preview (Matching Screenshot 1)
            val latestUserMsg = messages.lastOrNull { it.role == "user" }?.content
            val latestAiMsg = streamingText ?: messages.lastOrNull { it.role == "assistant" }?.content

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // User Message Bubble (Right-aligned)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                            .background(Color(0xFF2B123D))
                            .border(1.dp, Color(0xFF4C1D6B), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = latestUserMsg ?: "আজকের পড়ার রুটিন বানিয়ে দাও",
                                fontSize = 13.5.sp,
                                color = CosmicTextPrimary
                            )
                            Text(
                                text = "9:41 PM ✓✓",
                                fontSize = 10.sp,
                                color = CosmicRoseSoft
                            )
                        }
                    }
                }

                // Assistant Message Bubble (Left-aligned with sparkle icon)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.Top
                ) {
                    // Circular Sparkle badge
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38144E))
                            .border(1.dp, CosmicRoseGlow.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = CosmicRoseGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                            .background(Color(0xFF170928))
                            .border(1.dp, CosmicCardBorder, RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = latestAiMsg ?: "অবশ্যই, রাহুল! আজকের জন্য তোমার পড়ার রুটিন তৈরি করে দিচ্ছি। তোমার লক্ষ্য: WBJEE + Semester + Law প্রস্তুতি।",
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = CosmicTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "9:41 PM",
                                fontSize = 10.sp,
                                color = CosmicTextSubtle
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Central Glowing Cosmic Voice Orb (Exact match to Screenshot 1)
            val isListening = speechInputState is SpeechInputState.Listening

            val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
            val orbPulseScale by infiniteTransition.animateFloat(
                initialValue = if (isListening || isSpeaking || isLoading) 0.96f else 0.98f,
                targetValue = if (isListening || isSpeaking || isLoading) 1.06f else 1.02f,
                animationSpec = infiniteRepeatable(
                    animation = tween(if (isListening || isSpeaking) 900 else 1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "orbPulse"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                contentAlignment = Alignment.Center
            ) {
                // Ambient Radial Glow Backdrop
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .scale(orbPulseScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    CosmicRoseGlow.copy(alpha = 0.35f),
                                    CosmicRose.copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // High-resolution luminous cosmic orb image
                Image(
                    painter = painterResource(id = R.drawable.cosmic_orb_glow),
                    contentDescription = "Cosmic Voice Orb",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(190.dp)
                        .scale(orbPulseScale)
                        .clickable {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                if (isListening) viewModel.stopVoiceInput()
                                else viewModel.startVoiceInput()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("central_cosmic_orb")
                )

                // Live Audio Waveform & Status overlay inside orb
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    LiveWaveformInsideOrb(isActive = isListening || isSpeaking)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            isListening -> "Listening..."
                            isProactiveThinking -> "Reaching out..."
                            isSynthesizingVoice -> "Creating human voice..."
                            isLoading -> "Thinking..."
                            isSpeaking -> "Speaking (${if (activeVoiceEngine == com.example.voice.ActiveVoiceEngine.GEMINI_NEURAL) "HD Neural" else "Device"})"
                            else -> "Tap to speak"
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CosmicTextPrimary,
                        modifier = Modifier.shadow(8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2050 Quick Control Bar: Floating Overlay | Auto-Talk | HD Neural Voice
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isOverlayRunning) Color(0xFF3A1236) else CosmicPillBg,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isOverlayRunning) CosmicRoseGlow else CosmicCardBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            if (isOverlayRunning) {
                                com.example.overlay.AiOverlayService.stop(context)
                            } else if (android.provider.Settings.canDrawOverlays(context)) {
                                com.example.overlay.AiOverlayService.start(context)
                            } else {
                                val intent = android.content.Intent(
                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    android.net.Uri.parse("package:${context.packageName}")
                                )
                                overlayPermissionLauncher.launch(intent)
                            }
                        }
                        .testTag("home_overlay_toggle")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (isOverlayRunning) "● Overlay ON" else "○ Overlay OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOverlayRunning) Color(0xFF34D399) else CosmicTextPrimary
                        )
                        Text(
                            text = "Floating shortcut",
                            fontSize = 9.5.sp,
                            color = CosmicTextMuted
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (settings.proactiveAutoTalkEnabled) Color(0xFF28123D) else CosmicPillBg,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (settings.proactiveAutoTalkEnabled) CosmicRoseGlow else CosmicCardBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            viewModel.toggleProactiveAutoTalk(!settings.proactiveAutoTalkEnabled)
                        }
                        .testTag("home_autotalk_toggle")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (settings.proactiveAutoTalkEnabled) "✦ Auto-Talk ON" else "Auto-Talk OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (settings.proactiveAutoTalkEnabled) CosmicRoseGlow else CosmicTextMuted
                        )
                        Text(
                            text = "Every ${settings.proactiveIntervalSeconds}s idle",
                            fontSize = 9.5.sp,
                            color = CosmicTextMuted
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (settings.useNeuralVoice) Color(0xFF102A38) else CosmicPillBg,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (settings.useNeuralVoice) Color(0xFF38BDF8) else CosmicCardBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            viewModel.toggleUseNeuralVoice(!settings.useNeuralVoice)
                        }
                        .testTag("home_neural_voice_toggle")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (settings.useNeuralVoice) "HD Human" else "Device TTS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (settings.useNeuralVoice) Color(0xFF7DD3FC) else CosmicTextMuted
                        )
                        Text(
                            text = if (settings.useNeuralVoice) "Gemini 3.1" else "Offline voice",
                            fontSize = 9.5.sp,
                            color = CosmicTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode Controls Row: [∞ Continuous Mode [toggle]] | [🌐 বাংলা | हिन्दी | English]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Pill: Continuous Mode
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CosmicPillBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "∞",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CosmicRoseGlow
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Continuous Mode",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = CosmicTextPrimary
                            )
                        }

                        Switch(
                            checked = isContinuousActive,
                            onCheckedChange = { checked ->
                                viewModel.toggleContinuousVoice(checked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CosmicRose,
                                uncheckedThumbColor = CosmicTextMuted,
                                uncheckedTrackColor = Color(0xFF28133E)
                            ),
                            modifier = Modifier
                                .scale(0.75f)
                                .testTag("home_continuous_mode_switch")
                        )
                    }
                }

                // Right Pill: Language Switcher [বাংলা | हिन्दी | English]
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CosmicPillBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                    modifier = Modifier.height(44.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            tint = CosmicRoseGlow,
                            modifier = Modifier.size(16.dp)
                        )

                        LanguageChip(
                            label = "বাংলা",
                            isSelected = settings.preferredLanguage == AssistantLanguage.BENGALI,
                            onClick = { viewModel.updateLanguage(AssistantLanguage.BENGALI) }
                        )

                        LanguageChip(
                            label = "हिन्दी",
                            isSelected = settings.preferredLanguage == AssistantLanguage.HINDI,
                            onClick = { viewModel.updateLanguage(AssistantLanguage.HINDI) }
                        )

                        LanguageChip(
                            label = "English",
                            isSelected = settings.preferredLanguage == AssistantLanguage.ENGLISH,
                            onClick = { viewModel.updateLanguage(AssistantLanguage.ENGLISH) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons: Square Stop Button | Large Circular Glowing Rose Mic Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Square Stop Button: [ ■ Stop ]
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1E0E32))
                        .border(1.dp, CosmicCardBorder, RoundedCornerShape(16.dp))
                        .clickable {
                            viewModel.stopVoiceInput()
                            viewModel.stopSpeaking()
                        }
                        .testTag("home_stop_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Stop",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = CosmicTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.width(22.dp))

                // Large Circular Glowing Mic Button (Matching Screenshot 1)
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clickable {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                if (isListening) viewModel.stopVoiceInput()
                                else viewModel.startVoiceInput()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("home_main_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    // Outer radiant rose halo
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        CosmicRoseGlow.copy(alpha = 0.5f),
                                        CosmicRose.copy(alpha = 0.2f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(2.dp, CosmicRoseGlow, CircleShape)
                    )

                    // Inner White/Pink Circular Mic Button
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFFFD1DC),
                                        CosmicRose
                                    )
                                )
                            )
                            .shadow(12.dp, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = Color(0xFF140524),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Message Input Bar: ✦ Type a message... [ ➤ ]
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF160A26),
                border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = CosmicRoseGlow,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    OutlinedTextField(
                        value = inputMessage,
                        onValueChange = { inputMessage = it },
                        placeholder = {
                            Text(
                                text = "Type a message...",
                                fontSize = 14.sp,
                                color = CosmicTextMuted
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_message_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputMessage.isNotBlank()) {
                                    viewModel.sendMessage(inputMessage.trim())
                                    inputMessage = ""
                                }
                            }
                        )
                    )

                    // Circular Pink Send Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(CosmicRose, CosmicRoseGlow)
                                )
                            )
                            .clickable {
                                if (inputMessage.isNotBlank()) {
                                    viewModel.sendMessage(inputMessage.trim())
                                    inputMessage = ""
                                }
                            }
                            .testTag("home_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // "Today's Tasks" Section (Header: Today's Tasks | 3/5 done with progress bar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Today's Tasks",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CosmicTextPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$totalCompletedCount/5 done",
                        fontSize = 12.sp,
                        color = CosmicTextMuted
                    )

                    // Mini Progress Bar
                    Box(
                        modifier = Modifier
                            .width(60.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF28133E))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(totalCompletedCount / 5f)
                                .height(5.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(CosmicRose, CosmicRoseGlow))
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Card 1: Study Plan (Today) with interactive checklist
            CardStudyPlan(
                tasksCompleted = tasksCompleted,
                onToggle = { key -> tasksCompleted[key] = !(tasksCompleted[key] ?: false) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Card 2: Coding Practice
            CardCodingPractice(
                isCompleted = tasksCompleted["coding"] ?: true,
                onToggle = { tasksCompleted["coding"] = !(tasksCompleted["coding"] ?: false) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Card 3: Law Question
            CardLawQuestion(
                isCompleted = tasksCompleted["law"] ?: false,
                onToggle = { tasksCompleted["law"] = !(tasksCompleted["law"] ?: false) }
            )
        }

        // Floating Bottom Navigation Dock (Tab 1: RAHUL AI Active)
        BottomNavDock(
            currentTab = NavTab.HOME,
            onTabSelected = { tab ->
                when (tab) {
                    NavTab.HOME -> {}
                    NavTab.CHATS, NavTab.CHAT, NavTab.HISTORY -> onNavigateToChat()
                    NavTab.SETTINGS -> onNavigateToSettings()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun LanguageChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) CosmicRose.copy(alpha = 0.4f) else Color.Transparent)
            .border(
                if (isSelected) 1.dp else 0.dp,
                if (isSelected) CosmicRoseGlow else Color.Transparent,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) Color.White else CosmicTextMuted
        )
    }
}

@Composable
private fun CardStudyPlan(
    tasksCompleted: Map<String, Boolean>,
    onToggle: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CosmicCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            // Header: Book icon | Study Plan (Today) | >
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF3B1228)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Book,
                            contentDescription = null,
                            tint = CosmicRoseGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = "Study Plan (Today)",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextPrimary
                    )
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CosmicTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Subtasks checklist (Matching Screenshot 1)
            TaskCheckItem(
                title = "Maths – Chapter 7 (Coordinate Geometry) – 1.5 hrs",
                time = "9:00 AM – 10:30 AM",
                isChecked = tasksCompleted["maths"] ?: true,
                onToggle = { onToggle("maths") }
            )

            TaskCheckItem(
                title = "English – Mock Test (Sectional) – 1 hr",
                time = "11:00 AM – 12:00 PM",
                isChecked = tasksCompleted["english"] ?: true,
                onToggle = { onToggle("english") }
            )

            TaskCheckItem(
                title = "Law – Indian Constitution (Part III) – 1.5 hrs",
                time = "2:00 PM – 3:30 PM",
                isChecked = tasksCompleted["law"] ?: false,
                onToggle = { onToggle("law") }
            )

            TaskCheckItem(
                title = "Physics – Current Electricity – 1 hr",
                time = "7:00 PM – 8:00 PM",
                isChecked = tasksCompleted["physics"] ?: false,
                onToggle = { onToggle("physics") }
            )
        }
    }
}

@Composable
private fun TaskCheckItem(
    title: String,
    time: String,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Check circle
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (isChecked) CosmicRose else Color.Transparent)
                .border(1.dp, if (isChecked) CosmicRoseGlow else CosmicTextSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isChecked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (isChecked) FontWeight.Medium else FontWeight.Normal,
                color = if (isChecked) CosmicTextPrimary else CosmicTextMuted
            )
            Text(
                text = time,
                fontSize = 10.sp,
                color = CosmicTextSubtle
            )
        }
    }
}

@Composable
private fun CardCodingPractice(
    isCompleted: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CosmicCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F3528)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = "Coding Practice",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextPrimary
                    )
                    Text(
                        text = "LeetCode – 2 problems (Arrays + Strings)",
                        fontSize = 11.5.sp,
                        color = CosmicTextMuted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "1/2",
                    fontSize = 12.sp,
                    color = CosmicTextMuted
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF28133E))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(4.dp)
                            .background(CosmicRose)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CosmicTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CardLawQuestion(
    isCompleted: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CosmicCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF38144E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = null,
                        tint = Color(0xFFC084FC),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = "Law Question",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CosmicTextPrimary
                    )
                    Text(
                        text = "CrPC Section 41 – key provisions (summary)",
                        fontSize = 11.5.sp,
                        color = CosmicTextMuted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Completed",
                    tint = CosmicRoseGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CosmicTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveWaveformMini(tint: Color) {
    Canvas(modifier = Modifier.size(width = 16.dp, height = 12.dp)) {
        val barWidth = 1.8.dp.toPx()
        val spacing = 2.dp.toPx()
        val heights = listOf(4.dp.toPx(), 9.dp.toPx(), 12.dp.toPx(), 7.dp.toPx())
        val startX = 0f
        heights.forEachIndexed { index, h ->
            val x = startX + index * (barWidth + spacing)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = tint,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun LiveWaveformInsideOrb(isActive: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_bars")
    val h1 by infiniteTransition.animateFloat(
        initialValue = 6f, targetValue = 24f,
        animationSpec = infiniteRepeatable(tween(400, easing = LinearEasing), RepeatMode.Reverse),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 18f, targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(350, easing = LinearEasing), RepeatMode.Reverse),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 10f, targetValue = 28f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
        label = "h3"
    )

    Canvas(modifier = Modifier.size(width = 44.dp, height = 30.dp)) {
        val barWidth = 3.dp.toPx()
        val spacing = 3.5.dp.toPx()
        val heights = if (isActive) {
            listOf(h1.dp.toPx(), h2.dp.toPx(), h3.dp.toPx(), h1.dp.toPx(), h2.dp.toPx())
        } else {
            listOf(6.dp.toPx(), 14.dp.toPx(), 20.dp.toPx(), 14.dp.toPx(), 6.dp.toPx())
        }

        val totalW = heights.size * barWidth + (heights.size - 1) * spacing
        val startX = (size.width - totalW) / 2f

        heights.forEachIndexed { index, h ->
            val x = startX + index * (barWidth + spacing)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private val LinearEasing = androidx.compose.animation.core.LinearEasing
