package app.action

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Spoken replies, off by default (Settings > Speak replies). Uses the phone's own text-to-speech. */
class Speaker(context: Context) {
    @Volatile private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS }

    fun speak(text: String, language: String = "") {
        if (!ready || text.isBlank()) return
        if (language.isNotBlank()) {
            try {
                tts.language = Locale.forLanguageTag(language)
            } catch (e: Exception) {
            }
        }
        tts.speak(text.take(400), TextToSpeech.QUEUE_ADD, null, "action-${System.nanoTime()}")
    }

    fun stop() {
        if (ready) tts.stop()
    }

    fun shutdown() {
        try {
            tts.stop()
            tts.shutdown()
        } catch (e: Exception) {
        }
    }
}
