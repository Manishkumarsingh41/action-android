package app.action

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/** Finds an installed app by the name the user or the model said. */
object Apps {
    data class App(val label: String, val pkg: String)

    fun launchable(ctx: Context): List<App> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { App(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** The best match for `name`, or null. */
    fun find(ctx: Context, name: String): App? {
        val apps = launchable(ctx)
        val n = norm(name)
        if (n.isEmpty()) return null
        return apps.firstOrNull { norm(it.label) == n }
            ?: apps.firstOrNull { norm(it.label).startsWith(n) }
            ?: apps.firstOrNull { n.length >= 3 && norm(it.label).contains(n) }
            ?: apps.firstOrNull { norm(it.pkg).endsWith(n) }
            ?: apps.filter { n.length >= 4 && norm(it.label).length >= 4 && n.contains(norm(it.label)) }.maxByOrNull { it.label.length }
    }

    fun suggestions(ctx: Context, name: String): List<String> {
        val n = norm(name)
        return launchable(ctx).map { it.label }
            .sortedBy { l -> val ln = norm(l); if (ln.isEmpty()) 99 else ln.zip(n).takeWhile { it.first == it.second }.size.let { -it } }
            .take(5)
    }

    fun open(ctx: Context, app: App): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(app.pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            ctx.startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }
}

/** The phone, as the agent sees it: screenshots, the element table, gestures and the overlay. */
class AndroidDevice(private val svc: ActionService, private val settings: Settings) : Device {
    private val reader = ScreenReader(svc)
    @Volatile private var nodes: Map<Int, AccessibilityNodeInfo> = emptyMap()
    @Volatile private var focusedNode: AccessibilityNodeInfo? = null
    /** The newest screenshot at full size, for inspect crops. */
    private var full: Bitmap? = null

    override fun capture(seq: Int): Frame? {
        // Let Action's own sheet close and the app underneath come back first.
        val until = SystemClock.uptimeMillis() + 2000
        while (svc.foregroundPackage() == svc.packageName && SystemClock.uptimeMillis() < until) Thread.sleep(100)
        val bmp = svc.overlay.withHidden { svc.screenshot() } ?: return null
        val sw = bmp.width
        val sh = bmp.height
        val k = minOf(1.0, settings.screenshotSize.toDouble() / maxOf(sw, sh))
        val w = maxOf(1, (sw * k).roundToInt())
        val h = maxOf(1, (sh * k).roundToInt())
        val small = if (w != sw || h != sh) Bitmap.createScaledBitmap(bmp, w, h, true) else bmp
        val jpeg = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 75, it) }.toByteArray()
        val tb = Bitmap.createScaledBitmap(small, 16, 32, true)
        val px = IntArray(16 * 32)
        tb.getPixels(px, 0, 16, 0, 0, 16, 32)
        tb.recycle()
        val thumb = IntArray(px.size) { i ->
            val c = px[i]
            (((c shr 16) and 0xff) * 3 + ((c shr 8) and 0xff) * 6 + (c and 0xff)) / 10
        }
        if (small !== bmp) small.recycle()
        val read = reader.read(sw, sh, w.toDouble() / sw)
        synchronized(this) {
            full?.recycle()
            full = bmp
        }
        nodes = read.nodes
        focusedNode = read.focusedNode
        return Frame(jpeg, w, h, sw, sh, read.table, read.app, read.focused, read.keyboard, thumb, seq)
    }

    override fun crop(frame: Frame, x: Int, y: Int, w: Int, h: Int): ByteArray? = synchronized(this) {
        val b = full ?: return null
        val s = 1.0 / frame.scale
        val l = (x * s).roundToInt().coerceIn(0, b.width - 1)
        val t = (y * s).roundToInt().coerceIn(0, b.height - 1)
        val cw = (w * s).roundToInt().coerceIn(1, b.width - l)
        val ch = (h * s).roundToInt().coerceIn(1, b.height - t)
        val part = Bitmap.createBitmap(b, l, t, cw, ch)
        val k = minOf(1.0, 1024.0 / maxOf(cw, ch))
        val out = if (k < 1) Bitmap.createScaledBitmap(part, maxOf(1, (cw * k).roundToInt()), maxOf(1, (ch * k).roundToInt()), true) else part
        val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        if (out !== part) out.recycle()
        if (part !== b) part.recycle()
        bytes
    }

    override fun confirm(cmd: Command, verdict: Verdict): Boolean = svc.overlay.confirm(confirmQuestion(cmd, verdict), 60_000)

    override fun event(e: AgentEvent) = Hub.onEvent(e)

    override fun settle(cmd: Command) {
        val min = when (cmd.verb) {
            "open" -> 1200L
            "tap", "el_press", "long", "el_long", "press" -> 350L
            "scroll", "swipe", "el_scroll", "drag" -> 450L
            "type", "el_type", "el_focus" -> 150L
            else -> 200L
        }
        val start = SystemClock.uptimeMillis()
        Thread.sleep(min)
        // Then until the app stops changing for 250 ms (at most 1.5 s more).
        while (SystemClock.uptimeMillis() - start < min + 1500 && SystemClock.uptimeMillis() - svc.lastEventAt < 250) Thread.sleep(50)
    }

    // ------------------------------------------------------------ actions

    override fun execute(cmd: Command, frame: Frame, mode: Mode, planNumber: Int): ExecResult {
        val s = 1.0 / frame.scale
        fun sx(v: Int) = (v * s).toFloat().coerceIn(0f, frame.screenWidth - 1f)
        fun sy(v: Int) = (v * s).toFloat().coerceIn(0f, frame.screenHeight - 1f)
        fun len(v: Int) = (v * s).toFloat()
        val ov = svc.overlay
        val el = cmd.element

        // Drawings show in every mode and never touch the app.
        when (cmd.verb) {
            "point_at" -> return ov.draw(Ink("point", sx(cmd.x), sy(cmd.y), label = cmd.label)).let { ExecResult.OK }
            "el_point" -> el?.let { ov.draw(Ink("point", sx(it.cx), sy(it.cy), label = cmd.label)) }.let { return ExecResult.OK }
            "circle" -> return ov.draw(Ink("circle", sx(cmd.x), sy(cmd.y), r = len(cmd.r), label = cmd.label)).let { ExecResult.OK }
            "arrow" -> return ov.draw(Ink("arrow", sx(cmd.x), sy(cmd.y), sx(cmd.x2), sy(cmd.y2), label = cmd.label)).let { ExecResult.OK }
            "box" -> return ov.draw(Ink("box", sx(cmd.x), sy(cmd.y), sx(cmd.x + cmd.w), sy(cmd.y + cmd.h), label = cmd.label)).let { ExecResult.OK }
            "el_box" -> el?.let { ov.draw(Ink("box", sx(it.x), sy(it.y), sx(it.x + it.w), sy(it.y + it.h), label = cmd.label)) }.let { return ExecResult.OK }
            "label" -> return ov.draw(Ink("label", sx(cmd.x), sy(cmd.y), label = cmd.label)).let { ExecResult.OK }
            "step" -> return ov.draw(Ink("step", sx(cmd.x), sy(cmd.y), label = cmd.label, n = cmd.k)).let { ExecResult.OK }
            "clear" -> return ov.clearInk().let { ExecResult.OK }
            "answer" -> return ExecResult.OK // shown by the Answer event
        }

        if (mode != Mode.ACT) return plan(cmd, frame, planNumber, ::sx, ::sy)

        return when (cmd.verb) {
            "tap" -> {
                ov.draw(Ink("pulse", sx(cmd.x), sy(cmd.y)))
                ok(svc.tap(sx(cmd.x), sy(cmd.y), cmd.count), "the tap was cancelled")
            }
            "long" -> {
                ov.draw(Ink("pulse", sx(cmd.x), sy(cmd.y)))
                ok(svc.longPress(sx(cmd.x), sy(cmd.y), cmd.ms), "the long-press was cancelled")
            }
            "swipe" -> ok(svc.swipe(sx(cmd.x), sy(cmd.y), sx(cmd.x2), sy(cmd.y2), cmd.ms), "the swipe was cancelled")
            "drag" -> ok(svc.drag(sx(cmd.x), sy(cmd.y), sx(cmd.x2), sy(cmd.y2), cmd.ms), "the drag was cancelled")
            "scroll" -> scroll(frame, sx(cmd.x), sy(cmd.y), len(cmd.dx), len(cmd.dy))
            "type" -> {
                val node = focusedNode()
                    ?: return ExecResult.fail("no text field has focus: tap the field first, or use type #N \"text\"")
                insertText(node, cmd.text)
            }
            "press" -> press(cmd.key)
            "open" -> {
                val app = Apps.find(svc, cmd.text)
                    ?: return ExecResult.fail("no app named ${quote(cmd.text)}; closest installed: ${Apps.suggestions(svc, cmd.text).joinToString(", ")}")
                ok(Apps.open(svc, app), "could not open ${app.label}")
            }
            "el_press", "el_long", "el_type", "el_focus", "el_scroll" -> element(cmd, frame)
            else -> ExecResult.fail("${cmd.verb} is not supported here")
        }
    }

    private fun ok(b: Boolean, why: String) = if (b) ExecResult.OK else ExecResult.fail(why)

    /** Dry run: show where it would act, post nothing. `open` only checks the name. */
    private fun plan(cmd: Command, frame: Frame, n: Int, sx: (Int) -> Float, sy: (Int) -> Float): ExecResult {
        val ov = svc.overlay
        val el = cmd.element
        when (cmd.verb) {
            "tap", "long" -> ov.draw(Ink("plan", sx(cmd.x), sy(cmd.y), label = if (cmd.verb == "long") "long-press" else "tap", n = n))
            "swipe", "drag", "scroll" -> {
                val (x2, y2) = if (cmd.verb == "scroll") Pair(cmd.x - cmd.dx / 2, cmd.y - cmd.dy / 2) else Pair(cmd.x2, cmd.y2)
                val (x1, y1) = if (cmd.verb == "scroll") Pair(cmd.x + cmd.dx / 2, cmd.y + cmd.dy / 2) else Pair(cmd.x, cmd.y)
                ov.draw(Ink("plan_arrow", sx(x1.coerceIn(0, frame.width - 1)), sy(y1.coerceIn(0, frame.height - 1)),
                    sx(x2.coerceIn(0, frame.width - 1)), sy(y2.coerceIn(0, frame.height - 1)), label = cmd.verb, n = n))
            }
            "type" -> {
                val f = frame.focused
                if (f != null) ov.draw(Ink("plan", sx(f.cx), sy(f.cy), label = "type ${quote(oneLine(cmd.text, 30))}", n = n))
                else ov.status("Would type ${quote(oneLine(cmd.text, 30))}")
            }
            "press" -> ov.status("Would press ${cmd.key}")
            "open" -> {
                val app = Apps.find(svc, cmd.text)
                    ?: return ExecResult.fail("no app named ${quote(cmd.text)}; closest installed: ${Apps.suggestions(svc, cmd.text).joinToString(", ")}")
                ov.status("Would open ${app.label}")
            }
            "el_press", "el_long", "el_type", "el_focus", "el_scroll" -> if (el != null) {
                val what = when (cmd.verb) {
                    "el_type" -> "type ${quote(oneLine(cmd.text, 30))}"
                    "el_long" -> "long-press"
                    "el_focus" -> "focus"
                    "el_scroll" -> if (cmd.dy > 0) "scroll down" else "scroll up"
                    else -> "tap"
                }
                ov.draw(Ink("plan", sx(el.cx), sy(el.cy), label = what, n = n))
            }
        }
        return ExecResult.OK
    }

    /** Scroll by moving a finger slowly the other way, clear of the system gesture edges. */
    private fun scroll(frame: Frame, x: Float, y: Float, dx: Float, dy: Float): ExecResult {
        val w = frame.screenWidth.toFloat()
        val h = frame.screenHeight.toFloat()
        val top = h * 0.12f
        val bottom = h * 0.88f
        val left = w * 0.06f
        val right = w * 0.94f
        val mx = dx.coerceIn(-(right - left), right - left)
        val my = dy.coerceIn(-(bottom - top), bottom - top)
        val x1 = (x + mx / 2).coerceIn(left, right)
        val y1 = (y + my / 2).coerceIn(top, bottom)
        val x2 = (x1 - mx).coerceIn(left, right)
        val y2 = (y1 - my).coerceIn(top, bottom)
        if (abs(x2 - x1) < 2 && abs(y2 - y1) < 2) return ExecResult.fail("nothing to scroll")
        // Slow enough that the list stops where the finger lets go.
        val ms = (350 + (abs(y2 - y1) + abs(x2 - x1)) / 3).toInt().coerceAtMost(1200)
        return ok(svc.swipe(x1, y1, x2, y2, ms), "the scroll was cancelled")
    }

    private fun press(key: String): ExecResult = when (key) {
        "back" -> ok(svc.global(AccessibilityService.GLOBAL_ACTION_BACK), "back did nothing")
        "home" -> ok(svc.global(AccessibilityService.GLOBAL_ACTION_HOME), "home did nothing")
        "recents" -> ok(svc.global(AccessibilityService.GLOBAL_ACTION_RECENTS), "recents did nothing")
        "notifications" -> ok(svc.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS), "notifications did nothing")
        "quicksettings" -> ok(svc.global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS), "quick settings did nothing")
        "enter" -> {
            val node = focusedNode() ?: return ExecResult.fail("no text field has focus: tap the field first, or tap the keyboard's own key")
            if (node.actionList.any { it.id == AccessibilityAction.ACTION_IME_ENTER.id }) {
                ok(node.performAction(AccessibilityAction.ACTION_IME_ENTER.id), "enter did nothing")
            } else {
                ExecResult.fail("this field has no Enter action: tap the keyboard's Enter, Search or Send key instead")
            }
        }
        "delete" -> {
            val node = focusedNode() ?: return ExecResult.fail("no text field has focus")
            val cur = currentText(node)
            var a = node.textSelectionStart
            var b = node.textSelectionEnd
            if (a < 0 || b < 0 || a > cur.length || b > cur.length) {
                a = cur.length
                b = cur.length
            }
            if (a == b && a == 0) ExecResult.OK
            else {
                val from = if (a == b) a - 1 else minOf(a, b)
                val to = maxOf(a, b)
                setText(node, cur.substring(0, from) + cur.substring(to), from)
            }
        }
        else -> ExecResult.fail("unknown key $key")
    }

    /** The focused text field, read fresh (the one from the frame may be stale). */
    private fun focusedNode(): AccessibilityNodeInfo? {
        val n = try { svc.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) } catch (e: Exception) { null }
        return n?.takeIf { it.isEditable && it.packageName?.toString() != svc.packageName } ?: focusedNode?.takeIf { it.refresh() && it.isFocused && it.isEditable }
    }

    private fun currentText(n: AccessibilityNodeInfo): String = if (n.isShowingHintText) "" else n.text?.toString() ?: ""

    /** Type at the cursor (or over the selection), like a keyboard would. */
    private fun insertText(n: AccessibilityNodeInfo, text: String): ExecResult {
        val cur = currentText(n)
        var a = n.textSelectionStart
        var b = n.textSelectionEnd
        if (a < 0 || b < 0 || a > cur.length || b > cur.length) {
            a = cur.length
            b = cur.length
        }
        val from = minOf(a, b)
        val to = maxOf(a, b)
        return setText(n, cur.substring(0, from) + text + cur.substring(to), from + text.length)
    }

    private fun setText(n: AccessibilityNodeInfo, text: String, cursor: Int): ExecResult {
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        if (!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return ExecResult.fail("the field refused the text")
        val sel = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
        }
        n.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel)
        return ExecResult.OK
    }

    /** Element commands act on the node itself, after checking it is still the same element. */
    private fun element(cmd: Command, frame: Frame): ExecResult {
        val el = cmd.element ?: return ExecResult.fail("no element")
        val node = nodes[cmd.el] ?: return ExecResult.fail("stale_target: #${cmd.el} is gone; use the next turn's list")
        if (!node.refresh() || !node.isVisibleToUser) return ExecResult.fail("stale_target: #${cmd.el} is gone; use the next turn's list")
        val r = Rect().also { node.getBoundsInScreen(it) }
        val s = 1.0 / frame.scale
        val tol = 48 * svc.resources.displayMetrics.density
        if (abs(r.centerX() - el.cx * s) > tol || abs(r.centerY() - el.cy * s) > tol) {
            return ExecResult.fail("stale_target: #${cmd.el} moved; use the next turn's list")
        }
        val cx = r.exactCenterX()
        val cy = r.exactCenterY()
        return when (cmd.verb) {
            "el_press" -> {
                svc.overlay.draw(Ink("pulse", cx, cy))
                if (clickable(node)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) ExecResult.OK
                else ok(svc.tap(cx, cy), "the tap was cancelled")
            }
            "el_long" -> {
                svc.overlay.draw(Ink("pulse", cx, cy))
                if (node.isLongClickable && node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) ExecResult.OK
                else ok(svc.longPress(cx, cy, 700), "the long-press was cancelled")
            }
            "el_focus" -> {
                node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                if (node.isEditable) node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                ExecResult.OK
            }
            "el_scroll" -> {
                val action = if (cmd.dy > 0) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                ok(node.performAction(action), "#${cmd.el} cannot scroll ${if (cmd.dy > 0) "down" else "up"} any further")
            }
            "el_type" -> {
                if (!node.isEditable) return ExecResult.fail("#${cmd.el} is not a text field")
                node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                setText(node, cmd.text, cmd.text.length)
            }
            else -> ExecResult.fail("unknown element command")
        }
    }

    /** The node or its nearest clickable ancestor (Android often makes the row, not the text, clickable). */
    private fun clickable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var x: AccessibilityNodeInfo? = n
        var d = 0
        while (x != null && d < 4) {
            if (x.isClickable && x.isEnabled) return x
            x = x.parent
            d++
        }
        return null
    }
}
