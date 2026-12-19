# Testing

Run the local JVM unit tests from the repository root:

```bash
./gradlew testDebugUnitTest
```

The suite in `app/src/test/java/app/action/CoreTest.kt` exercises command parsing and validation, coordinate conversion, streaming parser behavior, risk detection and safety-gate decisions, instant commands, prompt construction, agent execution/declines, Dry run and Guide restrictions, and the scripted Demo provider.

The Build APK GitHub Actions workflow runs the same unit-test task before assembling the release APK. The JVM suite does not replace testing on physical Android devices; verify accessibility setup, screenshots, permissions, overlays, provider networking, and gestures on supported Android versions before a release.
