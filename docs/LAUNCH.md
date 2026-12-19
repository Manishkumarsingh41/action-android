# Launch checklist and draft copy

## Before launch

- [ ] Replace the demo and screenshot placeholders with real captures that contain no private data.
- [ ] Verify current comparison details, release assets, signing, privacy, and project links.
- [ ] Add GitHub topics and repository description from [SEO.md](SEO.md).
- [ ] Replace the security-contact placeholder in [SECURITY.md](../SECURITY.md).
- [ ] Confirm community URLs and enable GitHub Discussions categories.
- [ ] Prepare a stable release and verify the APK from a clean download.

## Show HN draft

**Title:** Show HN: Action – an open-source Android AI agent and Skydive alternative

**Body:** I built Action, an Android accessibility-based agent that can read the screen and carry out tasks using voice or text. It supports Dry run, Act, and Guide modes, hosted model providers, and compatible local model servers. It is MIT-licensed, and Demo mode lets you explore the interface without a key or network request. I would appreciate feedback on safety, reliability, and Android support.

## Reddit drafts

**r/Android:** I made Action, an open-source Android agent that can plan tasks from the screen and use taps/swipes/text. It works with several LLM providers or a local compatible server. Dry run is the default; Demo works without a key. What would make this useful or trustworthy for you?

**r/LocalLLaMA:** Action is an Android computer-use agent that can connect to an OpenAI-compatible local server (for example Ollama, LM Studio, or vLLM). Model requests can stay on your LAN. I’m looking for feedback on local-model reliability and device compatibility.

**r/selfhosted:** Action brings an accessibility-based phone agent to Android, with a configurable local-model endpoint and no usage telemetry. The local-server configuration is yours to operate; I’d value feedback on deployment and privacy documentation.

## X / Twitter thread draft

1. I built Action: an open-source Android AI agent, inspired by desktop computer-use agents.
2. Speak or type a request; it reads the screen and proposes steps. Dry run is the default, with separate Act and Guide modes.
3. Use hosted model providers or point it at a compatible model server on your LAN. Demo mode works without an API key.
4. It is MIT-licensed. Feedback on safety, Android support, and reliability is welcome: [release/repository link]

## Product Hunt draft

- **Name:** Action
- **Tagline:** Open-source AI agent for Android
- **Description:** Action reads your Android screen and helps carry out phone tasks using voice or text. Choose Dry run, Act, or Guide; connect a hosted provider or a local OpenAI-compatible model server. Demo mode works without a key or network connection.
- **Topics:** Artificial Intelligence, Android, Open Source, Developer Tools

## AlternativeTo listing draft

**Action** is a free, MIT-licensed Android AI agent and an alternative for people looking for OpenAI Skydive-style phone interaction. It supports Dry run, Act, and Guide modes, several hosted model providers, and custom local model servers. Requires Android 11 or later and Accessibility permission.

## F-Droid submission checklist

- [ ] Review current F-Droid metadata, build, signing, and inclusion requirements.
- [ ] Verify source builds reproducibly from a tagged release and document all network behavior.
- [ ] Check dependencies and permissions against current F-Droid policies.
- [ ] Prepare screenshots and metadata under `fastlane/metadata/android/en-US/`.
- [ ] Submit the app metadata/build recipe through the current F-Droid process; do not imply acceptance until approved.

## Awesome-list submission targets

Check each list's current scope and contribution rules before submitting:

- `awesome-llm-agents`
- `awesome-android-automation`
- `awesome-skydive`

Suggested one-line entry: **Action** — open-source Android agent for screen-aware automation with hosted or local LLM providers.
