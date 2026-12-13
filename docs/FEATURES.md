# Features

This document describes what MediaFlow 1.0 actually ships. Tool counts come from the registries in `ui/video`, `ui/audio`, and `ui/image`; platform behaviour comes from the extractors in `platform/`. If a capability is limited or unfinished, it is called out rather than marketed away.

## At a glance

| Area | What you get |
|---|---|
| Downloader | 8 source types: YouTube, Instagram, TikTok, Facebook, X/Twitter, Pinterest, Reddit, direct media links |
| Download manager | Concurrent queue, live progress and speed, pause/resume, cancel, Room-backed history |
| Library | On-device browsing of downloaded video, audio, and images |
| Video tools | 22 tools across convert, edit, audio, GIF/frames, subtitles, metadata, and batch |
| Audio tools | 28 tools across convert, edit, enhance, record/speech, tags, analysis, and batch |
| Image tools | 22 tools across convert, resize, AI background, effects, EXIF, PDF, and batch |
| Stickers | Animated GIF, WhatsApp sticker, Telegram sticker, square GIF sticker |
| Mockup studios | 4 studios: WhatsApp, X/Twitter, news/newspaper, Instagram/TikTok social |
| Interface | Material 3, dark/light/system theme, optional dynamic colour, share-intent and clipboard intake |
| Privacy | No accounts, no ads, no analytics, no telemetry; processing stays on the device |

---

## Downloader

### Intake

- Paste a URL into the Home screen.
- Share text containing a URL from another app via the Android share sheet.
- Auto-detect a media URL from the clipboard on launch (toggle in Settings).
- Recognise platform domains plus common short-link hosts (`youtu.be`, `fb.watch`, `vm.tiktok.com`, `instagr.am`).
- Follow redirects for opaque share links.
- Fall back to HTML/OpenGraph discovery for pages and direct files that are not one of the named platforms.

### Analysis

A successful analysis returns:

- title, author, thumbnail, duration, and source platform
- available formats with quality labels and estimated size
- separate video, audio, and image options where the source exposes them
- carousel/multi-item breakdowns (for posts with several photos or clips)
- the ability to download one format, an audio-only track, or every item in a carousel

### Platform support

| Platform | Accepted inputs | Typically fetched | Notes |
|---|---|---|---|
| YouTube | `watch?v=`, `youtu.be`, Shorts, embed URLs | MP4 video (progressive or muxed), M4A audio, WAV | Tries the InnerTube Android client, then Piped, then Invidious. A video may be unavailable if every upstream rejects the request. |
| Instagram | Posts, reels, IGTV, `/share/…`, `/s/…`, username-prefixed post URLs | Photos, video, carousels, audio | Anonymous access is heavily login-walled. Public posts often resolve; stories and private/login-required content usually do not. |
| TikTok | `tiktok.com`, `vm.`/`vt.` short links | Watermark-free or HD MP4, photo carousels, audio | Uses the tikwm API first, then tikmate, then oEmbed metadata. Third-party services can rate-limit or disappear. |
| Facebook | Public videos, reels, `fb.watch` links | MP4 video | Parses public page HTML/OpenGraph data. Private, age-gated, and login-required posts are not supported. |
| X / Twitter | Status URLs | MP4 video, images, GIF | Uses the syndication endpoint and public mirror APIs. Protected or deleted posts fail. |
| Pinterest | Pin URLs | Image or video pin | Parses pin page metadata. |
| Reddit | Post URLs | Video, images, galleries | Uses Reddit's public JSON endpoint with a descriptive user agent. NSFW/quarantined content may require authentication. |
| Direct media | Any `http(s)` link to an image, audio, or video file | The file itself | Content type and filename are inferred from headers and the URL. |

General boundaries: DRM-protected content, paid/login-required content, deleted posts, region locks, and platforms that actively block anonymous access are out of scope. Extraction depends on third-party endpoints that change without notice.

### Format handling

| Output | Details |
|---|---|
| Video | MP4 container. Separate video+audio streams are muxed with Android `MediaMuxer`. |
| Audio | M4A stream copied directly when available; WAV decoded with `MediaCodec` when requested. |
| Image | Original image bytes, with conversion when the requested output differs. |
| Naming | Sanitised titles with collision-safe unique names. |

---

## Download manager

- Adds downloads to a queue and runs up to **3 concurrently** by default.
- Shows per-item and aggregate progress, downloaded/total size, speed, and ETA.
- Supports pause, resume, and cancel for the current app session.
- Resumes HTTP transfers with a `Range` request when the server supports `206 Partial Content`; if the server ignores the range, the partial file is restarted safely.
- Stores state in Room and exposes it through `StateFlow`.
- Writes finished media to `MediaStore` by default:
  - `Movies/MediaDownloader`
  - `Music/MediaDownloader`
  - `Pictures/MediaDownloader`
  - non-media files such as subtitles go to `Downloads/MediaDownloader`
- Supports a custom folder chosen through the Storage Access Framework (persisted URI permission).
- Runs a cleanup pass for stale temporary files.
- Can open the system Downloads view or share a finished file through `FileProvider`.

### Honest limitations

- Downloads are owned by the **application process**, not a foreground service or `WorkManager`. If Android kills the app, running or queued downloads stop.
- Pause/resume survives while the process is alive. After a restart, the queue item is marked as not resumable and must be re-analysed.
- The queue is not a background download service; large downloads should keep the app in the foreground.
- Notification toggles exist in Settings, but notifications are **not implemented** in the download pipeline yet.

---

## Video tools (22)

### Convert & compress
`Video Converter` · `Video Compressor`

- Convert among MP4, MKV, MOV, AVI, FLV, and 3GP.
- Supported codecs in the bundled FFmpeg build: H.264, MPEG-4, and stream copy. H.265, VP9, and VP8 are listed but marked unsupported; WEBM output is marked unsupported.
- Compression presets with resolution/bitrate controls and size comparison.

### Editing & cut
`Video Trimmer & Cutter` · `Video Merger` · `Video Splitter` · `Video Cropper` · `Rotator & Flipper` · `Video Reverser` · `Speed Controller` · `FPS & Aspect Ratio` · `Video Stabilizer`

- Frame-accurate trim/cut, multi-clip merge, time-based split.
- Crop presets, rotation/flip, reverse, speed ramp, FPS and aspect-ratio changes.
- Deshake stabilisation through FFmpeg's `deshake` filter.

### Audio from video
`Extract Audio Track` · `Mute / Remove Audio`

- Export MP3, WAV, M4A/AAC, FLAC, or a lossless stream copy.
- Strip the audio track while keeping the video stream.

### GIF, frames & stickers
`Video to GIF` · `Animated WEBP` · `Frame Extractor` · `Contact Sheet Storyboard`

- Two-pass palette GIF export with FPS and width controls.
- Animated WebP export.
- Single frames or interval frame batches saved to the gallery.
- Contact-sheet storyboard generation.

### Subtitles
`Extract Subtitles` · `Add / Burn Subtitles` · `Subtitles Converter & Sync`

- Extract embedded subtitle tracks.
- Burn or attach subtitle files.
- Convert between subtitle formats and adjust timing/sync.

### Metadata & batch
`Video Metadata & Tracks` · `Batch Video Studio`

- Inspect container, duration, resolution, codecs, bitrate, and track layout.
- Batch-process multiple videos with one operation and per-item progress.

---

## Audio tools (28)

### Convert & compress
`Audio Converter` · `Audio Compressor`

- Supported outputs in the bundled FFmpeg build: MP3, WAV, AAC, FLAC, M4A, WMA, AIFF, and AMR. OGG/Vorbis and Opus are listed but marked unsupported.
- Bitrate, sample-rate, and channel controls; compression presets.
- Hardware/software `MediaCodec` fallback paths for common formats.

### Editing & cut
`Audio Trimmer & Cutter` · `Audio Merger` · `Audio Splitter` · `Audio Reverser` · `Speed Controller` · `Volume Booster / Changer` · `Loudness Normalizer` · `Silence Remover` · `Fade In & Fade Out` · `Mono / Stereo Converter`

- Trim, merge, split, reverse, speed, gain, normalize, silence removal, fades, and channel conversion.
- Waveform and duration-aware controls.

### Enhance & EQ
`Noise Reduction` · `Voice Enhancer` · `Equalizer & Tone` · `Hum & Hiss Filter`

- Noise-floor-based reduction, voice presence enhancement, EQ presets, and hum/hiss filtering.

### Record & speech
`Voice & Audio Recorder` · `Text to Speech (TTS)` · `Speech to Text (STT)`

- Record from the microphone (requires microphone permission).
- Use the device's TTS engine to synthesize speech to a file.
- Transcribe through Android's `SpeechRecognizer`. Whether recognition is on-device or cloud-backed depends on the device's speech service.

### Tags & artwork
`ID3 Tag Editor` · `Album Cover Art` · `Metadata Cleaner`

- Read/write title, artist, album, genre, year, track, and comment tags.
- Embed or replace album artwork.
- Strip metadata for privacy.

### Analysis & utilities
`Ringtone Maker` · `Volume & Dynamic Inspector` · `Audio Base64` · `Audio Comparison` · `Duplicate Audio Finder`

- Create ringtones with duration/fade controls.
- Inspect peak, RMS, and dynamic range.
- Encode audio to Base64 or decode Base64 back to a file.
- Compare two tracks and detect duplicate files by content hash.

### Batch
`Batch Audio Studio` — convert, compress, normalize, denoise, or tag multiple tracks.

---

## Image tools (22)

### Convert & compress
`Format Converter` · `Image Compressor`

- Convert JPG, PNG, WebP, BMP, SVG, and PDF targets. EXIF orientation is respected.
- Quality/size comparison with target-size compression.

### Resize & crop
`Image Resizer` · `Image Cropper`

- Pixel, percentage, aspect-ratio, and target-KB resizing.
- 1:1, 4:3, 16:9, 9:16, and freeform crops.

### Background (AI)
`AI Background Remover` · `Chroma / Transparent Generator` · `Change Background Color` · `Replace Background Image`

- On-device ML Kit selfie segmentation for subject cutouts to transparent PNG.
- Colour-key removal with tolerance.
- Replace the background with a solid colour or another image.

### Editing & effects
`Rotate & Flip` · `Blur & Sharpen` · `Watermark & Text Overlay` · `Borders & Rounded Corners` · `Brightness, Contrast & Grayscale`

- Geometry, blur/sharpen, styled text watermarks, borders, rounded corners, brightness/contrast, and grayscale.

### Advanced & EXIF
`Image Upscaler` · `EXIF & Metadata Viewer` · `Remove EXIF & Privacy Data` · `Color Picker & Dominant Colors` · `Image ↔ Base64` · `Images to PDF Document` · `Duplicate Image Detector` · `Image Comparison Tool`

- Local upscaling, full EXIF inspection, metadata stripping, palette extraction.
- Base64 encode/decode.
- Multi-page PDF creation.
- Perceptual/content duplicate detection and side-by-side comparison.

### Batch
`Batch Image Studio` — convert, compress, or resize many images with progress and cancellation.

---

## Sticker & GIF studio

Accessible from **Tools → Stickers**.

| Mode | Output |
|---|---|
| Animated GIF | `.gif` at a chosen FPS and width |
| WhatsApp sticker | 512 × 512 `.webp` |
| Telegram sticker | 512 × 512 `.webp` |
| Square GIF sticker | 512 × 512 `.gif` |

- Choose a start time and duration.
- Crop/letterbox to a square automatically.
- Adjustable quality and frame rate.
- Direct share to WhatsApp or the system share sheet.

---

## Mockup studios

All rendering is local, using Android Canvas. Exports go to the gallery and can be shared. No account or network is required.

### WhatsApp studio
- Modes: individual chat, group chat, channel, status.
- Light and dark themes.
- Wallpaper: pattern, solid colour, or custom image.
- Message types: text, image, voice note, document.
- Delivery ticks: none, single, double grey, double blue.
- Status: text or media, with age labels.
- Configurable header, group members, fonts, and export format (PNG/JPG).

### X / Twitter studio
- Modes: single post, thread, profile feed, reply/quote.
- Themes: light, dim, lights out.
- Verification badge and profile configuration.
- Media: none, single image, 2–4 image grid, video, poll, link card.
- Export PNG/JPG with undo/redo history.

### News & newspaper studio
- Modes: newspaper front page, breaking TV card, editorial cutout.
- Templates: classic broadsheet, modern tabloid, Urdu/bilingual RTL, breaking TV alert, social news card.
- Editable kicker, headline, subheadline, dateline, byline, body columns, pull quote, sidebar, ticker, and media.
- Typography, colour, alignment, and visibility controls.
- Save/load drafts and export PNG/JPG.

### Instagram / TikTok social studio
- Modes: Instagram post, Instagram story, Instagram DM, TikTok/Reel.
- Light and dark themes.
- Editable profile, caption, audio label, engagement counts, DM messages, and media.
- Aspect ratio, high-scale export, watermark toggle, PNG/JPG.
- Undo/redo history.

---

## Library, history & file management

- Room-backed download history with status, quality, size, and timestamps.
- Library screen groups downloaded video, audio, and images with thumbnails.
- Open, share, or delete files; deletion can optionally remove the underlying file.
- Clear history with or without deleting files.
- Storage display path and free-space indicators on Home.

## Interface & accessibility

- Material 3 with custom light/dark palettes and an optional dynamic-colour theme.
- Five-tab bottom navigation: Home, Downloader, Tools, Library, Settings.
- Edge-to-edge layout, responsive Compose screens, and large touch targets.
- Share-sheet intake from other apps.
- In-app privacy policy, terms, and open-source licence dialogs.
- Content descriptions on primary actions.

## Settings that are wired today

| Setting | Behaviour |
|---|---|
| App theme | Works immediately (system/dark/light) |
| Dynamic colour | Works immediately on Android 12+ |
| Custom download folder | Works through SAF |
| Auto-detect clipboard | Works on Home |
| Clear cache / clear history | Works |
| Theme, privacy, and licence dialogs | Work |

Other switches on the Settings screen persist their values but are **not yet consumed by the download or processing pipeline**: default quality/format, max concurrent downloads, Wi-Fi-only, auto-retry, separate-by-type, hardware acceleration, default codec, fast presets, confirm-before-download/delete, and notification options. They are UI scaffolding for future releases, not working controls in 1.0.

## Not in 1.0

- Background/foreground-service downloads or WorkManager scheduling
- Download notifications
- Login/cookie-based extraction for private or age-gated content
- Playlist/channel/bulk-profile downloading
- DRM removal (not supported by design)
- Cloud sync or accounts
- iOS or desktop clients
