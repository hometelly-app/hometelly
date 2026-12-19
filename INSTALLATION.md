# Installing HomeTelly

HomeTelly is installed by sideloading. It is not on the Google Play Store.

From the [Releases page](https://github.com/hometelly-app/hometelly/releases), download both files:

- `HomeTelly-0.4.0-beta.1.apk`
- `SHA256SUMS.txt`

## 1. Check the download

On Windows PowerShell, in the folder with both files:

```powershell
Get-FileHash .\HomeTelly-0.4.0-beta.1.apk -Algorithm SHA256
Get-Content .\SHA256SUMS.txt
```

The two values must match:

```
abb615033d03beecf7aa662757c8b43d4c083283f6e3d11d18ef165b44d6e521  HomeTelly-0.4.0-beta.1.apk
```

If they do not, do not install the file.

### Optional: check the signing certificate

With `apksigner` from the Android SDK build-tools:

```powershell
apksigner verify --print-certs .\HomeTelly-0.4.0-beta.1.apk
```

Expected output includes `Verifies` and:

```
Signer #1 certificate DN: CN=HomeTelly, O=HomeTelly
Signer #1 certificate SHA-256 digest: d75894c879248f1e933c9cbba13a508975c9180abb10d65653c9830afd053501
```

Every official HomeTelly release is signed with this certificate.

## 2. Install on the TV

### Option A: adb over the network (recommended)

1. On the TV open **Settings > System > About** and press OK on **Android TV OS build** seven times to enable developer options.
2. Open **Settings > System > Developer options** and enable **USB debugging** (or **Wireless debugging**).
3. Find the TV's address under **Settings > Network**.
4. On your computer, with Android Platform Tools installed:

```powershell
adb connect <tv-address>:5555
adb install .\HomeTelly-0.4.0-beta.1.apk
```

Accept the debugging prompt on the TV the first time.

### Option B: a file manager on the TV

1. Copy the APK to a USB drive or a cloud folder reachable from the TV.
2. Install a file manager app from the TV's app store, open the APK and allow **Install unknown apps** for that file manager when asked.

## 3. First start

1. Open HomeTelly from the launcher. Choose **Tunarr** or **M3U Playlist**.
2. Enter the address. For Tunarr a hostname or IP is enough (port 8000 is assumed). For M3U enter the full playlist URL.
3. Select **Test Connection**. Check the channel count and guide status.
4. Select **Save and watch**.

The first guide load can take longer while HomeTelly builds its guide index. Later starts are fast. A successful test does not prove every channel will decode, so try several channels.

## Updating

Install the new APK over the old one. Settings and caches are kept, because every official release is signed with the same key:

```powershell
adb install -r .\HomeTelly-<new-version>.apk
```

### If you have a build that is not an official release

A build you made yourself, or any pre-release test build, is signed with a different key. Android refuses to install an official release over it ("signatures do not match", or `INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Uninstall the other build first. **This deletes HomeTelly's settings and caches on that TV**, so note your source address before you start. Then install the official APK and set up the source again.

## Uninstalling

**Settings > Apps > HomeTelly > Uninstall.** This removes the app's settings, cached playlist and guide, and cached images.

## Troubleshooting

| Symptom | Things to check |
|---|---|
| "Playlist failed" on test | The address is reachable from the TV (not only from your computer). Use a channel list, not a single video URL. For Tunarr check the port. |
| Channels load but there is no guide | The playlist may not name a guide. Open Settings > Edit TV source > Advanced and enter a guide URL, or choose Guide off. |
| Guide says "No matching IDs" | The guide's channel IDs do not match the playlist's `tvg-id` values. |
| A secure address stops working | HomeTelly refuses a redirect from `https://` to `http://`. Enter the final address directly, or fix the server's redirect. |
| A channel shows a frozen picture with sound | Check that the stream is 8-bit H.264 ([COMPATIBILITY.md](COMPATIBILITY.md)). Then see [KNOWN-ISSUES.md](KNOWN-ISSUES.md) and save Diagnostics (see [SUPPORT.md](SUPPORT.md)). Settings > Delivery can be switched between Auto, HLS and MPEG-TS. |
| Slow or stuttering start | Settings > Buffer: try Stable. |
| "Install blocked" | Allow installs from the app you used to open the APK. |
| "App not installed" or a signature error | See "If you have a build that is not an official release" above. |
