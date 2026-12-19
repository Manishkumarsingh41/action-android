# Architecture

```text
Screenshot + accessibility tree + request
                    |
                    v
               Prompt.kt
                    |
                    v
       Providers.kt (selected model)
                    |
                    v
   streaming command parser — Commands.kt
                    |
                    v
           Agent.kt (run loop)
                    |
                    v
           Safety.kt (gate)
                    |
                    v
       ActionService.kt / AndroidDevice.kt
                    |
                    v
         gesture or key action
                    |
                    v
 new screenshot + accessibility tree -> next loop
```

The surrounding components:

- `MainActivity.kt` configures providers, keys, privacy disclosure, modes, and accessibility setup.
- `TaskActivity.kt` collects the user's voice/text request and starts a run.
- `ScreenReader.kt` extracts visible accessibility elements; `ActionService.kt` captures screenshots and dispatches Android actions.
- `AndroidDevice.kt` implements the agent's device interface, including screenshot and screen-state capture.
- `Instant.kt` handles supported common requests without a model call.
- `Overlay.kt` renders controls, annotations, and confirmation prompts.
- `Agent.kt` coordinates streamed model output, command execution, safety verdicts, and the next capture.
- `Commands.kt` parses and validates the streamed command grammar; `Prompt.kt` builds model instructions and context; `Providers.kt` implements provider adapters.

The diagram is a high-level map. See the named source files for the exact current control flow.
