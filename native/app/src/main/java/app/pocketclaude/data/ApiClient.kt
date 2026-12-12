package app.pocketclaude.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class ApiException(
    val status: Int,
    override val message: String,
    val detail: String? = null,
) : Exception(message)

/**
 * Thin native client for the Pocket Claude Rust server. All calls are blocking and are
 * dispatched to IO by the public suspend functions.
 */
class ApiClient(private val prefs: Prefs) {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val streamClient: OkHttpClient = client.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    val imageClient: OkHttpClient = client.newBuilder()
        .addInterceptor { chain ->
            val token = prefs.token
            val request = if (token.isBlank()) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            chain.proceed(request)
        }
        .build()

    val baseUrl: String get() = prefs.server
    val token: String get() = prefs.token

    fun url(path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        return baseUrl.trimEnd('/') + path
    }

    fun assetUrl(path: String?): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("http") || path.startsWith("data:") || path.startsWith("content:")) return path
        return url(path)
    }

    private fun requestBuilder(path: String, json: Boolean = false): Request.Builder {
        val builder = Request.Builder().url(url(path))
        if (token.isNotBlank()) builder.header("Authorization", "Bearer $token")
        if (json) builder.header("Content-Type", "application/json; charset=utf-8")
        return builder
    }

    private fun errorFrom(response: Response): ApiException {
        val raw = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
        var message = "Request failed (${response.code})"
        var detail: String? = null
        runCatching {
            val obj = JSONObject(raw)
            if (obj.has("error")) message = obj.str("error", message)
            detail = obj.str("detail").ifBlank { null }
        }
        return ApiException(response.code, message, detail)
    }

    private suspend fun execute(
        method: String,
        path: String,
        body: JSONObject? = null,
    ): String = withContext(Dispatchers.IO) {
        val builder = requestBuilder(path, json = body != null)
        val requestBody = body?.toString()?.toRequestBody(jsonMedia)
        builder.method(method, requestBody)
        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw errorFrom(response)
                response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw ApiException(0, "Can't reach ${baseUrl.ifBlank { "the server" }}. Is the Pocket server running?")
        }
    }

    private suspend fun objectCall(method: String, path: String, body: JSONObject? = null): JSONObject =
        JSONObject(execute(method, path, body).ifBlank { "{}" })

    private suspend fun arrayCall(method: String, path: String, body: JSONObject? = null): JSONArray =
        JSONArray(execute(method, path, body).ifBlank { "[]" })

    suspend fun health(): JSONObject = objectCall("GET", "/api/health")

    suspend fun pair(code: String): String {
        val result = objectCall("POST", "/api/pair", JSONObject().put("code", code))
        val value = result.str("token")
        if (value.isNotBlank()) prefs.token = value
        return value
    }

    suspend fun bootstrap(): Bootstrap = Bootstrap.parse(objectCall("GET", "/api/bootstrap"))

    suspend fun conversations(): List<ConversationSummary> {
        val array = arrayCall("GET", "/api/conversations")
        return buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(ConversationSummary.parse(it)) } }
    }

    suspend fun conversation(id: String): Conversation =
        Conversation.parse(objectCall("GET", "/api/conversations/$id"))

    suspend fun createConversation(
        title: String? = null,
        providerId: String? = null,
        model: String? = null,
    ): Conversation {
        val body = JSONObject()
        title?.let { body.put("title", it) }
        providerId?.takeIf { it.isNotBlank() }?.let { body.put("providerId", it) }
        model?.takeIf { it.isNotBlank() }?.let { body.put("model", it) }
        return Conversation.parse(objectCall("POST", "/api/conversations", body))
    }

    suspend fun updateConversation(id: String, patch: JSONObject): Conversation =
        Conversation.parse(objectCall("PATCH", "/api/conversations/$id", patch))

    suspend fun deleteConversation(id: String) {
        execute("DELETE", "/api/conversations/$id")
    }

    suspend fun generateTitle(id: String): String =
        objectCall("POST", "/api/conversations/$id/title").str("title")

    suspend fun search(query: String): List<SearchHit> {
        val array = arrayCall("GET", "/api/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}")
        return buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(SearchHit.parse(it)) } }
    }

    suspend fun providers(): List<Provider> {
        val array = arrayCall("GET", "/api/providers")
        return buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(Provider.parse(it)) } }
    }

    private fun providerBody(draft: ProviderDraft, includeKey: Boolean): JSONObject = JSONObject().apply {
        put("name", draft.name.trim())
        put("kind", draft.kind.wire)
        put("baseUrl", draft.baseUrl.trim())
        if (includeKey && draft.apiKey.isNotBlank()) put("apiKey", draft.apiKey.trim())
        put("models", JSONArray(draft.models))
        put("defaultModel", draft.defaultModel.trim())
    }

    suspend fun createProvider(draft: ProviderDraft): Provider =
        Provider.parse(objectCall("POST", "/api/providers", providerBody(draft, includeKey = true)))

    suspend fun updateProvider(id: String, draft: ProviderDraft): Provider =
        Provider.parse(objectCall("PATCH", "/api/providers/$id", providerBody(draft, includeKey = true)))

    suspend fun deleteProvider(id: String) {
        execute("DELETE", "/api/providers/$id")
    }

    suspend fun testProvider(id: String, model: String?): JSONObject {
        val body = JSONObject()
        model?.takeIf { it.isNotBlank() }?.let { body.put("model", it) }
        return objectCall("POST", "/api/providers/$id/test", body)
    }

    suspend fun providerModels(id: String): List<String> =
        objectCall("GET", "/api/providers/$id/models").arr("models")?.strings().orEmpty()

    suspend fun skills(): List<Skill> {
        val array = arrayCall("GET", "/api/skills")
        return buildList { for (i in 0 until array.length()) array.optJSONObject(i)?.let { add(Skill.parse(it)) } }
    }

    suspend fun updateSkill(name: String, patch: JSONObject) {
        execute("PATCH", "/api/skills/${java.net.URLEncoder.encode(name, "UTF-8")}", patch)
    }

    suspend fun updateSettings(patch: JSONObject): Settings =
        Settings.parse(objectCall("PATCH", "/api/settings", patch))

    suspend fun uploadFile(bytes: ByteArray, filename: String, mime: String): Attachment = withContext(Dispatchers.IO) {
        val media = (mime.ifBlank { "application/octet-stream" }).toMediaType()
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", filename, bytes.toRequestBody(media))
            .build()
        val request = requestBuilder("/api/files").post(body).build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw errorFrom(response)
                Attachment.parse(JSONObject(response.body?.string().orEmpty().ifBlank { "{}" }))
            }
        } catch (e: IOException) {
            throw ApiException(0, "Upload failed. Check the server connection.")
        }
    }

    /**
     * Streams one assistant turn. [onEvent] is invoked on the IO dispatcher; the caller is
     * responsible for hopping to Main before touching UI state.
     */
    suspend fun streamMessage(
        conversationId: String,
        body: JSONObject,
        onEvent: (SseEvent) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val request = requestBuilder("/api/conversations/$conversationId/messages", json = true)
            .post(body.toString().toRequestBody(jsonMedia))
            .header("Accept", "text/event-stream")
            .build()
        val call = streamClient.newCall(request)
        coroutineContext[Job]?.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw errorFrom(response)
                val source = response.body?.source() ?: throw ApiException(0, "The server returned an empty stream.")
                val data = StringBuilder()
                while (true) {
                    coroutineContext.ensureActive()
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.isEmpty() -> {
                            if (data.isNotEmpty()) {
                                SseEvent.parse(data.toString())?.let(onEvent)
                                data.setLength(0)
                            }
                        }
                        line.startsWith(":") -> Unit
                        line.startsWith("data:") -> {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.removePrefix("data:").trimStart())
                        }
                    }
                }
                if (data.isNotEmpty()) SseEvent.parse(data.toString())?.let(onEvent)
            }
        } catch (e: IOException) {
            coroutineContext.ensureActive()
            throw ApiException(0, "Lost connection to the server.")
        }
    }
}

