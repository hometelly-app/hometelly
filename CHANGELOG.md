# Changelog

Versions follow `major.minor.patch[-prerelease]`. The version code increases with every build that is shared.

## 0.4.0-beta.1 (version code 18), first public pre-release

Released under the Apache License 2.0. Signed with the HomeTelly release key (certificate SHA-256 `d75894c879248f1e933c9cbba13a508975c9180abb10d65653c9830afd053501`). Release APK SHA-256 `abb615033d03beecf7aa662757c8b43d4c083283f6e3d11d18ef165b44d6e521`.

First planned public beta. Not yet published.

### Security and privacy

- Media3 platform diagnostics reporting (Android `MediaMetricsManager`) is turned off. HomeTelly's own on-device Diagnostics screen is unchanged.
- Text and timestamp metadata removed from the app's PNG images. The images look the same.
- Privacy policy rewritten. Support and security reports go through GitHub only.

- Guava (a library pulled in by the video player) raised to 33.7.2-android to fix advisory GHSA-xxph-c9ww-hj94.
- Refuse redirects from HTTPS to plain HTTP for every request the app makes (playlist, guide, streams, segments). Plain HTTP sources entered directly, including private-network servers, are unaffected.
- XMLTV reader: external entities and external DTDs are never loaded; secure processing is requested where the parser supports it; a `DOCTYPE` is still accepted.
- Size limits: playlist 32 MiB, guide download 256 MiB, uncompressed guide 1 GiB, 500,000 programmes per guide. Guide text fields are length-limited.
- Diagnostics export removes web addresses, email addresses and IP addresses.
- Setup test notes passwords or tokens in an address (user information or query parameters such as `password` or `token`) and plain HTTP to public hosts.

### Reliability

- The programme index is flushed to storage before it replaces the previous one, and leftover partial downloads are removed at start.
- Diagnostics report frames rendered, skipped and dropped, codec errors, playback position and buffer. Separators in the report were fixed.

### Build

- Release build with signing from the maintainer's environment. Checksummed Gradle wrapper. Portable build scripts.

### Documentation

- Apache 2.0 `LICENSE` added. `TRADEMARKS.md` covers the name and artwork.

- README, installation, configuration, compatibility, privacy, security, support, contributing, known issues, third-party notices and issue templates.

### Unchanged

Tunarr and M3U setup, XMLTV guide, channel surfing, carousel, transparent overlays, guide cache, playback engine and the application ID `tv.home.live`.