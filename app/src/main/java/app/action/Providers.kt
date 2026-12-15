package app.action

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean

/*
 * Model adapters: thin HTTP clients that stream text, no vendor SDKs (as in
 * Freefall's providers/). Each yields text deltas as they arrive so command
 * lines run while the model is still writing.
 */
object Providers {
    fun create(s: Settings): Provider {
        val id = s.provider
        val model = s.model(id)
        val key = s.key(id)
        return when (id) {
            "openai" -> OpenAIResponses(model, key ?: "")
            "anthropic" -> AnthropicMessages(model, key ?: "")
            "gemini" -> GeminiProvider(model, key ?: "")
            "openrouter" -> ChatCompletions("openrouter", model, key, "https://openrouter.ai/api/v1", openRouter = true)
            "custom" -> ChatCompletions("custom", model, key, s.baseUrl)
            else -> DemoProvider()
        }
    }
}

private fun dataUrl(jpeg: ByteArray) = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg)
private fun b64(jpeg: ByteArray) = Base64.getEncoder().encodeToString(jpeg)

abstract class HttpProvider(protected val secret: String?) : Provider {
    /** Never put the key in a message: scrub it from anything a server echoes back. */
    protected fun redact(text: String): String {
        var t = text
        if (!secret.isNullOrBlank() && secret.length >= 8) t = t.replace(secret, "[key]")
        return t.replace(Regex("(sk-|sk-ant-|AIza)[A-Za-z0-9_\\-]{8,}"), "[key]")
    }

    /**
     * POST `body` and hand each server-sent `data:` payload to `onData`.
     * `onData` returns false to stop reading. Cancel closes the connection.
     */
    protected fun sse(url: String, headers: Map<String, String>, body: JSONObject, cancel: AtomicBoolean, onData: (String) -> Boolean) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = 90_000
        conn.doOutput = true
        conn.setRequestProperty("content-type", "application/json")
        conn.setRequestProperty("accept", "text/event-stream")
        for ((k, v) in headers) conn.setRequestProperty(k, v)
        // Stop closes the connection at once, even while the model has not written anything yet.
        val watcher = Thread {
            try {
                while (!cancel.get()) Thread.sleep(100)
                conn.disconnect()
            } catch (e: InterruptedException) {
            }
        }.apply {
            isDaemon = true
            start()
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try {
                    conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                } catch (e: Exception) {
                    ""
                }
                throw ProviderException("$name: HTTP $code ${redact(errorMessage(err)).take(300)}".trim())
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { r ->
                while (!cancel.get()) {
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substring(5).trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break
                    if (!onData(data)) break
                }
            }
        } catch (e: IOException) {
            if (!cancel.get()) throw ProviderException("$name: ${redact(e.message ?: e.javaClass.simpleName)}")
        } finally {
            watcher.interrupt()
            conn.disconnect()
        }
    }

    private fun errorMessage(body: String): String = try {
        val o = JSONObject(body)
        val e = o.opt("error")
        when (e) {
            is JSONObject -> e.optString("message", e.toString())
            is String -> e
            else -> o.optString("message", body)
        }
    } catch (e: Exception) {
        body
    }
}

/** OpenAI Responses API (streaming SSE). */
class OpenAIResponses(private val model: String, key: String, private val baseUrl: String = "https://api.openai.com/v1") : HttpProvider(key) {
    override val name = "openai:$model"
    override val space = PIXELS

    override fun stream(system: String, user: String, images: List<ByteArray>, maxTokens: Int, cancel: AtomicBoolean, onText: (String) -> Unit) {
        if (secret.isNullOrBlank()) throw ProviderException("no OpenAI API key")
        val content = JSONArray().put(JSONObject().put("type", "input_text").put("text", user))
        for (img in images) content.put(JSONObject().put("type", "input_image").put("image_url", dataUrl(img)))
        val body = JSONObject()
            .put("model", model)
            .put("input", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", content)))
            .put("stream", true)
            .put("store", false)
            // Room for a reasoning model's thinking on top of the command lines.
            .put("max_output_tokens", maxTokens * 3)
        var wrote = false
        sse("$baseUrl/responses", mapOf("Authorization" to "Bearer $secret"), body, cancel) { data ->
            val ev = JSONObject(data)
            when (val kind = ev.optString("type")) {
                "response.output_text.delta" -> {
                    wrote = true
                    onText(ev.optString("delta"))
                    true
                }
                "response.completed" -> false
                "response.incomplete" -> if (wrote) false else throw ProviderException("OpenAI: the reply was cut off before any command")
                "error", "response.failed" -> throw ProviderException("OpenAI: ${redact(ev.optJSONObject("error")?.optString("message") ?: kind)}")
                else -> true
            }
        }
    }
}

/** OpenAI-compatible chat completions: OpenRouter, Ollama, LM Studio, vLLM. */
class ChatCompletions(
    private val vendor: String,
    private val model: String,
    key: String?,
    private val baseUrl: String,
    private val openRouter: Boolean = false,
) : HttpProvider(key) {
    override val name = "$vendor:$model"
    override val space = modelSpace(model)

    override fun stream(system: String, user: String, images: List<ByteArray>, maxTokens: Int, cancel: AtomicBoolean, onText: (String) -> Unit) {
        if (openRouter && secret.isNullOrBlank()) throw ProviderException("no OpenRouter API key")
        if (!openRouter) Settings.checkBaseUrl(baseUrl)?.let { throw ProviderException(it) }
        val content = JSONArray().put(JSONObject().put("type", "text").put("text", user))
        for (img in images) content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", dataUrl(img))))
        val body = JSONObject()
            .put("model", model)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", content)))
            .put("max_tokens", maxTokens)
            .put("temperature", 0.2)
            .put("stream", true)
        val headers = HashMap<String, String>()
        if (!secret.isNullOrBlank()) headers["Authorization"] = "Bearer $secret"
        if (openRouter) {
            // Keep latency low: no reasoning tokens unless the model requires them.
            body.put("reasoning", JSONObject().put("enabled", false))
            headers["X-Title"] = "Action"
        }
        sse("${baseUrl.trimEnd('/')}/chat/completions", headers, body, cancel) { data ->
            val ev = JSONObject(data)
            ev.optJSONObject("error")?.let { throw ProviderException("$vendor: ${redact(it.optString("message", "error"))}") }
            val choices = ev.optJSONArray("choices") ?: return@sse true
            for (i in 0 until choices.length()) {
                val delta = choices.optJSONObject(i)?.optJSONObject("delta") ?: continue
                val text = if (delta.isNull("content")) "" else delta.optString("content")
                if (text.isNotEmpty()) onText(text)
            }
            true
        }
    }
}

/** Anthropic Messages API (streaming SSE). */
class AnthropicMessages(private val model: String, key: String, private val baseUrl: String = "https://api.anthropic.com/v1") : HttpProvider(key) {
    override val name = "anthropic:$model"
    override val space = PIXELS

    override fun stream(system: String, user: String, images: List<ByteArray>, maxTokens: Int, cancel: AtomicBoolean, onText: (String) -> Unit) {
        if (secret.isNullOrBlank()) throw ProviderException("no Anthropic API key")
        val content = JSONArray()
        // Images before the text, as Anthropic recommends.
        for (img in images) {
            content.put(JSONObject().put("type", "image").put("source",
                JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", b64(img))))
        }
        content.put(JSONObject().put("type", "text").put("text", user))
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", maxTokens)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            .put("stream", true)
        val headers = mapOf("x-api-key" to (secret ?: ""), "anthropic-version" to "2023-06-01")
        sse("$baseUrl/messages", headers, body, cancel) { data ->
            val ev = JSONObject(data)
            when (ev.optString("type")) {
                "content_block_delta" -> {
                    val d = ev.optJSONObject("delta")
                    if (d != null && d.optString("type") == "text_delta") onText(d.optString("text"))
                    true
                }
                "message_stop" -> false
                "error" -> throw ProviderException("Anthropic: ${redact(ev.optJSONObject("error")?.optString("message") ?: "error")}")
                else -> true
            }
        }
    }
}

/** Google Gemini streamGenerateContent (SSE). Gemini models write X Y on a 0-1000 grid. */
class GeminiProvider(private val model: String, key: String, private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta") : HttpProvider(key) {
    override val name = "gemini:$model"
    override val space = NORM1000

    /** The lowest thinking setting each Gemini family accepts (Freefall's providers/gemini.py). */
    private fun thinking(): JSONObject? {
        val m = Regex("gemini-(\\d+)(?:\\.(\\d+))?").find(model)
        val major = m?.groupValues?.get(1)?.toIntOrNull() ?: 2
        val minor = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
        if (major >= 4) {
            if (listOf("live", "image", "tts", "embedding", "decision").any { it in model }) return null
            return JSONObject().put("thinkingLevel", "low")
        }
        if ("flash" !in model) return null
        if (major < 3) return JSONObject().put("thinkingBudget", 0)
        if (major == 3 && minor >= 8) return JSONObject().put("thinkingLevel", "low")
        return JSONObject().put("thinkingLevel", "minimal")
    }

    override fun stream(system: String, user: String, images: List<ByteArray>, maxTokens: Int, cancel: AtomicBoolean, onText: (String) -> Unit) {
        if (secret.isNullOrBlank()) throw ProviderException("no Gemini API key")
        val parts = JSONArray()
        for (img in images) parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64(img))))
        parts.put(JSONObject().put("text", user))
        val gen = JSONObject().put("maxOutputTokens", maxTokens).put("temperature", 0.2)
        thinking()?.let { gen.put("thinkingConfig", it) }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("generationConfig", gen)
        val url = "$baseUrl/models/$model:streamGenerateContent?alt=sse"
        sse(url, mapOf("x-goog-api-key" to (secret ?: "")), body, cancel) { data ->
            val ev = JSONObject(data)
            ev.optJSONObject("error")?.let { throw ProviderException("Gemini: ${redact(it.optString("message", it.optString("status")))}") }
            val cands = ev.optJSONArray("candidates") ?: return@sse true
            for (i in 0 until cands.length()) {
                val ps = cands.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                for (j in 0 until ps.length()) {
                    val p = ps.optJSONObject(j) ?: continue
                    if (p.optBoolean("thought", false)) continue
                    val t = p.optString("text")
                    if (t.isNotEmpty()) onText(t)
                }
            }
            true
        }
    }
}
