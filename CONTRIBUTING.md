# Contributing

Issues, documentation improvements, bug reports, and pull requests are welcome. For security vulnerabilities, use the private process in [SECURITY.md](SECURITY.md), not a public issue.

## Build and test

- JDK 17
- Android SDK 35 (including platform and build tools)
- Android Studio is optional; the Gradle wrapper is included.

Build and run the unit tests:

```bash
./gradlew testDebugUnitTest
```

Open the project in Android Studio to run it on a device. Android 11 or later is required by the screenshot API. See [TESTING.md](docs/TESTING.md) for test scope and device-test guidance.

## Code style

Follow the existing Kotlin style and patterns. Keep changes focused, preserve Dry run as the default, and avoid logging screen content, requests, or credentials. Add focused tests for behavior changes and update user-facing documentation when behavior or setup changes.

## Pull request checklist

- [ ] Explain the user-visible change and link any related issue.
- [ ] Keep the change scoped and follow existing project conventions.
- [ ] Add or update tests for behavior changes.
- [ ] Run `./gradlew testDebugUnitTest`.
- [ ] Update relevant documentation, including privacy/safety notes when applicable.
- [ ] Do not include API keys, personal data, or screenshots containing sensitive information.
- [ ] For UI changes, include screenshots from a test device when safe to share.

## Good first issues

Look for issues labeled `good first issue` and `help wanted`. Ask for clarification on an issue before making a large or behavior-changing contribution. Good starter work includes documentation fixes, focused parser/test improvements, and usability fixes that preserve existing safety behavior. See the [good first issue template](.github/ISSUE_TEMPLATE/good_first_issue.md).
