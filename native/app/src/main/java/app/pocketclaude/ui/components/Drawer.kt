package app.pocketclaude.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.ConversationSummary
import app.pocketclaude.ui.Screen
import app.pocketclaude.ui.theme.InstrumentSerif
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette
import kotlinx.coroutines.delay

@Composable
fun DrawerOverlay(
    open: Boolean,
    conversations: List<ConversationSummary>,
    activeId: String?,
    onClose: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onNewChat: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPocketPalette.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val drawerWidth = minOf(maxWidth * 0.87f, 360.dp)
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(onClick = onClose),
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally(tween(280)) { -it },
            exit = slideOutHorizontally(tween(220)) { -it },
        ) {
            Sidebar(
                conversations = conversations,
                activeId = activeId,
                onClose = onClose,
                onOpenConversation = onOpenConversation,
                onNewChat = onNewChat,
                onNavigate = onNavigate,
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun Sidebar(
    conversations: List<ConversationSummary>,
    activeId: String?,
    onClose: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onNewChat: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPocketPalette.current
    var expanded by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(20)
        shown = true
    }
    val visible = if (expanded) conversations else conversations.take(6)

    Column(
        modifier = modifier
            .background(palette.sidebar)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(240)) + slideInHorizontally(tween(280)) { -12 },
        ) {
            Text(
                "Claude",
                color = palette.text,
                fontFamily = InstrumentSerif,
                fontSize = 44.sp,
                letterSpacing = (-0.8).sp,
                modifier = Modifier.padding(start = 22.dp, top = 20.dp, bottom = 20.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
        ) {
            SectionLabel("Recents", Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp))
            if (visible.isEmpty()) {
                Text(
                    "No chats yet. Start one below.",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            visible.forEachIndexed { index, conversation ->
                AnimatedVisibility(
                    visible = shown,
                    enter = fadeIn(tween(220, delayMillis = 60 + index * 38)) +
                        slideInHorizontally(tween(260, delayMillis = 60 + index * 38)) { -18 },
                ) {
                    val active = conversation.id == activeId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.selected else Color.Transparent)
                            .clickable { onOpenConversation(conversation.id) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            conversation.title.ifBlank { "New chat" },
                            color = if (active) palette.text else palette.textSoft,
                            fontFamily = Inter,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (conversations.size > 6) {
                AnimatedVisibility(visible = shown, enter = fadeIn(tween(220, delayMillis = 300))) {
                    Text(
                        if (expanded) "Show less" else "Show more",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel("More", Modifier.padding(start = 12.dp, bottom = 6.dp))
            val moreRows = listOf(
                Triple("Providers", Icons.Outlined.GridView, Screen.Providers),
                Triple("Appearance", Icons.Outlined.Palette, Screen.Appearance),
                Triple("Skills", Icons.Outlined.AutoAwesome, Screen.Skills),
                Triple("Search", Icons.Outlined.Search, Screen.Search),
            )
            moreRows.forEachIndexed { index, (label, icon, screen) ->
                AnimatedVisibility(
                    visible = shown,
                    enter = fadeIn(tween(220, delayMillis = 280 + index * 35)) +
                        slideInHorizontally(tween(260, delayMillis = 280 + index * 35)) { -16 },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onNavigate(screen) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        Icon(icon, null, tint = palette.textSoft, modifier = Modifier.size(19.dp))
                        Text(
                            label,
                            color = palette.text,
                            fontFamily = Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Outlined.ChevronRight,
                            null,
                            tint = palette.muted2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(300, delayMillis = 380)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.panel)
                        .clickable { onNavigate(Screen.Settings) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = palette.text, modifier = Modifier.size(20.dp))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(palette.panel)
                        .clickable { onNavigate(Screen.Search) }
                        .padding(horizontal = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(Icons.Outlined.Search, null, tint = palette.muted, modifier = Modifier.size(18.dp))
                    Text("Search", color = palette.muted, fontFamily = Inter, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(palette.text)
                        .clickable { onNewChat() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Edit, "New chat", tint = palette.bg, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
