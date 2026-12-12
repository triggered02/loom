package app.pocketclaude.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketclaude.data.ApiClient
import app.pocketclaude.data.ApiException
import app.pocketclaude.data.Attachment
import app.pocketclaude.data.Bootstrap
import app.pocketclaude.data.ChatMessage
import app.pocketclaude.data.Conversation
import app.pocketclaude.data.MessageStep
import app.pocketclaude.data.Prefs
import app.pocketclaude.data.Provider
import app.pocketclaude.data.ProviderDraft
import app.pocketclaude.data.Settings
import app.pocketclaude.data.SseEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = Prefs(application)
    val api = ApiClient(prefs)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var streamJob: Job? = null
    private var loadJob: Job? = null
    private var connectJob: Job? = null
    private var searchJob: Job? = null
    private var toastJob: Job? = null

    init {
        autoConnect()
    }

    // ── Connection ──────────────────────────────────────────────────────────

    private fun autoConnect() {
        viewModelScope.launch {
            _state.update { it.copy(phase = Phase.LOADING, error = null) }
            try {
                val boot = api.bootstrap()
                prefs.hasConnected = true
                _state.update { it.copy(phase = Phase.READY, error = null, needsPair = false) }
                applyBootstrap(boot, initial = true)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        phase = Phase.CONNECT,
                        connecting = false,
                        error = (e as? ApiException)?.message ?: "Could not reach the Pocket server.",
                        needsPair = (e as? ApiException)?.status == 401,
                    )
                }
            }
        }
    }

    fun connect(server: String, token: String, code: String? = null) {
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            prefs.server = server.ifBlank { Prefs.DEFAULT_SERVER }
            prefs.token = token
            try {
                if (!code.isNullOrBlank()) api.pair(code.trim())
                val boot = api.bootstrap()
                prefs.hasConnected = true
                _state.update {
                    it.copy(
                        phase = Phase.READY,
                        connecting = false,
                        error = null,
                        needsPair = false,
                        screen = Screen.Chat,
                        drawerOpen = false,
                    )
                }
                applyBootstrap(boot, initial = true)
            } catch (e: Exception) {
                val err = e as? ApiException
                _state.update {
                    it.copy(
                        phase = Phase.CONNECT,
                        connecting = false,
                        error = err?.message ?: "Could not connect to that server.",
                        needsPair = err?.status == 401,
                    )
                }
            }
        }
    }

    fun savedServer(): String = prefs.server
    fun savedToken(): String = prefs.token

    /** Return to the connect screen without clearing the saved server or token. */
    fun openConnectScreen() {
        if (streamJob?.isActive == true) cancelStream(clearLive = true, refresh = false)
        loadJob?.cancel()
        _state.update {
            it.copy(
                phase = Phase.CONNECT,
                connecting = false,
                error = null,
                needsPair = false,
                drawerOpen = false,
                modelSheetOpen = false,
                live = LiveState(),
            )
        }
    }

    private fun applyBootstrap(boot: Bootstrap, initial: Boolean = false) {
        val configured = boot.providers.firstOrNull { it.id == boot.settings.defaultProviderId }
        val defaultProvider = configured?.takeIf { it.effectiveModel.isNotBlank() }
            ?: boot.providers.firstOrNull { it.effectiveModel.isNotBlank() }
            ?: configured
            ?: boot.providers.firstOrNull()
        val defaultModel = boot.settings.defaultModel.ifBlank { defaultProvider?.effectiveModel.orEmpty() }
        _state.update { current ->
            val keepSelection = current.selectedProviderId.isNotBlank() && boot.providers.any { it.id == current.selectedProviderId }
            current.copy(
                bootstrap = boot,
                settings = boot.settings,
                providers = boot.providers,
                conversations = boot.conversations,
                skills = boot.skills,
                serverInfo = boot.server,
                selectedProviderId = if (keepSelection) current.selectedProviderId else defaultProvider?.id.orEmpty(),
                selectedModel = if (keepSelection && current.selectedModel.isNotBlank()) current.selectedModel else defaultModel,
            )
        }
        if (initial) {
            val first = boot.conversations.firstOrNull()
            if (first != null) openConversation(first.id) else _state.update {
                it.copy(conversation = null, conversationLoading = false, conversationError = null)
            }
        }
    }

    fun refreshBootstrap(silent: Boolean = true) {
        viewModelScope.launch {
            try {
                val boot = api.bootstrap()
                applyBootstrap(boot, initial = false)
            } catch (e: Exception) {
                if (!silent) showToast((e as? ApiException)?.message ?: "Could not refresh.", true)
            }
        }
    }

    // ── Conversations ───────────────────────────────────────────────────────

    fun openConversation(id: String) {
        if (streamJob?.isActive == true) cancelStream(clearLive = true, refresh = false)
        loadJob?.cancel()
        _state.update {
            it.copy(
                screen = Screen.Chat,
                drawerOpen = false,
                modelSheetOpen = false,
                conversationLoading = true,
                conversation = it.conversation?.takeIf { current -> current.id == id },
                conversationError = null,
                live = LiveState(),
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val conversation = api.conversation(id)
                _state.update {
                    it.copy(
                        conversation = conversation,
                        conversationLoading = false,
                        conversationError = null,
                        selectedProviderId = conversation.providerId,
                        selectedModel = conversation.model,
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) return@launch
                _state.update {
                    it.copy(
                        conversationLoading = false,
                        conversationError = (e as? ApiException)?.message ?: "Could not load this chat.",
                    )
                }
            }
        }
    }

    fun newChat() {
        if (_state.value.creatingChat) return
        loadJob?.cancel()
        if (streamJob?.isActive == true) cancelStream(clearLive = true, refresh = false)
        _state.update { it.copy(creatingChat = true, drawerOpen = false, screen = Screen.Chat, modelSheetOpen = false) }
        viewModelScope.launch {
            try {
                val conversation = api.createConversation(
                    providerId = _state.value.selectedProviderId,
                    model = _state.value.selectedModel,
                )
                _state.update {
                    it.copy(
                        conversation = conversation,
                        conversationLoading = false,
                        conversationError = null,
                        live = LiveState(),
                        selectedProviderId = conversation.providerId,
                        selectedModel = conversation.model,
                        creatingChat = false,
                    )
                }
                refreshConversations()
            } catch (e: Exception) {
                _state.update { it.copy(creatingChat = false) }
                showToast((e as? ApiException)?.message ?: "Could not start a chat.", true)
            }
        }
    }

    fun send(content: String, attachments: List<Attachment>) {
        if (_state.value.streaming) return
        if (content.isBlank() && attachments.isEmpty()) return
        viewModelScope.launch {
            var existing = _state.value.conversation
            if (existing == null || existing.id.isBlank()) {
                existing = try {
                    api.createConversation(
                        providerId = _state.value.selectedProviderId,
                        model = _state.value.selectedModel,
                    )
                } catch (e: Exception) {
                    showToast((e as? ApiException)?.message ?: "Could not start a chat.", true)
                    return@launch
                }
                val created = existing
                _state.update {
                    it.copy(
                        conversation = created,
                        selectedProviderId = created.providerId,
                        selectedModel = created.model,
                    )
                }
                refreshConversations()
            }
            val conversation = existing ?: return@launch
            val tempId = "temp-${System.currentTimeMillis()}"
            val optimistic = ChatMessage(
                id = tempId,
                role = "user",
                content = content.trim(),
                attachments = attachments,
                createdAt = Instant.now().toString(),
            )
            _state.update { current ->
                val conv = current.conversation ?: conversation
                val messages = conv.messages + optimistic
                current.copy(
                    conversation = conv.copy(messages = messages, messageCount = messages.size),
                    streaming = true,
                    live = LiveState(),
                    conversationError = null,
                )
            }
            val body = JSONObject().apply {
                put("content", content.trim())
                put("attachments", JSONArray(attachments.map(::attachmentJson)))
                put("providerId", conversation.providerId)
                put("model", conversation.model)
            }
            startStream(conversation.id, body, tempId)
        }
    }

    fun regenerate() {
        val conversation = _state.value.conversation ?: return
        if (_state.value.streaming) return
        val index = conversation.messages.indexOfLast { it.role == "assistant" }
        if (index < 0) {
            showToast("Nothing to regenerate yet.")
            return
        }
        val messages = conversation.messages.toMutableList().apply { removeAt(index) }
        _state.update {
            it.copy(
                conversation = conversation.copy(messages = messages, messageCount = messages.size),
                streaming = true,
                live = LiveState(),
            )
        }
        val body = JSONObject().apply {
            put("content", "")
            put("regenerate", true)
            put("providerId", conversation.providerId)
            put("model", conversation.model)
        }
        startStream(conversation.id, body, null)
    }

    private fun startStream(conversationId: String, body: JSONObject, tempId: String?) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            var sawDone = false
            try {
                api.streamMessage(conversationId, body) { event ->
                    if (event is SseEvent.Done) sawDone = true
                    handleEvent(event, tempId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? ApiException)?.message ?: "The stream ended unexpectedly."
                _state.update { it.copy(streaming = false, live = it.live.copy(error = message)) }
            } finally {
                _state.update { if (it.streaming) it.copy(streaming = false) else it }
                if (sawDone) {
                    refreshConversations()
                } else {
                    // Cancelled or failed: reconcile with the server's partial-message guard.
                    delay(420)
                    refreshConversationSilently(conversationId, clearLive = false)
                }
            }
        }
    }

    private fun handleEvent(event: SseEvent, tempId: String?) {
        when (event) {
            is SseEvent.Start -> _state.update { current ->
                val conversation = current.conversation ?: return@update current
                val messages = if (tempId != null) {
                    conversation.messages.map { message ->
                        if (message.id == tempId) event.userMessage ?: message else message
                    }
                } else {
                    conversation.messages
                }
                current.copy(
                    conversation = conversation.copy(
                        messages = messages,
                        providerId = event.providerId.ifBlank { conversation.providerId },
                        model = event.model.ifBlank { conversation.model },
                    ),
                    selectedProviderId = event.providerId.ifBlank { current.selectedProviderId },
                    selectedModel = event.model.ifBlank { current.selectedModel },
                )
            }

            is SseEvent.Delta -> _state.update {
                it.copy(live = it.live.copy(content = it.live.content + event.text))
            }

            is SseEvent.ThinkingDelta -> _state.update {
                it.copy(live = it.live.copy(thinking = it.live.thinking + event.text))
            }

            is SseEvent.ToolStart -> _state.update {
                val step = MessageStep(
                    id = event.id,
                    type = if (event.name == "use_skill") "skill" else "tool",
                    name = event.name,
                    label = event.label,
                    status = "running",
                )
                it.copy(live = it.live.copy(steps = it.live.steps + step))
            }

            is SseEvent.ToolEnd -> _state.update { current ->
                val steps = current.live.steps
                val index = steps.indexOfFirst { it.id == event.id }
                val updated = if (index >= 0) {
                    steps.toMutableList().apply {
                        set(index, get(index).copy(
                            status = if (event.ok) "done" else "error",
                            detail = event.summary.ifBlank { event.detail },
                        ))
                    }
                } else {
                    steps + MessageStep(
                        id = event.id,
                        type = "tool",
                        name = event.name,
                        label = event.name,
                        detail = event.summary.ifBlank { event.detail },
                        status = if (event.ok) "done" else "error",
                    )
                }
                current.copy(live = current.live.copy(steps = updated))
            }

            is SseEvent.SkillUsed -> _state.update { current ->
                val steps = current.live.steps
                val index = steps.indexOfLast { it.name == "use_skill" }
                val updated = if (index >= 0) {
                    steps.toMutableList().apply {
                        set(index, get(index).copy(
                            label = "Used ${event.title} skill",
                            status = "done",
                        ))
                    }
                } else {
                    steps + MessageStep(
                        id = "skill-${event.name}",
                        type = "skill",
                        name = event.name,
                        label = "Used ${event.title} skill",
                        status = "done",
                    )
                }
                current.copy(live = current.live.copy(steps = updated))
            }

            is SseEvent.Usage -> _state.update {
                it.copy(live = it.live.copy(inputTokens = event.inputTokens, outputTokens = event.outputTokens))
            }

            is SseEvent.Context -> _state.update {
                it.copy(live = it.live.copy(contextPercent = event.percent))
            }

            SseEvent.Compacting -> _state.update {
                it.copy(live = it.live.copy(compacting = true))
            }

            is SseEvent.Title -> _state.update { current ->
                val conversation = current.conversation
                val conversations = current.conversations.map {
                    if (it.id == conversation?.id) it.copy(title = event.title) else it
                }
                current.copy(
                    conversation = conversation?.copy(title = event.title),
                    conversations = conversations,
                )
            }

            is SseEvent.Done -> _state.update { current ->
                val conversation = current.conversation ?: return@update current.copy(streaming = false, live = LiveState())
                val live = current.live
                val finalMessage = event.message ?: if (live.content.isNotBlank() || live.steps.isNotEmpty()) {
                    ChatMessage(
                        id = "live-${System.currentTimeMillis()}",
                        role = "assistant",
                        content = live.content,
                        thinking = live.thinking.ifBlank { null },
                        steps = live.steps,
                        inputTokens = live.inputTokens,
                        outputTokens = live.outputTokens,
                        createdAt = Instant.now().toString(),
                    )
                } else {
                    null
                }
                val messages = if (finalMessage != null) {
                    conversation.messages.filterNot { it.id == finalMessage.id } + finalMessage
                } else {
                    conversation.messages
                }
                val summary = event.conversation
                val updatedConversation = conversation.copy(
                    messages = messages,
                    messageCount = messages.size,
                    title = summary?.title ?: conversation.title,
                    providerId = summary?.providerId?.ifBlank { conversation.providerId } ?: conversation.providerId,
                    model = summary?.model?.ifBlank { conversation.model } ?: conversation.model,
                    updatedAt = summary?.updatedAt ?: conversation.updatedAt,
                )
                val conversations = current.conversations
                    .filterNot { it.id == updatedConversation.id } + updatedConversation.summaryOnly()
                current.copy(
                    conversation = updatedConversation,
                    conversations = sortConversations(conversations),
                    streaming = false,
                    live = LiveState(),
                )
            }

            is SseEvent.Error -> _state.update {
                it.copy(
                    streaming = false,
                    live = it.live.copy(error = event.message),
                )
            }
        }
    }

    fun stopStream() {
        val id = _state.value.conversation?.id
        streamJob?.cancel()
        streamJob = null
        _state.update { it.copy(streaming = false) }
        if (id != null) {
            viewModelScope.launch {
                delay(560)
                refreshConversationSilently(id, clearLive = true)
            }
        }
    }

    private fun cancelStream(clearLive: Boolean, refresh: Boolean) {
        val id = _state.value.conversation?.id
        streamJob?.cancel()
        streamJob = null
        _state.update { it.copy(streaming = false, live = if (clearLive) LiveState() else it.live) }
        if (refresh && id != null) {
            viewModelScope.launch {
                delay(450)
                refreshConversationSilently(id, clearLive = true)
            }
        }
    }

    private fun refreshConversationSilently(id: String, clearLive: Boolean) {
        viewModelScope.launch {
            try {
                if (_state.value.streaming) return@launch
                val conversation = api.conversation(id)
                if (_state.value.conversation?.id != id || _state.value.streaming) return@launch
                val persistedAssistant = conversation.messages.lastOrNull()?.takeIf {
                    it.role == "assistant" && (it.error != null || it.stopped)
                }
                _state.update {
                    it.copy(
                        conversation = conversation,
                        selectedProviderId = conversation.providerId,
                        selectedModel = conversation.model,
                        conversationLoading = false,
                        live = if (clearLive || persistedAssistant != null) LiveState() else it.live,
                    )
                }
            } catch (_: Exception) {
                // Keep whatever is on screen; the next open will reconcile.
            }
        }
    }

    fun renameConversation(title: String) {
        val conversation = _state.value.conversation ?: return
        if (title.isBlank() || conversation.id.isBlank()) return
        viewModelScope.launch {
            try {
                val updated = api.updateConversation(conversation.id, JSONObject().put("title", title.trim()))
                _state.update {
                    it.copy(
                        conversation = updated,
                        conversations = sortConversations(
                            it.conversations.map { item -> if (item.id == updated.id) updated.summaryOnly() else item },
                        ),
                    )
                }
                showToast("Renamed")
            } catch (e: Exception) {
                showToast((e as? ApiException)?.message ?: "Could not rename.", true)
            }
        }
    }

    fun togglePin() {
        val conversation = _state.value.conversation ?: return
        val pinned = !conversation.pinned
        viewModelScope.launch {
            try {
                val updated = api.updateConversation(conversation.id, JSONObject().put("pinned", pinned))
                _state.update {
                    it.copy(
                        conversation = updated,
                        conversations = sortConversations(
                            it.conversations.map { item -> if (item.id == updated.id) updated.summaryOnly() else item },
                        ),
                    )
                }
                showToast(if (pinned) "Pinned to Recents" else "Unpinned")
            } catch (e: Exception) {
                showToast((e as? ApiException)?.message ?: "Could not update the chat.", true)
            }
        }
    }

    fun generateTitle() {
        val conversation = _state.value.conversation ?: return
        if (conversation.id.isBlank()) return
        viewModelScope.launch {
            try {
                val title = api.generateTitle(conversation.id)
                if (title.isBlank()) return@launch
                _state.update {
                    it.copy(
                        conversation = it.conversation?.copy(title = title),
                        conversations = sortConversations(
                            it.conversations.map { item -> if (item.id == conversation.id) item.copy(title = title) else item },
                        ),
                    )
                }
                showToast("Title generated")
            } catch (e: Exception) {
                showToast((e as? ApiException)?.message ?: "Could not generate a title.", true)
            }
        }
    }

    fun deleteConversation() {
        val conversation = _state.value.conversation ?: return
        if (conversation.id.isBlank()) return
        if (streamJob?.isActive == true) cancelStream(clearLive = true, refresh = false)
        viewModelScope.launch {
            try {
                api.deleteConversation(conversation.id)
                val remaining = _state.value.conversations.filterNot { it.id == conversation.id }
                _state.update {
                    it.copy(
                        conversations = remaining,
                        conversation = null,
                        live = LiveState(),
                        streaming = false,
                    )
                }
                showToast("Chat deleted")
                val next = remaining.firstOrNull()
                if (next != null) openConversation(next.id)
            } catch (e: Exception) {
                showToast((e as? ApiException)?.message ?: "Could not delete the chat.", true)
            }
        }
    }

    fun refreshConversations() {
        viewModelScope.launch {
            try {
                val conversations = api.conversations()
                _state.update { it.copy(conversations = conversations) }
            } catch (_: Exception) {
                // Keep the local list.
            }
        }
    }

    private fun sortConversations(items: List<app.pocketclaude.data.ConversationSummary>) =
        items.sortedWith(compareByDescending<app.pocketclaude.data.ConversationSummary> { it.pinned }.thenByDescending { it.updatedAt })

    // ── Models ──────────────────────────────────────────────────────────────

    fun openModelSheet() {
        if (_state.value.streaming) {
            showToast("Stop the response before switching models.")
            return
        }
        _state.update { it.copy(modelSheetOpen = true) }
    }

    fun closeModelSheet() {
        _state.update { it.copy(modelSheetOpen = false) }
    }

    fun selectModel(providerId: String, model: String) {
        val conversation = _state.value.conversation
        _state.update {
            it.copy(
                selectedProviderId = providerId,
                selectedModel = model,
                modelSheetOpen = false,
                conversation = conversation?.copy(providerId = providerId, model = model),
            )
        }
        if (conversation != null && conversation.id.isNotBlank()) {
            viewModelScope.launch {
                try {
                    val updated = api.updateConversation(
                        conversation.id,
                        JSONObject().put("providerId", providerId).put("model", model),
                    )
                    _state.update {
                        it.copy(
                            conversation = updated,
                            conversations = sortConversations(
                                it.conversations.map { item -> if (item.id == updated.id) updated.summaryOnly() else item },
                            ),
                        )
                    }
                } catch (e: Exception) {
                    showToast((e as? ApiException)?.message ?: "Could not switch models.", true)
                }
            }
        }
    }

    // ── Drawer / navigation ─────────────────────────────────────────────────

    fun setDrawer(open: Boolean) {
        _state.update { it.copy(drawerOpen = open) }
    }

    fun navigate(screen: Screen) {
        _state.update { it.copy(screen = screen, drawerOpen = false, modelSheetOpen = false) }
        if (screen == Screen.Search) {
            _state.update { it.copy(searchQuery = "", searchResults = emptyList()) }
        }
    }

    fun back() {
        _state.update { current ->
            when {
                current.drawerOpen -> current.copy(drawerOpen = false)
                current.modelSheetOpen -> current.copy(modelSheetOpen = false)
                else -> {
                    val parent = current.screen.parent()
                    if (parent != null) current.copy(screen = parent) else current
                }
            }
        }
    }

    fun showToast(message: String, error: Boolean = false) {
        toastJob?.cancel()
        _state.update { it.copy(toast = message, toastError = error) }
        toastJob = viewModelScope.launch {
            delay(2800)
            _state.update { it.copy(toast = null) }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _state.update { it.copy(toast = null) }
    }

    // ── Settings ────────────────────────────────────────────────────────────

    fun patchSettings(patch: JSONObject, optimistic: ((Settings) -> Settings)? = null) {
        val before = _state.value.settings
        if (optimistic != null) _state.update { it.copy(settings = optimistic(it.settings)) }
        viewModelScope.launch {
            try {
                val updated = api.updateSettings(patch)
                _state.update { it.copy(settings = updated) }
            } catch (e: Exception) {
                _state.update { it.copy(settings = before) }
                showToast((e as? ApiException)?.message ?: "Could not save that setting.", true)
            }
        }
    }

    fun setTheme(theme: String) = patchSettings(JSONObject().put("theme", theme)) { it.copy(theme = theme) }
    fun setAccent(accent: String) = patchSettings(JSONObject().put("accent", accent)) { it.copy(accent = accent) }
    fun setFontSize(size: Float) = patchSettings(JSONObject().put("fontSize", size.toDouble())) { it.copy(fontSize = size) }
    fun setDensity(density: String) = patchSettings(JSONObject().put("density", density)) { it.copy(density = density) }
    fun setBubbleStyle(style: String) = patchSettings(JSONObject().put("bubbleStyle", style)) { it.copy(bubbleStyle = style) }
    fun setContextMode(mode: String) = patchSettings(JSONObject().put("contextMode", mode)) { it.copy(contextMode = mode) }
    fun setContextBudget(budget: Float) = patchSettings(JSONObject().put("contextBudget", budget.toDouble())) { it.copy(contextBudget = budget) }
    fun setMaxOutputTokens(tokens: Int) = patchSettings(JSONObject().put("maxOutputTokens", tokens)) { it.copy(maxOutputTokens = tokens) }
    fun setTemperature(value: Float) = patchSettings(JSONObject().put("temperature", value.toDouble())) { it.copy(temperature = value) }
    fun setSystemPrompt(value: String) = patchSettings(JSONObject().put("systemPrompt", value)) { it.copy(systemPrompt = value) }
    fun setAutoTitle(value: Boolean) = patchSettings(JSONObject().put("autoTitle", value)) { it.copy(autoTitle = value) }
    fun setShowThinking(value: Boolean) = patchSettings(JSONObject().put("showThinking", value)) { it.copy(showThinking = value) }
    fun setShowModelChip(value: Boolean) = patchSettings(JSONObject().put("showModelChip", value)) { it.copy(showModelChip = value) }
    fun setSendOnEnter(value: Boolean) = patchSettings(JSONObject().put("sendOnEnter", value)) { it.copy(sendOnEnter = value) }

    // ── Skills ──────────────────────────────────────────────────────────────

    fun toggleSkill(name: String, enabled: Boolean) {
        val before = _state.value.skills
        _state.update { current ->
            current.copy(skills = current.skills.map { if (it.name == name) it.copy(enabled = enabled) else it })
        }
        viewModelScope.launch {
            try {
                api.updateSkill(name, JSONObject().put("enabled", enabled))
            } catch (e: Exception) {
                _state.update { it.copy(skills = before) }
                showToast((e as? ApiException)?.message ?: "Could not update that skill.", true)
            }
        }
    }

    fun refreshSkills() {
        viewModelScope.launch {
            try {
                val skills = api.skills()
                _state.update { it.copy(skills = skills) }
            } catch (_: Exception) {
            }
        }
    }

    // ── Search ──────────────────────────────────────────────────────────────

    fun search(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(searchResults = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(220)
            val requested = query.trim()
            _state.update { it.copy(searching = true) }
            try {
                val results = api.search(requested)
                if (_state.value.searchQuery.trim() == requested) {
                    _state.update { it.copy(searchResults = results, searching = false) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(searching = false) }
            }
        }
    }

    // ── Providers ───────────────────────────────────────────────────────────

    fun clearProviderNotice() {
        _state.update { it.copy(providerNotice = null, providerNoticeError = false) }
    }

    fun saveProvider(existingId: String?, draft: ProviderDraft, onSuccess: () -> Unit) {
        _state.update { it.copy(providerBusy = true, providerNotice = null) }
        viewModelScope.launch {
            try {
                if (existingId == null) api.createProvider(draft) else api.updateProvider(existingId, draft)
                val boot = api.bootstrap()
                _state.update {
                    it.copy(
                        providers = boot.providers,
                        settings = boot.settings,
                        providerBusy = false,
                        providerNotice = null,
                    )
                }
                showToast("Provider saved")
                onSuccess()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        providerBusy = false,
                        providerNotice = (e as? ApiException)?.message ?: "Could not save the provider.",
                        providerNoticeError = true,
                    )
                }
            }
        }
    }

    fun testProvider(id: String, model: String) {
        _state.update { it.copy(providerBusy = true, providerNotice = null) }
        viewModelScope.launch {
            try {
                val result = api.testProvider(id, model)
                val latency = result.optInt("latencyMs")
                val usedModel = result.str("model")
                _state.update {
                    it.copy(
                        providerBusy = false,
                        providerNotice = "Connected in ${latency} ms${if (usedModel.isBlank()) "" else " · $usedModel"}",
                        providerNoticeError = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        providerBusy = false,
                        providerNotice = (e as? ApiException)?.message ?: "The test failed.",
                        providerNoticeError = true,
                    )
                }
            }
        }
    }

    fun fetchProviderModels(id: String, onModels: (List<String>) -> Unit) {
        _state.update { it.copy(providerBusy = true, providerNotice = null) }
        viewModelScope.launch {
            try {
                val models = api.providerModels(id)
                val providers = api.providers()
                _state.update {
                    it.copy(
                        providers = providers,
                        providerBusy = false,
                        providerNotice = if (models.isEmpty()) "No models returned." else "${models.size} models fetched",
                        providerNoticeError = false,
                    )
                }
                onModels(models)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        providerBusy = false,
                        providerNotice = (e as? ApiException)?.message ?: "Could not fetch models.",
                        providerNoticeError = true,
                    )
                }
            }
        }
    }

    fun deleteProvider(id: String, onDone: () -> Unit) {
        _state.update { it.copy(providerBusy = true) }
        viewModelScope.launch {
            try {
                api.deleteProvider(id)
                val boot = api.bootstrap()
                _state.update {
                    it.copy(
                        providers = boot.providers,
                        settings = boot.settings,
                        providerBusy = false,
                    )
                }
                showToast("Provider removed")
                onDone()
            } catch (e: Exception) {
                _state.update { it.copy(providerBusy = false) }
                showToast((e as? ApiException)?.message ?: "Could not remove the provider.", true)
            }
        }
    }

    // ── Attachments ─────────────────────────────────────────────────────────

    fun uploadAttachment(uri: Uri, onResult: (Attachment?) -> Unit) {
        _state.update { it.copy(uploadingCount = it.uploadingCount + 1) }
        viewModelScope.launch {
            var uploaded: Attachment? = null
            try {
                val (bytes, name, mime) = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val resolvedMime = resolver.getType(uri) ?: "application/octet-stream"
                    var resolvedName = "upload"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0) resolvedName = cursor.getString(index) ?: resolvedName
                        }
                    }
                    val resolvedBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read that file.")
                    Triple(resolvedBytes, resolvedName, resolvedMime)
                }
                if (bytes.size > 12 * 1024 * 1024) {
                    showToast("Files must be smaller than 12 MB.", true)
                    return@launch
                }
                uploaded = api.uploadFile(bytes, name, mime)
            } catch (e: Exception) {
                showToast((e as? ApiException)?.message ?: e.message ?: "Upload failed.", true)
            } finally {
                _state.update { it.copy(uploadingCount = (it.uploadingCount - 1).coerceAtLeast(0)) }
                onResult(uploaded)
            }
        }
    }

    private fun attachmentJson(attachment: Attachment): JSONObject = JSONObject().apply {
        put("id", attachment.id)
        put("name", attachment.name)
        put("mime", attachment.mime)
        put("size", attachment.size)
        put("url", attachment.url)
        put("kind", attachment.kind)
        attachment.text?.let { put("text", it) }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    fun providerById(id: String?): Provider? = _state.value.providers.firstOrNull { it.id == id }

    override fun onCleared() {
        streamJob?.cancel()
        super.onCleared()
    }
}

private fun JSONObject.str(key: String, fallback: String = ""): String =
    if (!has(key) || isNull(key)) fallback else optString(key, fallback)
