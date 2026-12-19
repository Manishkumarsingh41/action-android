# Privacy

Action processes screen content to plan and carry out a request. The selected provider and server configuration determine where request data goes.

## What leaves the phone

When Action sends a request to a configured model, it can include a screenshot, visible accessibility text and labels, and the request you typed or spoke. Password field contents are not read from the screen reader's accessibility tree. Voice is transcribed by Android's speech-recognition service; whether recognition stays on-device depends on the selected speech-recognition service and the on-device voice setting.

## What does not

- Action does not send screen data while idle.
- Action does not include password field contents read from the screen.
- Action has no usage telemetry.
- Demo mode runs its scripted provider on the phone and makes no network request.

## Where request data goes

Hosted-provider requests go to the provider selected in Action (OpenRouter, OpenAI, Anthropic, or Google Gemini). A custom provider sends requests to the server URL you configure. Those services' own privacy policies and retention practices apply after receipt.

To keep model requests on your local network, run a compatible model server such as Ollama, LM Studio, or vLLM on your LAN and configure Action to use that server. This keeps those requests on the network path to your chosen server; it does not control logging or access on that server or elsewhere on your LAN. Action permits plain HTTP only for local/private addresses; use HTTPS for servers outside the local network.

## Use without a model server

Choose **Demo** for an offline walkthrough with no API key or network request. Demo illustrates the interface; it does not provide real task automation.
