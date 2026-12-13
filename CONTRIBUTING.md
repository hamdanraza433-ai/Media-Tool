# Contributing to MediaFlow

Thanks for taking the time to improve MediaFlow. This project values small, verifiable changes over large rewrites, and honest documentation over marketing claims.

## Before you start

- Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) to understand the extraction and download pipelines.
- Check [docs/FEATURES.md](docs/FEATURES.md) so code and documentation stay aligned.
- For a large feature, open an issue first to agree on scope.
- Never commit credentials, cookies, keystores, private links, or copyrighted media.

By opening a pull request you confirm that you wrote the contribution or have the right to submit it, and that it may be distributed under the repository's [licence](LICENSE).

## Development setup

| Requirement | Version |
|---|---|
| JDK | 17 |
| Android SDK | Platform 36 + Build-Tools 36 |
| Android device/emulator | Optional for unit tests; required for UI verification |
| Gradle | Use the included wrapper |

Create `local.properties` in the repository root:

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

Then:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```

The release build uses `keystore.properties` if present and falls back to debug signing otherwise. See [docs/INSTALLATION.md](docs/INSTALLATION.md#sign-a-release-build).

## What to work on

Good first contributions:

- Fix a platform URL that no longer parses.
- Add a unit test for a pure helper.
- Improve an error message so users know whether the platform, the network, or the file is at fault.
- Correct documentation that no longer matches the code.
- Remove an unused dependency or dead code.

Please avoid:

- Adding analytics, ads, accounts, or cloud processing.
- Adding a dependency for something the platform already provides.
- Recreating UI screenshots, mockups, or AI images and presenting them as real screenshots.
- Re-enabling R8 without a verified keep-rule pass and a device smoke test.
- Silently swallowing extraction failures.

## Code style

- Kotlin official style, 4-space indentation, trailing commas where the file already uses them.
- Compose: keep composables small, hoist state, avoid side effects in composition, and use `remember`/`LaunchedEffect` correctly.
- Prefer `StateFlow` and immutable UI state in ViewModels.
- Keep Android framework calls off the main thread.
- Do not add string literals to shared code when a resource is practical; the app is currently English-only, but that is being improved.
- Match the surrounding naming and package structure. Do not reformat unrelated files.
- No `TODO` without an issue reference.

### Extractor changes

1. Keep the `MediaExtractor` contract: `supportedPlatform`, `canHandle`, `suspend extract`.
2. Return `Result.failure` with a message a user can understand. Do not throw past the boundary.
3. Keep strategies ordered from most reliable to most fallback-ish.
4. Add a unit test for URL parsing, shortcode extraction, or response parsing. Network tests should be opt-in and must not depend on a specific live post.
5. Confirm the link type is public. Never use cookies, session tokens, or credentials.
6. Update [docs/FEATURES.md](docs/FEATURES.md) if support changes.

### Tool changes

1. Add the enum entry and description in the matching ViewModel.
2. Implement the operation in `util/` with a `Result` and progress callback.
3. Save through `MediaStoreUtils`; never write directly to `/sdcard`.
4. Handle cancellation and clean up temp files.
5. Add tests for calculations (bitrate, crop bounds, tag parsing).
6. Update the tool count and description in the docs if the public surface changes.

### UI changes

- Verify on a real device or emulator in dark and light themes.
- Test a small phone width and a tablet/large width if the layout is responsive.
- Include **real** screenshots in the PR (before/after if relevant). Follow the naming rules in [screenshots/README.md](screenshots/README.md).
- Check content descriptions and touch-target sizes.
- Do not introduce fake download progress, fake notifications, or placeholder data.

## Pull requests

1. Branch from `main` with a short descriptive name (`fix/instagram-share-links`, `feat/audio-fade`).
2. Keep one logical change per PR.
3. Describe the problem, the approach, and the user-visible result.
4. Include test evidence and screenshots for UI changes.
5. Update documentation and `CHANGELOG.md` when behaviour changes.
6. Make sure CI passes.

The PR template contains the full checklist.

## Release process (maintainers)

1. Update `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Move `CHANGELOG.md` entries from Unreleased into a dated version.
3. Run `.\gradlew.bat test` and `.\gradlew.bat assembleRelease`.
4. Install the release APK on a physical device and smoke-test:
   - launch, theme switch, URL analysis, one download, Library, one video/audio/image tool, one mockup export.
5. Verify the signature with `apksigner verify --verbose`.
6. Create a GitHub Release, attach `MediaFlow-Downloader.apk`, and paste the release notes.
7. Copy the APK to the repository root and `installer/` if those distributables are part of the release.
8. Update the social preview only when the brand artwork changes.

Do not publish an APK signed with the debug key. Do not commit a keystore or `keystore.properties`.

## Reporting bugs

Use the issue templates. Include:

- app version and Android version
- device model
- platform and URL type (not the private URL itself)
- exact error text
- whether the content is public

For security issues, use [SECURITY.md](SECURITY.md), not a public issue.

## Community

Be respectful and constructive. Read [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
