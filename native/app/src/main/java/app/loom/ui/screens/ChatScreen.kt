package app.loom.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import app.loom.data.ChatMessage
import app.loom.ui.AppViewModel
import app.loom.ui.LiveState
import app.loom.ui.UiState
import app.loom.ui.components.AssistantMessage
import app.loom.ui.components.Composer
import app.loom.ui.components.IconCircle
import app.loom.ui.components.LoomButton
import app.loom.ui.components.LoomDialog
import app.loom.ui.components.LoomTextField
import app.loom.ui.components.UserMessage
import app.loom.ui.theme.InstrumentSerif
import app.loom.ui.theme.Inter
import app.loom.ui.theme.LocalLoomPalette
import java.util.Calendar

@Composable
fun ChatScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalLoomPalette.current
    val conversation = state.conversation
    var renameOpen by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }
    var deleteOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isAtBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()
            last == null || (
                last.index >= layout.totalItemsCount - 1 &&
                    last.offset + last.size <= layout.viewportEndOffset + 12
                )
        }
    }

    val messages = conversation?.messages.orEmpty()
    val compact = state.settings.density == "compact"
    val live = state.live
    val showLive = state.streaming || !live.isEmpty
    val itemCount = messages.size + if (showLive) 1 else 0

    LaunchedEffect(itemCount, live.content.length, live.thinking.length, state.streaming) {
        if (itemCount > 0 && isAtBottom) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    LaunchedEffect(state.streaming) {
        if (state.streaming && itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .imePadding(),
    ) {
        ChatHeader(
            state = state,
            onMenu = {
                keyboard?.hide()
                focusManager.clearFocus()
                vm.setDrawer(true)
            },
            onRename = {
                renameValue = conversation?.title.orEmpty()
                renameOpen = true
            },
            onOverflow = { menuOpen = true },
            menuOpen = menuOpen,
            onDismissMenu = { menuOpen = false },
            onPin = { menuOpen = false; vm.togglePin() },
            onGenerateTitle = { menuOpen = false; vm.generateTitle() },
            onDelete = { menuOpen = false; deleteOpen = true },
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.conversationLoading && conversation == null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Loading your chat", color = palette.muted, fontFamily = Inter, fontSize = 12.sp)
                    }
                }

                state.conversationError != null && conversation == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "Couldn't open this chat",
                            color = palette.text,
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            state.conversationError.orEmpty(),
                            color = palette.muted,
                            fontFamily = Inter,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        LoomButton(
                            "Back to chats",
                            onClick = {
                                val next = state.conversations.firstOrNull()
                                if (next != null) vm.openConversation(next.id) else vm.newChat()
                            },
                            primary = false,
                        )
                    }
                }

                messages.isEmpty() && !showLive -> {
                    EmptyChat(
                        userName = state.settings.userName,
                        onPrompt = { prompt -> vm.send(prompt, emptyList()) },
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = if (compact) 2.dp else 6.dp,
                            bottom = if (compact) 10.dp else 18.dp,
                        ),
                    ) {
                        items(
                            count = messages.size,
                            key = { index -> messages[index].id.ifBlank { "message-$index" } },
                        ) { index ->
                            val message = messages[index]
                            if (message.role == "user") {
                                UserMessage(
                                    message = message,
                                    bubbleStyle = state.settings.bubbleStyle,
                                    assetUrl = vm.api::assetUrl,
                                    fontSize = state.settings.fontSize,
                                    compact = compact,
                                )
                            } else {
                                val isLast = index == messages.lastIndexOfLastAssistant()
                                AssistantMessage(
                                    message = message,
                                    fontSize = state.settings.fontSize,
                                    showThinking = state.settings.showThinking,
                                    onRegenerate = if (isLast && !state.streaming) {
                                        { vm.regenerate() }
                                    } else {
                                        null
                                    },
                                    onToast = { vm.showToast(it) },
                                    compact = compact,
                                )
                            }
                        }
                        if (showLive) {
                            item(key = "live-assistant") {
                                AssistantMessage(
                                    message = ChatMessage(
                                        id = "live",
                                        role = "assistant",
                                        content = live.content,
                                        thinking = live.thinking.ifBlank { null },
                                        steps = live.steps,
                                        inputTokens = live.inputTokens,
                                        outputTokens = live.outputTokens,
                                    ),
                                    fontSize = state.settings.fontSize,
                                    showThinking = state.settings.showThinking,
                                    streaming = state.streaming,
                                    live = live,
                                    onRegenerate = if (!state.streaming && live.error != null) {
                                        { vm.regenerate() }
                                    } else {
                                        null
                                    },
                                    onToast = { vm.showToast(it) },
                                    compact = compact,
                                )
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isAtBottom && itemCount > 0,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 12.dp),
                enter = fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 2 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 2 },
            ) {
                Surface(
                    onClick = {
                        scope.launch {
                            if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
                        }
                    },
                    shape = CircleShape,
                    color = palette.panel,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Jump to latest message",
                            tint = palette.textSoft,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.bg.copy(alpha = 0f), palette.bg, palette.bg),
                    ),
                )
                .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                .navigationBarsPadding(),
        ) {
            Composer(
                streaming = state.streaming,
                modelLabel = state.activeModelLabel,
                showModelChip = state.settings.showModelChip,
                uploading = state.uploadingCount,
                sendOnEnter = state.settings.sendOnEnter,
                assetUrl = vm.api::assetUrl,
                onOpenModel = { vm.openModelSheet() },
                onSend = { content, attachments -> vm.send(content, attachments) },
                onStop = { vm.stopStream() },
                onUpload = { uri, callback -> vm.uploadAttachment(uri, callback) },
                onToast = { vm.showToast(it) },
            )
        }
    }

    if (renameOpen) {
        LoomDialog(
            onDismiss = { renameOpen = false },
            title = "Rename chat",
            confirmLabel = "Rename",
            onConfirm = {
                if (renameValue.isNotBlank()) {
                    vm.renameConversation(renameValue)
                    renameOpen = false
                }
            },
            content = {
                LoomTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    placeholder = "Chat title",
                )
            },
        )
    }

    if (deleteOpen) {
        LoomDialog(
            onDismiss = { deleteOpen = false },
            title = "Delete this chat?",
            message = "The conversation and its messages will be removed from your Loom server. This cannot be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                deleteOpen = false
                vm.deleteConversation()
            },
        )
    }
}

private fun List<ChatMessage>.lastIndexOfLastAssistant(): Int = indexOfLast { it.role == "assistant" }

@Composable
private fun ChatHeader(
    state: UiState,
    onMenu: () -> Unit,
    onRename: () -> Unit,
    onOverflow: () -> Unit,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    onPin: () -> Unit,
    onGenerateTitle: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalLoomPalette.current
    val conversation = state.conversation
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bg)
            .statusBarsPadding()
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        IconCircle(Icons.Rounded.Menu, onMenu, contentDescription = "Open menu", size = 40)
        Column(Modifier.weight(1f).padding(horizontal = 3.dp)) {
            Text(
                conversation?.title?.ifBlank { "New chat" } ?: "Loom",
                color = palette.text,
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val provider = state.providers.firstOrNull { it.id == conversation?.providerId }
            val subtitle = when {
                state.streaming -> "Responding…"
                provider != null && conversation?.model?.isNotBlank() == true -> "${provider.name} · ${conversation?.model.orEmpty()}"
                provider != null -> provider.name
                else -> "Loom"
            }
            Text(
                subtitle,
                color = palette.muted2,
                fontFamily = Inter,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        if (conversation?.id?.isNotBlank() == true) {
            IconCircle(
                Icons.Rounded.Edit,
                onRename,
                contentDescription = "Rename chat",
                size = 40,
                filled = false,
            )
            Box {
                IconCircle(
                    Icons.Rounded.MoreHoriz,
                    onOverflow,
                    contentDescription = "More",
                    size = 40,
                    filled = false,
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = onDismissMenu,
                    modifier = Modifier.background(palette.panel),
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = palette.text, fontFamily = Inter, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = palette.textSoft, modifier = Modifier.size(18.dp)) },
                        onClick = { onDismissMenu(); onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("Generate title", color = palette.text, fontFamily = Inter, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = palette.textSoft, modifier = Modifier.size(18.dp)) },
                        onClick = onGenerateTitle,
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (conversation?.pinned == true) "Unpin" else "Pin to Recents",
                                color = palette.text,
                                fontFamily = Inter,
                                fontSize = 14.sp,
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.PushPin, null, tint = palette.textSoft, modifier = Modifier.size(18.dp)) },
                        onClick = onPin,
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = palette.danger, fontFamily = Inter, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = palette.danger, modifier = Modifier.size(18.dp)) },
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyChat(userName: String, onPrompt: (String) -> Unit) {
    val palette = LocalLoomPalette.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 5 -> "Still up?"
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        hour < 22 -> "Good evening"
        else -> "Late night"
    }
    val name = userName.trim()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60)
        visible = true
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(400))) {
            Column {
                Text(
                    if (name.isEmpty()) greeting else "$greeting, $name",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "What can I help\nwith today?",
                    color = palette.text,
                    fontFamily = InstrumentSerif,
                    fontSize = 42.sp,
                    lineHeight = 44.sp,
                    letterSpacing = (-0.6).sp,
                )
                Spacer(Modifier.height(26.dp))
                Suggestion(
                    icon = Icons.Rounded.TipsAndUpdates,
                    title = "Explain something complex",
                    subtitle = "Break down a hard idea, step by step",
                ) { onPrompt("Explain something complex to me, step by step.") }
                Spacer(Modifier.height(9.dp))
                Suggestion(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Use a skill",
                    subtitle = "Math, chemistry, coding and more",
                ) { onPrompt("What skills do you have, and how do they work?") }
                Spacer(Modifier.height(9.dp))
                Suggestion(
                    icon = Icons.Rounded.Today,
                    title = "Plan my day",
                    subtitle = "Turn a messy list into a clear plan",
                ) { onPrompt("Help me plan my day. I'll describe what's on my plate.") }
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(palette.success),
                    )
                    Text(
                        "Connected to your Loom server",
                        color = palette.muted2,
                        fontFamily = Inter,
                        fontSize = 10.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun Suggestion(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalLoomPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panel.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.panel2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
            Text(subtitle, color = palette.muted, fontFamily = Inter, fontSize = 11.sp, modifier = Modifier.padding(top = 1.dp))
        }
    }
}
