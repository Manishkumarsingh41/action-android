# Releasing Action

The existing **Build APK** workflow in `.github/workflows/build-apk.yml` runs unit tests and assembles the release APK. Pushing a version tag such as `v0.1.0` triggers the workflow; it attaches `Action.apk` and `Action-v0.1.0.apk` to the corresponding GitHub release. The versioned APK name includes the pushed tag.

Before creating a release, confirm the changelog and app version, push the tag, wait for the Build APK workflow to finish, then inspect the release assets and signing information. See [SECURITY.md](../SECURITY.md) for APK verification guidance. A release SHA-256 checksum is not currently attached by this workflow; publish a checksum through a trusted channel before asking users to compare one.
