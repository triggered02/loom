package app.pocketclaude.ui

import app.pocketclaude.data.Attachment
import app.pocketclaude.data.Bootstrap
import app.pocketclaude.data.Conversation
import app.pocketclaude.data.ConversationSummary
import app.pocketclaude.data.MessageStep
import app.pocketclaude.data.Provider
import app.pocketclaude.data.SearchHit
import app.pocketclaude.data.ServerInfo
import app.pocketclaude.data.Settings
import app.pocketclaude.data.Skill

sealed interface Screen {
    data object Chat : Screen
    data object Settings : Screen
    data object Providers : Screen
    data class ProviderForm(val providerId: String?) : Screen
    data object Appearance : Screen
    data object Skills : Screen
    data object Context : Screen
    data object Search : Screen

    fun parent(): Screen? = when (this) {
        Chat -> null
        Settings -> Chat
        Providers, Appearance, Skills, Context -> Settings
        is ProviderForm -> Providers
        Search -> Chat
    }
}

enum class Phase { LOADING, CONNECT, READY }

data class LiveState(
    val content: String = "",
    val thinking: String = "",
    val steps: List<MessageStep> = emptyList(),
    val error: String? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val contextPercent: Float? = null,
    val compacting: Boolean = false,
) {
    val isEmpty: Boolean get() = content.isEmpty() && thinking.isEmpty() && steps.isEmpty() && error == null
}

data class UiState(
    val phase: Phase = Phase.LOADING,
    val connecting: Boolean = false,
    val error: String? = null,
    val needsPair: Boolean = false,
    val bootstrap: Bootstrap? = null,
    val settings: Settings = Settings(),
    val providers: List<Provider> = emptyList(),
    val conversations: List<ConversationSummary> = emptyList(),
    val skills: List<Skill> = emptyList(),
    val serverInfo: ServerInfo? = null,
    val screen: Screen = Screen.Chat,
    val drawerOpen: Boolean = false,
    val conversation: Conversation? = null,
    val conversationLoading: Boolean = false,
    val conversationError: String? = null,
    val streaming: Boolean = false,
    val live: LiveState = LiveState(),
    val selectedProviderId: String = "",
    val selectedModel: String = "",
    val modelSheetOpen: Boolean = false,
    val creatingChat: Boolean = false,
    val toast: String? = null,
    val toastError: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SearchHit> = emptyList(),
    val searching: Boolean = false,
    val uploadingCount: Int = 0,
    val providerBusy: Boolean = false,
    val providerNotice: String? = null,
    val providerNoticeError: Boolean = false,
) {
    val activeProvider: Provider?
        get() = providers.firstOrNull { it.id == selectedProviderId }

    val activeModelLabel: String
        get() {
            val provider = providers.firstOrNull { it.id == (conversation?.providerId ?: selectedProviderId) }
            val model = conversation?.model?.ifBlank { selectedModel }.orEmpty()
                .ifBlank { provider?.effectiveModel.orEmpty() }
            val name = provider?.name ?: "Model"
            return if (model.isBlank()) name else "$name · $model"
        }

    val currentConversationId: String?
        get() = conversation?.id?.takeIf { it.isNotBlank() }
}

data class ComposerAttachment(
    val attachment: Attachment,
)
