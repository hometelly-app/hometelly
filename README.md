<h1 align="center">HomeTelly</h1>
<p align="center"><strong>Live TV on Android TV and Google TV, the way a television should feel.</strong><br>
Bring your own authorised channels. Up and Down to change channel. A guide on the remote.</p>

> **Public beta: 0.4.0-beta.1.** Free and open source (Apache 2.0). No accounts, no advertising, no analytics or telemetry. Please read [KNOWN-ISSUES.md](KNOWN-ISSUES.md) before you start.

**HomeTelly does not include, provide, find or unlock any television content.** It plays the live channels from a source you supply and are entitled to use: a [Tunarr](https://tunarr.com) server or an M3U playlist.

## Features

- **Tunarr setup wizard.** Enter the server name or address, test the connection, and watch.
- **Any M3U playlist** of live channels, with an optional XMLTV guide from the playlist, from Tunarr, or from a URL you enter.
- **Full-screen live playback** of HLS and MPEG-TS streams.
- **Traditional channel surfing.** Up and Down (or Channel +/-), number entry, and a channel carousel.
- **Now and next** with descriptions, ratings, episode numbers, channel logos and programme artwork.
- **A scrolling programme guide** you can move through time with Left and Right.
- **Transparent overlays** so the picture stays visible.
- **Fast start.** The guide is cached on the TV in a compact index and loads in seconds after the first run.
- **Diagnostics** you can save to a file. Web, email and IP addresses are removed.
- **Private by design.** No account, no cloud service, no developer analytics or telemetry. Media3 platform diagnostics are turned off. Your source details stay on your TV. See [PRIVACY.md](PRIVACY.md).

## Requirements

| | |
|---|---|
| Device | Android TV or Google TV with a D-pad remote |
| Android | 8.0 (API 26) or newer |
| Network | The TV must reach your source. Plain HTTP on a home network is supported. |
| Source | A Tunarr server, or an M3U playlist of live channels |
| Video | **8-bit H.264** recommended. See [COMPATIBILITY.md](COMPATIBILITY.md). |

Tested on Chromecast with Google TV (HD), Android 14. Other devices are untested.

## Download and install

Releases are published on the [Releases page](https://github.com/hometelly-app/hometelly/releases). Each release has two files:

| File | Purpose |
|---|---|
| `HomeTelly-0.4.0-beta.1.apk` | The app |
| `SHA256SUMS.txt` | Its SHA-256 checksum |

Release APKs are signed with the HomeTelly release key. The certificate's SHA-256 fingerprint is:

```
d75894c879248f1e933c9cbba13a508975c9180abb10d65653c9830afd053501
```

Verify the checksum (and, optionally, the certificate), then sideload the APK. Step-by-step instructions are in [INSTALLATION.md](INSTALLATION.md). HomeTelly is not on the Google Play Store.

## Quick start

1. Install the APK on your TV ([INSTALLATION.md](INSTALLATION.md)).
2. Open HomeTelly. Choose **Tunarr** or **M3U Playlist**.
3. Enter your address, select **Test Connection**, then **Save and watch**.

Details for every kind of source are in [CONFIGURATION.md](CONFIGURATION.md).

## Remote control

| Key | Action |
|---|---|
| Up / Down, Channel +/- | Change channel |
| Number keys | Enter a channel number |
| OK or Right | Show programme information |
| Guide | Open the programme guide |
| Left (at live time) | Open the menu: Guide, Channels, Settings, Diagnostics |
| Back | Dismiss overlays and menus. At full screen, asks before exit. |

## Documentation

| | |
|---|---|
| [INSTALLATION.md](INSTALLATION.md) | Verify, sideload, update, uninstall, troubleshoot |
| [CONFIGURATION.md](CONFIGURATION.md) | Tunarr, M3U and XMLTV set-up |
| [COMPATIBILITY.md](COMPATIBILITY.md) | Supported devices and formats, Tunarr recommendations |
| [KNOWN-ISSUES.md](KNOWN-ISSUES.md) | What does not work yet |
| [PRIVACY.md](PRIVACY.md) | What is stored and what is contacted |
| [SECURITY.md](SECURITY.md) | Reporting a vulnerability, design notes |
| [SUPPORT.md](SUPPORT.md) | Getting help (GitHub Issues only) |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Building and contributing |
| [CHANGELOG.md](CHANGELOG.md), [RELEASE-NOTES.md](RELEASE-NOTES.md) | What changed |
| [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) | Open-source components |
| [TRADEMARKS.md](TRADEMARKS.md) | Use of the HomeTelly name and artwork |

## Building from source

Requires JDK 17 and the Android SDK (platform 36, build-tools 36.0.0).

```powershell
.\tools\Invoke-Gradle.ps1
```

Set `JAVA_HOME` and `ANDROID_HOME` first, or copy `tools\local-env.example.ps1` to `tools\local-env.ps1`. This runs the unit tests and builds a debug APK. `.\tools\Package-Release.ps1` builds the unsigned release APK. For 0.4.0-beta.1, repeated builds on the maintainer's toolchain (JDK 17.0.21, Gradle 9.3.1, AGP 9.1.1, build-tools 36.0.0) produce SHA-256 `dfa22a11130478487c171598e45b811c33c94fb638093f7c45d504fe66cdf160`. Other environments may differ. Builds you make yourself are signed with your own key and cannot update an official install. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

HomeTelly is licensed under the [Apache License, Version 2.0](LICENSE). Third-party components are listed in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md). The HomeTelly name and artwork are covered by [TRADEMARKS.md](TRADEMARKS.md).
