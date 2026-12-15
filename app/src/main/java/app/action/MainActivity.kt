package app.action

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as SystemSettings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

/** Setup and settings: turn the service on, pick a model and key, accept what is sent, modes, safety, voice, log. */
class MainActivity : Activity() {
    private lateinit var s: Settings
    private lateinit var serviceStatus: TextView
    private lateinit var serviceBtn: Button
    private lateinit var restrictedNote: TextView
    private lateinit var micStatus: TextView
    private lateinit var providerSpinner: Spinner
    private lateinit var modelInput: EditText
    private lateinit var keyInput: EditText
    private lateinit var keyStatus: TextView
    private lateinit var keyHint: TextView
    private lateinit var baseUrlInput: EditText
    private lateinit var disclosure: TextView
    private lateinit var acceptBtn: Button
    private lateinit var tryInput: EditText
    private lateinit var tryNote: TextView
    private lateinit var logView: TextView
    private val modeChips = HashMap<Mode, TextView>()
    private val refresh: () -> Unit = { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        s = Settings(this)
        val scroll = ScrollView(this)
        val root = Ui.vbox(this, 18f)
        scroll.addView(root)

        root.addView(Ui.text(this, "Action", 30f, bold = true))
        root.addView(Ui.text(this, "Talk, it taps. A voice and screen agent for your phone that works with any model.", 15f, color = Ui.muted(this)))

        // 1. Accessibility service
        val c1 = Ui.card(this)
        c1.addView(Ui.text(this, "1. Turn on Action", 17f, bold = true))
        serviceStatus = Ui.text(this, "", 14f)
        c1.addView(Ui.matchWidth(serviceStatus, 6f))
        serviceBtn = Button(this).apply {
            text = "Open Accessibility settings"
            setOnClickListener { startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        c1.addView(Ui.matchWidth(serviceBtn, 6f))
        restrictedNote = Ui.text(
            this,
            "Installed the APK yourself? Android may grey out Action there (\"restricted setting\"). Then open App info, tap ⋮ at the top right, choose \"Allow restricted settings\", and try again.",
            13f, color = Ui.muted(this),
        )
        c1.addView(Ui.matchWidth(restrictedNote, 6f))
        c1.addView(Ui.matchWidth(Button(this).apply {
            text = "Open App info"
            setOnClickListener {
                startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }, 4f))
        micStatus = Ui.text(this, "", 14f)
        c1.addView(Ui.matchWidth(micStatus, 10f))
        c1.addView(Ui.matchWidth(Button(this).apply {
            text = "Allow microphone"
            setOnClickListener { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        }, 4f))
        root.addView(c1)

        // 2. Model
        val c2 = Ui.card(this)
        c2.addView(Ui.text(this, "2. Pick a model", 17f, bold = true))
        providerSpinner = Spinner(this)
        providerSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Catalog.providers.map { it.title })
        providerSpinner.setSelection(Catalog.providers.indexOfFirst { it.id == s.provider }.coerceAtLeast(0))
        providerSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val p = Catalog.providers[position].id
                if (p != s.provider) {
                    s.provider = p
                    loadModelFields()
                    refreshStatus()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        c2.addView(Ui.matchWidth(providerSpinner, 8f))
        keyHint = Ui.text(this, "", 13f, color = Ui.muted(this))
        c2.addView(Ui.matchWidth(keyHint, 4f))
        c2.addView(Ui.matchWidth(Ui.text(this, "Model id", 13f, bold = true), 10f))
        modelInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
        }
        c2.addView(Ui.matchWidth(modelInput))
        baseUrlInput = EditText(this).apply {
            hint = "http://192.168.1.10:11434/v1"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
        }
        c2.addView(Ui.matchWidth(baseUrlInput))
        c2.addView(Ui.matchWidth(Ui.text(this, "API key", 13f, bold = true), 10f))
        keyInput = EditText(this).apply {
            hint = "Paste your key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
        }
        c2.addView(Ui.matchWidth(keyInput))
        keyStatus = Ui.text(this, "", 13f, color = Ui.muted(this))
        c2.addView(Ui.matchWidth(keyStatus, 4f))
        val saveRow = Ui.hbox(this)
        saveRow.addView(Button(this).apply {
            text = "Save"
            setOnClickListener { saveModel() }
        })
        saveRow.addView(Button(this).apply {
            text = "Remove key"
            setOnClickListener {
                s.setKey(s.provider, null)
                keyInput.setText("")
                refreshStatus()
            }
        })
        c2.addView(Ui.matchWidth(saveRow, 6f))
        c2.addView(Ui.matchWidth(Ui.text(this, "Keys are encrypted with a key kept in the Android Keystore and only ever sent to the provider they belong to.", 12f, color = Ui.muted(this)), 6f))
        root.addView(c2)

        // 3. Disclosure
        val c3 = Ui.card(this)
        c3.addView(Ui.text(this, "3. What leaves your phone", 17f, bold = true))
        disclosure = Ui.text(this, "", 14f)
        c3.addView(Ui.matchWidth(disclosure, 6f))
        acceptBtn = Button(this).apply {
            text = "I understand"
            setOnClickListener {
                s.disclosureAccepted = Catalog.recipient(s.provider, s.baseUrl)
                refreshStatus()
            }
        }
        c3.addView(Ui.matchWidth(acceptBtn, 6f))
        root.addView(c3)

        // 4. Mode and safety
        val c4 = Ui.card(this)
        c4.addView(Ui.text(this, "4. Mode and safety", 17f, bold = true))
        val modes = Ui.hbox(this)
        for (m in Mode.entries) {
            val chip = Ui.chip(this, m.title) { pickMode(m) }
            modeChips[m] = chip
            modes.addView(chip)
        }
        c4.addView(Ui.matchWidth(modes, 8f))
        c4.addView(Ui.matchWidth(Ui.text(
            this,
            "Dry run plans every step and shows where it would tap, and taps nothing. Act taps, swipes and types for you. Guide answers and points; you do the tapping.",
            13f, color = Ui.muted(this),
        ), 6f))
        c4.addView(Ui.matchWidth(switch("Ask before sending, deleting, paying or entering passwords", s.confirmations) { on, sw ->
            if (!on) {
                AlertDialog.Builder(this)
                    .setTitle("Turn confirmations off?")
                    .setMessage("Action will then send, delete and pay without asking you first. Dangerous text is still refused.")
                    .setPositiveButton("Turn off") { _, _ -> s.confirmations = false }
                    .setNegativeButton("Keep asking") { _, _ -> sw.isChecked = true }
                    .setOnCancelListener { sw.isChecked = true }
                    .show()
            } else {
                s.confirmations = true
            }
        }, 10f))
        c4.addView(Ui.matchWidth(Ui.text(this, "Stop any time: tap Stop on the floating pill, or press volume down twice.", 13f, color = Ui.muted(this)), 6f))
        c4.addView(Ui.matchWidth(Ui.text(this, "Max turns per request", 13f, bold = true), 10f))
        c4.addView(Ui.matchWidth(EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(s.maxTurns.toString())
            setOnFocusChangeListener { _, has -> if (!has) text.toString().toIntOrNull()?.let { s.maxTurns = it } }
        }))
        root.addView(c4)

        // 5. Voice and controls
        val c5 = Ui.card(this)
        c5.addView(Ui.text(this, "5. Voice and controls", 17f, bold = true))
        c5.addView(Ui.matchWidth(switch("Voice stays on this phone (on-device speech recognition)", s.onDeviceVoice) { on, _ -> s.onDeviceVoice = on }, 8f))
        c5.addView(Ui.matchWidth(switch("Run as soon as I stop talking", s.autoRun) { on, _ -> s.autoRun = on }, 4f))
        c5.addView(Ui.matchWidth(switch("Speak replies", s.speak) { on, _ -> s.speak = on }, 4f))
        c5.addView(Ui.matchWidth(switch("Show the floating pill", s.floatingButton) { on, _ ->
            s.floatingButton = on
            Hub.service?.overlay?.refresh()
        }, 4f))
        c5.addView(Ui.matchWidth(Ui.text(this, "Language (blank = phone default; e.g. en-IN, hi-IN)", 13f, bold = true), 10f))
        c5.addView(Ui.matchWidth(EditText(this).apply {
            isSingleLine = true
            setText(s.language)
            setOnFocusChangeListener { _, has -> if (!has) s.language = text.toString() }
        }))
        c5.addView(Ui.matchWidth(Ui.text(
            this,
            "The accessibility button (or its shortcut) opens Talk, and stops Action while it works.",
            13f, color = Ui.muted(this),
        ), 6f))
        root.addView(c5)

        // 6. Try it
        val c6 = Ui.card(this)
        c6.addView(Ui.text(this, "Try it", 17f, bold = true))
        tryInput = EditText(this).apply {
            hint = "e.g. open Chrome and search for today's weather"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        c6.addView(Ui.matchWidth(tryInput, 6f))
        tryNote = Ui.text(this, "Action starts on the screen behind this one, so it leaves this app first.", 13f, color = Ui.muted(this))
        c6.addView(Ui.matchWidth(tryNote, 4f))
        c6.addView(Ui.matchWidth(Button(this).apply {
            text = "Run"
            setOnClickListener {
                val err = Hub.start(this@MainActivity, tryInput.text.toString(), s.mode, delayMs = 900)
                if (err != null) tryNote.text = err else moveTaskToBack(true)
            }
        }, 6f))
        root.addView(c6)

        // 7. Log
        val c7 = Ui.card(this)
        val logHead = Ui.hbox(this)
        logHead.addView(Ui.text(this, "Log", 17f, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        logHead.addView(Button(this).apply {
            text = "Clear"
            setOnClickListener { Hub.clearLog() }
        })
        c7.addView(Ui.matchWidth(logHead))
        logView = Ui.text(this, "", 11f, color = Ui.muted(this)).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        c7.addView(Ui.matchWidth(logView, 6f))
        root.addView(c7)

        root.addView(Ui.matchWidth(Ui.text(
            this,
            "Action is an Android port of Freefall (github.com/walidboulanouar/freefall), MIT License. No telemetry: the log stays on this phone.",
            12f, color = Ui.muted(this),
        ), 16f))

        // Edge to edge (Android 15): keep content clear of the status bar, navigation bar and keyboard.
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(scroll)
        loadModelFields()
        pickMode(s.mode, save = false)
    }

    override fun onResume() {
        super.onResume()
        Hub.addListener(refresh)
        refreshStatus()
    }

    override fun onPause() {
        Hub.removeListener(refresh)
        saveModel(quiet = true)
        super.onPause()
    }

    private fun switch(label: String, on: Boolean, changed: (Boolean, Switch) -> Unit): Switch = Switch(this).apply {
        text = label
        isChecked = on
        setTextColor(Ui.fg(this@MainActivity))
        setOnCheckedChangeListener { b, v -> changed(v, b as Switch) }
    }

    private fun loadModelFields() {
        val info = Catalog.of(s.provider)
        modelInput.setText(s.model())
        modelInput.hint = info.defaultModel
        keyHint.text = info.keyHint
        keyInput.setText("")
        val keyed = info.id !in setOf("demo")
        keyInput.visibility = if (keyed) View.VISIBLE else View.GONE
        keyStatus.visibility = if (keyed) View.VISIBLE else View.GONE
        baseUrlInput.visibility = if (info.id == "custom") View.VISIBLE else View.GONE
        modelInput.isEnabled = info.id != "demo"
        baseUrlInput.setText(s.baseUrl)
    }

    private fun saveModel(quiet: Boolean = false) {
        val p = s.provider
        if (p != "demo") s.setModel(p, modelInput.text.toString())
        if (p == "custom") {
            val url = baseUrlInput.text.toString().trim()
            val bad = Settings.checkBaseUrl(url)
            if (bad == null) s.baseUrl = url else if (!quiet) keyStatus.text = bad
        }
        val k = keyInput.text.toString().trim()
        if (k.isNotEmpty()) {
            s.setKey(p, k)
            keyInput.setText("")
        }
        if (!quiet) refreshStatus()
    }

    private fun pickMode(m: Mode, save: Boolean = true) {
        if (m == Mode.ACT && !s.actConsent) {
            AlertDialog.Builder(this)
                .setTitle("Let Action tap and type?")
                .setMessage(
                    "In Act mode Action taps, swipes and types in your apps for you, using the model you picked. " +
                        "It asks before sending, deleting, paying or entering a password (unless you turn that off). " +
                        "Stop it any time with the Stop button or by pressing volume down twice.",
                )
                .setPositiveButton("Allow") { _, _ ->
                    s.actConsent = true
                    pickMode(Mode.ACT)
                }
                .setNegativeButton("Not now", null)
                .show()
            return
        }
        if (save) s.mode = m
        for ((k, v) in modeChips) Ui.setChip(this, v, k == m)
    }

    private fun refreshStatus() {
        val on = Hub.service != null
        serviceStatus.text = if (on) "Accessibility service: on ✓" else "Accessibility service: off. Open Accessibility settings, find Action under Downloaded apps (or Installed services) and turn it on."
        serviceBtn.text = if (on) "Accessibility settings" else "Open Accessibility settings"
        restrictedNote.visibility = if (on) View.GONE else View.VISIBLE
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        micStatus.text = if (mic) "Microphone: allowed ✓" else "Microphone: not allowed (only needed to talk to Action)"

        val info = Catalog.of(s.provider)
        val key = s.key()
        keyStatus.text = when {
            info.id == "demo" -> ""
            !key.isNullOrBlank() -> "Key saved ✓ (ends …${key.takeLast(4)})"
            info.needsKey -> "No key saved yet."
            else -> "No key (optional for a local server)."
        }
        val to = Catalog.recipient(s.provider, s.baseUrl)
        disclosure.text = if (s.provider == "demo") {
            "The Demo model runs on this phone and sends nothing anywhere. It only shows how Action works."
        } else {
            "While Action works on a request, it sends screenshots of your screen, the text of the app you are using " +
                "(never the contents of password fields) and your request to $to. Your voice is turned into text by your phone's " +
                "speech recognizer (on this phone only, if you pick that below). Nothing is sent while Action is idle, and there is no telemetry."
        }
        val accepted = s.disclosureOk()
        acceptBtn.text = if (accepted) "Accepted ✓" else "I understand"
        acceptBtn.isEnabled = !accepted
        logView.text = Hub.logText().ifEmpty { "Nothing yet." }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
    }
}
