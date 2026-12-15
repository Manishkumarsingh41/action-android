package app.action

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.text.method.ScrollingMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

const val ORANGE = 0xFFFF7A1A.toInt()

/** One drawing on the screen, in screen pixels. `ttl` 0 keeps it until cleared. */
data class Ink(
    val kind: String,
    val x: Float,
    val y: Float,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val r: Float = 0f,
    val label: String = "",
    val n: Int = 0,
    val ttl: Long = when (kind) {
        "pulse" -> 650L
        "plan", "plan_arrow" -> 0L
        else -> 0L
    },
    val born: Long = SystemClock.uptimeMillis(),
)

/** The full-screen drawing layer: markers, plans, boxes, arrows. Never touchable. */
@SuppressLint("ViewConstructor")
class InkView(context: Context) : View(context) {
    private val items = ArrayList<Ink>()
    private val dp = context.resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ORANGE
        strokeWidth = 3 * dp
        strokeCap = Paint.Cap.ROUND
        setShadowLayer(6 * dp, 0f, 0f, 0x66FF7A1A)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = ORANGE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13f, context.resources.displayMetrics)
        isFakeBoldText = true
    }

    fun add(i: Ink) {
        items.add(i)
        if (items.size > 60) items.removeAt(0)
        invalidate()
    }

    fun clear() {
        items.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        items.removeAll { it.ttl > 0 && now - it.born > it.ttl }
        var animating = false
        for (i in items) {
            val age = now - i.born
            val fade = if (i.ttl > 0) (1f - age.toFloat() / i.ttl).coerceIn(0f, 1f) else 1f
            if (i.ttl > 0) animating = true
            stroke.alpha = (255 * fade).toInt()
            when (i.kind) {
                "pulse" -> {
                    val rr = (10 + 30 * (age.toFloat() / i.ttl)) * dp
                    canvas.drawCircle(i.x, i.y, rr, stroke)
                    fill.alpha = (200 * fade).toInt()
                    canvas.drawCircle(i.x, i.y, 6 * dp, fill)
                    fill.alpha = 255
                }
                "point" -> {
                    canvas.drawCircle(i.x, i.y, 16 * dp, stroke)
                    canvas.drawCircle(i.x, i.y, 5 * dp, fill)
                    if (i.label.isNotEmpty()) tag(canvas, i.label, i.x + 20 * dp, i.y - 12 * dp)
                }
                "circle" -> {
                    canvas.drawCircle(i.x, i.y, i.r, stroke)
                    if (i.label.isNotEmpty()) tag(canvas, i.label, i.x + i.r + 6 * dp, i.y - 12 * dp)
                }
                "box" -> {
                    canvas.drawRoundRect(RectF(min(i.x, i.x2), min(i.y, i.y2), maxOf(i.x, i.x2), maxOf(i.y, i.y2)), 8 * dp, 8 * dp, stroke)
                    if (i.label.isNotEmpty()) tag(canvas, i.label, min(i.x, i.x2), min(i.y, i.y2) - 28 * dp)
                }
                "arrow", "plan_arrow" -> {
                    arrow(canvas, i.x, i.y, i.x2, i.y2)
                    val lab = if (i.kind == "plan_arrow") "${i.n}  ${i.label}" else i.label
                    if (lab.isNotEmpty()) tag(canvas, lab, i.x + 10 * dp, i.y - 12 * dp)
                }
                "label" -> tag(canvas, i.label, i.x, i.y)
                "step", "plan" -> {
                    val num = if (i.kind == "plan") i.n else i.n
                    canvas.drawCircle(i.x, i.y, 13 * dp, fill)
                    val s = num.toString()
                    canvas.drawText(s, i.x - text.measureText(s) / 2, i.y + text.textSize / 3, text)
                    if (i.label.isNotEmpty()) tag(canvas, i.label, i.x + 18 * dp, i.y - 12 * dp)
                }
            }
        }
        stroke.alpha = 255
        if (animating) postInvalidateOnAnimation()
    }

    private fun tag(canvas: Canvas, s0: String, x0: Float, y0: Float) {
        val s = if (s0.length > 40) s0.take(39) + "…" else s0
        val w = text.measureText(s) + 16 * dp
        val h = 24 * dp
        val x = x0.coerceIn(4 * dp, maxOf(4 * dp, width - w - 4 * dp))
        val y = y0.coerceIn(4 * dp, maxOf(4 * dp, height - h - 4 * dp))
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), h / 2, h / 2, fill)
        canvas.drawText(s, x + 8 * dp, y + h / 2 + text.textSize / 3, text)
    }

    private fun arrow(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
        canvas.drawLine(x1, y1, x2, y2, stroke)
        val a = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
        val len = 16 * dp
        for (d in listOf(Math.toRadians(150.0), Math.toRadians(-150.0))) {
            canvas.drawLine(x2, y2, x2 + (len * cos(a + d)).toFloat(), y2 + (len * sin(a + d)).toFloat(), stroke)
        }
    }
}

/**
 * Action's overlay: the drawing layer, and a small control pill (status,
 * talk, type, stop, answers and confirmations). Accessibility overlays need
 * no "draw over other apps" permission. Both are hidden while a screenshot
 * is taken, and the pill lets taps through while a gesture runs.
 */
class Overlay(private val svc: ActionService, private val settings: Settings) {
    private val wm = svc.getSystemService(WindowManager::class.java)
    private val dp = svc.resources.displayMetrics.density
    private var attached = false

    private lateinit var ink: InkView
    private lateinit var inkParams: WindowManager.LayoutParams
    private lateinit var panel: LinearLayout
    private lateinit var panelParams: WindowManager.LayoutParams
    private lateinit var dot: View
    private lateinit var statusView: TextView
    private lateinit var talkBtn: TextView
    private lateinit var typeBtn: TextView
    private lateinit var stopBtn: TextView
    private lateinit var bubble: TextView
    private lateinit var confirmBox: LinearLayout
    private lateinit var confirmText: TextView
    private lateinit var allowBtn: TextView

    @Volatile private var running = false
    private var confirmLatch: CountDownLatch? = null
    @Volatile private var confirmAnswer = false
    private var confirmShownAt = 0L
    private var hideBubbleAt = 0L

    private fun onMain() = Looper.myLooper() == Looper.getMainLooper()

    private fun ui(block: () -> Unit) {
        if (onMain()) block() else svc.main.post(block)
    }

    /** Run on the main thread and wait for it (at most 1 s). */
    private fun uiSync(block: () -> Unit) {
        if (onMain()) return block()
        val l = CountDownLatch(1)
        svc.main.post {
            try {
                block()
            } finally {
                l.countDown()
            }
        }
        l.await(1, TimeUnit.SECONDS)
    }

    private fun screen() = wm.maximumWindowMetrics.bounds

    fun attach() = ui {
        if (attached) return@ui
        ink = InkView(svc)
        val b = screen()
        inkParams = WindowManager.LayoutParams(
            b.width(), b.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            title = "Action ink"
        }
        wm.addView(ink, inkParams)
        buildPanel()
        wm.addView(panel, panelParams)
        attached = true
        refreshPanel()
    }

    fun detach() = ui {
        if (!attached) return@ui
        cancelConfirm()
        try {
            wm.removeView(ink)
            wm.removeView(panel)
        } catch (e: Exception) {
        }
        attached = false
    }

    fun onRotate() = ui {
        if (!attached) return@ui
        val b = screen()
        inkParams.width = b.width()
        inkParams.height = b.height()
        wm.updateViewLayout(ink, inkParams)
    }

    private fun pill(color: Int, radius: Float): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun button(label: String, bg: Int, onClick: () -> Unit): TextView = TextView(svc).apply {
        text = label
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        gravity = Gravity.CENTER
        minWidth = (40 * dp).toInt()
        setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
        background = pill(bg, 18 * dp)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = (6 * dp).toInt()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPanel() {
        panel = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            background = pill(0xEE1C1C1E.toInt(), 22 * dp)
            setPadding((10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt())
            elevation = 8 * dp
        }
        val row = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        dot = View(svc).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ORANGE) }
            layoutParams = LinearLayout.LayoutParams((10 * dp).toInt(), (10 * dp).toInt()).apply { marginEnd = (8 * dp).toInt() }
        }
        statusView = TextView(svc).apply {
            text = "Action"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        talkBtn = button("🎤", 0xFF3A3A3C.toInt()) { svc.openTask(voice = true) }
        talkBtn.contentDescription = "Talk to Action"
        typeBtn = button("⌨", 0xFF3A3A3C.toInt()) { svc.openTask(voice = false) }
        typeBtn.contentDescription = "Type a request"
        stopBtn = button("Stop", 0xFFD93025.toInt()) { Hub.stop("Stopped by you") }
        row.addView(dot)
        row.addView(statusView)
        row.addView(talkBtn)
        row.addView(typeBtn)
        row.addView(stopBtn)
        panel.addView(row)

        bubble = TextView(svc).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            maxLines = 12
            isVerticalScrollBarEnabled = true
            movementMethod = ScrollingMovementMethod()
            setPadding(0, (8 * dp).toInt(), 0, (2 * dp).toInt())
            visibility = View.GONE
            setOnClickListener { hideBubble() }
        }
        panel.addView(bubble)

        confirmBox = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, (8 * dp).toInt(), 0, 0)
        }
        confirmText = TextView(svc).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
        val buttons = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, (8 * dp).toInt(), 0, 0)
        }
        val deny = button("Don't", 0xFF3A3A3C.toInt()) { answer(false) }
        allowBtn = button("Allow", ORANGE) {
            // A tap in the first moment is more likely a stray one than a decision.
            if (SystemClock.uptimeMillis() - confirmShownAt > 500) answer(true)
        }
        buttons.addView(deny)
        buttons.addView(allowBtn)
        confirmBox.addView(confirmText)
        confirmBox.addView(buttons)
        panel.addView(confirmBox)

        val b = screen()
        panelParams = WindowManager.LayoutParams(
            min(b.width() - (24 * dp).toInt(), (440 * dp).toInt()),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = settings.panelY.takeIf { it >= 0 } ?: (44 * dp).toInt()
            title = "Action controls"
        }

        // Drag the pill up or down by its status text; a tap opens the type sheet.
        var downY = 0f
        var startY = 0
        var dragged = false
        statusView.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY
                    startY = panelParams.y
                    dragged = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val d = e.rawY - downY
                    if (abs(d) > 12 * dp) dragged = true
                    if (dragged) {
                        panelParams.y = (startY + d).toInt().coerceIn(0, screen().height() - (80 * dp).toInt())
                        wm.updateViewLayout(panel, panelParams)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragged) settings.panelY = panelParams.y
                    else if (!running) svc.openTask(voice = false)
                }
            }
            true
        }
    }

    private fun refreshPanel() {
        if (!attached) return
        stopBtn.visibility = if (running) View.VISIBLE else View.GONE
        talkBtn.visibility = if (running) View.GONE else View.VISIBLE
        typeBtn.visibility = if (running) View.GONE else View.VISIBLE
        val show = running || settings.floatingButton || bubble.visibility == View.VISIBLE || confirmBox.visibility == View.VISIBLE
        panel.visibility = if (show) View.VISIBLE else View.GONE
    }

    fun refresh() = ui { refreshPanel() }

    fun setRunning(on: Boolean, mode: Mode? = null) = ui {
        running = on
        if (!attached) return@ui
        if (on) {
            statusView.text = "Starting… (${mode?.title ?: ""})"
            hideBubbleNow()
        } else {
            statusView.text = "Action"
        }
        (dot.background as? GradientDrawable)?.setColor(if (on) 0xFF34C759.toInt() else ORANGE)
        refreshPanel()
    }

    fun status(text: String) = ui {
        if (attached) statusView.text = text
    }

    /** A said line, an answer or the final result, under the pill. Tap to dismiss. */
    fun say(text: String, keepMs: Long = 9000) = ui {
        if (!attached) return@ui
        bubble.text = text
        bubble.scrollTo(0, 0)
        bubble.visibility = View.VISIBLE
        refreshPanel()
        val at = SystemClock.uptimeMillis() + keepMs
        hideBubbleAt = at
        if (keepMs > 0) svc.main.postDelayed({ if (hideBubbleAt == at) hideBubbleNow() }, keepMs)
    }

    private fun hideBubble() = ui { hideBubbleNow() }

    private fun hideBubbleNow() {
        if (!attached) return
        bubble.visibility = View.GONE
        refreshPanel()
    }

    fun draw(i: Ink) = ui {
        if (attached) ink.add(i)
    }

    fun clearInk() = ui {
        if (attached) ink.clear()
    }

    /** Hide the overlay while `block` takes a screenshot, so the model sees the app, not Action. */
    fun <T> withHidden(block: () -> T): T {
        uiSync {
            if (attached) {
                ink.alpha = 0f
                panel.alpha = 0f
            }
        }
        Thread.sleep(70) // let one frame without the overlay reach the screen
        try {
            return block()
        } finally {
            ui {
                if (attached) {
                    ink.alpha = 1f
                    panel.alpha = 1f
                }
            }
        }
    }

    /** While a gesture runs, taps go through the pill to the app underneath. */
    fun passThrough(on: Boolean) = uiSync {
        if (!attached) return@uiSync
        val f = panelParams.flags
        panelParams.flags = if (on) f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else f and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (f != panelParams.flags) wm.updateViewLayout(panel, panelParams)
    }

    /** Ask the user; blocks the caller (never the main thread). No answer within `timeoutMs` means no. */
    fun confirm(question: String, timeoutMs: Long): Boolean {
        if (onMain()) return false
        val latch = CountDownLatch(1)
        confirmAnswer = false
        uiSync {
            if (!attached) {
                latch.countDown()
                return@uiSync
            }
            confirmLatch = latch
            confirmText.text = question
            confirmBox.visibility = View.VISIBLE
            confirmShownAt = SystemClock.uptimeMillis()
            refreshPanel()
        }
        Hub.service?.speaker?.let { if (settings.speak) it.speak("Should I go ahead?", settings.language) }
        val answered = latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        ui {
            confirmLatch = null
            if (attached) {
                confirmBox.visibility = View.GONE
                refreshPanel()
            }
        }
        return answered && confirmAnswer
    }

    private fun answer(yes: Boolean) {
        confirmAnswer = yes
        confirmLatch?.countDown()
    }

    /** Stop pressed: a pending question counts as no. */
    fun cancelConfirm() {
        confirmAnswer = false
        confirmLatch?.countDown()
    }
}
