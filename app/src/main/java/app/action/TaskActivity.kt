package app.action

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The talk / type sheet (the Mac app's popover): say or type a request, pick
 * the mode, run. It closes before Action looks at the screen, so the app you
 * were in is what Action sees.
 */
class TaskActivity : Activity() {
    companion object {
        const val EXTRA_VOICE = "voice"
        private const val REQ_MIC = 7
    }

    private lateinit var s: Settings
    private lateinit var input: EditText
    private lateinit var note: TextView
    private lateinit var micBtn: Button
    private lateinit var setupBtn: Button
    private val chips = HashMap<Mode, TextView>()
    private var mode = Mode.DRY_RUN
    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        s = Settings(this)
        mode = s.mode
        window.setGravity(Gravity.BOTTOM)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setFinishOnTouchOutside(true)

        val root = Ui.vbox(this, 18f).apply {
            background = Ui.rounded(Ui.sheetBg(this@TaskActivity), Ui.dp(this@TaskActivity, 24f).toFloat())
        }
        val head = Ui.hbox(this)
        head.addView(Ui.text(this, "Action", 20f, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(Ui.text(this, "${Catalog.of(s.provider).title} · ${s.model()}", 12f, color = Ui.muted(this)))
        root.addView(head)
        root.addView(Ui.gap(this, 12f))

        val modes = Ui.hbox(this)
        for (m in Mode.entries) {
            val c = Ui.chip(this, m.title) { pick(m) }
            chips[m] = c
            modes.addView(c)
        }
        root.addView(modes)

        input = EditText(this).apply {
            hint = "What should I do?"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_GO
            setHorizontallyScrolling(false)
            setOnEditorActionListener { _, id, ev ->
                if (id == EditorInfo.IME_ACTION_GO || (ev?.keyCode == KeyEvent.KEYCODE_ENTER && ev.action == KeyEvent.ACTION_DOWN)) {
                    run()
                    true
                } else {
                    false
                }
            }
        }
        root.addView(Ui.matchWidth(input, 10f))

        note = Ui.text(this, "", 13f, color = Ui.muted(this))
        root.addView(Ui.matchWidth(note, 4f))

        val buttons = Ui.hbox(this).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        setupBtn = Button(this).apply {
            text = "Setup"
            setOnClickListener {
                startActivity(Intent(this@TaskActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }
        }
        micBtn = Button(this).apply {
            text = "🎤 Talk"
            setOnClickListener { if (listening) stopListening() else startListening() }
        }
        val runBtn = Button(this).apply {
            text = "Run"
            setOnClickListener { run() }
        }
        buttons.addView(setupBtn)
        buttons.addView(micBtn)
        buttons.addView(runBtn)
        root.addView(Ui.matchWidth(buttons, 8f))

        // Edge to edge (Android 15): keep the sheet above the navigation bar and the keyboard.
        val pad = Ui.dp(this, 18f)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.ime())
            v.setPadding(pad, pad, pad, pad + b.bottom)
            insets
        }
        setContentView(root)
        pick(mode, save = false)
        showReadiness()
        if (intent.getBooleanExtra(EXTRA_VOICE, false)) startListening()
        else window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        input.requestFocus()
    }

    private fun showReadiness() {
        val why = when {
            Hub.service == null -> "Turn on Action in Settings > Accessibility first (tap Setup)."
            else -> s.notReady()
        }
        note.text = why ?: when (mode) {
            Mode.DRY_RUN -> "Dry run: shows each step on screen, taps nothing."
            Mode.ACT -> "Act: taps and types for you. Asks before sending, deleting or paying. Volume down twice stops."
            Mode.GUIDE -> "Guide: answers and points; you do the tapping."
        }
        setupBtn.visibility = if (why != null) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun pick(m: Mode, save: Boolean = true) {
        if (m == Mode.ACT && !s.actConsent) {
            AlertDialog.Builder(this)
                .setTitle("Let Action tap and type?")
                .setMessage(
                    "In Act mode Action taps, swipes and types in your apps for you. It asks before sending, deleting, " +
                        "paying or entering a password. Stop it any time with the Stop button or by pressing volume down twice.",
                )
                .setPositiveButton("Allow") { _, _ ->
                    s.actConsent = true
                    pick(Mode.ACT)
                }
                .setNegativeButton("Not now", null)
                .show()
            return
        }
        mode = m
        if (save) s.mode = m
        for ((k, v) in chips) Ui.setChip(this, v, k == m)
        if (::note.isInitialized) showReadiness()
    }

    private fun run() {
        stopListening()
        val text = input.text.toString().trim()
        val err = Hub.start(this, text, mode, delayMs = 700)
        if (err != null) {
            note.text = err
            return
        }
        finish()
    }

    // ------------------------------------------------------------ voice

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        val onDevice = s.onDeviceVoice
        val r = if (onDevice) {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                note.text = "On-device speech is not available on this phone, so voice is off (Setup > Voice). Type instead."
                return
            }
        } else {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                note.text = "This phone has no speech recognizer. Type instead."
                return
            }
            SpeechRecognizer.createSpeechRecognizer(this)
        }
        recognizer?.destroy()
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                note.text = "Listening…"
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                note.text = "…"
            }

            override fun onError(error: Int) {
                listening = false
                micBtn.text = "🎤 Talk"
                note.text = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap Talk and try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Action needs the microphone permission."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs the network here."
                    else -> "Voice error ($error). Type instead."
                }
            }

            override fun onResults(results: Bundle?) {
                listening = false
                micBtn.text = "🎤 Talk"
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    input.setText(text)
                    input.setSelection(text.length)
                    if (s.autoRun) run() else showReadiness()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) input.setText(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        if (s.language.isNotBlank()) intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, s.language)
        if (onDevice) intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        listening = true
        micBtn.text = "■ Done"
        r.startListening(intent)
    }

    private fun stopListening() {
        if (listening) recognizer?.stopListening()
        listening = false
        if (::micBtn.isInitialized) micBtn.text = "🎤 Talk"
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startListening()
        else if (requestCode == REQ_MIC) note.text = "Without the microphone, type your request."
    }

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}
