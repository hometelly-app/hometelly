# Configuring a source

HomeTelly needs one source: a Tunarr server or an M3U playlist. You can change it later under **Menu > Settings > Edit TV source**.

Examples below use reserved example addresses. Replace them with your own and never post your real ones.

## Tunarr

1. Choose **Tunarr**.
2. Enter the server's host name, IP address, or full URL.

| You type | HomeTelly uses |
|---|---|
| `tunarr` or `203.0.113.10` | `http://<host>:8000/api/channels.m3u` (port 8000 assumed) |
| `203.0.113.10:8080` | `http://203.0.113.10:8080/api/channels.m3u` |
| `https://tv.example.invalid/tunarr` | `https://tv.example.invalid/tunarr/api/channels.m3u` |

The guide is read from `<server>/api/xmltv.xml` automatically.

3. Select **Test Connection**. It reports the channel count and whether the guide matches your channels.
4. Select **Save and watch**.

Before you rely on it, read the video recommendations in [COMPATIBILITY.md](COMPATIBILITY.md): use 8-bit H.264.

## M3U playlist

1. Choose **M3U Playlist**.
2. Enter the playlist URL (`http://` or `https://`).

The playlist must list **channels**, one entry per channel, not a single video. HomeTelly reads these standard attributes from each `#EXTINF` line:

| Attribute | Used for |
|---|---|
| `tvg-id` (or `channel-id`) | Matching the channel to the guide |
| `tvg-chno` (or `channel-number`) | Channel number for number entry and sorting |
| `tvg-name` | Name when the line has none |
| `tvg-logo` | Channel logo |
| `group-title` | Group |

If the playlist header names a guide (`x-tvg-url` or `url-tvg`), HomeTelly uses it automatically.

## XMLTV guide

- Automatic: from Tunarr, or from the playlist header as above.
- Manual: **Advanced settings > Guide URL** to set an address. **Guide off** turns the guide off. Clear the field to return to automatic.
- Format: standard XMLTV. Plain `.xml` and gzip-compressed files both work. A `<!DOCTYPE tv SYSTEM "xmltv.dtd">` header is accepted and the DTD is never fetched.
- Matching: the `channel` attribute of each `<programme>` must equal the playlist's `tvg-id`. "No matching IDs" means they differ.
- Times need a UTC offset (for example `20261102183000 +1000`). Without one, UTC is assumed.
- Limits: guides larger than 256 MiB compressed or 1 GiB uncompressed, or with more than 500,000 programmes, are rejected. Playlists above 32 MiB are rejected.
- Refresh: about every 30 minutes while the app is open, and the last good guide is kept if a refresh fails.

## Addresses, passwords and HTTPS

- Plain `http://` addresses work, including on a private network. This is how most home servers are reached.
- If a secure `https://` address redirects to a plain `http://` address, HomeTelly **refuses to follow it**. Fix the redirect on the server (see [COMPATIBILITY.md](COMPATIBILITY.md)), or enter the final address directly.
- A password or token in the address (`user:pass@host`, or `?password=...`) is stored on the TV **without encryption**. Setup shows a note when it sees one. Prefer sources that do not need it.

## Settings

| Setting | Options |
|---|---|
| Buffer | Fast, Balanced, Stable. Try Stable for stuttering. |
| Delivery | Auto, HLS, MPEG-TS. Auto detects from the stream. |
| Banner | 3, 6, 9 or 12 seconds |
| Recovery | Automatic retry on playback errors, on or off |
| Logos, Artwork | On or off |
