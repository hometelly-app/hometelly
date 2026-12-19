# Compatibility

## Supported devices

| Device | Status |
|---|---|
| Chromecast with Google TV (HD), Android 14 | Developed and checked by the maintainer. Two units. |
| Other Android TV and Google TV devices, Android 8.0+ | Expected to work. **Untested.** |
| Phones, tablets, Fire TV, other platforms | Not supported. The app needs the Android TV (leanback) launcher. |

## Supported formats

| | Supported | Notes |
|---|---|---|
| Delivery | HLS (`.m3u8`), MPEG-TS | Detected automatically. Override under Settings > Delivery. |
| Video | H.264 / AVC, 8-bit, 4:2:0 | **Recommended.** Plays on every device that decodes H.264 in hardware. |
| Video | HEVC, MPEG-2 | Depends on the device. Untested. |
| Video | 10-bit H.264, High 4:2:2, High 4:4:4 | **Not recommended.** Hardware decoders often cannot show them. See below. |
| Audio | AAC, AC-3 and others the device decodes | |
| Playlist | M3U / M3U8 channel lists | One entry per channel. |
| Guide | XMLTV, plain or gzip | |
| Not supported | Video on demand, recording, DRM-protected streams, other container formats | |

## Recommended stream format: 8-bit H.264

For the widest support, have your source deliver **H.264 (AVC), 8-bit, 4:2:0** video (`yuv420p`), with AAC or AC-3 audio, as HLS or MPEG-TS.

| Setting | Recommended |
|---|---|
| Video codec | H.264 / AVC |
| Profile | High, Main or Baseline (not High 10, High 4:2:2 or High 4:4:4) |
| Bit depth | 8 bits per sample |
| Pixel format | `yuv420p` |
| Scan | Progressive. Deinterlace in the source if you can. |

Many Android TV devices decode H.264 in hardware, and hardware decoders often support only 8-bit profiles. A 10-bit H.264 stream can play fine on a computer and still fail on a TV box.

## Known case: frozen picture with sound (10-bit H.264)

**Symptom:** the picture freezes (or never moves) while the sound keeps playing. HomeTelly shows no error.

**Confirmed cause in one reproduced case:** a Tunarr 2026.12.0 channel using the *original* transcoding backend produced H.264 **High 10, `yuv420p10le`** video even though the transcode profile was set to 8-bit. The stream played in VLC but froze on a Chromecast with Google TV (HD). Switching that channel to the **ErsatzTV next v0.2.11** backend and restarting its streaming session produced H.264 **High, `yuv420p`, 8-bit**. Playback then worked without any change to HomeTelly.

Other frozen-video reports have not been confirmed to have the same cause. If yours is different, please open a playback issue.

### Check your stream

With FFprobe (from FFmpeg), run it against a short capture of the stream. Do not post the address.

```powershell
ffprobe -hide_banner -v error -select_streams v:0 -show_entries stream=codec_name,profile,pix_fmt,bits_per_raw_sample,width,height,field_order -of default=nw=1 capture.ts
```

Good: `codec_name=h264`, `profile=High` (or Main), `pix_fmt=yuv420p`.
Problem: `profile=High 10`, `pix_fmt=yuv420p10le`, or `bits_per_raw_sample=10`.

HomeTelly's Diagnostics file also shows the video codec string. For H.264, `avc1.64…` is High (8-bit) and `avc1.6E…` is High 10.

## Tunarr recommendations

1. For each channel, use a transcode configuration that outputs 8-bit H.264 (High or Main profile, `yuv420p`), progressive.
2. If a channel shows frozen video with sound, check it with FFprobe. If it is 10-bit, change the channel to the **ErsatzTV next** transcoding backend with an 8-bit H.264 profile.
3. **Restart the channel's streaming session** (or the server) after changing settings. A running session can keep serving the old stream.
4. Re-run FFprobe on a fresh capture and confirm `High` and `yuv420p`.
5. Serve the channel list over a single scheme. If you publish Tunarr behind an HTTPS reverse proxy, make sure it does not redirect to `http://`. HomeTelly refuses HTTPS-to-HTTP redirects.
6. Keep Tunarr and your reverse proxy on your private network unless you add authentication. HomeTelly sends no credentials of its own.

Backend names and menus change between Tunarr releases. The point is the same: make the output 8-bit.

## Other notes

- A successful **Test Connection** only checks the playlist and guide. It does not check that video decodes.
- HomeTelly does not yet warn about unsupported video profiles.
- If you see a different playback problem, open a "Playback and codec compatibility" issue and include the Diagnostics file and the FFprobe result (with addresses removed).
