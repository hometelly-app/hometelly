# HomeTelly 0.4.0-beta.1

First public beta of HomeTelly for Android TV and Google TV. Package `tv.home.live`, version code 18. Free and open source under the [Apache License 2.0](LICENSE).

HomeTelly plays live channels from a source you supply: a Tunarr server or an M3U playlist, with an optional XMLTV guide. It includes no content.

## Files

| File | SHA-256 |
|---|---|
| `HomeTelly-0.4.0-beta.1.apk` | `abb615033d03beecf7aa662757c8b43d4c083283f6e3d11d18ef165b44d6e521` |
| `SHA256SUMS.txt` | Checksum list for the APK |

Signing certificate: `CN=HomeTelly, O=HomeTelly`, SHA-256 `d75894c879248f1e933c9cbba13a508975c9180abb10d65653c9830afd053501`. Signature schemes v2 and v3.

## Highlights

- Tunarr setup wizard and generic M3U playlists, with an XMLTV programme guide.
- Full-screen live HLS and MPEG-TS playback with traditional Up/Down channel surfing, number entry and a channel carousel.
- Now and next information, descriptions, ratings, episode numbers, channel logos and programme artwork.
- A scrolling programme guide and transparent overlays.
- A cached guide index for a fast start.
- On-device Diagnostics with addresses removed.
- No account, no advertising, no developer analytics or telemetry.

## Changes since the private 0.3.x builds

- **Privacy:** Media3 platform diagnostics reporting to Android is turned off. See [PRIVACY.md](PRIVACY.md).
- **Security:** Guava, a library used by the video player, was raised to 33.7.2-android to fix advisory GHSA-xxph-c9ww-hj94.
- **Security:** a secure (HTTPS) address that redirects to plain HTTP is refused. Plain HTTP addresses you enter, including on a private network, still work.
- **Security:** the XMLTV reader never loads external entities or external DTDs.
- **Reliability:** playlists and guides have size limits (playlist 32 MiB, guide 256 MiB download and 1 GiB uncompressed, 500,000 programmes). Very long guide text is shortened.
- **Reliability:** interrupted downloads are cleaned up at start, and the guide index is flushed to storage before it replaces the previous one.
- **Setup:** a note is shown when an address contains a password or token, or uses plain HTTP over the internet. Nothing is blocked.
- **Diagnostics:** the saved file removes web, email and IP addresses. It also reports frames rendered and dropped, codec errors and playback position.

## Before you start

- Use **8-bit H.264** streams. 10-bit H.264 can show a frozen picture with sound on some devices. See [COMPATIBILITY.md](COMPATIBILITY.md).
- Tested on Chromecast with Google TV (HD), Android 14. Other devices are untested.
- A password or token in a source address is stored on the TV without encryption.
- If you have a pre-release or self-built HomeTelly installed, uninstall it first. See [INSTALLATION.md](INSTALLATION.md).

## Install

Verify the SHA-256 (and optionally the certificate), then sideload. See [INSTALLATION.md](INSTALLATION.md).

## Known issues

See [KNOWN-ISSUES.md](KNOWN-ISSUES.md).

## Feedback

Use [GitHub Issues](https://github.com/hometelly-app/hometelly/issues) with the templates. Never include your addresses, passwords or tokens. Report security problems privately as described in [SECURITY.md](SECURITY.md).
