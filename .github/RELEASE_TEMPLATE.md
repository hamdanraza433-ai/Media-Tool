# MediaFlow Downloader & Studio vX.Y.Z

<!-- Keep the first paragraph short; it is what people see in the release list. -->

One or two sentences describing the theme of this release.

## Highlights

- **Headline feature** — what changed and why it matters.
- **Improvement** — the user-visible benefit.
- **Fix** — the bug that no longer happens.

## Download

| | |
|---|---|
| APK | [`MediaFlow-Downloader.apk`](https://github.com/hamdanraza433-ai/Media-Tool/releases/download/vX.Y.Z/MediaFlow-Downloader.apk) |
| Size | ~XX MB |
| SHA-256 | `paste-the-hash-here` |
| Requirements | Android 7.0+ (API 24), universal APK |

Verify on Windows:

```powershell
Get-FileHash .\MediaFlow-Downloader.apk -Algorithm SHA256
```

Verify the signature with `apksigner verify --verbose`.

## What's new

### Downloader

- ...

### Media tools

- ...

### Mockups / UI

- ...

## Fixes

- ...

## Known issues

- Downloads are process-scoped; background/foreground-service downloads are not in this release.
- Instagram anonymous extraction is limited by upstream login walls.
- Other known limitations: see [docs/FEATURES.md](../docs/FEATURES.md).

## Upgrade notes

- This build is signed with the project release key. If you installed a build signed with another key, uninstall it first.
- App data is not backed up by Android; uninstalling removes history and preferences. Downloaded media remains in the gallery.

## Full changelog

[`vX.Y.Z`](https://github.com/hamdanraza433-ai/Media-Tool/compare/vPREVIOUS...vX.Y.Z)
