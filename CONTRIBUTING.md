# Contributing

Thank you for contributing to MediaFlow Downloader.

## Development Setup

- JDK 17
- Android SDK 36
- Android device or emulator

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

## Guidelines

- Keep changes focused and documented.
- Follow Kotlin and Jetpack Compose conventions.
- Add or update tests for functional changes.
- Do not commit APKs, build outputs, keystores, API keys, credentials, or local SDK paths.
- Do not include copyrighted or private media in tests.
- Run `test` and `assembleRelease` before opening a pull request.

## Pull Requests

1. Create a focused branch.
2. Describe the problem and implementation.
3. Include test evidence.
4. Include screenshots for UI changes.
5. Update README or documentation when behavior changes.
