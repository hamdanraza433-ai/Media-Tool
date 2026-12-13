# Changelog

All notable changes to MediaFlow Downloader & Studio are documented here.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html) for release names.

## [Unreleased]

### Added

- Brand system: master logo, transparent mark, app-icon exports, README header, social preview, and feature graphic.
- Documentation suite: architecture, features, installation, FAQ, privacy, and documentation index.
- Screenshot capture standards with a canonical naming scheme.
- Contributor Covenant code of conduct and a release-notes template.
- Richer issue forms with platform/device fields and a template chooser.

### Changed

- Redesigned the README with accurate capability tables, platform caveats, build instructions, privacy notes, roadmap, and credits.
- Expanded contribution and pull-request guidance.
- Reformatted the changelog to Keep a Changelog structure.

### Fixed

- Corrected documentation claims that did not match the implementation (notifications, settings wiring, format support, and background downloads).

## [1.0.0] - 2026-12-13

The first public, signed release.

### Added

- Downloader for YouTube, Instagram, TikTok, Facebook, X/Twitter, Pinterest, Reddit, and direct media links.
- Platform detection, URL normalization, and multi-strategy extractors with fallbacks.
- Video quality selection, audio-only extraction, image downloads, and carousel breakdowns.
- Concurrent download queue with live progress, speed, pause/resume, cancel, and HTTP range resume.
- Room-backed download history and a separate media Library.
- MediaStore output to `Movies/MediaDownloader`, `Music/MediaDownloader`, `Pictures/MediaDownloader`, and `Downloads/MediaDownloader`.
- Custom Storage Access Framework folder support.
- Share-sheet URL intake and clipboard detection.
- 22 video tools, including convert, compress, trim, merge, split, crop, rotate, reverse, speed, FPS/aspect, deshake, audio extraction/mute, GIF, animated WebP, frame extraction, contact sheet, subtitles, metadata, and batch.
- 28 audio tools, including convert, compress, edit, enhance, record, TTS/STT, tags/artwork, ringtone, analysis, Base64, comparison, duplicate detection, and batch.
- 22 image tools, including convert, compress, resize, crop, AI background removal, chroma key, background replacement, effects, upscaling, EXIF, PDF, Base64, duplicate detection, and batch.
- GIF and sticker studio with WhatsApp/Telegram 512 × 512 WebP and square GIF modes.
- Four mockup studios: WhatsApp, X/Twitter, news/newspaper, and Instagram/TikTok.
- Material 3 light/dark themes, optional dynamic colour, and five-tab navigation.
- In-app privacy policy, terms, and open-source licence dialogs.
- GitHub Actions CI running unit tests and a release build on Windows.

### Changed

- Release minification and resource shrinking are disabled to avoid release-only startup crashes.
- Cleartext traffic is disabled and legacy external-storage configuration was removed.
- Instagram URL handling now covers `/share/…`, `/s/…`, `/reels/`, and username-prefixed posts, with redirect resolution.
- Platform domain matching now requires exact domains or subdomains.
- Download IDs and HTTP range handling were made more robust.
- App data is excluded from Android cloud backup and device transfer.

### Fixed

- Release APK crash caused by R8 minification.
- Instagram opaque share links that did not resolve to a shortcode.
- Incorrect platform detection for lookalike domains.
- Download filename collisions and partial-range handling when servers ignore `Range`.

### Removed

- Scratch probe scripts and generated debug artifacts from version control.
- Legacy external-storage flags and cleartext networking.

### Known issues

- Downloads are process-scoped; they stop if Android kills the app. There is no foreground service or `WorkManager` job yet.
- Download notifications are not implemented despite the permission and Settings toggles.
- Most Settings switches persist but are not consumed by the download/processing pipeline.
- Instagram anonymous extraction is login-walled; stories and private content usually fail.
- The bundled FFmpeg build does not support H.265, VP9/VP8, WEBM output, OGG/Vorbis, or Opus. Those options are marked unsupported.
- The APK is universal (~55 MB); there are no per-ABI splits.
- Real device screenshots are not yet included in the repository.

[Unreleased]: https://github.com/hamdanraza433-ai/Media-Tool/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/hamdanraza433-ai/Media-Tool/releases/tag/v1.0.0
