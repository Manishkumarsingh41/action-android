# Safety behavior

This guide describes the checks currently implemented in [`Safety.kt`](../app/src/main/java/app/action/Safety.kt), along with the mode restrictions in [`Agent.kt`](../app/src/main/java/app/action/Agent.kt). It is implementation documentation, not a guarantee that every third-party app or model behaves safely.

## Blocked command text

Before command execution, text in `type` and `el_type` commands is checked for dangerous shell-like text. The current deny patterns include:

- Recursive/forced `rm` variants, `sudo`, and `su -c`.
- `mkfs`, `dd if=...`, and the `:(){...` fork-bomb pattern.
- `curl` or `wget` piped to `sh` or `bash`.
- Android package-manager `pm uninstall` and `pm clear`.
- `wipe data`.

The text is normalized for selected shell obfuscations before this check. A match is denied, regardless of whether confirmations are enabled. This is a targeted deny list, not a general-purpose terminal sandbox.

## Actions that can require confirmation

The risk heuristic applies to tap, long-press, drag, text entry, key press, and app-open commands. Risky terms in the proposed action and, when the target is unknown, the task context can require confirmation. Categories include:

- Sending or submitting, replying, forwarding, publishing, posting, or tweeting.
- Deleting, removing, erasing, trashing, permanently removing, uninstalling, formatting, factory resetting, or dropping a table.
- Buying, purchasing, paying, checkout, placing an order, transferring, or wiring money.
- Passwords, passcodes, passphrases, credentials, API/secret/private keys, OTPs, and UPI PINs.
- Unsubscribing, signing/logging in, resending, and canceling a subscription, membership, plan, account, or order.
- Equivalent risky vocabulary covered by the implementation's multilingual lists.

Additional confirmation floors apply when a target element's name contains a risk term; a risky dialog contains the target (except a recognized cancel/back-out button); text is entered in a password field; or Enter is pressed while the focused field is unknown. A tap at unknown coordinates and Enter also use task context in risk scoring.

Confirmations are enabled by default, but users can disable them in settings. When disabled, a confirmation verdict becomes allow; explicit deny verdicts, including blocked text, remain denied.

## Modes and other controls

- **Dry run** displays a proposed plan and does not perform real app actions.
- **Guide** is restricted to answer/point/draw-style guidance in the agent; action verbs are refused.
- **Act** can perform actions after the user enables it. The user can stop a run from the overlay or with the volume-down stop gesture.

Risk classification is heuristic and depends on visible accessibility text and screen state. Review the plan, keep confirmations enabled, and supervise Act mode. See [PRIVACY.md](../PRIVACY.md) for screen-data handling.
