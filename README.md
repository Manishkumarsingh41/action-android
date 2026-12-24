# Action Open-source Android AI agent (OpenAI Skydive alternative)

Control your Android phone with voice or text. Action reads the screen, plans steps, and taps, swipes, or types for you. It works with OpenAI, Claude, Gemini, OpenRouter, or local Ollama/LM Studio/vLLM servers. MIT licensed and free.

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="MIT License"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white" alt="Android 11 or later">
  <a href="https://github.com/Manishkumarsingh41/action-android/releases/latest"><img src="https://img.shields.io/github/v/release/Manishkumarsingh41/action-android?display_name=tag" alt="Latest release"></a>
  <a href="https://github.com/Manishkumarsingh41/action-android/releases"><img src="https://img.shields.io/github/downloads/Manishkumarsingh41/action-android/total" alt="Downloads"></a>
  <a href=".github/workflows/build-apk.yml"><img src="https://img.shields.io/github/actions/workflow/status/Manishkumarsingh41/action-android/build-apk.yml?label=Build%20APK" alt="Build APK workflow"></a>
  <a href="CONTRIBUTING.md"><img src="https://img.shields.io/badge/PRs-welcome-brightgreen.svg" alt="Pull requests welcome"></a>
</p>

<p align="center">
  <a href="https://github.com/Manishkumarsingh41/action-android/releases/latest"><img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20Download%20latest%20APK-GitHub%20Releases-2ea44f?style=for-the-badge" alt="Download latest APK"></a>
</p>
<p align="center"><a href="docs/DEMO.md">Try Demo mode — no API key or network needed</a></p>

## Quick start (60 seconds)

1. [Download the latest APK](https://drive.google.com/file/d/1tWx24Qb8UzZwPLL1Z0ebbGDKlI_XADzx/view?usp=drivesdk).
2. Install and open Action. Tap **Demo** (no API key needed), or choose a provider and add its API key.
3. Enable Action's Accessibility service when Android prompts you.
4. Say or type what you want done. Start with **Dry run** to review the plan before enabling **Act**.

## 15-second demo

![Action demo](docs/demo.gif)

*Placeholder for a 15-second demo: open Chrome, search, tap result. Replace `docs/demo.gif` with a recorded demo.*

## Why Action?

- **Android, not macOS:** use an agent on your phone.
- **Any model provider:** use hosted providers or a compatible local server.
- **Free and MIT licensed:** no subscription or license fee.
- **Local-network option:** connect to Ollama, LM Studio, or vLLM on your LAN.

## Why is this safe?

- **MIT license:** inspect, modify, and build the app yourself.
- **No telemetry:** Action does not report usage; its activity log stays on-device.
- **API keys protected:** keys are encrypted with a key stored in Android Keystore.
- **Sensitive actions ask first:** confirmations are enabled by default and can be turned off in settings.
- **Password field contents are not read:** only field labels and metadata are used.
- **Dangerous shell commands are blocked:** typed command text is checked before it can run.
- **Local-model mode keeps requests on your LAN:** choose your own server; this is not the default hosted-provider mode.

## Also known as / Search terms

OpenAI Skydive alternative for Android, Android computer-use agent, Android LLM automation, open-source phone agent.

## Action compared with OpenAI Skydive

| | Action | OpenAI Skydive | Joyride | Freefall |
|---|---|---|---|---|
| Platform | Android 11+ | macOS | — | macOS |
| Open source | Yes | No | — | Yes |
| License | MIT | — | — | — |
| Model providers | OpenRouter, OpenAI, Anthropic, Gemini, OpenAI-compatible servers | OpenAI | — | — |
| Local model support | Yes | — | — | — |
| Modes | Dry run, Act, Guide | — | — | — |
| Safety confirmations | Yes, configurable | — | — | — |
| Price | Free; model usage may cost extra | — | — | — |
## Step-by-step setup

**Action — Talk to it, and it taps.** Action is a voice and screen agent for Android. It works with any model.

### Step 1: Turn on the Action accessibility service

1. Open **Settings > Accessibility > Downloaded apps > Action**.
2. Turn on the **Action accessibility service** so Action can read the screen and tap for you.
3. If Android blocks it, open **Settings > Apps > Action**, tap the three-dot menu, choose **Allow restricted settings**, then turn the service on again.
4. Allow the **microphone** permission so you can talk to Action.

### Step 2: Pick a model

1. Choose a provider: **OpenRouter**, **OpenAI**, **Anthropic**, **Gemini**, **Local / custom**, or **Demo**.
2. Enter a model ID. Example: `gemini-3.1-flash-lite`.
3. Paste your API key for that provider. Demo mode needs no API key.
4. Your keys are encrypted with Android Keystore and are only sent to the provider you chose.

### Step 3: What leaves your phone

- When you run a task, screenshots, screen text, and your request are sent to the model you chose.
- Password fields are never sent.
- Voice recognition runs on your device.
- Nothing is sent while Action is idle.
- There is no telemetry.

### Step 4: Mode and safety

- **Dry run:** Action shows the plan but does not tap.
- **Act:** Action taps, swipes, and types for you.
- **Guide:** Action tells you what to do, step by step.
- Action asks before sending, deleting, paying, or using passwords.
- To stop at any time, tap the floating pill, or press **Volume Down** twice.
- A task runs for a maximum of **15 turns**.

### Step 5: Voice and controls

- Speech recognition runs on your device.
- Action can run your request when you stop talking.
- Turn on **Speak replies** if you want Action to read its answers out loud.
- Use the floating pill to start or stop Action from any app.
- Pick your language, for example `en-IN` or `hi-IN`.
- The accessibility button opens Talk, and it also stops Action while a task is running.

### Try it

Say or type: **"Open Chrome and search for the weather today."**

You can clear the log at any time from the app.

Action is an Android port of Freefall. It is open source under the MIT license.


Unknown third-party details are shown as “—”; verify before publishing or relying on this comparison. See [Joyride](https://github.com/fundotinc/joyride) and [Freefall](https://github.com/colonelpanic8/freefall).

### What Action can do that Skydive can't

- Control Android apps on an Android phone.
- Connect to providers beyond OpenAI, including local OpenAI-compatible models.
- Offer Dry run, Act, and Guide modes.
- Be used without a subscription or app license fee (provider usage may still cost money).

### What Skydive can do that Action can't

- Control a macOS desktop with OS-level desktop integration. Action is an Android accessibility agent, not a Mac desktop controller.

## Alternatives

- [Joyride](https://github.com/fundotinc/joyride) — another project in the AI agent / computer-use space; compare its current capabilities and platform directly.
- [Freefall](https://github.com/colonelpanic8/freefall) — open-source computer-use agent for macOS and a design inspiration for Action.

## Build and install

### Download an APK from GitHub Releases

1. Download the [latest APK](https://github.com/Manishkumarsingh41/action-android/releases/latest), or browse [all releases](https://github.com/Manishkumarsingh41/action-android/releases).
2. Push a version tag such as `v0.1.0` to trigger the **Build APK** workflow. It runs tests and builds the app, then attaches `Action.apk` and `Action-v0.1.0.apk` to the GitHub release. See [release notes for maintainers](docs/RELEASING.md).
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

See [Privacy](PRIVACY.md), [Safety details](docs/SAFETY.md), and [Security reporting and APK checks](SECURITY.md).

## What data is sent

While processing a request, Action sends the selected model provider screenshots of the screen, visible app text and labels, and your request. Password field contents are excluded. Voice input is transcribed by Android's speech recognizer. Enable **Voice stays on this phone** to use on-device recognition where available.

Action does not send data while idle. When connected to a local model server, such as Ollama, LM Studio, or vLLM, requests remain on your local network. Plain HTTP connections are limited to local addresses. See [PRIVACY.md](PRIVACY.md) for the full data flow.

## How it works

For each interaction, Action provides the model with a screenshot, accessibility elements, and your request. The model streams commands, which pass through a safety check before Action performs an allowed gesture or key action. Each command runs as soon as its line is complete, while the model is still writing the next one. Action then captures an updated screenshot and continues until the task is complete.

Example commands include:

```
tap X Y [x2]      long X Y        swipe X1 Y1 X2 Y2 [MS]     drag X1 Y1 X2 Y2
scroll X Y DX DY  type "text"     press back|home|recents|notifications|quicksettings|enter|delete
open "App"        wait MS         inspect X Y W H             say "..."   note "..."   done "..."
press #N   long #N   type #N "text"   focus #N   scroll #N down|up
point X Y "label"   box X Y W H "label"   circle X Y R   arrow X1 Y1 X2 Y2
step K X Y   label X Y "text"   answer "..."   clear
```

Common requests such as “scroll down,” “go back,” “open Chrome,” and “type hello” can be handled without a model request. Gemini models can return coordinates on a 0–1000 grid; Action converts them to screen coordinates.

## Project screenshots

These are capture slots; replace each image with a real, current app screenshot before publishing.

| Setup | Dry run | Act mode | Guide mode |
|---|---|---|---|
| ![Setup screen placeholder](docs/screenshots/setup.png) | ![Dry run placeholder](docs/screenshots/dry_run.png) | ![Act mode placeholder](docs/screenshots/act_mode.png) | ![Guide mode placeholder](docs/screenshots/guide_mode.png) |

## Architecture and tests

- [Architecture and source map](docs/ARCHITECTURE.md)
- [Testing guide](docs/TESTING.md)

Run the unit tests with `./gradlew testDebugUnitTest`.

## Community

- GitHub Discussions: [start or join a discussion](https://github.com/Manishkumarsingh41/action-android/discussions)
- Discord: *community link coming soon*
- Telegram: *community link coming soon*
- Matrix: *community link coming soon*

Contributions and issue reports are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md), the [roadmap](ROADMAP.md), and [good first issue guidance](.github/ISSUE_TEMPLATE/good_first_issue.md).

## More project information

- [Changelog](CHANGELOG.md)
- [Launch checklist and draft posts](docs/LAUNCH.md)
- Suggested GitHub topics: `skydive`, `openai-skydive`, `android-automation`, `ai-agent`, `accessibility-service`, `llm-agent`, `android-ai`, `openai-alternative`, `ollama`, `local-llm`, `mobile-agent`, `computer-use`. See [TOPICS.md](docs/TOPICS.md) and [repository SEO settings](docs/SEO.md).
- [Demo mode](docs/DEMO.md)
- [Privacy policy](PRIVACY.md) and [security policy](SECURITY.md)
- [Release process](docs/RELEASING.md)
- [Fastlane / app-store metadata](fastlane/metadata/android/en-US/full_description.txt)
- [All documentation and templates](docs/INDEX.md)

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

## Limitations

- Android 11 or later is required for the accessibility screenshot API.
- Apps that block screenshots, including some banking and video apps, may appear black.
- Games and apps with custom-drawn interfaces may not expose accessibility elements. Action can still use screenshots, but interactions may be slower or less precise.
- Touching the screen does not pause Action. Use **Stop** or press volume down twice to stop it.

## Credits

Action is an independent Android project. It is not affiliated with or endorsed by OpenAI. Skydive and ChatGPT are trademarks of OpenAI.

## License

This project is distributed under the MIT License. See [LICENSE](LICENSE).

## Screenshots

> Placeholder: The actual screenshot image files are not uploaded yet. Each screenshot will be added at the path shown below.

### 01-turn-on-action.png

![01-turn-on-action.png](screenshots/01-turn-on-action.png)

_Placeholder — screenshot will be added here: `screenshots/01-turn-on-action.png`._

### 02-pick-a-model.png

![02-pick-a-model.png](screenshots/02-pick-a-model.png)

_Placeholder — screenshot will be added here: `screenshots/02-pick-a-model.png`._

### 03-model-list.png

![03-model-list.png](screenshots/03-model-list.png)

_Placeholder — screenshot will be added here: `screenshots/03-model-list.png`._

### 04-what-leaves-your-phone.png

![04-what-leaves-your-phone.png](screenshots/04-what-leaves-your-phone.png)

_Placeholder — screenshot will be added here: `screenshots/04-what-leaves-your-phone.png`._

### 05-mode-and-safety.png

![05-mode-and-safety.png](screenshots/05-mode-and-safety.png)

_Placeholder — screenshot will be added here: `screenshots/05-mode-and-safety.png`._

### 06-voice-and-controls.png

![06-voice-and-controls.png](screenshots/06-voice-and-controls.png)

_Placeholder — screenshot will be added here: `screenshots/06-voice-and-controls.png`._

### 07-try-it-and-log.png

![07-try-it-and-log.png](screenshots/07-try-it-and-log.png)

_Placeholder — screenshot will be added here: `screenshots/07-try-it-and-log.png`._

### 08-floating-pill.png

![08-floating-pill.png](screenshots/08-floating-pill.png)

_Placeholder — screenshot will be added here: `screenshots/08-floating-pill.png`._
