# Security

Please report suspected security vulnerabilities privately rather than opening a public issue. **Maintainer: replace this placeholder with a monitored security contact before publishing:** `SECURITY-CONTACT-PLACEHOLDER@example.invalid`.

Include the affected version, Android version/device if relevant, steps to reproduce, and impact. Do not include real API keys, passwords, or other personal data in a report.

## Verifying a release APK

Download APKs only from the repository's [GitHub Releases](https://github.com/Manishkumarsingh41/action-android/releases) page and review the release/tag and workflow provenance. Where Android SDK Build Tools are installed, verify APK structure and inspect the signing certificate:

```bash
apksigner verify --verbose --print-certs Action.apk
```

Compute a local SHA-256 digest with `sha256sum Action.apk`. The current release workflow does not publish a checksum file; a digest computed only from your download does not independently establish authenticity. Compare it only with a checksum published by the maintainer through a trusted channel. Android updates must also be signed with the same signing key as the installed app.
