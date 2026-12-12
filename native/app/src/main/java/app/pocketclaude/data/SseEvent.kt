package app.pocketclaude.data

import org.json.JSONObject

/** One frame from POST /api/conversations/{id}/messages (server-sent events). */
sealed interface SseEvent {
    data class Start(
        val providerId: String,
        val model: String,
        val userMessage: ChatMessage?,
    ) : SseEvent

    data class Delta(val text: String) : SseEvent
    data class ThinkingDelta(val text: String) : SseEvent

    data class ToolStart(
        val id: String,
        val name: String,
        val label: String,
    ) : SseEvent

    data class ToolEnd(
        val id: String,
        val name: String,
        val ok: Boolean,
        val summary: String,
        val detail: String?,
    ) : SseEvent

    data class SkillUsed(
        val name: String,
        val title: String,
        val description: String?,
    ) : SseEvent

    data class Usage(val inputTokens: Int?, val outputTokens: Int?) : SseEvent
    data class Context(val estimatedTokens: Int, val budget: Int, val percent: Float) : SseEvent
    data class Title(val title: String) : SseEvent
    data object Compacting : SseEvent

    data class Done(
        val message: ChatMessage?,
        val conversation: ConversationSummary?,
    ) : SseEvent

    data class Error(val message: String, val detail: String? = null) : SseEvent

    companion object {
        fun parse(raw: String): SseEvent? {
            val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            return when (json.str("type")) {
                "start" -> Start(
                    providerId = json.str("providerId"),
                    model = json.str("model"),
                    userMessage = json.obj("userMessage")?.let(ChatMessage::parse),
                )
                "delta" -> Delta(json.str("text"))
                "thinking_delta" -> ThinkingDelta(json.str("text"))
                "tool_start" -> ToolStart(
                    id = json.str("id"),
                    name = json.str("name"),
                    label = json.str("label", "Tool"),
                )
                "tool_end" -> ToolEnd(
                    id = json.str("id"),
                    name = json.str("name"),
                    ok = json.bool("ok", true),
                    summary = json.str("summary"),
                    detail = json.str("detail").ifBlank { null },
                )
                "skill" -> SkillUsed(
                    name = json.str("name"),
                    title = json.str("title", json.str("name")),
                    description = json.str("description").ifBlank { null },
                )
                "usage" -> Usage(
                    inputTokens = if (json.has("inputTokens") && !json.isNull("inputTokens")) json.optInt("inputTokens") else null,
                    outputTokens = if (json.has("outputTokens") && !json.isNull("outputTokens")) json.optInt("outputTokens") else null,
                )
                "context" -> Context(
                    estimatedTokens = json.int("estimatedTokens"),
                    budget = json.int("budget"),
                    percent = json.float("percent"),
                )
                "title" -> Title(json.str("title"))
                "compacting" -> Compacting
                "done" -> Done(
                    message = json.obj("message")?.let(ChatMessage::parse),
                    conversation = json.obj("conversation")?.let(ConversationSummary::parse),
                )
                "error" -> Error(json.str("message", "Something went wrong."), json.str("detail").ifBlank { null })
                else -> null
            }
        }
    }
}
