# Security

## Reporting a vulnerability

Please report security problems privately, not in public issues. Use GitHub's private vulnerability reporting for this repository: <https://github.com/hometelly-app/hometelly/security/advisories/new> ("Security" tab, "Report a vulnerability"). Include the version, device and steps. Do not include your playlist or server addresses, passwords or tokens.

There is no security email address. The address `maintainers@hometelly.invalid` that appears in this repository's Git history is a placeholder that cannot receive mail.

You will get an acknowledgement as soon as the maintainer can, and credit in the release notes if you want it. There is no bug bounty.

## Supported versions

Only the latest beta release is supported.

## Design notes

- The app asks for two permissions: `INTERNET` and `ACCESS_NETWORK_STATE` (added by the Media3 player library). It has two exported components: the launcher activity, and the AndroidX profile-installer receiver, which requires the `DUMP` permission and so can only be called by the system or `adb shell`.
- Plain HTTP is allowed on purpose so that home servers work. Use HTTPS where your source offers it. The setup screen warns when a password is embedded in an address.
- Source addresses are stored in the app's private storage without encryption. Android backup is off.
- Playlists and guides are untrusted input. Downloads and parsed fields have size limits. XMLTV parsing never loads external entities or external DTDs and uses secure processing where the parser supports it.
- A redirect from HTTPS to plain HTTP is refused for playlist, guide, stream and segment requests. Plain HTTP addresses you enter yourself are allowed.
- Diagnostics exports have web addresses, email addresses and IP addresses removed.
- Media3 platform diagnostics reporting is turned off. The app contains no analytics or telemetry SDK.
- The app does not scan networks or discover servers.

## Release integrity

Each release has a `SHA256SUMS.txt` file with the APK's SHA-256. Every official release is signed with the HomeTelly release key:

- Certificate: `CN=HomeTelly, O=HomeTelly`
- Certificate SHA-256: `d75894c879248f1e933c9cbba13a508975c9180abb10d65653c9830afd053501`

Check both before installing (see [INSTALLATION.md](INSTALLATION.md)). An APK signed with any other certificate is not an official HomeTelly release.

## Known limitations

- A malicious playlist can direct the app to contact other hosts.
- A password inside a source address is stored unencrypted.
- HTTP traffic is not encrypted.
