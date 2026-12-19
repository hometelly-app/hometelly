# Contributing

Thanks for helping. HomeTelly is a small, television-first player and the scope is deliberately narrow.

## Scope

In scope: reliability, device compatibility, remote-control behaviour, guide handling, accessibility, security, documentation and tests.

Out of scope: bundled or discovered content, accounts, cloud services, advertising, analytics or telemetry, video on demand, recording, server-side transcoding or media management, and major visual redesigns. Please open an issue to discuss anything large before writing code.

## Ground rules

- **Never include private data** in issues, pull requests, tests or fixtures: playlist or server addresses, user names, passwords, IP addresses of your network, real channel lists, logs from your setup, or screenshots showing them. Use `example.invalid` and the documentation addresses `203.0.113.0/24`.
- Playback reliability comes before interface work. Do not change the playback engine, carousel, overlays or guide cache without evidence and a clear description of the effect on a real device.
- Keep changes small and focused. No unrelated refactoring.
- No new dependencies without discussion. State the licence of any dependency you propose.
- Do not add content sources, scraping or anything that finds or unlocks television content.

## Building and testing

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.0.0, Windows PowerShell (the scripts are PowerShell, the Gradle project is standard).

```powershell
$env:JAVA_HOME    = 'C:\Path\To\jdk-17'
$env:ANDROID_HOME = 'C:\Path\To\Android\Sdk'
.\tools\Invoke-Gradle.ps1                       # unit tests + debug APK, offline
.\tools\Invoke-Gradle.ps1 -Online               # allow dependency downloads
```

Run the full unit test suite before every pull request. Add a test for every behaviour change. Tests use synthetic fixtures only.

Release builds are made by the maintainer with an external signing key. `tools\Package-Release.ps1` builds an unsigned release APK for verification when no key is configured. Never commit keystores or passwords. The repository ignores common key file types, but check before you commit.

## Pull requests

1. Fork, branch from `main`.
2. Describe what changed and why, and how you tested it. Say which device you tried it on, if any.
3. Update `CHANGELOG.md` and any user documentation affected.
4. By submitting a pull request you confirm you wrote the change or have the right to submit it, and that it is licensed under the Apache License, Version 2.0 ([LICENSE](LICENSE)), as described in section 5 of that licence. Do not submit replacement branding or artwork without discussing it first (see [TRADEMARKS.md](TRADEMARKS.md)).

## Reporting issues

Use the issue templates. For security problems follow [SECURITY.md](SECURITY.md), not a public issue.
