# Privacy

HomeTelly is a player for live TV sources you configure yourself. It has no accounts, no advertising, and no analytics or telemetry operated by the developer. **HomeTelly does not send any data to the developer.** The developer runs no server that the app connects to.

This policy applies to HomeTelly 0.4.0-beta.1 and later.

## What the app connects to

HomeTelly connects only to addresses that come from you or from the sources you configure:

- The Tunarr server or M3U playlist address you enter.
- The programme guide (XMLTV) address: from Tunarr, from the playlist, or one you enter.
- The stream and video-segment addresses listed in your playlist.
- The channel logo and programme artwork addresses listed in your playlist and guide.

If your playlist or guide refers to other hosts, HomeTelly connects to them when it needs them. Every host it connects to can see your TV's IP address and what is requested. Use only sources you trust.

HomeTelly refuses to follow a redirect from a secure `https://` address to a plain `http://` address for playlists, guides and streams. Plain `http://` addresses that you enter yourself, including servers on your home network, are allowed, because many home servers (including Tunarr) do not use HTTPS. Traffic over plain HTTP is not encrypted and can be read by anyone on the network path. Logo and artwork downloads are handled by a separate image library to which this redirect rule does not apply.

## What is stored on the TV

Everything below is kept in HomeTelly's private app storage on the TV. None of it is sent to the developer.

| Data | Purpose |
|---|---|
| Your source configuration: source type, Tunarr or playlist address, optional playlist and guide overrides, and whether the guide is turned off | To reconnect on start |
| The resolved playlist and guide addresses (after any redirects) | To reuse cached copies |
| A copy of the last playlist and guide downloaded, and a compact programme index built from the guide | Fast start and offline viewing |
| Channel logos and programme artwork, cached by the image library in the app's cache folder | So images do not download repeatedly |
| Your settings (buffer, delivery, banner time, recovery, logos and artwork switches) | Your preferences |
| The last channel you watched | To resume it |

**Passwords and tokens.** If you put a user name, password or access token in an address (for example `http://user:password@host/...` or `...?token=...`), it is stored **as part of that address, without encryption**. Android's app sandbox keeps it from other apps, but someone with root access to the TV, or with physical access to a debuggable build, could read it. The setup screen shows a note when it sees one. Prefer sources that do not need credentials in the address. Cached playlist files may also contain any tokens your server writes into channel addresses.

Android backup is turned off for HomeTelly. **Uninstalling the app deletes all of this.** *Settings > Apps > HomeTelly > Clear storage* also deletes it, and *Clear cache* removes the cached logos and artwork.

## Diagnostics in HomeTelly

The **Diagnostics** screen shows technical information about playback and the guide. When you choose **save**, HomeTelly writes it to a text file in the location you pick. It contains:

- The app version, TV model and Android version.
- Channel and programme counts, and guide cache timing.
- The stream type, codecs, decoder name, resolution and frame counters.
- Timings and error class names.

Web addresses, email addresses and IP addresses are removed before the file is written. **The file stays on your device unless you share it.** Read it before you attach it to an issue.

## Media3 platform diagnostics: turned off

HomeTelly plays video with Android's Media3 library. By default, Media3 reports playback events and performance data to Android's media metrics service (`MediaMetricsManager`) on Android 12 and later. Google may collect that data if usage and diagnostics sharing is turned on for the device. **HomeTelly turns this reporting off** (`setUsePlatformDiagnostics(false)`), so the player does not send playback sessions to that service.

## What is outside HomeTelly's control

Your TV's operating system and its vendor services run independently of HomeTelly. Depending on your device and its settings, Android, Google TV or the device maker may collect diagnostics, crash reports, app usage statistics or network information about all apps, HomeTelly included. HomeTelly cannot see or control this. Review your device's privacy and *Usage & diagnostics* settings to manage it.

The servers you connect to (Tunarr, playlist providers, guide providers, and image and stream hosts) have their own logging and privacy practices.

## Children

HomeTelly provides no content of its own. What your sources show is your responsibility.

## Questions and changes

Ask questions in the project's GitHub Issues: <https://github.com/hometelly-app/hometelly/issues>. Never post your addresses, passwords or tokens there. Changes to this policy are listed in [CHANGELOG.md](CHANGELOG.md).
