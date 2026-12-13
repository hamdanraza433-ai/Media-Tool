# Privacy Policy

**Last updated: 14 December 2026**

MediaFlow Downloader & Studio is a local Android application. It has no accounts, no advertising SDKs, no analytics, no crash reporting, and no server operated by the project. This document explains exactly what stays on your device and what leaves it when you ask the app to fetch a link.

The summary used inside the app is intentionally short; this document is the complete version.

## 1. What we collect

**Nothing.** The project does not collect, transmit, sell, or share personal data, device identifiers, media links, download history, files, or usage telemetry. There is no sign-in and no cloud sync.

## 2. What is stored on your device

| Data | Where | Why | How to remove it |
|---|---|---|---|
| Download history (URL, title, platform, quality, size, status, timestamps) | Room database, app-private storage | Show the Downloader and Library screens | Settings → Clear history |
| Preferences (theme, storage folder, toggles) | `SharedPreferences` | Remember your choices | Clear app data or uninstall |
| Saved news mockup drafts | `SharedPreferences` (`fakegen_news_presets`) | Reload a mockup | Delete drafts in the studio, clear app data |
| Temporary download/transcode files | App cache | Streaming, muxing, conversion | Settings → Clear cache, or app cleanup |
| Finished media | `Movies/MediaDownloader`, `Music/MediaDownloader`, `Pictures/MediaDownloader`, `Downloads/MediaDownloader`, or your chosen SAF folder | Your files | Delete from the app, gallery, or a file manager |
| Diagnostics written with `android.util.Log` | Android log buffer | Debugging | Cleared by the system on reboot; not uploaded anywhere |

Android cloud backup and device-to-device transfer are **disabled** for all app data (`allowBackup=false` plus explicit exclusions for shared preferences, databases, and files). Uninstalling the app removes its private database, preferences, and cache. Media already written to shared collections remains until you delete it.

## 3. When data leaves your device

The app contacts the internet only to resolve a link you provide and to download the media you request. It does not send your history, preferences, or files to the project.

### Platform endpoints

Depending on the URL, requests may go to:

| Purpose | Hosts |
|---|---|
| YouTube analysis and media | `youtube.com` (InnerTube player), `img.youtube.com`, `googlevideo.com` CDN |
| YouTube fallbacks | `pipedapi.tokhmi.xyz`, `api.piped.private.coffee`, `piped-api.lunar.icu`, `inv.nadeko.net`, `invidious.nerdvpn.de`, `invidious.tiekoetter.com` |
| Instagram | `instagram.com`, `api.instagram.com`, `cdninstagram.com`, `fbcdn.net` |
| TikTok | `tiktok.com` (oEmbed), `tikwm.com`, `tikmate.app` |
| X / Twitter | `cdn.syndication.twimg.com`, `api.fxtwitter.com`, `api.vxtwitter.com`, `api.fixupx.com`, `video.twimg.com`, `pbs.twimg.com` |
| Facebook | `facebook.com`, `fb.watch`, `fbcdn.net` |
| Pinterest | `pinterest.com`, `pinimg.com` |
| Reddit | `reddit.com` (public `.json`), `redd.it`, media CDNs |
| Direct links | The host in the URL you supplied |

These third parties receive the request URL, your IP address, and the HTTP headers sent by the app (a browser-like user agent, `Accept`, and `Accept-Language`; Reddit also receives a descriptive app user agent). Their handling of that information is governed by their own privacy policies. Some are community-run mirrors and may be unavailable or change ownership.

### DNS fallback

The app first uses the system DNS resolver. If resolution fails (for example, a blocked CDN), it may query:

- Google Public DNS over HTTPS: `https://8.8.8.8/resolve`, `https://8.8.4.4/resolve`
- Cloudflare DNS over HTTPS: `https://1.1.1.1/dns-query`

Those queries disclose the hostname being resolved to Google or Cloudflare. A small static IP fallback table is built in for a few X/Twitter CDN hosts. This fallback exists because some ISPs block those domains.

### What is never sent

- No account credentials, because there are none.
- No analytics events, device fingerprint, advertising ID, or crash reports.
- No contents of your gallery, microphone, or files unless you explicitly select them for a tool.
- No download history or saved drafts.

## 4. Permissions

| Permission | When it is used | Required? |
|---|---|---|
| `INTERNET` | Resolving links and downloading media | Yes for downloads |
| `ACCESS_NETWORK_STATE` | Network availability checks | Yes |
| `POST_NOTIFICATIONS` | Requested on Android 13+ for future download notifications | Optional |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Declared for a future foreground download service; not currently started | No |
| `RECORD_AUDIO` | Voice/audio recorder and speech tools | Optional |
| `WRITE_EXTERNAL_STORAGE` (max API 28) | Saving to shared storage on Android 9 and below | Only on old Android |
| `READ_EXTERNAL_STORAGE` (max API 32) | Reading media you select on older Android | Only on old Android |

The app uses the Storage Access Framework for custom folders. It keeps the URI permission you grant so it can write to that folder later. You can revoke it by choosing another folder or clearing the grant in Android settings.

## 5. On-device processing

Video, audio, image, sticker, and mockup processing runs on your device using FFmpeg, Android `MediaCodec`/`MediaMuxer`, ML Kit selfie segmentation, `ExifInterface`, and Android Canvas. The AI background remover uses the bundled ML Kit selfie-segmentation model; no image is uploaded to a segmentation service.

Two system features can involve a vendor service:

- **Text-to-speech** uses the TTS engine installed on your device.
- **Speech-to-text** uses Android's `SpeechRecognizer`. Depending on the device and language pack, recognition may run on-device or through the device vendor's speech service, which could use the network.

MediaFlow does not receive or store audio from those system services. Review your device vendor's privacy settings if you need on-device-only recognition.

## 6. Files and sharing

- Finished files are written to Android `MediaStore` or a folder you choose, so other gallery/media apps can see them by design.
- Sharing uses Android's share sheet and `FileProvider`; the receiving app gets access only to the file you share.
- Clipboard detection reads clipboard text while the Home screen is active to find a URL. It does not store or transmit the clipboard contents.

## 7. Security

- Cleartext HTTP traffic is disabled (`usesCleartextTraffic=false`); network requests use HTTPS.
- No API keys, passwords, or signing material are stored in the app or repository.
- Release builds are signed; `keystore.properties` and keystores are excluded from version control.
- App data is excluded from Android backup.
- Logcat entries may include URLs for troubleshooting; they remain on the device and are not uploaded.

No method of transmission or storage is perfectly secure. Use the app on a trusted device and network, and avoid downloading content you do not have the right to access.

## 8. Children

MediaFlow is a general-purpose media utility, not directed at children under 13. It does not knowingly collect personal information from anyone.

## 9. Your responsibilities

MediaFlow does not host media. It fetches content from the platform you point it at. You are responsible for complying with copyright law and each platform's terms of service. Do not use the app to redistribute content you do not own or have permission to use.

## 10. Changes

Material changes to this policy will be reflected in this file and in the in-app privacy dialog, with an updated date. Because the app collects nothing, changes are expected to be limited to new integrations or permissions.

## 11. Contact

For privacy questions, open a regular GitHub issue that contains no sensitive information:

https://github.com/hamdanraza433-ai/Media-Tool/issues

For a security-sensitive report, use the private advisory flow described in [SECURITY.md](../SECURITY.md).
