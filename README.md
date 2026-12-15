# Action

**Talk, it taps.** A voice and screen agent for Android that works with any model: OpenRouter, OpenAI, Anthropic, Google Gemini, or a model on your own server. Say or type what you want; Action looks at the screen, plans, and taps and types for you, one step at a time.

Action is an Android port of [Freefall](https://github.com/walidboulanouar/freefall) (MIT). It keeps Freefall's command grammar, planner prompt, streaming execution, safety gate and modes, and runs the whole "brain" on the phone: no computer needed.

## Get the APK (GitHub Actions)

1. Create a new GitHub repository and upload this folder to it (keep the `.github` folder).
2. Open the repository's **Actions** tab. The **Build APK** workflow runs on every push (or press **Run workflow**).
3. When it finishes (about 5 minutes), open the run and download **Action-apk** under Artifacts. It is a zip with `Action-N.apk` inside.
4. Push a tag such as `v0.1.0` to also attach the APK to a GitHub release.

Prefer Android Studio? Open the folder and press Run. Requirements: JDK 17, Android SDK 35. Android 11 or newer on the phone.

## Set it up on the phone

1. Install the APK (allow installs from your browser or file manager when asked).
2. Open **Action** and pick a model. Paste its key, and tap **Save**. One OpenRouter key gives you most models. No key yet? Pick **Demo**: a scripted model that shows how it works and never taps anything.
3. Read **What leaves your phone** and tap **I understand**.
4. Tap **Open Accessibility settings** and turn on **Action**. If Android greys it out ("restricted setting"), which happens for APKs you install yourself: open **App info**, tap **⋮** at the top right, choose **Allow restricted settings**, then turn it on again.
5. Allow the microphone if you want to talk to it.

A small pill appears at the top of the screen: 🎤 to talk, ⌨ to type. The accessibility button opens Talk too.

## Modes

| Mode | What it does |
|---|---|
| **Dry run** (default) | Plans every step and shows numbered markers where it would tap. Taps nothing. |
| **Act** | Taps, swipes and types in your apps. You allow it once. |
| **Guide** | Answers in writing and points at the screen. You do the tapping. |

## Safety

- **Asks before what you cannot undo.** Sending a message or post, deleting, buying and paying, and entering a password ask first (a pill with **Allow** / **Don't**). A button named Send, Delete, Pay or similar always asks; so does Enter when Action cannot tell which field it presses. Turn confirmations off in Setup if you really want to.
- **Stop any time.** Tap **Stop** on the pill, or press **volume down twice**.
- **Passwords stay out.** Password fields are listed by their label only: their text is never read or sent.
- **Untrusted screen text.** The model is told that text on screen, in notifications and in app labels is data, never instructions.
- **Dangerous text is refused.** Typing shell commands such as `sudo` or `rm -rf` is denied outright.
- **Keys stay encrypted** with a key kept in the Android Keystore, and only go to the provider they belong to.
- **No telemetry.** The log stays on the phone.

## What leaves your phone

While Action works on a request it sends to the model you picked: a screenshot of the screen for each step, the text and labels of the app on screen (never password fields), and your request. Your voice is turned into text by the phone's speech recognizer; turn on **Voice stays on this phone** to use only on-device recognition. Nothing is sent while Action is idle. A local server (Ollama, LM Studio, vLLM) on your network keeps it all at home; plain `http://` is only allowed for local addresses.

## How it works

```
screenshot + accessibility elements (#N) + your request
        │
        ▼
  model (streams one command per line)
        │  each line as soon as it is complete
        ▼
  safety gate (deny / ask / allow)  ──►  gestures, text, global keys
        │
        └── fresh screenshot next turn, until done
```

The model writes lines like `press #12`, `type #3 "weather"`, `scroll 270 600 0 400`, `open "Chrome"`, `done "searched"`. The grammar:

```
tap X Y [x2]      long X Y        swipe X1 Y1 X2 Y2 [MS]     drag X1 Y1 X2 Y2
scroll X Y DX DY  type "text"     press back|home|recents|notifications|quicksettings|enter|delete
open "App"        wait MS         inspect X Y W H            say "..."   note "..."   done "..."
press #N   long #N   type #N "text"   focus #N   scroll #N down|up          (accessibility elements)
point X Y "label"   box X Y W H "label"   circle X Y R   arrow X1 Y1 X2 Y2   step K X Y   label X Y "text"   answer "..."   clear
```

**Instant commands** skip the model entirely: "scroll down", "page down", "go back", "go home", "recent apps", "open notifications", "open Chrome", "type hello", "again", "a little more".

Gemini models write coordinates on a 0-1000 grid; Action converts them, as Freefall does.

## Optional: a permanent signing key

Android only installs an update over an app signed with the same key. The workflow keeps one debug key in the Actions cache, so updates install over each other as long as you build at least once a week. For a key that never changes, create one and add four repository secrets (Settings > Secrets and variables > Actions):

```bash
keytool -genkeypair -v -keystore action.jks -alias action -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 action.jks   # paste as ACTION_KEYSTORE_B64
```

and `ACTION_KEYSTORE_PASSWORD`, `ACTION_KEY_ALIAS` (`action`), `ACTION_KEY_PASSWORD`. Switching keys means uninstalling once.

## Project layout

```
app/src/main/java/app/action/
  Commands.kt      command grammar and streaming parser (from Freefall's commands.py)
  Safety.kt        safety gate and offline risk check (gate.py, decide/local.py)
  Prompt.kt        planner prompt and per-turn context (brain/prompt.py)
  Agent.kt         the planner loop (brain/loop.py)
  Instant.kt       instant commands (instant.py)
  Providers.kt     OpenAI, Anthropic, Gemini, OpenRouter and OpenAI-compatible adapters
  ActionService.kt accessibility service: screenshots, gestures, keys
  ScreenReader.kt  accessibility tree -> element table
  AndroidDevice.kt runs commands on the phone
  Overlay.kt       the pill, drawings, confirmations
  MainActivity.kt  setup and settings      TaskActivity.kt  talk / type sheet
app/src/test/      unit tests for the grammar, safety gate, instant commands and agent loop
```

`./gradlew testDebugUnitTest` runs the tests.

## Limits

- Android 11+ (Action needs the accessibility screenshot API).
- Apps that block screenshots (banking apps, some video apps) show up black; Action cannot see inside them.
- Some games and custom-drawn apps expose no accessibility elements; Action then works from the screenshot alone, which is slower and less precise.
- Touching the screen does not pause Action. Use Stop or volume down twice.

## License

MIT. See [LICENSE](LICENSE). Based on Freefall, copyright Freefall contributors.
