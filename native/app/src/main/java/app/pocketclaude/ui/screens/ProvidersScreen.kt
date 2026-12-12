package app.pocketclaude.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.PROVIDER_PRESETS
import app.pocketclaude.data.Provider
import app.pocketclaude.data.ProviderDraft
import app.pocketclaude.data.ProviderKind
import app.pocketclaude.data.ProviderPreset
import app.pocketclaude.ui.AppViewModel
import app.pocketclaude.ui.Screen
import app.pocketclaude.ui.UiState
import app.pocketclaude.ui.components.PocketButton
import app.pocketclaude.ui.components.PocketCard
import app.pocketclaude.ui.components.PocketDialog
import app.pocketclaude.ui.components.PocketTextField
import app.pocketclaude.ui.components.SectionLabel
import app.pocketclaude.ui.components.Segmented
import app.pocketclaude.ui.components.TopBar
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette

@Composable
fun ProvidersScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalPocketPalette.current
    var pendingDelete by remember { mutableStateOf<Provider?>(null) }
    SettingsScaffold(
        "Providers",
        onBack = { vm.back() },
        actions = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.panel)
                    .clickable { vm.navigate(Screen.ProviderForm(null)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, "Add provider", tint = palette.text, modifier = Modifier.size(20.dp))
            }
        },
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Bring your own keys. The server speaks the native API for each provider, encrypts keys with AES-256-GCM, and never exposes them to this app.",
            color = palette.muted,
            fontFamily = Inter,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(18.dp))
        PocketButton(
            "Add provider",
            onClick = { vm.navigate(Screen.ProviderForm(null)) },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Add,
        )
        Spacer(Modifier.height(18.dp))
        state.providers.forEachIndexed { index, provider ->
            ProviderCard(
                provider = provider,
                isDefault = state.settings.defaultProviderId == provider.id,
                onEdit = { vm.navigate(Screen.ProviderForm(provider.id)) },
                onDelete = { pendingDelete = provider },
            )
            if (index != state.providers.lastIndex) Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Nexus tip: use the Fireworks OpenAI-compatible endpoint with model id auto and an fw_… key.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    val deleting = pendingDelete
    if (deleting != null) {
        PocketDialog(
            onDismiss = { pendingDelete = null },
            title = "Remove ${deleting.name}?",
            message = "Chats that use this provider will need a new model. The encrypted key is deleted with it.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
                pendingDelete = null
                vm.deleteProvider(deleting.id) {}
            },
        )
    }
}

@Composable
private fun ProviderCard(
    provider: Provider,
    isDefault: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPocketPalette.current
    PocketCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(palette.panel2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        provider.name.take(1).uppercase(),
                        color = palette.accent,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            provider.name,
                            color = palette.text,
                            fontFamily = Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isDefault) {
                            Text(
                                "DEFAULT",
                                color = palette.accent,
                                fontFamily = Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.7.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        buildString {
                            append(provider.kind.label)
                            if (provider.baseUrl.isNotBlank()) append(" · ${provider.baseUrl.removePrefix("https://").removePrefix("http://")}")
                        },
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 3.dp)) {
                        Icon(Icons.Outlined.Key, null, tint = palette.muted2, modifier = Modifier.size(11.dp))
                        Text(
                            if (provider.hasKey) "Key ${provider.keyHint}" else "No key · demo only",
                            color = palette.muted2,
                            fontFamily = Inter,
                            fontSize = 9.5.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable(onClick = onEdit)
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Edit, null, tint = palette.textSoft, modifier = Modifier.size(14.dp))
                    Text("Edit", color = palette.textSoft, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                if (!provider.builtin) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Delete, "Delete provider", tint = palette.muted2, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderFormScreen(vm: AppViewModel, state: UiState, providerId: String?) {
    val palette = LocalPocketPalette.current
    val existing = remember(providerId, state.providers) { state.providers.firstOrNull { it.id == providerId } }
    var name by remember(providerId) { mutableStateOf(existing?.name.orEmpty()) }
    var kind by remember(providerId) { mutableStateOf(existing?.kind ?: ProviderKind.OPENAI) }
    var baseUrl by remember(providerId) { mutableStateOf(existing?.baseUrl.orEmpty()) }
    var apiKey by remember(providerId) { mutableStateOf("") }
    var modelsText by remember(providerId) { mutableStateOf(existing?.models?.joinToString(", ").orEmpty()) }
    var defaultModel by remember(providerId) { mutableStateOf(existing?.defaultModel.orEmpty()) }
    var deleteOpen by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val busy = state.providerBusy
    val notice = state.providerNotice

    androidx.compose.runtime.LaunchedEffect(providerId) {
        vm.clearProviderNotice()
    }

    SettingsScaffold(
        if (providerId == null) "Add provider" else "Edit provider",
        onBack = { vm.navigate(Screen.Providers) },
    ) {
        Spacer(Modifier.height(4.dp))
        if (notice != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (state.providerNoticeError) palette.danger.copy(alpha = 0.1f) else palette.success.copy(alpha = 0.1f))
                    .border(
                        1.dp,
                        if (state.providerNoticeError) palette.danger.copy(alpha = 0.4f) else palette.success.copy(alpha = 0.35f),
                        RoundedCornerShape(13.dp),
                    )
                    .padding(12.dp),
            ) {
                Text(
                    notice,
                    color = palette.textSoft,
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        if (localError != null) {
            Text(localError.orEmpty(), color = palette.danger, fontFamily = Inter, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
        }

        SectionLabel("Type", Modifier.padding(start = 4.dp, bottom = 8.dp))
        Segmented(
            options = listOf(
                "openai" to "OpenAI",
                "anthropic" to "Anthropic",
                "gemini" to "Gemini",
                "demo" to "Demo",
            ),
            selected = kind.wire,
            onSelect = { value ->
                kind = ProviderKind.from(value)
                vm.clearProviderNotice()
            },
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel("Quick presets", Modifier.padding(start = 4.dp, bottom = 8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            PROVIDER_PRESETS.forEach { preset ->
                PresetChip(preset) {
                    name = preset.label
                    kind = preset.kind
                    baseUrl = preset.baseUrl
                    defaultModel = preset.model
                    modelsText = preset.model
                    localError = null
                    vm.clearProviderNotice()
                }
            }
        }
        if (kind == ProviderKind.OPENAI && baseUrl.contains("fireworks.ai")) {
            Spacer(Modifier.height(7.dp))
            Text(
                "Nexus uses the OpenAI-compatible endpoint and the model ID auto. Paste your Fireworks fw_… key below.",
                color = palette.muted,
                fontFamily = Inter,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Connection", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketTextField(
            value = name,
            onValueChange = { name = it },
            label = "Display name",
            placeholder = "OpenRouter, Local Ollama, Work gateway…",
        )
        if (kind != ProviderKind.DEMO) {
            Spacer(Modifier.height(11.dp))
            PocketTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = "Base URL",
                placeholder = "https://api.openai.com/v1",
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "OpenAI-compatible: include /v1. Ollama: http://127.0.0.1:11434/v1 on the server machine.",
                color = palette.muted2,
                fontFamily = Inter,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        Spacer(Modifier.height(11.dp))
        PocketTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = "API key",
            placeholder = if (existing?.hasKey == true) "Leave blank to keep ${existing?.keyHint.orEmpty()}" else "Paste your key",
            password = true,
        )
        Text(
            "Stored encrypted on the server. This client only sends it once, in the provider form.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(top = 5.dp, start = 2.dp),
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel("Models", Modifier.padding(start = 4.dp, bottom = 8.dp))
        PocketTextField(
            value = modelsText,
            onValueChange = { modelsText = it },
            label = "Models",
            placeholder = "gpt-4.1, gpt-4.1-mini",
            singleLine = false,
            minLines = 2,
            maxLines = 5,
        )
        Text(
            "Comma or newline separated. The first model is used as the default if you leave the next field blank.",
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(top = 5.dp, start = 2.dp),
        )
        Spacer(Modifier.height(11.dp))
        PocketTextField(
            value = defaultModel,
            onValueChange = { defaultModel = it },
            label = "Default model",
            placeholder = "auto",
        )

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            PocketButton(
                "Save provider",
                onClick = {
                    localError = null
                    val models = parseModels(modelsText)
                    val resolvedDefault = defaultModel.trim().ifBlank { models.firstOrNull().orEmpty() }
                    when {
                        name.isBlank() -> localError = "Give the provider a name."
                        kind != ProviderKind.DEMO && baseUrl.isBlank() -> localError = "Base URL is required."
                        kind != ProviderKind.DEMO && models.isEmpty() && resolvedDefault.isBlank() -> localError = "Add at least one model."
                        else -> vm.saveProvider(
                            existingId = providerId,
                            draft = ProviderDraft(
                                name = name,
                                kind = kind,
                                baseUrl = baseUrl,
                                apiKey = apiKey,
                                models = if (models.isEmpty() && resolvedDefault.isNotBlank()) listOf(resolvedDefault) else models,
                                defaultModel = resolvedDefault,
                            ),
                        ) { vm.navigate(Screen.Providers) }
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = !busy,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            PocketButton(
                "Fetch models",
                onClick = {
                    if (existing != null) {
                        vm.fetchProviderModels(existing.id) { models ->
                            modelsText = models.joinToString(", ")
                            if (defaultModel.isBlank()) defaultModel = models.firstOrNull().orEmpty()
                        }
                    }
                },
                primary = false,
                enabled = existing != null && !busy,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Refresh,
            )
            PocketButton(
                "Test",
                onClick = {
                    if (existing != null) vm.testProvider(existing.id, defaultModel.ifBlank { parseModels(modelsText).firstOrNull().orEmpty() })
                },
                primary = false,
                enabled = existing != null && !busy,
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Star,
            )
        }
        if (existing == null) {
            Spacer(Modifier.height(5.dp))
            Text(
                "Save the provider before testing it or fetching its model list.",
                color = palette.muted2,
                fontFamily = Inter,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        if (busy) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp, color = palette.accent)
                Text("Talking to the server…", color = palette.muted, fontFamily = Inter, fontSize = 11.5.sp)
            }
        }

        if (existing != null && !existing.builtin) {
            Spacer(Modifier.height(26.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                    .clickable { deleteOpen = true }
                    .padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(Icons.Rounded.Delete, null, tint = palette.danger, modifier = Modifier.size(17.dp))
                Text("Remove this provider", color = palette.danger, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (deleteOpen && existing != null) {
        PocketDialog(
            onDismiss = { deleteOpen = false },
            title = "Remove ${existing.name}?",
            message = "Chats that use this provider will need a new model. The encrypted key is deleted with it.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
                deleteOpen = false
                vm.deleteProvider(existing.id) { vm.navigate(Screen.Providers) }
            },
        )
    }
}

@Composable
private fun PresetChip(preset: ProviderPreset, onClick: () -> Unit) {
    val palette = LocalPocketPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.panel)
            .border(1.dp, palette.borderSoft, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            preset.label,
            color = palette.textSoft,
            fontFamily = Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
        )
    }
}

private fun parseModels(text: String): List<String> =
    text.split(',', '\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
