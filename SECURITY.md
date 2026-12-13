# Security Policy

## Supported versions

Security fixes are prioritized for the latest published release (`1.0.x`) and the current `main` branch. Older builds may not receive fixes.

## Reporting a vulnerability

**Do not publish vulnerability details in a public issue, discussion, or pull request.**

Report privately through GitHub Security Advisories:

https://github.com/hamdanraza433-ai/Media-Tool/security/advisories/new

Include:

- affected component and app version
- Android version and device/ABI if relevant
- reproduction steps or a minimal proof of concept
- expected vs. actual behaviour
- logs or screenshots that do not expose credentials, cookies, or private media
- whether the issue requires a malicious URL, a malicious file, or physical access

You will receive an acknowledgement through the advisory thread. Please allow time to reproduce and prepare a fix before public disclosure. Credit can be included in the advisory and release notes if you want it.

## Scope

Security fixes are prioritized for:

- Android application code and exported components
- URL parsing, redirects, and content extraction
- Download, file naming, and storage handling (`MediaStore`, SAF, `FileProvider`)
- Clipboard, share intents, and permission handling
- FFmpeg invocation and media parsing
- Build configuration, signing, and GitHub Actions

Out of scope:

- Platforms blocking anonymous extraction, or content that requires a login
- DRM circumvention requests
- Vulnerabilities in third-party mirror services that the app contacts
- Issues that require a rooted device or a modified APK
- Social engineering or physical access

## Safe harbour

Good-faith security research that follows this policy will not be pursued or reported. Do not access, modify, or exfiltrate other people’s data, and do not run denial-of-service tests against third-party services.

## Secrets

No API keys, passwords, cookies, or signing keystores should be committed to this repository. Release signing reads `keystore.properties` locally; the file and `*.jks`/`*.keystore` are ignored by Git. If you believe a secret was exposed, report it privately and rotate it immediately.

## Dependency and platform risk

The app relies on public platform endpoints and community mirrors (Piped, Invidious, tikwm, tikmate, fxtwitter, vxtwitter, fixupx). Their availability and trustworthiness can change independently of this project. The app does not send credentials to them, but their responses are parsed as untrusted input.
