
# Action

[Download the latest APK](https://github.com/Manishkumarsingh41/action-android/releases/latest/download/Action.apk) · [All releases](https://github.com/Manishkumarsingh41/action-android/releases)

<p>
  <img src="https://img.shields.io/badge/license-MIT-blue" alt="License: MIT">
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white" alt="Android 11 or later">
</p>

**The open-source alternative to OpenAI Skydive, for Android. Talk, it taps.**

OpenAI Skydive lets ChatGPT see and operate your Mac while you talk. It runs only on macOS, uses only OpenAI's models, and requires a ChatGPT Pro or Business Premium plan. Action brings the same experience to Android: say or type what you want, and Action reads the screen, plans the steps, and taps, swipes, and types in your apps for you.

Action is MIT-licensed, works with any model provider or with a model on your own server, and costs nothing beyond your model usage.

## Action compared with OpenAI Skydive

| | Action | OpenAI Skydive |
|---|---|---|
| Open source | Yes, MIT | No |
| Platform | Android 11 or later | macOS (ChatGPT desktop app) |
| Models | Any: OpenRouter, OpenAI, Anthropic, Google Gemini, or a local server | OpenAI only |
| Price | Free; you pay only for model usage (nothing with a local model) | ChatGPT Pro (from $100 a month) or Business Premium |
| Availability | Anywhere | Pro: outside the EEA, UK and Switzerland at launch; Business Premium: worldwide |
| Runs fully on your own network | Yes, with Ollama, LM Studio, or vLLM | No |

Skydive details are as of December 2026.

## Build and install

### Download an APK from GitHub Releases

1. Download the latest APK from the link at the top of this page, or browse [all releases](https://github.com/Manishkumarsingh41/action-android/releases).
2. To publish a new release, push a version tag such as `v0.1.0`. The **Build APK** workflow tests and builds the app, then attaches both `Action.apk` and a versioned APK such as `Action-v0.1.0.apk` to that GitHub release. The APK's version name matches the tag.
3. For non-release builds, run the **Build APK** workflow from the repository's **Actions** tab and download the **Action-apk** artifact.

### Build with Android Studio

Open the project in Android Studio and run the app. The project requires JDK 17 and Android SDK 35. The device must run Android 11 or later.

## Set up Action

1. Install the APK. If prompted, allow your browser or file manager to install apps.
2. Open Action, select a model provider, enter its API key, and tap **Save**. OpenRouter provides access to models from multiple providers. Select **Demo** to try a scripted walkthrough that does not interact with apps.
3. Review **What leaves your phone** and tap **I understand**.
4. Tap **Open Accessibility settings** and enable Action. If Android blocks the setting for a manually installed APK, open the app's info page, select **⋮ > Allow restricted settings**, then enable the accessibility service.
5. Grant microphone access if you want to use voice input.

The on-screen control lets you speak or type a request. The accessibility button also opens the request interface.

## Modes

| Mode | Description |
|---|---|
| **Dry run** (default) | Plans actions and displays numbered markers without interacting with the screen. |
| **Act** | Performs taps, swipes, and text entry after you enable the mode. |
| **Guide** | Provides written guidance and highlights screen elements; you perform the actions. |

## Safety and privacy

- **Confirmation for sensitive actions:** Actions such as sending, deleting, purchasing, paying, or entering a password require confirmation. Action also requests confirmation for buttons with labels such as **Send**, **Delete**, or **Pay**. Confirmation settings can be changed in Setup.
- **Stop at any time:** Tap **Stop** on the on-screen control or press the volume-down button twice.
- **Password protection:** Password fields are identified by their labels only; their contents are not read or sent.
- **Screen content is treated as data:** Text from screens, notifications, and app labels is not treated as an instruction.
- **Restricted commands:** Potentially dangerous shell commands, including `sudo` and `rm -rf`, are blocked.
- **Encrypted API keys:** Keys are stored using Android Keystore and sent only to their selected provider.
- **No telemetry:** The activity log remains on the device.

## What data is sent

While processing a request, Action sends the selected model provider screenshots of the screen, visible app text and labels, and your request. Password field contents are excluded. Voice input is transcribed by Android's speech recognizer. Enable **Voice stays on this phone** to use on-device recognition where available.

Action does not send data while idle. When connected to a local model server, such as Ollama, LM Studio, or vLLM, requests remain on your local network. Plain HTTP connections are limited to local addresses.

## How it works

For each interaction, Action provides the model with a screenshot, accessibility elements, and your request. The model streams commands, which pass through a safety check before Action performs an allowed gesture or key action. Each command runs as soon as its line is complete, while the model is still writing the next one. Action then captures an updated screenshot and continues until the task is complete.

Example commands include:

```
tap X Y [x2]      long X Y        swipe X1 Y1 X2 Y2 [MS]     drag X1 Y1 X2 Y2
scroll X Y DX DY  type "text"     press back|home|recents|notifications|quicksettings|enter|delete
open "App"        wait MS         inspect X Y W H            say "..."   note "..."   done "..."
press #N   long #N   type #N "text"   focus #N   scroll #N down|up
point X Y "label"   box X Y W H "label"   circle X Y R   arrow X1 Y1 X2 Y2
step K X Y   label X Y "text"   answer "..."   clear
```

Common requests such as “scroll down,” “go back,” “open Chrome,” and “type hello” can be handled without a model request. Gemini models can return coordinates on a 0–1000 grid; Action converts them to screen coordinates.

## Signing and updates

Android permits an app update only when it is signed with the same key as the installed version. The GitHub Actions workflow caches a debug signing key; builds can install as updates while the cache is retained. For a permanent signing key, create one and add the following repository secrets under **Settings > Secrets and variables > Actions**:

```bash
keytool -genkeypair -v -keystore action.jks -alias action -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 action.jks
```

Set the output of the second command as `ACTION_KEYSTORE_B64`, then add `ACTION_KEYSTORE_PASSWORD`, `ACTION_KEY_ALIAS` (set to `action`), and `ACTION_KEY_PASSWORD`. Changing signing keys requires uninstalling the existing app before installing the new build.

## Project structure

```
app/src/main/java/app/action/
  Commands.kt       Command grammar and streaming parser
  Safety.kt         Safety checks and risk assessment
  Prompt.kt         Planner prompt and per-turn context
  Agent.kt          Planner execution loop
  Instant.kt        Model-free common commands
  Providers.kt      Model provider integrations
  ActionService.kt  Accessibility service and device actions
  ScreenReader.kt   Accessibility tree processing
  AndroidDevice.kt  Android device integration
  Overlay.kt        Controls, annotations, and confirmations
  MainActivity.kt   Setup and settings
  TaskActivity.kt   Voice and text request interface
app/src/test/       Unit tests
```

Run the unit tests with:

```bash
./gradlew testDebugUnitTest
```

## Limitations

- Android 11 or later is required for the accessibility screenshot API.
- Apps that block screenshots, including some banking and video apps, may appear black.
- Games and apps with custom-drawn interfaces may not expose accessibility elements. Action can still use screenshots, but interactions may be slower or less precise.
- Touching the screen does not pause Action. Use **Stop** or press volume down twice to stop it.

## Credits

Action is built on [Freefall](https://github.com/walidboulanouar/freefall), the open-source Skydive alternative for macOS. It reuses Freefall's command grammar, planner design, and safety checks.

Action is an independent project and is not affiliated with or endorsed by OpenAI. Skydive and ChatGPT are trademarks of OpenAI.

## License

This project is distributed under the MIT License. See [LICENSE](LICENSE).
