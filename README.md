<div align="center">

<img src="assets/banners/readme-header.png" alt="Pocket Studio — Download. Create. Transform." width="100%" />

<br />

**Pocket Studio — Download. Create. Transform.**
A native Android media workstation with a multi-platform downloader, 72 offline processing utilities, Sticker Studio, and 4 mockup studios — running completely on your device.

<br />

[![Download APK](https://img.shields.io/badge/Download-APK-6366F1?style=for-the-badge&logo=android&logoColor=white)](https://github.com/hamdanraza433-ai/Media-Tool/releases/latest/download/MediaFlow-Downloader.apk)
[![Installation](https://img.shields.io/badge/Read-Installation-0EA5E9?style=for-the-badge&logo=readme&logoColor=white)](docs/INSTALLATION.md)
[![Features](https://img.shields.io/badge/Explore-Features-10B981?style=for-the-badge&logo=bookstack&logoColor=white)](docs/FEATURES.md)

<br />

[![Release](https://img.shields.io/github/v/release/hamdanraza433-ai/Media-Tool?style=flat-square&color=6366F1&label=release)](https://github.com/hamdanraza433-ai/Media-Tool/releases)
[![Downloads](https://img.shields.io/github/downloads/hamdanraza433-ai/Media-Tool/total?style=flat-square&color=06B6D4)](https://github.com/hamdanraza433-ai/Media-Tool/releases)
[![CI](https://github.com/hamdanraza433-ai/Media-Tool/actions/workflows/android.yml/badge.svg)](https://github.com/hamdanraza433-ai/Media-Tool/actions/workflows/android.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#tech-stack)
[![Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](#tech-stack)
[![License](https://img.shields.io/badge/License-Proprietary-334155?style=flat-square)](LICENSE)

</div>

---

## Why Pocket Studio

Most downloaders stop at “save file”. Pocket Studio combines a full download queue with an on-device creative workstation.

| Capability | What it means |
|---|---|
| **One intake, many sources** | YouTube, Instagram, TikTok, Facebook, X/Twitter, Pinterest, Reddit, and direct media links share a single analyser and format picker. |
| **A real download manager** | Concurrent queue, live progress and speed, pause/resume, collision-safe names, and Room-backed history. |
| **72 media tools** | 22 video, 28 audio, and 22 image tools — powered by FFmpeg, MediaCodec, MediaMuxer, ML Kit, and Android Canvas. |
| **A sticker studio** | Turn a clip into an animated GIF, a 512 × 512 WhatsApp sticker, a Telegram sticker, or a square GIF. |
| **Four mockup studios** | WhatsApp chats and statuses, X posts and threads, newspaper front pages and TV alerts, Instagram/TikTok posts and reels. |
| **Private by construction** | No accounts, no ads, no analytics, no telemetry. Processing stays on the device; Android backup is disabled. |

---

## Download

The latest signed APK is always available at the same URL:

```text
https://github.com/hamdanraza433-ai/Media-Tool/releases/latest/download/MediaFlow-Downloader.apk
```

1. Download the APK.
2. Allow **Install unknown apps** for your browser or file manager if Android asks.
3. Install and launch. Android 7.0 or newer is required.

See [Installation](docs/INSTALLATION.md) for first-run storage setup, signature notes, and troubleshooting.

### Requirements

| Requirement | Value |
|---|---|
| Android | 7.0 (API 24) or newer |
| Architecture | Universal APK: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` |
| Size | ~55 MB APK |
| Network | Needed for analysis and downloading; tools work offline |
| Permissions | Internet and network state; notifications and microphone are optional |

---

## What’s inside

<img src="assets/banners/feature-graphic.png" alt="Pocket Studio feature graphic: download from 8 sources, manage a queue and library, convert with 72+ tools, and create mockups" width="100%" />

### Downloader

- URL analysis with title, author, thumbnail, duration, and available qualities
- Video, audio-only, image, and carousel-item selection
- Direct-link and OpenGraph fallback for pages outside the named platforms
- Share-sheet intake and clipboard detection
- Separate video + audio streams muxed into MP4 with `MediaMuxer`
- M4A stream copy or WAV decode for audio-only requests
- Files written through `MediaStore` (`PocketStudio`) or a custom Storage Access Framework folder

### Download manager

- Queue with 3 concurrent transfers by default
- Live progress, speed, ETA, and per-item status
- Pause, resume, and cancel within the app session
- HTTP range resume when the server supports `206 Partial Content`
- Persistent history in Room and a separate Library browser
- Share and open finished files through `FileProvider`

### Media tools

| Suite | Count | Highlights |
|---|---:|---|
| Video | 22 | Convert, compress, trim, merge, split, crop, rotate, reverse, speed, FPS/aspect, deshake, extract/mute audio, GIF, animated WebP, frames, contact sheet, subtitles, metadata, batch |
| Audio | 28 | Convert, compress, trim, merge, split, reverse, speed, gain, normalize, silence removal, fades, mono/stereo, denoise, voice enhance, EQ, hum filter, record, TTS, STT, ID3/artwork, ringtone, analysis, Base64, compare, dedupe, batch |
| Image | 22 | Convert, compress, resize, crop, AI background removal, chroma key, background replace, rotate/flip, blur/sharpen, watermark, borders, colour adjust, upscale, EXIF view/strip, palette, Base64, images→PDF, dedupe, compare, batch |
| Stickers | 4 modes | Animated GIF, WhatsApp sticker, Telegram sticker, square GIF sticker |
| Mockups | 4 studios | WhatsApp, X/Twitter, news/newspaper, Instagram/TikTok |

The full capability matrix, supported formats, and limitations are in [docs/FEATURES.md](docs/FEATURES.md).

---

## Platform support

| Platform | Status | What normally works |
|---|---|---|
| YouTube | Supported, upstream-dependent | MP4 video and M4A/WAV audio through InnerTube, Piped, and Invidious fallbacks |
| Instagram | Supported (Public) | Public posts, reels, photos, carousels, and `/share/` links via Polaris Web GraphQL (`Private/Stories` still require login) |
| TikTok | Supported | Public videos, photo carousels, and audio |
| X / Twitter | Supported | Public post video, images, and GIFs |
| Facebook | Limited | Public videos and reels |
| Pinterest | Supported | Public image and video pins |
| Reddit | Supported | Public post video, images, and galleries |
| Direct media | Supported | Any `http(s)` image, audio, or video file |

Private, deleted, login-required, age-restricted, and DRM-protected content is outside the app’s scope. Extraction relies on public endpoints that change without notice; Instagram in particular often requires a login for anonymous requests. See [docs/FAQ.md](docs/FAQ.md#why-does-instagram-fail).

---

## Screenshots

Real device screenshots are being collected. This repository deliberately does **not** use recreated or AI-generated UI images, because they would misrepresent the app. The canonical capture list and naming scheme live in [`screenshots/README.md`](screenshots/README.md).

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.3.20, Java 17 |
| UI | Jetpack Compose, Material 3, Compose BOM 2026.03.01 |
| Architecture | Single module, MVVM, Kotlin Coroutines and `StateFlow` |
| Build | AGP 9.0.1, Gradle wrapper, minSdk 24, target/compileSdk 36 |
| Persistence | Room 2.6.1 (Java entity/DAO), `SharedPreferences` |
| Networking | OkHttp 4.12.0, coroutine retry helpers, DoH fallback |
| Media | FFmpeg (`io.github.pao11:ffmpeg-android:1.1.0`), `MediaCodec`, `MediaMuxer`, Media3 1.3.1 |
| Images & AI | Coil 2.6.0, ML Kit selfie segmentation 16.0.0-beta4, `ExifInterface` 1.3.7, AndroidSVG 1.4 |
| CI | GitHub Actions on `windows-latest`, JDK 17, unit tests + release APK artifact |

<details>
<summary><strong>Project structure</strong></summary>

```text
app/src/main/java/com/mediaflow/downloader/
├── data/          Room database, models, repository
├── domain/        platform detection + extractor contracts
├── downloader/    queue, OkHttp streaming, muxing
├── platform/      YouTube, Instagram, TikTok, X, Facebook,
│                  Pinterest, Reddit, generic extractors
├── ui/            Compose screens and ViewModels
├── util/          media engines, storage, GIF/WebP, mockups
└── theme/         Material 3 tokens
```

The full architecture, data flow, and extension guides are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

</details>

---

## Build from source

**Requirements:** JDK 17, Android SDK 36, Git.

```powershell
# Create local.properties once (see docs/INSTALLATION.md)
# sdk.dir=C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk

.\gradlew.bat test
.\gradlew.bat assembleRelease
```

Release output:

```text
app/build/outputs/apk/release/app-release.apk
```

Signing credentials are read from a local `keystore.properties` file, which is excluded from Git. Without it, release builds fall back to debug signing so CI artifacts remain installable. See [Installation](docs/INSTALLATION.md#sign-a-release-build) for the template.

> **Note on minification:** R8 is intentionally disabled for the distributed APK (`isMinifyEnabled = false`). A previous minified build crashed at startup; re-enabling it requires a verified keep-rule pass and a device smoke test.

---

## Privacy & permissions

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Analyse links and download media |
| `POST_NOTIFICATIONS` | Optional; reserved for upcoming download notifications |
| `RECORD_AUDIO` | Optional voice recorder and speech tools |
| Storage (API ≤ 28/32 only) | Read/write on older Android versions |

- No accounts, advertising, analytics, crash reporting, or telemetry.
- Download history, preferences, and drafts are stored locally; Android backup and device transfer are disabled.
- Files are saved to `Movies/PocketStudio`, `Music/PocketStudio`, `Pictures/PocketStudio`, or a folder you choose.
- Network requests go to the platform you point the app at, plus public mirror services used for extraction. The exact host list and DNS fallback behaviour are documented in [docs/PRIVACY.md](docs/PRIVACY.md).

---

## Roadmap

- [x] v1.0.0 — signed release, 8 source types, 72 tools, 4 mockup studios
- [x] v1.1.0 — Instagram Polaris GraphQL extractor, editorial Material 3 theme, real-app mockup vector textures, automated release workflow
- [ ] Foreground-service downloads and completion/failure notifications
- [ ] Wire the remaining Settings switches (defaults, concurrency, Wi-Fi-only, retry, confirmations)
- [ ] Capture and publish the real screenshot set
- [ ] Remove unused dependencies (`navigation3`, `work-runtime`, `okhttp-logging`)
- [ ] Harden and health-check extractor fallbacks
- [ ] Localize the UI

No dates are promised. Priorities follow upstream breakage and contributor capacity.

---

## FAQ

- [Is MediaFlow free?](docs/FAQ.md#is-mediaflow-free)
- [Why does Instagram fail?](docs/FAQ.md#why-does-instagram-fail)
- [Where are my files saved?](docs/FAQ.md#where-are-my-files-saved)
- [Do the Settings switches work?](docs/FAQ.md#do-the-settings-switches-work)
- [Why is the APK 55 MB?](docs/FAQ.md#why-is-the-apk-about-55-mb)

More in [docs/FAQ.md](docs/FAQ.md).

---

## Contributing

Contributions are welcome — extractor fixes, tool improvements, tests, and documentation. Start with [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

Security issues should be reported privately through [GitHub Security Advisories](https://github.com/hamdanraza433-ai/Media-Tool/security/advisories), not public issues. See [SECURITY.md](SECURITY.md).

---

## Credits

Pocket Studio stands on open-source work:

- [AndroidX / Jetpack Compose](https://developer.android.com/jetpack) and [Material 3](https://m3.material.io/)
- [Kotlin](https://kotlinlang.org/), [Coroutines](https://github.com/Kotlin/kotlinx.coroutines)
- [OkHttp](https://square.github.io/okhttp/), [Room](https://developer.android.com/training/data-storage/room), [Coil](https://coil-kt.github.io/coil/)
- [FFmpeg](https://ffmpeg.org/) via [`io.github.pao11:ffmpeg-android`](https://github.com/pao11/ffmpeg-android)
- [ML Kit Selfie Segmentation](https://developers.google.com/ml-kit/vision/selfie-segmentation)
- [Media3 / ExoPlayer](https://github.com/androidx/media), [AndroidSVG](https://github.com/BigBadaboom/androidsvg)
- Community extraction mirrors: Piped, Invidious, tikwm, tikmate, fxtwitter, vxtwitter, fixupx

Pocket Studio is not affiliated with YouTube, Instagram, TikTok, X, Facebook, Pinterest, Reddit, or WhatsApp. All trademarks belong to their respective owners.

---

## License

Copyright © 2026 Hamdan Raza. **All rights reserved.**

The repository is public for review and contributions. Use, copying, modification, redistribution, sublicensing, or sale requires prior written permission from the copyright holder. See [LICENSE](LICENSE).

## Disclaimer

Pocket Studio does not host or own any media. Use it only for content you own or are authorized to download, and comply with copyright law and each platform’s terms of service. The software is provided “as is”, without warranty of any kind.

<div align="center">
<br />
<sub>Built with Kotlin, Compose, and a stubborn preference for local processing.</sub>
</div>
