# MediaFlow Downloader

Native Android media downloader and creative suite built with Kotlin, Jetpack Compose, Material 3, Room, OkHttp, MediaStore, and FFmpeg/native Android media tools.

![Android](https://img.shields.io/badge/Android-24+-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Material_3-6750A4)
![License](https://img.shields.io/badge/License-Proprietary-1F2937)
![CI](https://github.com/hamdanraza433-ai/Media-Tool/actions/workflows/android.yml/badge.svg)

## Download

[**Download the latest APK**](https://github.com/hamdanraza433-ai/Media-Tool/releases/latest/download/MediaFlow-Downloader.apk)

The release asset URL is stable and works in browsers and Android download managers:

```text
https://github.com/hamdanraza433-ai/Media-Tool/releases/latest/download/MediaFlow-Downloader.apk
```

Older release assets are available on the [Releases](https://github.com/hamdanraza433-ai/Media-Tool/releases) page.

Android may require **Install unknown apps** permission for direct APK installation.

## Highlights

- Social media URL analysis and download options
- YouTube, Instagram, TikTok, Facebook, X/Twitter, Reddit, and Pinterest support
- Direct media link detection
- Room-based download history and progress tracking
- Scoped storage with Android MediaStore
- Video, audio, and image conversion tools
- Batch media processing
- Social, news, and WhatsApp-style mockup generators
- Dark, light, and dynamic Material 3 themes
- Android share-intent and clipboard support

## Supported Platforms

| Platform | Status |
|---|---|
| YouTube | Supported with multiple extraction fallbacks |
| Instagram | Public posts, reels, photos, carousels, and stories |
| TikTok | Public video links |
| X / Twitter | Public posts and media |
| Facebook | Public videos and reels |
| Pinterest | Public pins and videos |
| Reddit | Public posts, videos, and galleries |
| Direct media | Direct HTTP image, audio, and video links |

Private, deleted, login-required, DRM-protected, and age-restricted content may not be available.

## Tech Stack

- Kotlin and Jetpack Compose
- Material 3
- Room Database
- OkHttp
- Coroutines and Flow
- Coil
- Android MediaStore
- Media3
- Native Android MediaMuxer/MediaCodec
- FFmpeg Android library
- GitHub Actions

## Project Structure

```text
app/src/main/java/com/mediaflow/downloader/
├── data/          Room database, models, repository
├── domain/        Platform detection and extractor contracts
├── downloader/    Download queue and OkHttp streaming
├── platform/      YouTube, Instagram, TikTok, and other extractors
├── ui/            Compose screens and ViewModels
├── util/          Media, image, video, audio, and mockup tools
└── theme/         Material and design tokens
```

## Build

Requirements:

- Android Studio or JDK 17
- Android SDK 36
- Gradle wrapper included

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```

Release output:

```text
app/build/outputs/apk/release/app-release.apk
```

Release signing credentials are read from a local `keystore.properties` file, which is excluded from version control. If it is absent, release builds fall back to Android debug signing so CI artifacts remain installable.

## CI

GitHub Actions runs unit tests and creates a release APK on pushes and pull requests targeting `main`.

## Security and Distribution

- No API key or signing password is stored in source
- Production APK signing should use a protected release keystore
- Cloud/device backup excludes private app data
- Cleartext network traffic is disabled
- Third-party media extraction availability can change

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for setup and contribution guidelines.

## Security

See [SECURITY.md](SECURITY.md) for vulnerability reporting.

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## Development Notice

Media content is subject to the terms and rights of the original platform. Use this application only for media you own or are authorized to download.
