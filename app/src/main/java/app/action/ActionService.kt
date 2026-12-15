package app.action

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The part of Action that sees and acts: screenshots, the accessibility tree,
 * gestures, global keys, and the overlay. Android's equivalent of Freefall's
 * macOS client. Turned on by the user in Settings > Accessibility.
 */
class ActionService : AccessibilityService() {
    val main = Handler(Looper.getMainLooper())
    private val shots = Executors.newSingleThreadExecutor()
    lateinit var overlay: Overlay
        private set
    var speaker: Speaker? = null
        private set
    lateinit var settings: Settings
        private set

    /** Uptime of the last accessibility event from another app: the screen is still changing. */
    @Volatile var lastEventAt = 0L
        private set
    private var lastVolumeDown = 0L
    private var buttonCallback: AccessibilityButtonController.AccessibilityButtonCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        settings = Settings(this)
        overlay = Overlay(this, settings)
        overlay.attach()
        speaker = Speaker(this)
        Hub.service = this
        // The accessibility button (nav bar or floating) opens the talk sheet.
        val cb = object : AccessibilityButtonController.AccessibilityButtonCallback() {
            override fun onClicked(controller: AccessibilityButtonController) {
                if (Hub.running) Hub.stop("Stopped from the accessibility button") else openTask(voice = true)
            }
        }
        accessibilityButtonController.registerAccessibilityButtonCallback(cb, main)
        buttonCallback = cb
        Hub.changed()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.packageName?.toString() != packageName) lastEventAt = SystemClock.uptimeMillis()
    }

    override fun onInterrupt() {}

    /** Volume down twice within a second stops everything (Freefall's "Esc twice"). The key still changes the volume. */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val now = SystemClock.uptimeMillis()
            if (now - lastVolumeDown < 1000 && Hub.running) {
                lastVolumeDown = 0
                Hub.stop("Stopped: volume down pressed twice")
            } else {
                lastVolumeDown = now
            }
        }
        return false
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::overlay.isInitialized) overlay.onRotate()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        if (Hub.service !== this) return
        Hub.stop("The Action accessibility service was turned off")
        Hub.service = null
        buttonCallback?.let { accessibilityButtonController.unregisterAccessibilityButtonCallback(it) }
        buttonCallback = null
        if (::overlay.isInitialized) overlay.detach()
        speaker?.shutdown()
        speaker = null
        Hub.changed()
    }

    fun openTask(voice: Boolean) {
        startActivity(
            Intent(this, TaskActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(TaskActivity.EXTRA_VOICE, voice),
        )
    }

    // ------------------------------------------------------------ screen

    /** A screenshot of the whole display, or null. Blocks; never call on the main thread. */
    fun screenshot(): Bitmap? {
        repeat(4) {
            val latch = CountDownLatch(1)
            var bmp: Bitmap? = null
            var err = 0
            takeScreenshot(Display.DEFAULT_DISPLAY, shots, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val hb = result.hardwareBuffer
                    try {
                        val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                        bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                        hw?.recycle()
                    } catch (e: Exception) {
                        err = -1
                    } finally {
                        hb.close()
                        latch.countDown()
                    }
                }

                override fun onFailure(errorCode: Int) {
                    err = errorCode
                    latch.countDown()
                }
            })
            latch.await(5, TimeUnit.SECONDS)
            bmp?.let { return it }
            // Android allows about three screenshots a second.
            Thread.sleep(if (err == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) 400 else 250)
        }
        return null
    }

    /** The package of the app the user sees, or null. */
    fun foregroundPackage(): String? = try {
        rootInActiveWindow?.packageName?.toString()
    } catch (e: Exception) {
        null
    }

    // ------------------------------------------------------------ gestures

    /** Dispatch a gesture and wait until it completes. False when the system cancelled it. */
    fun gesture(stroke: GestureDescription.StrokeDescription, vararg more: GestureDescription.StrokeDescription): Boolean {
        val b = GestureDescription.Builder().addStroke(stroke)
        for (s in more) b.addStroke(s)
        return dispatch(b.build())
    }

    private fun dispatch(g: GestureDescription): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        overlay.passThrough(true)
        try {
            main.post {
                val sent = dispatchGesture(g, object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        ok = true
                        latch.countDown()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        latch.countDown()
                    }
                }, main)
                if (!sent) latch.countDown()
            }
            latch.await(g.strokeCount.toLong() * MAX_GESTURE_MS + 3000, TimeUnit.MILLISECONDS)
        } finally {
            overlay.passThrough(false)
        }
        return ok
    }

    fun tap(x: Float, y: Float, count: Int = 1): Boolean {
        val strokes = (0 until count).map { i ->
            GestureDescription.StrokeDescription(Path().apply { moveTo(x, y) }, i * 140L, 50L)
        }
        return gesture(strokes[0], *strokes.drop(1).toTypedArray())
    }

    fun longPress(x: Float, y: Float, ms: Int): Boolean =
        gesture(GestureDescription.StrokeDescription(Path().apply { moveTo(x, y) }, 0L, ms.toLong()))

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Int): Boolean =
        gesture(GestureDescription.StrokeDescription(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, 0L, ms.toLong()))

    /** Long-press, then move and let go (moves an item). */
    fun drag(x1: Float, y1: Float, x2: Float, y2: Float, ms: Int): Boolean {
        val hold = GestureDescription.StrokeDescription(Path().apply { moveTo(x1, y1); lineTo(x1 + 1f, y1) }, 0L, 650L, true)
        if (!dispatch(GestureDescription.Builder().addStroke(hold).build())) return false
        val move = hold.continueStroke(Path().apply { moveTo(x1 + 1f, y1); lineTo(x2, y2) }, 0L, ms.toLong(), false)
        return dispatch(GestureDescription.Builder().addStroke(move).build())
    }

    fun global(action: Int): Boolean = performGlobalAction(action)
}
