package app.pocketclaude.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.Skill
import app.pocketclaude.ui.AppViewModel
import app.pocketclaude.ui.Screen
import app.pocketclaude.ui.UiState
import app.pocketclaude.ui.components.LoadingDots
import app.pocketclaude.ui.components.PocketButton
import app.pocketclaude.ui.components.PocketCard
import app.pocketclaude.ui.components.PocketDialog
import app.pocketclaude.ui.components.PocketSlider
import app.pocketclaude.ui.components.PocketSwitch
import app.pocketclaude.ui.components.PocketTextField
import app.pocketclaude.ui.components.SectionLabel
import app.pocketclaude.ui.components.Segmented
import app.pocketclaude.ui.components.TopBar
import app.pocketclaude.ui.theme.ACCENTS
import app.pocketclaude.ui.theme.InstrumentSerif
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette
import app.pocketclaude.ui.theme.SKINS
import kotlin.math.roundToInt

@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPocketPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        TopBar(title, onBack, actions = actions)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            content = content,
        )
    }
}

@Composable
fun SettingsHubScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    var aboutOpen by remember { mutableStateOf(false) }
    SettingsScaffold("Settings", onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        Surface(
            color = palette.panel,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSoft),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("C", color = Color.White, fontFamily = InstrumentSerif, fontSize = 30.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "Local profile",
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                    )
                    Text(
                        if (state.providers.any { it.hasKey }) "Your keys · ${state.providers.size} providers" else "Demo mode · add a provider to go live",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { vm.navigate(Screen.Providers) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Edit, "Edit providers", tint = palette.text, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Workspace", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column {
                SettingsRow(
                    icon = Icons.Outlined.GridView,
                    title = "Models & providers",
                    subtitle = "OpenAI, Anthropic, Gemini, Ollama, any compatible API",
                    value = state.providers.size.toString(),
                    onClick = { vm.navigate(Screen.Providers) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = "Appearance",
                    subtitle = "Skins, accent, type and density",
                    value = SKINS.firstOrNull { it.id == state.settings.theme }?.name ?: "Claude Dark",
                    onClick = { vm.navigate(Screen.Appearance) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Tune,
                    title = "Chat & context",
                    subtitle = "Compaction, budget, temperature, system prompt",
                    value = "${(state.settings.contextBudget * 100).roundToInt()}%",
                    onClick = { vm.navigate(Screen.Context) },
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Skills",
                    subtitle = "Auto-invoked instructions and tools",
                    value = "${state.skills.count { it.enabled }}/${state.skills.size}",
                    onClick = { vm.navigate(Screen.Skills) },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("System", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column {
                SettingsRow(
                    icon = Icons.Outlined.Info,
                    title = "About Pocket Claude",
                    subtitle = "v0.2.0-native · native Compose client",
                    value = "v${state.serverInfo?.version ?: "—"}",
                    onClick = { aboutOpen = true },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Server", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column {
                SettingsRow(
                    icon = Icons.Outlined.Wifi,
                    title = "Status",
                    subtitle = "Rust core reachable",
                    value = "Connected",
                    showChevron = false,
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Link,
                    title = "Address",
                    subtitle = vm.savedServer(),
                    value = "",
                    showChevron = false,
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Key,
                    title = "Access",
                    subtitle = if (vm.savedToken().isBlank()) "Loopback trusted" else "Paired with token",
                    value = if (vm.savedToken().isBlank()) "Local" else "Paired",
                    showChevron = false,
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Link,
                    title = "Change connection",
                    subtitle = "Edit the server URL, token or pair code",
                    value = "Edit",
                    onClick = { vm.openConnectScreen() },
                )
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "Pocket Claude keeps the model keys on your machine. This native client talks directly to the Rust API over HTTP.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    if (aboutOpen) {
        PocketDialog(
            onDismiss = { aboutOpen = false },
            title = "Pocket Claude",
            message = "Native Android client v0.2.0-native.\n\nKotlin · Jetpack Compose · OkHttp SSE · Markwon.\nServer ${vm.savedServer()} · v${state.serverInfo?.version ?: "—"}.\n\nNo WebView. Your models, your rules.",
            confirmLabel = "Close",
            dismissLabel = "Dismiss",
            onConfirm = { aboutOpen = false },
        )
    }
}

@Composable
private fun RowDivider() {
    val palette = LocalPocketPalette.current
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp),
        thickness = 1.dp,
        color = palette.borderSoft,
    )
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String = "",
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalPocketPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(
            modifier = Modifier
                .size(37.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(palette.panel2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = palette.textSoft, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = palette.text,
                fontFamily = Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value.isNotBlank()) {
            Text(
                value,
                color = palette.muted,
                fontFamily = Inter,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp),
            )
        }
        if (showChevron) {
            Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted2, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun AppearanceScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    val settings = state.settings
    var fontSize by remember(settings.fontSize) { mutableFloatStateOf(settings.fontSize) }

    SettingsScaffold("Appearance", onBack = { vm.back() }) {
        Spacer(Modifier.height(8.dp))
        SectionLabel("Skin", Modifier.padding(start = 4.dp, bottom = 8.dp))
        SKINS.chunked(2).forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { skin ->
                    SkinCard(
                        skin = skin,
                        selected = settings.theme == skin.id,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.setTheme(skin.id) },
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            if (rowIndex != SKINS.chunked(2).lastIndex) Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Accent", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth(), PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ACCENTS.forEach { hex ->
                    val selected = settings.accent.equals(hex, ignoreCase = true)
                    val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(palette.accent)
                    Box(
                        modifier = Modifier
                            .size(33.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = if (selected) palette.text else Color.Transparent,
                                shape = CircleShape,
                            )
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { vm.setAccent(hex) },
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Reading", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Text size",
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${fontSize.roundToInt()}px",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                    )
                }
                PocketSlider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 13f..23f,
                    steps = 9,
                    onValueChangeFinished = { vm.setFontSize(fontSize) },
                )
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = palette.borderSoft)
                Spacer(Modifier.height(14.dp))
                Text("Density", color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.5.sp)
                Spacer(Modifier.height(9.dp))
                Segmented(
                    options = listOf("comfortable" to "Comfortable", "compact" to "Compact"),
                    selected = settings.density,
                    onSelect = { vm.setDensity(it) },
                )
                Spacer(Modifier.height(16.dp))
                Text("User messages", color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.5.sp)
                Spacer(Modifier.height(9.dp))
                Segmented(
                    options = listOf("claude" to "Bubble", "soft" to "Soft", "minimal" to "Minimal"),
                    selected = settings.bubbleStyle,
                    onSelect = { vm.setBubbleStyle(it) },
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Skins change the whole app instantly. Accent colors recolor buttons, links, chips and the streaming caret.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun SkinCard(
    skin: app.pocketclaude.ui.theme.Skin,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalPocketPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panel)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) palette.accent else palette.borderSoft,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(9.dp)),
        ) {
            skin.swatch.forEach { color ->
                Box(Modifier.weight(1f).fillMaxSize().background(color))
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            skin.name,
            color = palette.text,
            fontFamily = Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            skin.description,
            color = palette.muted,
            fontFamily = Inter,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
fun ContextScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    val settings = state.settings
    var budget by remember(settings.contextBudget) { mutableFloatStateOf(settings.contextBudget) }
    var temperature by remember(settings.temperature) { mutableFloatStateOf(settings.temperature) }
    var maxTokens by remember(settings.maxOutputTokens) { mutableFloatStateOf(settings.maxOutputTokens.toFloat()) }
    var systemPrompt by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }

    SettingsScaffold("Chat & context", onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        Text(
            "How the server packs long conversations before each turn, and how the model is asked to respond.",
            color = palette.muted,
            fontFamily = Inter,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(22.dp))
        SectionLabel("Compaction", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Text("Context mode", color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.5.sp)
                Spacer(Modifier.height(9.dp))
                Segmented(
                    options = listOf("summarize" to "Summarize", "trim" to "Trim"),
                    selected = settings.contextMode,
                    onSelect = { vm.setContextMode(it) },
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Context budget",
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${(budget * 100).roundToInt()}%",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                    )
                }
                PocketSlider(
                    value = budget,
                    onValueChange = { budget = it },
                    valueRange = 0.2f..0.95f,
                    steps = 14,
                    onValueChangeFinished = { vm.setContextBudget(budget) },
                )
                Text(
                    "Compaction kicks in before the estimated prompt crosses this share of the model budget.",
                    color = palette.muted2,
                    fontFamily = Inter,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Generation", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Max output tokens", color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                    Text(maxTokens.roundToInt().toString(), color = palette.muted, fontFamily = Inter, fontSize = 12.sp)
                }
                PocketSlider(
                    value = maxTokens,
                    onValueChange = { maxTokens = it },
                    valueRange = 512f..8192f,
                    steps = 14,
                    onValueChangeFinished = { vm.setMaxOutputTokens((maxTokens / 512f).roundToInt() * 512) },
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Temperature", color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                    Text(String.format(java.util.Locale.US, "%.1f", temperature), color = palette.muted, fontFamily = Inter, fontSize = 12.sp)
                }
                PocketSlider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0f..1f,
                    steps = 9,
                    onValueChangeFinished = { vm.setTemperature(temperature) },
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Behaviour", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketCard(Modifier.fillMaxWidth()) {
            Column {
                ToggleRow("Show thinking", "Display the model's reasoning chip", settings.showThinking) { vm.setShowThinking(it) }
                RowDivider()
                ToggleRow("Auto title", "Name new chats from the first exchange", settings.autoTitle) { vm.setAutoTitle(it) }
                RowDivider()
                ToggleRow("Model chip", "Show the active model above the composer", settings.showModelChip) { vm.setShowModelChip(it) }
                RowDivider()
                ToggleRow("Send on Enter", "Keyboard enter sends instead of a new line", settings.sendOnEnter) { vm.setSendOnEnter(it) }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("System prompt", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketTextField(
            value = systemPrompt,
            onValueChange = { systemPrompt = it },
            placeholder = "Optional. Tell Claude how to behave in every chat…",
            singleLine = false,
            minLines = 5,
            maxLines = 9,
        )
        Spacer(Modifier.height(10.dp))
        PocketButton(
            "Save system prompt",
            onClick = { vm.setSystemPrompt(systemPrompt.trim()) },
            primary = false,
            modifier = Modifier.fillMaxWidth(),
            enabled = systemPrompt != settings.systemPrompt,
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalPocketPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, color = palette.muted, fontFamily = Inter, fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
        }
        PocketSwitch(checked, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    SettingsScaffold(
        "Skills",
        onBack = { vm.back() },
        actions = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { vm.refreshSkills() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Refresh, "Refresh skills", tint = palette.textSoft, modifier = Modifier.size(19.dp))
            }
        },
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Skills are instruction packs the model can load on its own. When a task matches, it calls use_skill, then follows the checklist. Toggle them here.",
            color = palette.muted,
            fontFamily = Inter,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(20.dp))
        if (state.skills.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 50.dp),
                contentAlignment = Alignment.Center,
            ) {
                LoadingDots(color = palette.accent)
            }
        }
        state.skills.forEachIndexed { index, skill ->
            SkillCard(skill) { enabled -> vm.toggleSkill(skill.name, enabled) }
            if (index != state.skills.lastIndex) Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Built-in skills ship with the server. Custom skills can be added from the web UI and are picked up here automatically.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillCard(skill: Skill, onToggle: (Boolean) -> Unit) {
    val palette = LocalPocketPalette.current
    var expanded by remember { mutableStateOf(false) }
    PocketCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panel2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        skill.icon ?: skill.title.take(1).uppercase(),
                        color = palette.accent,
                        fontFamily = InstrumentSerif,
                        fontSize = 21.sp,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        skill.title,
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    if (skill.builtin) {
                        Text("BUILT-IN", color = palette.muted2, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 8.5.sp, letterSpacing = 0.8.sp)
                    }
                }
                PocketSwitch(skill.enabled, onToggle)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                skill.description,
                color = palette.muted,
                fontFamily = Inter,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            if (skill.triggers.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    skill.triggers.take(8).forEach { trigger ->
                        Text(
                            trigger,
                            color = palette.muted,
                            fontFamily = Inter,
                            fontSize = 9.5.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.panel2)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Edit, null, tint = palette.muted, modifier = Modifier.size(13.dp))
                Text(
                    if (expanded) "Hide instructions" else "View instructions",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(160)) + expandVertically(tween(220)),
                exit = androidx.compose.animation.fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                Text(
                    skill.instructions,
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun SearchScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(160)
        focusRequester.requestFocus()
    }
    SettingsScaffold("Search", onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        PocketTextField(
            value = state.searchQuery,
            onValueChange = { vm.search(it) },
            placeholder = "Search chats and messages",
            keyboardType = KeyboardType.Text,
            modifier = Modifier.focusRequester(focusRequester),
            trailing = {
                if (state.searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { vm.search("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "Clear", tint = palette.muted, modifier = Modifier.size(16.dp))
                    }
                } else {
                    Icon(Icons.Outlined.Search, null, tint = palette.muted, modifier = Modifier.padding(end = 10.dp).size(18.dp))
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        when {
            state.searching -> {
                Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center) {
                    LoadingDots(color = palette.accent)
                }
            }
            state.searchQuery.isBlank() -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Find anything", color = palette.text, fontFamily = InstrumentSerif, fontSize = 32.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Titles, snippets and roles across every conversation on your server.",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            state.searchResults.isEmpty() -> {
                Text(
                    "No matches for “${state.searchQuery}”.",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                )
            }
            else -> {
                state.searchResults.forEachIndexed { index, hit ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(palette.panel)
                            .border(1.dp, palette.borderSoft, RoundedCornerShape(15.dp))
                            .clickable { vm.openConversation(hit.conversationId) }
                            .padding(13.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                hit.title,
                                color = palette.text,
                                fontFamily = Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                hit.role.ifBlank { "chat" },
                                color = palette.muted2,
                                fontFamily = Inter,
                                fontSize = 9.5.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.panel2)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            hit.snippet,
                            color = palette.muted,
                            fontFamily = Inter,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (index != state.searchResults.lastIndex) Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
