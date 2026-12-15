package app.action

import java.util.concurrent.atomic.AtomicBoolean

/**
 * The Demo model: scripted, no key, no network. It shows a plan and where it
 * would act, like Freefall's `fake:demo`, and never does real work.
 */
class DemoProvider : Provider {
    override val name = "demo"
    override val space = PIXELS

    override fun stream(system: String, user: String, images: List<ByteArray>, maxTokens: Int, cancel: AtomicBoolean, onText: (String) -> Unit) {
        val m = Regex("Screenshot: (\\d+)x(\\d+) px").find(user)
        val w = m?.groupValues?.get(1)?.toIntOrNull() ?: 540
        val h = m?.groupValues?.get(2)?.toIntOrNull() ?: 1200
        val firstElement = Regex("^#(\\d+) ", RegexOption.MULTILINE).find(user)?.groupValues?.get(1)
        val guide = system.contains("Guide mode")
        val script = buildString {
            if (guide) {
                append("answer \"This is the Demo model. It shows how Guide mode looks: a written answer here, and markers on your screen. Pick a real model in Action's settings to get real answers.\"\n")
                if (firstElement != null) append("point #$firstElement \"start here\"\n") else append("point ${w / 2} ${h / 2} \"start here\"\n")
                append("done \"demo answer shown\"\n")
            } else {
                append("say \"This is the Demo model. I plan every tap and post nothing.\"\n")
                if (firstElement != null) append("press #$firstElement\n") else append("tap ${w / 2} ${h / 2}\n")
                append("scroll ${w / 2} ${h / 2} 0 ${h / 3}\n")
                append("done \"dry run finished, nothing was tapped\"\n")
            }
        }
        for (chunk in script.chunked(9)) {
            if (cancel.get()) return
            Thread.sleep(15)
            onText(chunk)
        }
    }
}
