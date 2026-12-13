# Screenshots

This directory holds **real MediaFlow screenshots** captured from an Android device or emulator. Mockups, recreated HTML, and AI-generated UI images are not accepted here — they misrepresent the product.

## Capture set

Use the canonical filenames below so the README and docs can link to them without churn.

| File | Screen | What to show |
|---|---|---|
| `01-home.png` | Home | URL field, detected platform, paste/analyze actions |
| `02-analyze.png` | Home | A resolved link with the format/quality picker visible |
| `03-downloader.png` | Downloader | Active downloads with progress, speed, pause controls |
| `04-library.png` | Library | Downloaded media grid with filters |
| `05-video-tools.png` | Tools → Videos | Tool categories and a few tool cards |
| `06-audio-tools.png` | Tools → Audio | Tool categories and waveform/processing UI |
| `07-image-tools.png` | Tools → Images | Tool categories and background-removal entry |
| `08-stickers.png` | Tools → Stickers | GIF/sticker generator controls |
| `09-mockups.png` | Tools → Fake Image Gen | WhatsApp/X/news/social studio tabs |
| `10-settings.png` | Settings | Appearance, storage, and privacy sections |

Optional extras: `11-about.png`, `12-dark-theme.png`, `13-tablet.png`.

## Capture rules

- Use a clean install of the latest release, **not** a debug build with development banners.
- Use demo content that you own or that is explicitly licensed for screenshots. Do not show other people's private media, phone numbers, email addresses, or account names.
- Prefer the default dark theme for consistency. Capture one light-theme shot if it helps.
- Use a 1080 × 2400-class phone at 100% scale, or a 1440 × 2560 device. Crop the status bar only if it contains personal information.
- Export PNG. Do not apply heavy filters or add fake UI elements.
- Keep file size reasonable (< 1.5 MB each) with `pngquant` or Squoosh if needed.
- Redact anything sensitive before committing.

## How to capture

With Android platform tools installed:

```powershell
# Phone connected over USB with debugging enabled
adb devices
adb exec-out screencap -p > screenshots/01-home.png
```

Or use the device's built-in screenshot button and pull the file:

```powershell
adb pull /sdcard/Pictures/Screenshots/MediaFlow.png screenshots/01-home.png
```

`$env:ANDROID_HOME\platform-tools\adb.exe` is the usual location on Windows if `adb` is not on `PATH`.

## Naming and alt text

- Lowercase, zero-padded numbers, hyphenated names.
- Describe the screen, not the file: `01-home.png`, not `Screenshot_2026-12-14.png`.
- When embedding in Markdown, always write descriptive alt text:

```markdown
![MediaFlow home screen with a resolved video and quality picker](screenshots/02-analyze.png)
```

## Status

The capture set is **pending**. This repository does not currently include device screenshots because the build environment used for the recent release had no attached device or emulator. Add the files above from a real device, then link them from the README.
