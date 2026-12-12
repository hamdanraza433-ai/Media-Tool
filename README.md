# MediaFlow Downloader 🚀

**MediaFlow Downloader** is a production-grade, native Android application built using **Kotlin**, **Jetpack Compose**, **Material 3**, **Room Database**, **OkHttp**, and **Android Scoped Storage (MediaStore)**. 

It allows users to paste or share links from leading social media and video platforms, inspect available formats (video quality, audio-only, images), and stream-download files directly into public Android media folders (`Movies/MediaFlow`, `Music/MediaFlow`, `Pictures/MediaFlow`).

---

## ✨ Features

- **Multi-Platform Support**:
  - 🎥 **YouTube**: Innertube Android Client extraction supporting multiple video streams (1080p, 720p, 360p) and standalone M4A audio tracks.
  - 📸 **Instagram**: OpenGraph & oEmbed post and reel extraction for high-quality MP4 video and photos.
  - 🎵 **TikTok**: Automatic short-link resolver (`vm.tiktok.com`, `vt.tiktok.com`) with TikWM API for clean, watermark-free HD/SD video streams.
  - 📘 **Facebook**: Regex and OpenGraph extractor capturing HD and SD video streams from public videos, reels, and mobile links.
  - 🐦 **X (Twitter)**: Twitter syndication API extraction parsing multi-bitrate MP4 video variants and original resolution images.
  - 📌 **Pinterest**: JSON-LD & OpenGraph video extraction and high-resolution pin image extraction.
  - 🤖 **Reddit**: Reddit JSON parser extracting direct video streams and high-resolution media.
  - 🌐 **Direct Web Media / Generic**: Direct link inspector checking headers (`Content-Type: video/*, audio/*, image/*`) and HTML meta tags.

- **Pluggable & Extensible Architecture**:
  - `PlatformDetector` interface with URL normalization and tracking query stripper.
  - `MediaExtractor` interface with unified metadata and format models (`MediaInfo`, `MediaFormat`).
  - New platforms can be added simply by implementing `MediaExtractor` and registering it in `ExtractorRegistry`.

- **Reliable Streaming Downloader (`RealMediaDownloader`)**:
  - OkHttp chunked streaming engine with 32KB buffer.
  - Live progress tracking: bytes downloaded, total size, percentage, and real-time transfer speed (e.g., `3.4 MB/s`).
  - Cancellation support with atomic status updates.

- **Scoped Storage & MediaStore Integration**:
  - Saves files to standard public directories:
    - Videos ➡️ `Movies/MediaFlow/`
    - Audio ➡️ `Music/MediaFlow/`
    - Images ➡️ `Pictures/MediaFlow/`
  - Utilizes Android 10+ `IS_PENDING` flag to prevent incomplete files from appearing in system galleries.
  - Automatically indexes saved files with Android Media Scanner for immediate visibility in Google Photos, VLC, and gallery apps.

- **Modern Jetpack Compose UI**:
  - Material 3 Design with dynamic colors, dark/light themes, and platform-branded badges.
  - **Home Screen**: URL input bar with paste button, active clipboard detection banner, format selector radio group, and quick action cards.
  - **Downloads Screen**: Comprehensive history grouped by date (Today, Yesterday, Earlier) with animated progress bars, live speed indicators, and `Open`, `Share`, and `Delete` actions.
  - **Settings Screen**: Storage path display, default quality options, Wi-Fi only toggle, auto-clipboard toggle, dark mode selector, and cache cleaner.

- **System Integrations**:
  - **Android Share Target (`ACTION_SEND`)**: Tap "Share" on any link in TikTok, YouTube, Instagram, Twitter, etc., and select MediaFlow to immediately analyze and download.
  - **Foreground Clipboard Detection**: Safely detects supported links in clipboard upon app focus with an interactive banner.

---

## 📱 Pre-Built APK Locations

Both **Release** (optimized & signed) and **Debug** APKs are compiled and ready to install on your phone or emulator:

- **🚀 Release APK (Recommended - 13.3 MB)**:
  ```text
  app/build/outputs/apk/release/app-release.apk
  ```
- **🛠️ Debug APK (20.4 MB)**:
  ```text
  app/build/outputs/apk/debug/app-debug.apk
  ```

---

## 📲 How to Install & Run

### Method 1: Using ADB (Command Line)
If your phone has USB Debugging enabled and is connected to your PC:
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"
```

To launch the app immediately via ADB:
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell am start -n com.mediaflow.downloader/.ui.MainActivity
```

### Method 2: Direct Install on Phone
1. Transfer `app/build/outputs/apk/debug/app-debug.apk` to your phone via USB cable, Google Drive, WhatsApp, or Telegram.
2. Tap the APK file in your phone's File Manager / Downloads.
3. Allow **"Install from unknown sources"** when prompted.
4. Tap **Install** and open **MediaFlow Downloader**.

---

## 🛠️ Project Architecture

```
com.mediaflow.downloader/
├── MediaFlowApplication.kt          # Application singleton & dependency injection
├── data/
│   ├── database/
│   │   ├── AppDatabase.java         # Room Database configuration
│   │   ├── DownloadDao.java         # Room DAO for history & status
│   │   └── DownloadRecord.java      # Room Entity
│   ├── model/
│   │   ├── MediaModels.kt           # MediaInfo, MediaFormat, DownloadItem, DownloadStatus
│   │   └── Platform.kt              # Platform enum & brand color styling
│   └── repository/
│       └── DownloadRepository.kt    # Repository managing DB and local files
├── domain/
│   ├── detector/
│   │   └── PlatformDetector.kt      # URL regex matching & tracking query removal
│   └── extractor/
│       └── MediaExtractor.kt        # Extractor interface & registry
├── platform/
│   ├── facebook/FacebookExtractor.kt
│   ├── generic/GenericExtractor.kt
│   ├── instagram/InstagramExtractor.kt
│   ├── pinterest/PinterestExtractor.kt
│   ├── reddit/RedditExtractor.kt
│   ├── tiktok/TikTokExtractor.kt
│   ├── twitter/TwitterExtractor.kt
│   └── youtube/YouTubeExtractor.kt
├── downloader/
│   ├── DownloadManager.kt           # Flow-based job manager
│   ├── MediaDownloader.kt           # Downloader interface & progress model
│   └── RealMediaDownloader.kt       # OkHttp chunked streaming engine
├── ui/
│   ├── MainActivity.kt              # SingleTask Activity handling Share Intents
│   ├── Navigation.kt                # Scaffold & bottom navigation
│   ├── components/
│   │   ├── DownloadItemCard.kt      # Progress, speed, open, share, delete
│   │   ├── MediaPreviewCard.kt      # Thumbnail preview & format selector
│   │   ├── PlatformBadge.kt         # Platform pill with custom brand colors
│   │   └── SupportedPlatformsBar.kt # Horizontal platform carousel
│   ├── downloads/
│   │   ├── DownloadsScreen.kt       # Grouped download history screen
│   │   └── DownloadsViewModel.kt
│   ├── home/
│   │   ├── HomeScreen.kt            # URL analysis, clipboard banner, preview
│   │   └── HomeViewModel.kt
│   ├── settings/
│   │   ├── SettingsScreen.kt        # App preferences & storage information
│   │   └── SettingsViewModel.kt
│   └── theme/
│       ├── Color.kt
│       └── Theme.kt
└── util/
    ├── ClipboardHelper.kt           # Safe clipboard detector
    ├── FormatUtils.kt               # Byte, duration, speed formatters
    ├── MediaStoreUtils.kt           # Scoped storage & system intents
    └── NetworkClient.kt             # OkHttp client & user agent configs
```

---

## 🧪 Testing & Verification

Run the comprehensive unit test suite:
```powershell
.\gradlew.bat test
```
All unit tests (`PlatformDetectorTest`, `MediaModelsTest`, `FormatUtilsTest`) validate URL identification, model transformations, and progress calculation.

To rebuild the APK from source:
```powershell
.\gradlew.bat assembleDebug
```
