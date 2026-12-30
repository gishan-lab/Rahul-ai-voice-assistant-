package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicRoseGlow
import com.example.ui.theme.CosmicTextMuted

enum class NavTab {
    HOME,      // RAHUL AI
    CHATS,     // Chats
    SETTINGS,  // Settings
    // Backwards compatibility aliases
    CHAT,
    HISTORY
}

/**
 * 3-Tab Floating Bottom Navigation Dock matching Screenshots 1, 2, and 3:
 * Tab 1: [•|||•] RAHUL AI
 * Tab 2: [💬] Chats
 * Tab 3: [⚙️] Settings
 */
@Composable
fun BottomNavDock(
    currentTab: NavTab,
    onTabSelected: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    onOrbClick: (() -> Unit)? = null
) {
    val isHomeActive = currentTab == NavTab.HOME
    val isChatsActive = currentTab == NavTab.CHATS || currentTab == NavTab.CHAT || currentTab == NavTab.HISTORY
    val isSettingsActive = currentTab == NavTab.SETTINGS

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(24.dp, RoundedCornerShape(33.dp)),
            shape = RoundedCornerShape(33.dp),
            color = Color(0xF210051C), // Deep dark translucent velvety violet
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        CosmicCardBorder.copy(alpha = 0.8f),
                        Color(0xFF5B2284).copy(alpha = 0.5f),
                        CosmicCardBorder.copy(alpha = 0.8f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                // Tab 1: RAHUL AI (Audio bars icon)
                NavDockTabCustom(
                    label = "RAHUL AI",
                    isSelected = isHomeActive,
                    onClick = { onTabSelected(NavTab.HOME) },
                    testTag = "nav_tab_rahul_ai",
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    WaveformTabIcon(tint = tint)
                }

                // Tab 2: Chats (Chat bubble icon)
                NavDockTabStandard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    label = "Chats",
                    isSelected = isChatsActive,
                    onClick = { onTabSelected(NavTab.CHATS) },
                    testTag = "nav_tab_chats",
                    modifier = Modifier.weight(1f)
                )

                // Tab 3: Settings (Gear/flower icon)
                NavDockTabStandard(
                    icon = Icons.Default.Settings,
                    label = "Settings",
                    isSelected = isSettingsActive,
                    onClick = { onTabSelected(NavTab.SETTINGS) },
                    testTag = "nav_tab_settings",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NavDockTabStandard(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val activeColor = CosmicRoseGlow
    val inactiveColor = CosmicTextMuted
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        label = "tab_color"
    )

    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor
        )
    }
}

@Composable
private fun NavDockTabCustom(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconSlot: @Composable (tint: Color) -> Unit
) {
    val activeColor = CosmicRoseGlow
    val inactiveColor = CosmicTextMuted
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        label = "tab_custom_color"
    )

    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        iconSlot(contentColor)

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor
        )
    }
}

/**
 * 5-bar vertical waveform icon as seen in Tab 1 (RAHUL AI) in Screenshots.
 */
@Composable
private fun WaveformTabIcon(tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val barWidth = 2.4.dp.toPx()
        val spacing = 2.6.dp.toPx()
        val heights = listOf(8.dp.toPx(), 16.dp.toPx(), 22.dp.toPx(), 14.dp.toPx(), 8.dp.toPx())
        val totalWidth = heights.size * barWidth + (heights.size - 1) * spacing
        val startX = (size.width - totalWidth) / 2f

        heights.forEachIndexed { index, height ->
            val x = startX + index * (barWidth + spacing)
            val y = (size.height - height) / 2f
            drawRoundRect(
                color = tint,
                topLeft = Offset(x, y),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
