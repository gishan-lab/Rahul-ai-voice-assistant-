package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.BottomNavDock
import com.example.ui.components.NavTab
import com.example.ui.theme.CosmicCardBg
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicDarkBg
import com.example.ui.theme.CosmicPillBg
import com.example.ui.theme.CosmicRose
import com.example.ui.theme.CosmicRoseGlow
import com.example.ui.theme.CosmicTextMuted
import com.example.ui.theme.CosmicTextPrimary
import com.example.ui.theme.CosmicTextSubtle
import com.example.ui.viewmodel.MyraViewModel

private data class PreloadedChatItem(
    val id: String,
    val title: String,
    val snippet: String,
    val timestamp: String,
    val language: String,
    val category: String,
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color
)

/**
 * Screen 2: "Chats" history screen matching Screenshot 2 (download__1__7d827632.jpeg) 1:1.
 * Features Search bar, "+ New Chat" button, Category Chips, Pinned Chat Card with Cosmic Cat artwork,
 * and list of recent conversations with language tags and options.
 */
@Composable
fun ChatsListScreen(
    viewModel: MyraViewModel,
    onOpenConversation: (String) -> Unit,
    onNewChat: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val conversations by viewModel.conversations.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val preloadedChats = remember {
        listOf(
            PreloadedChatItem(
                id = "coding_practice",
                title = "Coding Practice",
                snippet = "How do I solve this LeetCode problem...",
                timestamp = "Today, 7:28 PM",
                language = "বাংলা",
                category = "Coding",
                icon = Icons.Default.Code,
                iconBg = Color(0xFF0D3325),
                iconTint = Color(0xFF34D399)
            ),
            PreloadedChatItem(
                id = "law_question",
                title = "Law Question",
                snippet = "CrPC Section 41 এর মূল বিষয়গুলো বলো...",
                timestamp = "Today, 4:12 PM",
                language = "বাংলা",
                category = "Law",
                icon = Icons.Default.Gavel,
                iconBg = Color(0xFF35154A),
                iconTint = Color(0xFFC084FC)
            ),
            PreloadedChatItem(
                id = "maths_geometry",
                title = "Maths – Coordinate Geometry",
                snippet = "Find the equation of the line passing...",
                timestamp = "Today, 1:03 PM",
                language = "English",
                category = "Study",
                icon = Icons.Default.Book,
                iconBg = Color(0xFF3E122A),
                iconTint = CosmicRoseGlow
            ),
            PreloadedChatItem(
                id = "notes_summary",
                title = "Notes Summary",
                snippet = "এই লেকচারের নোটগুলো সংক্ষেপে করে দাও...",
                timestamp = "Yesterday, 11:46 PM",
                language = "বাংলা",
                category = "Study",
                icon = Icons.Default.Description,
                iconBg = Color(0xFF2A1138),
                iconTint = Color(0xFFE879F9)
            ),
            PreloadedChatItem(
                id = "career_advice",
                title = "Career Advice",
                snippet = "After law, what are my career options...",
                timestamp = "Yesterday, 8:15 PM",
                language = "English",
                category = "General",
                icon = Icons.Default.Lightbulb,
                iconBg = Color(0xFF3A2108),
                iconTint = Color(0xFFFBBF24)
            ),
            PreloadedChatItem(
                id = "translate_this",
                title = "Translate This",
                snippet = "“Right to equality” বাংলায় অনুবাদ করে দাও...",
                timestamp = "May 14, 2025",
                language = "বাংলা",
                category = "Study",
                icon = Icons.Default.Translate,
                iconBg = Color(0xFF2A1647),
                iconTint = Color(0xFFA78BFA)
            ),
            PreloadedChatItem(
                id = "essay_draft",
                title = "Essay Draft",
                snippet = "Write an essay on artificial intelligence...",
                timestamp = "May 13, 2025",
                language = "English",
                category = "General",
                icon = Icons.Default.Description,
                iconBg = Color(0xFF261D1A),
                iconTint = Color(0xFFCBD5E1)
            ),
            PreloadedChatItem(
                id = "physics_electricity",
                title = "Physics – Current Electricity",
                snippet = "নিচের সমস্যার সমাধানটা দেখিয়ে দাও...",
                timestamp = "May 12, 2025",
                language = "বাংলা",
                category = "Study",
                icon = Icons.Default.Calculate,
                iconBg = Color(0xFF102747),
                iconTint = Color(0xFF60A5FA)
            )
        )
    }

    val filteredChats = remember(searchQuery, selectedCategory, preloadedChats) {
        preloadedChats.filter { item ->
            val matchesSearch = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.snippet.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            matchesSearch && matchesCategory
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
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

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CosmicPillBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                        modifier = Modifier.testTag("chats_today_focus_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "•|||• Today's focus • 5 tasks",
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

                Image(
                    painter = painterResource(id = R.drawable.cosmic_cat_mascot),
                    contentDescription = "Cosmic Cat Mascot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 82.dp, height = 66.dp)
                )
            }

            // Search Bar & "+ New Chat" Button Row (Matching Screenshot 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Search Input Field
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF160A26),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = CosmicTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search your chats...",
                                    fontSize = 13.sp,
                                    color = CosmicTextMuted
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chats_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )
                    }
                }

                // "+ New Chat" Glowing Capsule Button
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(CosmicRose, Color(0xFFF43F5E))
                            )
                        )
                        .clickable { onNewChat() }
                        .padding(horizontal = 16.dp)
                        .testTag("chats_new_chat_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Chat",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Category Filter Chips: [All] [Study] [Coding] [Law] [General] [filter icon]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val categories = listOf("All", "Study", "Coding", "Law", "General")
                categories.forEach { cat ->
                    val isSelected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isSelected) Color(0xFF381228) else Color(0xFF160A25)
                            )
                            .border(
                                1.dp,
                                if (isSelected) CosmicRoseGlow else CosmicCardBorder,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = cat,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.White else CosmicTextMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF160A25))
                        .border(1.dp, CosmicCardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filter",
                        tint = CosmicTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Chat List LazyColumn (Pinned Card + Recent Chats)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pinned Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = CosmicRoseGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pinned",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CosmicRoseGlow
                        )
                    }
                }

                // Pinned Card with Cosmic Cat Artwork (Matching Screenshot 2)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF180A28),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.selectConversation("study_plan_pinned")
                                onOpenConversation("study_plan_pinned")
                            }
                            .testTag("pinned_chat_card")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Book icon in Rose square
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF5B1736), Color(0xFF380E21))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Book,
                                            contentDescription = null,
                                            tint = CosmicRoseGlow,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column {
                                        Text(
                                            text = "Study Plan (Today)",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CosmicTextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "আজকের পড়ার রুটিন বানিয়ে দাও...",
                                            fontSize = 12.sp,
                                            color = CosmicTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "9:41 PM",
                                            fontSize = 10.5.sp,
                                            color = CosmicTextSubtle
                                        )
                                    }
                                }

                                // Pinned Artwork: Cute Cat Illustration with star pin badge
                                Box(
                                    modifier = Modifier.size(width = 96.dp, height = 72.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.pinned_cat_illustration),
                                        contentDescription = "Pinned Cat Illustration",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Star Pin Badge
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Pinned Star",
                                        tint = CosmicRoseGlow,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Chats Header
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Recent Chats",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CosmicTextPrimary
                        )
                        Text(
                            text = "${filteredChats.size + conversations.size} chats",
                            fontSize = 12.sp,
                            color = CosmicTextMuted
                        )
                    }
                }

                // User's active database conversations if any
                items(conversations) { conv ->
                    ChatHistoryRowItem(
                        title = conv.title,
                        snippet = "Active conversation",
                        timestamp = "Active",
                        language = if (conv.languageCode == "bn") "বাংলা" else "English",
                        icon = Icons.Default.Description,
                        iconBg = Color(0xFF231138),
                        iconTint = CosmicRoseGlow,
                        onClick = {
                            viewModel.selectConversation(conv.id)
                            onOpenConversation(conv.id)
                        },
                        onDelete = { viewModel.deleteConversation(conv.id) }
                    )
                }

                // Preloaded mock items matching Screenshot 2
                items(filteredChats) { chat ->
                    ChatHistoryRowItem(
                        title = chat.title,
                        snippet = chat.snippet,
                        timestamp = chat.timestamp,
                        language = chat.language,
                        icon = chat.icon,
                        iconBg = chat.iconBg,
                        iconTint = chat.iconTint,
                        onClick = {
                            viewModel.selectConversation(chat.id)
                            onOpenConversation(chat.id)
                        },
                        onDelete = {}
                    )
                }
            }
        }

        // Floating Bottom Navigation Dock (Tab 2: Chats Active)
        BottomNavDock(
            currentTab = NavTab.CHATS,
            onTabSelected = { tab ->
                when (tab) {
                    NavTab.HOME -> onNavigateToHome()
                    NavTab.CHATS, NavTab.CHAT, NavTab.HISTORY -> {}
                    NavTab.SETTINGS -> onNavigateToSettings()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun ChatHistoryRowItem(
    title: String,
    snippet: String,
    timestamp: String,
    language: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CosmicCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, CosmicCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Themed Icon Box
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CosmicTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = snippet,
                        fontSize = 12.sp,
                        color = CosmicTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = timestamp,
                        fontSize = 10.sp,
                        color = CosmicTextSubtle
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Language pill: "বাংলা" or "English"
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1E0E32),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF381852))
                ) {
                    Text(
                        text = language,
                        fontSize = 10.5.sp,
                        color = CosmicTextMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // 3-dots Menu
                Box {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = CosmicTextMuted,
                        modifier = Modifier
                            .clickable { showMenu = true }
                            .padding(4.dp)
                            .size(18.dp)
                    )

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open Chat") },
                            onClick = {
                                showMenu = false
                                onClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                showMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}
