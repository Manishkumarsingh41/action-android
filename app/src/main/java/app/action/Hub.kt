package app.action

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ties the service, the running agent, the overlay and the screens together. */
object Hub {
    @Volatile var service: ActionService? = null
    @Volatile private var agent: Agent? = null
    @Volatile private var mode: Mode = Mode.DRY_RUN
    /** This run showed an answer card: the final result does not cover it. */
    @Volatile private var answered = false
    private val history = ArrayList<String>()
    private val logLines = ArrayDeque<String>()
    private val main = Handler(Looper.getMainLooper())
    private val listeners = LinkedHashSet<() -> Unit>()
    private val time = SimpleDateFormat("HH:mm:ss", Locale.US)

    val running: Boolean get() = agent != null

    fun addListener(l: () -> Unit) = synchronized(listeners) { listeners.add(l) }
    fun removeListener(l: () -> Unit) = synchronized(listeners) { listeners.remove(l) }

    fun changed() {
        val ls = synchronized(listeners) { listeners.toList() }
        main.post { ls.forEach { it() } }
    }

    fun log(s: String) {
        synchronized(logLines) {
            logLines.addLast("${time.format(Date())}  $s")
            while (logLines.size > 400) logLines.removeFirst()
        }
        changed()
    }

    fun logText(): String = synchronized(logLines) { logLines.joinToString("\n") }

    fun clearLog() {
        synchronized(logLines) { logLines.clear() }
        changed()
    }

    /** Start a request. Returns why it cannot start, or null. */
    fun start(context: Context, task: String, requested: Mode, delayMs: Long = 0): String? {
        val svc = service ?: return "Turn on Action in Settings > Accessibility first."
        val s = Settings(context)
        if (task.isBlank()) return "Say or type what Action should do."
        s.notReady()?.let { return it }
        if (running) return "Action is already working on something. Stop it first."
        // The Demo model plans and points but never acts.
        val mode = if (s.provider == "demo" && requested == Mode.ACT) Mode.DRY_RUN else requested
        if (mode == Mode.ACT && !s.actConsent) return "Allow Act mode in Action's setup first: it taps and types for you."
        val provider = Providers.create(s)
        val dev = AndroidDevice(svc, s)
        val past = synchronized(history) { history.toList() }
        val a = Agent(provider, dev, AgentConfig(mode, s.maxTurns, 240, 1000, s.language, s.confirmations), past)
        agent = a
        this.mode = mode
        answered = false
        svc.speaker?.stop()
        svc.overlay.clearInk()
        svc.overlay.setRunning(true, mode)
        log("── ${mode.title} · ${provider.name}: $task")
        changed()
        Thread({
            if (delayMs > 0) Thread.sleep(delayMs)
            val r = if (a.stopped.get()) RunResult("stopped", a.stopReason) else a.run(task.trim())
            synchronized(history) {
                history.add("${quote(oneLine(task, 120))} -> ${r.status}${if (r.summary.isNotEmpty()) ": " + oneLine(r.summary, 160) else ""}")
                while (history.size > 6) history.removeAt(0)
            }
            agent = null
            finished(r, mode)
        }, "action-agent").start()
        return null
    }

    private fun finished(r: RunResult, mode: Mode) {
        val svc = service
        val text = when (r.status) {
            "done" -> if (mode == Mode.DRY_RUN) "Dry run: ${r.summary}\nNothing was tapped. Switch to Act to do it for real." else "Done: ${r.summary}"
            "asked" -> r.summary
            "declined" -> r.summary.ifEmpty { "Stopped: you declined." }
            "stopped" -> r.summary.ifEmpty { "Stopped." }
            "error" -> "Error: ${r.error}"
            "timeout" -> "Stopped: it took too long."
            "stuck" -> "Stopped: ${r.summary}"
            else -> r.summary.ifEmpty { r.status }
        }
        log("result: ${r.status}${if (r.summary.isNotEmpty()) " · " + r.summary else ""}${if (r.error.isNotEmpty()) " · " + r.error else ""} (${r.commands} commands, ${r.turns} turns)")
        if (svc != null) {
            svc.overlay.setRunning(false)
            if (!(answered && r.status == "done")) svc.overlay.say(text, if (r.status == "asked" || r.status == "error") 20_000 else 10_000)
            if (svc.settings.speak && r.status in setOf("done", "asked")) svc.speaker?.speak(r.summary, svc.settings.language)
            // Dry-run plans stay on screen a while so you can see them, then clear.
            if (mode != Mode.ACT) svc.main.postDelayed({ if (!running) svc.overlay.clearInk() }, if (mode == Mode.GUIDE) 60_000 else 15_000)
            else svc.overlay.clearInk()
        }
        changed()
    }

    fun stop(reason: String) {
        val a = agent ?: return
        a.stop(reason)
        service?.overlay?.cancelConfirm()
        service?.speaker?.stop()
        log(reason)
    }

    fun onEvent(e: AgentEvent) {
        val svc = service
        when (e) {
            is AgentEvent.Status -> svc?.overlay?.status(e.text)
            is AgentEvent.Log -> log(e.text)
            is AgentEvent.Planned -> svc?.overlay?.status("Plan ${e.n}: ${e.cmd.describe()}")
            is AgentEvent.Ran -> svc?.overlay?.status(e.cmd.describe())
            is AgentEvent.Refused -> svc?.overlay?.status("Skipped: ${e.raw}")
            is AgentEvent.Said -> {
                log("says: ${e.text}")
                svc?.overlay?.say(e.text)
                if (svc != null && svc.settings.speak) svc.speaker?.speak(e.text, svc.settings.language)
            }
            is AgentEvent.Answer -> {
                log("answer: ${e.text}")
                answered = true
                svc?.overlay?.say(e.text, 0)
            }
            is AgentEvent.Finished -> {}
        }
    }
}
