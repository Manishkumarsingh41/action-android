package app.action

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A model provider the app offers (the Mac app's Settings > Models list). */
data class ProviderInfo(
    val id: String,
    val title: String,
    val defaultModel: String,
    val keyHint: String,
    val needsKey: Boolean = true,
)

object Catalog {
    val providers = listOf(
        ProviderInfo("openrouter", "OpenRouter", "google/gemini-3.1-flash-lite", "One key for many models: openrouter.ai/keys"),
        ProviderInfo("openai", "OpenAI", "gpt-6-luna", "platform.openai.com/api-keys"),
        ProviderInfo("anthropic", "Anthropic", "claude-haiku-5-5", "console.anthropic.com/settings/keys"),
        ProviderInfo("gemini", "Gemini", "gemini-3.1-flash-lite", "aistudio.google.com/apikey"),
        ProviderInfo("custom", "Local / custom server", "qwen2.5vl:7b", "Any OpenAI-compatible server (Ollama, LM Studio, vLLM). Key optional.", needsKey = false),
        ProviderInfo("demo", "Demo", "demo", "A scripted model for a first look: no key, no network, never acts.", needsKey = false),
    )

    fun of(id: String): ProviderInfo = providers.firstOrNull { it.id == id } ?: providers[0]

    /** Where data goes, in the words of the disclosure. */
    fun recipient(id: String, baseUrl: String): String = when (id) {
        "openrouter" -> "OpenRouter"
        "openai" -> "OpenAI"
        "anthropic" -> "Anthropic"
        "gemini" -> "Google (Gemini)"
        "custom" -> "your server at $baseUrl"
        else -> "nobody (the Demo model runs on this phone)"
    }
}

class Settings(context: Context) {
    private val p: SharedPreferences = context.applicationContext.getSharedPreferences("action", Context.MODE_PRIVATE)

    var provider: String
        get() = p.getString("provider", "openrouter") ?: "openrouter"
        set(v) = p.edit().putString("provider", v).apply()

    fun model(provider: String = this.provider): String =
        p.getString("model_$provider", null)?.takeIf { it.isNotBlank() } ?: Catalog.of(provider).defaultModel

    fun setModel(provider: String, model: String) = p.edit().putString("model_$provider", model.trim()).apply()

    var baseUrl: String
        get() = p.getString("base_url", "http://192.168.1.10:11434/v1") ?: ""
        set(v) = p.edit().putString("base_url", v.trim().trimEnd('/')).apply()

    var mode: Mode
        get() = Mode.of(p.getString("mode", Mode.DRY_RUN.id))
        set(v) = p.edit().putString("mode", v.id).apply()

    /** The user agreed once that Act mode taps and types for them. */
    var actConsent: Boolean
        get() = p.getBoolean("act_consent", false)
        set(v) = p.edit().putBoolean("act_consent", v).apply()

    var confirmations: Boolean
        get() = p.getBoolean("confirmations", true)
        set(v) = p.edit().putBoolean("confirmations", v).apply()

    var speak: Boolean
        get() = p.getBoolean("speak", false)
        set(v) = p.edit().putBoolean("speak", v).apply()

    var language: String
        get() = p.getString("language", "") ?: ""
        set(v) = p.edit().putString("language", v.trim()).apply()

    var onDeviceVoice: Boolean
        get() = p.getBoolean("on_device_voice", false)
        set(v) = p.edit().putBoolean("on_device_voice", v).apply()

    var autoRun: Boolean
        get() = p.getBoolean("auto_run", true)
        set(v) = p.edit().putBoolean("auto_run", v).apply()

    var floatingButton: Boolean
        get() = p.getBoolean("floating_button", true)
        set(v) = p.edit().putBoolean("floating_button", v).apply()

    var maxTurns: Int
        get() = p.getInt("max_turns", 15)
        set(v) = p.edit().putInt("max_turns", v.coerceIn(1, 50)).apply()

    var screenshotSize: Int
        get() = p.getInt("shot_size", 1280)
        set(v) = p.edit().putInt("shot_size", v.coerceIn(640, 2048)).apply()

    var panelY: Int
        get() = p.getInt("panel_y", -1)
        set(v) = p.edit().putInt("panel_y", v).apply()

    /** The recipient the user accepted the disclosure for ("" = never). It names the provider, so a new provider asks again. */
    var disclosureAccepted: String
        get() = p.getString("disclosure", "") ?: ""
        set(v) = p.edit().putString("disclosure", v).apply()

    fun disclosureOk(): Boolean = provider == "demo" || disclosureAccepted == Catalog.recipient(provider, baseUrl)

    fun key(provider: String = this.provider): String? = p.getString("key_$provider", null)?.let { Secrets.decrypt(it) }

    fun hasKey(provider: String = this.provider): Boolean = !key(provider).isNullOrBlank()

    fun setKey(provider: String, key: String?) {
        if (key.isNullOrBlank()) p.edit().remove("key_$provider").apply()
        else p.edit().putString("key_$provider", Secrets.encrypt(key.trim())).apply()
    }

    /** Why the selected model cannot run yet, or null. */
    fun notReady(): String? {
        val info = Catalog.of(provider)
        if (info.needsKey && !hasKey()) return "${info.title} needs a key. Paste it in Action's setup, or pick the Demo model."
        if (provider == "custom") checkBaseUrl(baseUrl)?.let { return it }
        if (!disclosureOk()) return "Read and accept what Action sends to ${Catalog.recipient(provider, baseUrl)} first (Action's setup)."
        return null
    }

    companion object {
        /** A custom server URL is https, or http to this phone or the local network only (keys never go over the internet in clear). */
        fun checkBaseUrl(url: String): String? {
            val u = try {
                java.net.URI(url)
            } catch (e: Exception) {
                return "The server address is not a URL."
            }
            val host = u.host ?: return "The server address has no host."
            return when (u.scheme) {
                "https" -> null
                "http" -> if (privateHost(host)) null else "Use https for a server outside your network (http is allowed only for local addresses)."
                else -> "The server address must start with http:// or https://."
            }
        }

        fun privateHost(host: String): Boolean {
            val h = host.lowercase()
            if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan")) return true
            val parts = h.split('.').mapNotNull { it.toIntOrNull() }
            if (parts.size != 4) return false
            return parts[0] == 10 || parts[0] == 127 || (parts[0] == 192 && parts[1] == 168) ||
                (parts[0] == 172 && parts[1] in 16..31) || (parts[0] == 100 && parts[1] in 64..127)
        }
    }
}

/** API keys are encrypted with a key that never leaves the Android Keystore. */
object Secrets {
    private const val ALIAS = "action-api-keys"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(out)
    }

    fun decrypt(stored: String): String? = try {
        val all = Base64.getDecoder().decode(stored)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, all, 0, 12))
        String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}
