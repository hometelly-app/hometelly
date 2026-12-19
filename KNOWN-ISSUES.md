# Known issues

Status for 0.4.0-beta.1.

## Playback

- **Frozen picture with sound on 10-bit H.264 streams.** If your source delivers H.264 High 10 (10-bit) video, a Chromecast with Google TV (HD) can show a frozen picture while the sound continues, and HomeTelly shows no error. In one reproduced case a Tunarr 2026.12.0 channel using the original transcoding backend produced 10-bit video despite an 8-bit setting. Switching it to the ErsatzTV next backend and restarting the streaming session fixed it. Use 8-bit H.264. See [COMPATIBILITY.md](COMPATIBILITY.md).
- HomeTelly does not yet detect or warn about unsupported video profiles.
- A successful **Test Connection** does not check that video decodes.
- Other frozen-video reports are not assumed to share that cause. Please report them.

## Compatibility

- Tested on Chromecast with Google TV (HD), Android 14, only. Other Android TV and Google TV devices are untested. Reports from other devices are welcome.
- Only HLS and MPEG-TS live streams are supported. There is no video on demand.
- Unusual playlist layouts may not parse. Report examples with the addresses removed.
- If a secure address redirects to plain HTTP, HomeTelly refuses it by design. Enter the final address or fix the server.
- Programme artwork and channel logos are loaded by an image library that does not apply the HTTPS-to-HTTP redirect rule. This affects pictures only.

## Security and privacy

- A password or token written in a source address is stored without encryption on the TV.
- Plain HTTP sources are allowed and are not encrypted in transit.

## Installing over test builds

- Official releases cannot be installed over a pre-release or self-built HomeTelly, because those use a different signing key. Uninstall the other build first, which removes its settings. See [INSTALLATION.md](INSTALLATION.md).

## Interface

- Remote control only. Touch and mouse are not designed for.
- Landscape only.
- No in-app list of open-source notices. They are in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## Developer notes

- Six Android lint findings in the remote-control key handler are accepted for this beta and recorded in `app/mobile/lint-baseline.xml`. One concerns predictive Back gestures on Android 16 and later. The other five are restricted-API warnings on the standard key-dispatch method. Remote-control behaviour is not affected on tested devices. They will be reviewed after the beta.

## Not included

No content, recording, timers, video on demand, accounts or casting.