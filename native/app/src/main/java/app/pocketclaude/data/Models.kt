package app.pocketclaude.data

import org.json.JSONArray
import org.json.JSONObject

/** Small, tolerant JSON helpers. The Rust server skips null fields, so every read is optional. */
internal fun JSONObject.str(key: String, fallback: String = ""): String =
    if (!has(key) || isNull(key)) fallback else optString(key, fallback)

internal fun JSONObject.bool(key: String, fallback: Boolean = false): Boolean =
    if (!has(key) || isNull(key)) fallback else optBoolean(key, fallback)

internal fun JSONObject.int(key: String, fallback: Int = 0): Int =
    if (!has(key) || isNull(key)) fallback else optInt(key, fallback)

internal fun JSONObject.long(key: String, fallback: Long = 0L): Long =
    if (!has(key) || isNull(key)) fallback else optLong(key, fallback)

internal fun JSONObject.float(key: String, fallback: Float = 0f): Float =
    if (!has(key) || isNull(key)) fallback else optDouble(key, fallback.toDouble()).toFloat()

internal fun JSONObject.obj(key: String): JSONObject? =
    if (!has(key) || isNull(key)) null else optJSONObject(key)

internal fun JSONObject.arr(key: String): JSONArray? =
    if (!has(key) || isNull(key)) null else optJSONArray(key)

internal fun JSONArray.strings(): List<String> = buildList {
    for (i in 0 until length()) {
        val value = optString(i, "")
        if (value.isNotEmpty()) add(value)
    }
}

enum class ProviderKind(val wire: String) {
    OPENAI("openai"),
    ANTHROPIC("anthropic"),
    GEMINI("gemini"),
    DEMO("demo");

    val label: String
        get() = when (this) {
            OPENAI -> "OpenAI-compatible"
            ANTHROPIC -> "Anthropic"
            GEMINI -> "Google Gemini"
            DEMO -> "Demo model"
        }

    companion object {
        fun from(value: String): ProviderKind = entries.firstOrNull { it.wire == value } ?: OPENAI
    }
}

data class Provider(
    val id: String = "",
    val name: String = "",
    val kind: ProviderKind = ProviderKind.OPENAI,
    val baseUrl: String = "",
    val models: List<String> = emptyList(),
    val defaultModel: String = "",
    val hasKey: Boolean = false,
    val keyHint: String = "",
    val builtin: Boolean = false,
) {
    val effectiveModel: String
        get() = defaultModel.ifBlank { models.firstOrNull().orEmpty() }

    companion object {
        fun parse(json: JSONObject): Provider = Provider(
            id = json.str("id"),
            name = json.str("name", "Provider"),
            kind = ProviderKind.from(json.str("kind")),
            baseUrl = json.str("baseUrl"),
            models = json.arr("models")?.strings().orEmpty(),
            defaultModel = json.str("defaultModel"),
            hasKey = json.bool("hasKey"),
            keyHint = json.str("keyHint"),
            builtin = json.bool("builtin"),
        )
    }
}

data class Settings(
    val theme: String = "claude-dark",
    val accent: String = "#d97757",
    val fontSize: Float = 17f,
    val density: String = "comfortable",
    val bubbleStyle: String = "claude",
    val showThinking: Boolean = true,
    val autoSkills: Boolean = true,
    val autoTitle: Boolean = true,
    val contextMode: String = "summarize",
    val contextBudget: Float = 0.68f,
    val maxOutputTokens: Int = 2048,
    val temperature: Float = 0.7f,
    val systemPrompt: String = "",
    val userName: String = "",
    val defaultProviderId: String = "",
    val defaultModel: String = "",
    val sendOnEnter: Boolean = false,
    val showModelChip: Boolean = true,
    val demoNoticeDismissed: Boolean = false,
    val haptics: Boolean = true,
) {
    companion object {
        fun parse(json: JSONObject): Settings = Settings(
            theme = json.str("theme", "claude-dark"),
            accent = json.str("accent", "#d97757"),
            fontSize = json.float("fontSize", 17f),
            density = json.str("density", "comfortable"),
            bubbleStyle = json.str("bubbleStyle", "claude"),
            showThinking = json.bool("showThinking", true),
            autoSkills = json.bool("autoSkills", true),
            autoTitle = json.bool("autoTitle", true),
            contextMode = json.str("contextMode", "summarize"),
            contextBudget = json.float("contextBudget", 0.68f),
            maxOutputTokens = json.int("maxOutputTokens", 2048),
            temperature = json.float("temperature", 0.7f),
            systemPrompt = json.str("systemPrompt"),
            userName = json.str("userName"),
            defaultProviderId = json.str("defaultProviderId"),
            defaultModel = json.str("defaultModel"),
            sendOnEnter = json.bool("sendOnEnter"),
            showModelChip = json.bool("showModelChip", true),
            demoNoticeDismissed = json.bool("demoNoticeDismissed"),
            haptics = json.bool("haptics", true),
        )
    }
}

data class ConversationSummary(
    val id: String = "",
    val title: String = "New chat",
    val providerId: String = "",
    val model: String = "",
    val projectId: String? = null,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val messageCount: Int = 0,
    val lastMessagePreview: String? = null,
    val isSample: Boolean = false,
) {
    companion object {
        fun parse(json: JSONObject): ConversationSummary = ConversationSummary(
            id = json.str("id"),
            title = json.str("title", "New chat"),
            providerId = json.str("providerId"),
            model = json.str("model"),
            projectId = json.str("projectId").ifBlank { null },
            pinned = json.bool("pinned"),
            archived = json.bool("archived"),
            createdAt = json.str("createdAt"),
            updatedAt = json.str("updatedAt"),
            messageCount = json.int("messageCount"),
            lastMessagePreview = json.str("lastMessagePreview").ifBlank { null },
            isSample = json.bool("isSample"),
        )
    }
}

data class Attachment(
    val id: String = "",
    val name: String = "attachment",
    val mime: String = "",
    val size: Long = 0L,
    val url: String = "",
    val kind: String = "file",
    val text: String? = null,
) {
    val isImage: Boolean get() = kind == "image" || mime.startsWith("image/")

    companion object {
        fun parse(json: JSONObject): Attachment = Attachment(
            id = json.str("id"),
            name = json.str("name", "attachment"),
            mime = json.str("mime"),
            size = json.long("size"),
            url = json.str("url"),
            kind = json.str("kind", "file"),
            text = json.str("text").ifBlank { null },
        )
    }
}

data class MessageStep(
    val id: String = "",
    val type: String = "tool",
    val name: String? = null,
    val label: String = "",
    val detail: String? = null,
    val status: String = "running",
) {
    val isSkill: Boolean get() = type == "skill" || name == "use_skill"

    companion object {
        fun parse(json: JSONObject): MessageStep = MessageStep(
            id = json.str("id"),
            type = json.str("type", "tool"),
            name = json.str("name").ifBlank { null },
            label = json.str("label", "Tool"),
            detail = json.str("detail").ifBlank { null },
            status = json.str("status", "done"),
        )
    }
}

data class ChatMessage(
    val id: String = "",
    val role: String = "assistant",
    val content: String = "",
    val attachments: List<Attachment> = emptyList(),
    val thinking: String? = null,
    val steps: List<MessageStep> = emptyList(),
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val providerId: String? = null,
    val model: String? = null,
    val createdAt: String = "",
    val stopped: Boolean = false,
    val error: String? = null,
) {
    companion object {
        fun parse(json: JSONObject): ChatMessage {
            val usage = json.obj("usage")
            val steps = json.arr("steps")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(MessageStep.parse(it)) }
                }
            }.orEmpty()
            val attachments = json.arr("attachments")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(Attachment.parse(it)) }
                }
            }.orEmpty()
            return ChatMessage(
                id = json.str("id"),
                role = json.str("role", "assistant"),
                content = json.str("content"),
                attachments = attachments,
                thinking = json.str("thinking").ifBlank { null },
                steps = steps,
                inputTokens = usage?.let { if (it.has("inputTokens") && !it.isNull("inputTokens")) it.optInt("inputTokens") else null },
                outputTokens = usage?.let { if (it.has("outputTokens") && !it.isNull("outputTokens")) it.optInt("outputTokens") else null },
                providerId = json.str("providerId").ifBlank { null },
                model = json.str("model").ifBlank { null },
                createdAt = json.str("createdAt"),
                stopped = json.bool("stopped"),
                error = json.str("error").ifBlank { null },
            )
        }
    }
}

data class Conversation(
    val id: String = "",
    val title: String = "New chat",
    val providerId: String = "",
    val model: String = "",
    val projectId: String? = null,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val messageCount: Int = 0,
    val lastMessagePreview: String? = null,
    val isSample: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val summary: String? = null,
) {
    fun summaryOnly(): ConversationSummary = ConversationSummary(
        id = id,
        title = title,
        providerId = providerId,
        model = model,
        projectId = projectId,
        pinned = pinned,
        archived = archived,
        createdAt = createdAt,
        updatedAt = updatedAt,
        messageCount = messageCount,
        lastMessagePreview = lastMessagePreview,
        isSample = isSample,
    )

    companion object {
        fun parse(json: JSONObject): Conversation {
            val messages = json.arr("messages")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(ChatMessage.parse(it)) }
                }
            }.orEmpty()
            return Conversation(
                id = json.str("id"),
                title = json.str("title", "New chat"),
                providerId = json.str("providerId"),
                model = json.str("model"),
                projectId = json.str("projectId").ifBlank { null },
                pinned = json.bool("pinned"),
                archived = json.bool("archived"),
                createdAt = json.str("createdAt"),
                updatedAt = json.str("updatedAt"),
                messageCount = json.int("messageCount", messages.size),
                lastMessagePreview = json.str("lastMessagePreview").ifBlank { null },
                isSample = json.bool("isSample"),
                messages = messages,
                summary = json.str("summary").ifBlank { null },
            )
        }
    }
}

data class Skill(
    val name: String = "",
    val title: String = "",
    val description: String = "",
    val triggers: List<String> = emptyList(),
    val instructions: String = "",
    val builtin: Boolean = false,
    val enabled: Boolean = true,
    val icon: String? = null,
) {
    companion object {
        fun parse(json: JSONObject): Skill = Skill(
            name = json.str("name"),
            title = json.str("title", json.str("name")),
            description = json.str("description"),
            triggers = json.arr("triggers")?.strings().orEmpty(),
            instructions = json.str("instructions"),
            builtin = json.bool("builtin"),
            enabled = json.bool("enabled", true),
            icon = json.str("icon").ifBlank { null },
        )
    }
}

data class ServerInfo(
    val version: String = "",
    val lanUrl: String? = null,
    val authRequired: Boolean = false,
    val demoOnly: Boolean = false,
) {
    companion object {
        fun parse(json: JSONObject): ServerInfo = ServerInfo(
            version = json.str("version"),
            lanUrl = json.str("lanUrl").ifBlank { null },
            authRequired = json.bool("authRequired"),
            demoOnly = json.bool("demoOnly"),
        )
    }
}

data class Bootstrap(
    val settings: Settings = Settings(),
    val providers: List<Provider> = emptyList(),
    val conversations: List<ConversationSummary> = emptyList(),
    val skills: List<Skill> = emptyList(),
    val server: ServerInfo = ServerInfo(),
) {
    companion object {
        fun parse(json: JSONObject): Bootstrap = Bootstrap(
            settings = json.obj("settings")?.let(Settings::parse) ?: Settings(),
            providers = json.arr("providers")?.let { array ->
                buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(Provider.parse(it)) } }
            }.orEmpty(),
            conversations = json.arr("conversations")?.let { array ->
                buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(ConversationSummary.parse(it)) } }
            }.orEmpty(),
            skills = json.arr("skills")?.let { array ->
                buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(Skill.parse(it)) } }
            }.orEmpty(),
            server = json.obj("server")?.let(ServerInfo::parse) ?: ServerInfo(),
        )
    }
}

data class SearchHit(
    val conversationId: String = "",
    val title: String = "",
    val snippet: String = "",
    val role: String = "",
    val updatedAt: String = "",
) {
    companion object {
        fun parse(json: JSONObject): SearchHit = SearchHit(
            conversationId = json.str("conversationId"),
            title = json.str("title", "Untitled"),
            snippet = json.str("snippet"),
            role = json.str("role"),
            updatedAt = json.str("updatedAt"),
        )
    }
}

data class ProviderDraft(
    val name: String = "",
    val kind: ProviderKind = ProviderKind.OPENAI,
    val baseUrl: String = "",
    val apiKey: String = "",
    val models: List<String> = emptyList(),
    val defaultModel: String = "",
)

data class ProviderPreset(
    val id: String,
    val label: String,
    val kind: ProviderKind,
    val baseUrl: String,
    val model: String,
    val note: String = "",
)

val PROVIDER_PRESETS = listOf(
    ProviderPreset("openai", "OpenAI", ProviderKind.OPENAI, "https://api.openai.com/v1", "gpt-4.1"),
    ProviderPreset(
        "nexus",
        "Fireworks Nexus",
        ProviderKind.OPENAI,
        "https://api.fireworks.ai/inference/v1",
        "auto",
        "Nexus Auto routes each turn. Use an fw_… key.",
    ),
    ProviderPreset("openrouter", "OpenRouter", ProviderKind.OPENAI, "https://openrouter.ai/api/v1", "openai/gpt-4.1"),
    ProviderPreset("groq", "Groq", ProviderKind.OPENAI, "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    ProviderPreset("deepseek", "DeepSeek", ProviderKind.OPENAI, "https://api.deepseek.com/v1", "deepseek-chat"),
    ProviderPreset("ollama", "Ollama", ProviderKind.OPENAI, "http://127.0.0.1:11434/v1", "llama3.2"),
    ProviderPreset("anthropic", "Anthropic", ProviderKind.ANTHROPIC, "https://api.anthropic.com", "claude-sonnet-4-5"),
    ProviderPreset("gemini", "Gemini", ProviderKind.GEMINI, "https://generativelanguage.googleapis.com", "gemini-2.5-pro"),
)
