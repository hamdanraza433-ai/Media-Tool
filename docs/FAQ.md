# FAQ

## General

### Is Pocket Studio free?

Yes. There are no ads, subscriptions, or in-app purchases. The source is public but the licence is proprietary: you may view and contribute, but redistribution or commercial use needs written permission. See [LICENSE](../LICENSE).

### Does it work offline?

The downloader needs a network connection. The video, audio, image, sticker, and mockup tools run locally and work offline once the media is on your device.

### Does it collect my data?

No accounts, ads, analytics, or telemetry. See [PRIVACY.md](PRIVACY.md) for the full data-flow description, including the third-party hosts contacted during extraction.

### Is it on the Play Store?

No. It is distributed as a signed APK through GitHub Releases. Sideloading requires allowing **Install unknown apps** for your browser or file manager.

### Which Android versions are supported?

Android 7.0 (API 24) and newer. The APK is universal and includes `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` native libraries.

### Why is the APK about 55 MB?

It bundles FFmpeg, ML Kit selfie segmentation, Media3/ExoPlayer, Compose, and native libraries for four CPU architectures. A per-ABI split would be smaller but would complicate direct downloads.

## Downloading

### Where are my files saved?

By default:

- video → `Movies/PocketStudio`
- audio → `Music/PocketStudio`
- images → `Pictures/PocketStudio`
- subtitles and other documents → `Downloads/PocketStudio`

You can choose a custom folder in **Settings → Storage & File Locations**. See [INSTALLATION.md](INSTALLATION.md).

### Why does Instagram fail?

Public posts, reels, photos, and multi-item carousels use Instagram’s Polaris Web GraphQL extractor (`v1.1.0+`). However, private accounts, 24-hour Stories, age-gated posts, and IP-level rate limits (`HTTP 429`) are restricted upstream by Instagram and require an authenticated session, which Pocket Studio does not collect.

### Why does YouTube fail with 403 or “no formats”?

YouTube periodically changes its player response and blocks clients. Pocket Studio tries the InnerTube Android client, Piped, and Invidious. If all are rejected, the link cannot be downloaded until an extractor update ships. Signed media URLs also expire; analyse the link again before retrying.

### Can I download private, age-restricted, or DRM-protected content?

No. The app only works with publicly accessible media. It does not bypass logins, paywalls, age gates, or DRM.

### Can I download a whole playlist or channel?

Not in 1.0. One URL resolves to one post/video (plus carousel items). Playlist and channel support is not implemented.

### Why do downloads stop when I leave the app?

The queue runs inside the app process, not a foreground service. Android may stop the process when it is backgrounded under memory pressure. Keep the app open for large downloads. Background downloads are planned.

### Can I resume after closing the app?

Not currently. Pause/resume works while the process is alive. After a restart, the item is marked as not resumable; re-analyse the link and start again. HTTP range resume is used within a session when the server supports it.

### Why do I get a notification permission prompt if notifications don’t work yet?

The permission is requested for a future download-notification feature. The Settings toggles also exist ahead of the implementation. You can deny the permission; downloads still work.

### A download reaches 99% and fails. Why?

Usually the server closed the connection, returned an HTML error page instead of media, or a separate audio/video stream could not be muxed. Re-analyse the link (URLs expire) and retry. If it repeats for one platform, open an issue with the URL type and the error message, not the private URL itself.

## Tools

### Which formats can I convert to?

- Video: MP4, MKV, MOV, AVI, FLV, 3GP. H.264, MPEG-4, and stream copy are supported. H.265/VP9/VP8 and WEBM output are listed but marked unsupported in the bundled FFmpeg build.
- Audio: MP3, WAV, AAC, FLAC, M4A, WMA, AIFF, AMR. OGG/Vorbis and Opus are marked unsupported.
- Image: JPG, PNG, WebP, BMP, SVG, PDF.

The app disables or rejects unsupported combinations rather than silently producing a broken file.

### Is the AI background remover really on-device?

Yes. It uses the bundled ML Kit selfie-segmentation model. It is optimized for people/selfies, not arbitrary objects or product photos.

### Why is speech-to-text sometimes online?

Android's `SpeechRecognizer` is a system service. Some devices run it on-device; others use the vendor's cloud service. Pocket Studio does not control or receive that audio. Text-to-speech likewise uses the installed system engine.

### Do the Settings switches work?

Some do, some don’t yet:

- **Working:** app theme, dynamic colour, custom storage folder, clipboard auto-detect, clear cache/history, policy dialogs.
- **Persisted but not wired:** default quality/format, max concurrent downloads, Wi-Fi-only, auto-retry, separate folders, hardware acceleration, default codec, fast presets, confirm-before-download/delete, and notification options.

This is documented in [FEATURES.md](FEATURES.md#settings-that-are-wired-today) and tracked as technical debt.

### Why can’t I export to WEBM/OGG/Opus or H.265?

The bundled `ffmpeg-android` build does not include those encoders. Enabling them requires a different FFmpeg build and a larger APK; it is not a UI toggle.

## Build and release

### How do I build it?

Install JDK 17 and Android SDK 36, create `local.properties`, then run:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleRelease
```

See [INSTALLATION.md](INSTALLATION.md) for signing and troubleshooting.

### Why is R8/minification disabled?

A previous minified release crashed at startup. R8 is disabled for the distributed APK until a verified keep-rule pass and device smoke test are done. The trade-off is a larger APK.

### How do I update?

Download the newer APK from Releases and install it over the existing app. Updates must be signed with the same key; if you built your own signed APK, uninstall the GitHub build first (or keep using your own signing key).

### Why doesn’t CI publish a release?

The workflow builds and stores an artifact only. Publishing a GitHub Release is a manual step, which keeps signing keys out of CI. See [CONTRIBUTING.md](../CONTRIBUTING.md).

## Contributing

### Can I contribute?

Yes. Read [CONTRIBUTING.md](../CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](../CODE_OF_CONDUCT.md). Extractor updates are especially useful, but include a test and a clear description of the platform behaviour.

### A platform changed and extraction broke. What should I report?

Open a bug report with:

- app version and Android version
- platform and type of URL (post, reel, Short)
- the exact error message shown in the app
- whether the content is public

Do not paste private links, cookies, or personal media.
