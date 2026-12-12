# Workspace Instructions & Rules

## Continuous APK Build Rule
- **Always build a fresh APK with every update**: Whenever source code changes or updates are made to the Android application, automatically compile a fresh APK using Gradle (`.\gradlew.bat assembleRelease` or `assembleDebug`).
- **Update Distributables**: Ensure the generated APK is also copied/updated to:
  - `MediaFlow-Downloader.apk` (workspace root)
  - `installer/MediaFlow-Downloader.apk`
- **Verify Build Output**: Ensure that the build succeeds without compilation or lint errors before completing any task.
