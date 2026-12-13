# Architecture

MediaFlow is a single-module Android application written in Kotlin and Jetpack Compose, with a small Java layer for Room persistence. There is no backend service: URL analysis calls public platform endpoints, and all processing happens on the device.

## Principles

1. **Local-first.** No accounts, analytics, or server-side storage. The only network calls are the ones needed to resolve a link or fetch the media the user asked for.
2. **Composable pipeline.** Detection, extraction, downloading, and processing are separate layers with small contracts, so a platform extractor can be replaced without touching the UI.
3. **Platform behaviour is expected to change.** Extractors use multiple fallbacks and should fail with a useful message rather than crash.
4. **MediaStore over raw paths.** Finished files go through `MediaStore` or a user-granted SAF tree, not arbitrary external-storage paths.

## High-level flow

```text
┌──────────────────────────────────────────────────────────────────┐
│ Compose UI                                                       │
│ Home · Downloader · Tools · Library · Settings                   │
└───────────────┬──────────────────────────────────────────────────┘
                │ events                    ▲ StateFlow / Room Flow
                ▼                           │
┌──────────────────────────────────────────────────────────────────┐
│ ViewModels                                                       │
│ HomeViewModel · DownloadsViewModel · Video/Audio/ImageTools*     │
│ SettingsViewModel · Mockup ViewModels                            │
└───────────────┬──────────────────────────────────────────────────┘
                │
                ▼
┌────────────────────────────┐     ┌──────────────────────────────┐
│ Domain                     │     │ Tool engines                 │
│ DefaultPlatformDetector    │     │ FFmpegRunner                 │
│ ExtractorRegistry          │     │ MediaCodec / MediaMuxer      │
│ MediaExtractor contract    │     │ ML Kit segmentation          │
└───────────────┬────────────┘     │ ExifInterface                │
                │                  │ Canvas renderers             │
                ▼                  └──────────────────────────────┘
┌────────────────────────────┐
│ Platform extractors        │
│ YouTube · Instagram        │
│ TikTok · Twitter           │
│ Facebook · Pinterest       │
│ Reddit · Generic           │
└───────────────┬────────────┘
                │ Result<MediaInfo>
                ▼
┌────────────────────────────┐     ┌──────────────────────────────┐
│ DownloadManager            │────▶│ Room (DownloadRecord)        │
│ queue · pause · resume     │     │ history + status             │
└───────────────┬────────────┘     └──────────────────────────────┘
                ▼
┌────────────────────────────┐     ┌──────────────────────────────┐
│ RealMediaDownloader        │────▶│ MediaStore / SAF tree        │
│ OkHttp streaming, muxing   │     │ Movies · Music · Pictures    │
└────────────────────────────┘     └──────────────────────────────┘
```

## Package map

```text
app/src/main/java/com/mediaflow/downloader/
├── MainActivity.kt              edge-to-edge host, share intent, theme prefs
├── Navigation.kt                five bottom tabs + tools sub-tabs
├── MediaFlowApplication.kt      service locator / app graph
├── data/
│   ├── database/                Room database, Java entity + DAO
│   ├── model/                   MediaType, MediaFormat, MediaInfo, Platform,
│   │                            DownloadItem, DownloadStatus
│   └── repository/              DownloadRepository
├── domain/
│   ├── detector/                PlatformDetector + DefaultPlatformDetector
│   └── extractor/               MediaExtractor + ExtractorRegistry
├── downloader/
│   ├── DownloadManager.kt       in-process queue and lifecycle
│   └── RealMediaDownloader.kt   streaming, range resume, mux/convert
├── platform/
│   ├── youtube/                 InnerTube, Piped, Invidious strategies
│   ├── instagram/               URL handler, HTML/GraphQL/oEmbed resolver
│   ├── tiktok/                  tikwm, tikmate, oEmbed
│   ├── twitter/                 syndication + mirror APIs
│   ├── facebook/                public page HTML
│   ├── pinterest/               pin page HTML
│   ├── reddit/                  public JSON
│   └── generic/                 HTML/media discovery, direct files
├── ui/
│   ├── home/                    URL intake and format picker
│   ├── downloads/               active queue and history
│   ├── library/                 downloaded media browser
│   ├── tools/                   Media Studio hub + fake image gen hub
│   ├── video/                   22 tools + batch
│   ├── audio/                   28 tools + batch
│   ├── image/                   22 tools + batch
│   ├── social/                  Instagram/TikTok mockup studio
│   ├── whatsapp/                WhatsApp mockup studio
│   ├── news/                    newspaper/TV mockup studio
│   ├── x/                       X/Twitter mockup studio
│   ├── settings/                preferences and policy dialogs
│   ├── components/              shared Compose components
│   └── theme/                   Material 3 theme
├── util/
│   ├── NetworkClient.kt         OkHttp factory, retry helpers
│   ├── FallbackDns.kt           system DNS → DoH → static fallback
│   ├── MediaStoreUtils.kt       MediaStore and SAF writes
│   ├── ClipboardHelper.kt       clipboard URL detection
│   ├── media/                   audio extraction, GIF/sticker encoders
│   ├── video/                   FFmpeg runner and video operations
│   ├── audio/                   audio operations, tags, batch
│   ├── image/                   image operations, EXIF, PDF, AI cutout
│   ├── gif/                     GIF/WebP encoders
│   ├── social|whatsapp|news|x/  mockup models, renderers, presets
│   └── fakegen/                 shared mockup export and undo/redo
└── theme/                       Compose colour tokens and typography
```

## Application graph

`MediaFlowApplication` is a lightweight service locator. On `onCreate` it builds:

1. `DefaultPlatformDetector`
2. `ExtractorRegistry` with the extractor order:
   `YouTube → Twitter → TikTok → Instagram → Reddit → Pinterest → Facebook → Generic`
3. `AppDatabase` (Room singleton)
4. `DownloadRepository`
5. `RealMediaDownloader` and `DownloadManager`
6. `ClipboardHelper`

`MainActivity` hosts a single `setContent` tree. It reads `app_theme` and `dynamic_color` directly from `mediaflow_settings` and observes preference changes with `OnSharedPreferenceChangeListener`, so theme changes apply without recreating the activity. Share intents are parsed into a URL and handed to `HomeViewModel`.

There is no dependency-injection framework. ViewModels obtain the graph through `MediaFlowApplication.instance` or `AndroidViewModel`.

## Navigation

The app uses **Compose state**, not a navigation graph:

- `MainNavigation` owns `currentTab` (`HOME`, `DOWNLOADER`, `TOOLS`, `LIBRARY`, `SETTINGS`) and crossfades between screens.
- The Tools tab keeps `selectedToolsTab` (`Videos`, `Images`, `Audio`, `Stickers`, `Fake Image Gen`).
- The Fake Image Gen hub keeps its own platform tab (`WhatsApp`, `X`, `News`, `Social`).
- Deep links are not declared; external intake happens through the `ACTION_SEND` text intent and the clipboard.

> **Note:** `androidx.navigation3` and `androidx.work` are declared in `gradle/libs.versions.toml` and the app dependencies, but the current code does not use either API. They are candidates for removal or for a future background-download implementation.

## URL analysis pipeline

```text
HomeViewModel.onUrlChanged / analyzeUrl
  → DefaultPlatformDetector.detect(raw)
      → validate URI, lowercase host
      → match platform by exact domain / subdomain
      → normalize (youtu.be, Shorts, x.com, tracking params)
      → extract media id where required
  → ExtractorRegistry.findExtractor(platform, url)
  → extractor.extract(url)
      → build MediaInfo(id, title, author, thumbnail, formats, items)
  → AnalyzeUiState.Success(mediaInfo)
```

### Extractor strategies

| Extractor | Strategy order |
|---|---|
| YouTube | InnerTube `player` with an Android client → Piped instances → Invidious instances → OpenGraph metadata fallback. Formats are filtered to MP4 video and M4A audio. |
| Instagram | Resolve share/redirect URLs → shortcode extraction → public HTML/GraphQL/embedded JSON → oEmbed. Story URLs get a dedicated path but still depend on public access. |
| TikTok | tikwm API (HD/no-watermark) → tikmate API → TikTok oEmbed for metadata. |
| Twitter / X | `cdn.syndication.twimg.com` tweet result → fxtwitter → vxtwitter/fixupx. |
| Facebook | Public page HTML, OpenGraph tags, embedded video URLs. |
| Pinterest | Pin page HTML and OpenGraph media. |
| Reddit | Public `.json` endpoint, then media/gallery extraction. |
| Generic | Direct content-type probe → `<video>`/`<audio>`/`<source>` discovery → OpenGraph/JSON-LD metadata → Google Drive-style file IDs. |

`MediaInfo` is the boundary object. It contains a list of `MediaFormat` entries, each with a container, quality label, media type, URL, and optional separate audio URL. Carousels are represented as `MediaItemBreakdown` entries with their own formats.

## Download pipeline

```text
HomeViewModel.downloadFormat(mediaInfo, format)
  → DownloadRepository.insertDownload(DownloadItem(status = QUEUED))
  → DownloadManager.enqueueDownload(...)
      → queuedTasks[dbId] = QueuedDownloadTask
      → processQueue() starts while activeJobs.size < maxConcurrentDownloads
      → startDownloadJob(task)
          → RealMediaDownloader.download(...)
              → stream primary URL into cacheDir/temp_dl_<id>_main.tmp
              → if separate audio: stream audio, mux with MediaMuxer
              → if audio-only WAV: decode with MediaCodec
              → if image conversion: BitmapFactory + compress
              → validate the result
              → write to MediaStore or the SAF tree
              → return output URI
          → repository.updateDownload(COMPLETED / FAILED)
          → delete temp files
```

Key details:

- **Queue:** `ConcurrentHashMap` of active jobs and queued tasks guarded by a `Mutex`. `maxConcurrentDownloads` defaults to 3.
- **Progress:** `StateFlow<Map<Long, DownloadProgress>>` exposed by `DownloadManager` and collected by Home/Downloads.
- **Range resume:** if a temp file exists, `Range: bytes=<n>-` is sent. A `206` appends; anything else restarts the temp file.
- **Muxing:** `MediaMuxerHelper` combines separate video and audio tracks into MP4.
- **Audio:** `MediaMuxerHelper.extractAudioTrack` or `decodeAudioToWav` handles audio-only requests.
- **Validation:** `MediaValidator` checks that the output looks like real media before it is published.
- **Persistence:** `DownloadRecord` stores URL, title, platform, media type, quality, paths, sizes, status, and timestamps.
- **Process scope:** the queue lives in a coroutine scope owned by the `DownloadManager` instance. There is no foreground service, so Android may stop the process and the queue with it.

### Storage

`MediaStoreUtils` is the single writer:

- Default relative paths: `Movies/MediaDownloader`, `Music/MediaDownloader`, `Pictures/MediaDownloader`.
- Non-media files: `Downloads/MediaDownloader`.
- `IS_PENDING = 1` during a write, then cleared so the file appears atomically.
- Custom SAF tree URI is persisted in `mediaflow_storage` preferences.
- Fallback to app-private storage if MediaStore insertion fails, plus `MediaScannerConnection` for legacy visibility.

## Tool engines

| Engine | Used for |
|---|---|
| `FFmpegRunner` | Most video and audio transforms. Resolves and verifies `libffmpeg.so` from `nativeLibraryDir`, runs it with `ProcessBuilder`, serialises executions with a mutex, parses `-progress` output for percentage/speed, and supports cancellation. |
| `MediaCodec` / `MediaMuxer` | Muxing separate streams, audio decode/extract, WAV writing, hardware-backed conversions where available. |
| ML Kit `segmentation-selfie` | On-device subject cutout for the AI background remover. |
| `ExifInterface` | EXIF read/write and metadata stripping. |
| `AndroidSVG` | SVG rendering/conversion. |
| Canvas renderers | WhatsApp, X, news, and social mockups at export resolution. |
| Custom GIF/WebP encoders | `AnimatedGifEncoder`, `AnimatedWebpEncoder`, `NeuQuant`, `LZWEncoder`. |
| Media3 ExoPlayer | In-app video preview. |
| Coil | Thumbnail and gallery image loading. |

`FFmpegRunner` is intentionally conservative: if the bundled binary cannot be found or executed, the tool reports a clear error instead of silently falling back to a different implementation. The bundled FFmpeg build does **not** include every encoder; unsupported containers/codecs are flagged in `VideoModels.kt` and `AudioModels.kt` (`isSupported = false`).

## Persistence

### Room

- Database: `AppDatabase` (singleton).
- Entity/DAO: `DownloadRecord.java`, `DownloadDao.java`.
- Repository: `DownloadRepository` converts records to `DownloadItem` and exposes `StateFlow<List<DownloadItem>>`.
- History is ordered by timestamp descending; queries also support recent items, lookup by URL, and status filters.

### SharedPreferences

| File | Keys | Owner |
|---|---|---|
| `mediaflow_settings` | `app_theme`, `dynamic_color`, `default_quality`, `default_video_format`, `default_audio_format`, `max_concurrent_downloads`, `wifi_only`, `auto_retry_failed`, `auto_clipboard`, `confirm_before_download`, `confirm_before_delete`, `hardware_acceleration`, `default_video_codec`, `fast_presets`, `notify_*` | `SettingsViewModel`, `MainActivity` (theme only) |
| `mediaflow_storage` | `custom_tree_uri` | `MediaStoreUtils` |

Only `app_theme`, `dynamic_color`, `auto_clipboard`, and `custom_tree_uri` are consumed outside the Settings screen today. See [FEATURES.md](FEATURES.md#settings-that-are-wired-today).

## Theming

`theme/Color.kt` defines the brand palette (indigo, cyan, emerald, rose, amber, midnight/slate surfaces). `MediaFlowDownloaderTheme` builds light and dark `ColorScheme`s and optionally applies dynamic colour from the wallpaper on Android 12+. Typography uses the system font; the marketing artwork uses Segoe UI Display.

## Build and release

| Item | Value |
|---|---|
| Module | `:app` |
| Application ID | `com.mediaflow.downloader` |
| minSdk / targetSdk / compileSdk | 24 / 36 / 36 |
| Kotlin / AGP | 2.3.20 / 9.0.1 |
| Compose BOM | 2026.03.01 |
| Java / Kotlin target | 17 |
| Release minification | Disabled (`isMinifyEnabled = false`, `isShrinkResources = false`) |
| Release signing | `keystore.properties` if present, otherwise debug signing |
| CI | GitHub Actions on `windows-latest`: `test` + `assembleRelease`, upload artifact |

The release build deliberately keeps R8 off for the distributed APK. Re-enabling it requires a verified keep-rule pass and a device smoke test; a previous release crashed at startup with minification enabled.

## Adding a new extractor

1. Add a `Platform` enum value with display name, brand colour, and domain keywords (`data/model/Platform.kt`).
2. Implement `MediaExtractor` under `platform/<name>/`:
   - `supportedPlatform`
   - `canHandle(url)`
   - `suspend fun extract(url): Result<MediaInfo>`
3. Build `MediaFormat` entries with a stable `id`, `qualityLabel`, `mediaType`, `container`, `downloadUrl`, and optional `audioUrl`.
4. Register the extractor in `MediaFlowApplication`; order matters because the registry falls back to the first `canHandle` match.
5. Extend `DefaultPlatformDetector` for domain recognition and normalization.
6. Add a unit test for URL parsing and any pure helpers (`app/src/test`).
7. Test with real, public links, then update `docs/FEATURES.md`.

## Adding a tool

1. Add an enum entry in the relevant `*ToolsViewModel` (`VideoToolType`, `AudioToolType`, `ImageToolType`) with title, description, category, and icon name.
2. Implement the operation in `util/video`, `util/audio`, or `util/image`, returning a `Result` and reporting progress.
3. Add the parameter panel and execution branch in the matching screen/ViewModel.
4. Save through `MediaStoreUtils`; never write directly to external storage.
5. Add unit tests for pure calculations (bitrate, crop math, tag parsing).
6. Update `docs/FEATURES.md` counts and descriptions.

## Known technical debt

| Area | Issue | Impact |
|---|---|---|
| Background work | No foreground service or `WorkManager`; queue is process-scoped | Downloads stop if Android kills the app |
| Notifications | Permission and preference UI exist; no notification code | Users cannot see completion/failure outside the app |
| Settings | Most toggles persist but are not read by the pipeline | Misleading controls (defaults, Wi-Fi-only, retry, concurrency) |
| Dependencies | `navigation3`, `work-runtime`, `okhttp-logging` are declared but unused | Larger APK, upgrade noise |
| Format support | Some advertised codecs/containers are marked unsupported in the bundled FFmpeg | UI descriptions overstate what the binary can do |
| Image formats | Converter description mentions HEIC/TIFF, but the output enum only offers JPG, PNG, WEBP, BMP, SVG, PDF; HEIC is decode-only via `ImageDecoder` | Users may expect HEIC/TIFF export that is not implemented |
| Instagram | Anonymous extraction is login-walled | Public posts succeed inconsistently; stories usually fail |
| Third-party mirrors | TikTok, X, and YouTube fallbacks depend on community services | Availability can change without an app update |
| R8 | Release minification is disabled | Larger APK, no shrinking |
| Localization | Strings are mostly inline in Compose | English-only UI |
| Tests | Unit tests cover pure logic; no instrumented UI suite | Regressions in screens rely on manual testing |
| Versioning | `versionCode = 1` for all builds | Store/updater version comparisons need a bump strategy |
