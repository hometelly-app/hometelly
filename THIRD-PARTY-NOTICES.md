# Third-party notices

HomeTelly's APK includes the open-source components below. Each is used under the Apache License, Version 2.0, the text of which is in [LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt). Copyright belongs to the respective authors. Where a component ships a NOTICE file, that notice applies.

This list was generated from the release runtime dependency graph of version 0.4.0-beta.1 (18) and the licence fields in each component's published POM. Items marked * have no licence in their own POM and take the licence of their parent project; confirm before each release.

| Component | Version | Licence | Project |
|---|---|---|---|
| AndroidX (activity, annotation, appcompat, arch, autofill, collection, compose animation / foundation / material / material3 / runtime / ui, concurrent, core, customview, emoji2, exifinterface, graphics, interpolator, lifecycle, profileinstaller, recyclerview, savedstate, startup, tracing, vectordrawable, versionedparcelable) | Compose BOM 2025.04.01, Activity 1.10.1, Lifecycle 2.8.7, others as resolved by Gradle | Apache-2.0 | https://developer.android.com/jetpack |
| Media3 (exoplayer, exoplayer-hls, datasource-okhttp, ui and their modules) | 1.6.1 | Apache-2.0 | https://github.com/androidx/media |
| Coil (coil, coil-base, coil-compose, coil-compose-base) | 2.7.0 | Apache-2.0 | https://github.com/coil-kt/coil |
| Accompanist Drawable Painter | 0.32.0 | Apache-2.0 | https://github.com/google/accompanist |
| OkHttp | 4.12.0 | Apache-2.0 | https://github.com/square/okhttp |
| Okio | 3.9.0 | Apache-2.0 | https://github.com/square/okio |
| Kotlin standard library | 2.2.10 | Apache-2.0 | https://github.com/JetBrains/kotlin |
| kotlinx.coroutines | 1.9.0 | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| JetBrains annotations | 23.0.0 | Apache-2.0 | https://github.com/JetBrains/java-annotations |
| JSpecify | 1.0.1 | Apache-2.0 | https://github.com/jspecify/jspecify |
| Guava (android flavour), failureaccess, listenablefuture * | 33.7.2-android, 1.0.3 | Apache-2.0 | https://github.com/google/guava |

## Mozilla Public Suffix List (inside OkHttp)

OkHttp's publicsuffixes.gz data file is compiled from the [Public Suffix List](https://publicsuffix.org/list/public_suffix_list.dat), which is subject to the [Mozilla Public License, version 2.0](https://mozilla.org/MPL/2.0/). The file is included unmodified in the APK. The list's source is available at the link above. OkHttp's own notice is at okhttp3/internal/publicsuffix/NOTICE inside the APK.

## Used only to build and test

JUnit 4.13.2 (Eclipse Public License 1.0), the Gradle build tool (Apache-2.0) and the Android Gradle Plugin (Apache-2.0) are not part of the APK.

## Fonts and library images

HomeTelly adds no font files of its own. Its text uses the Android system fonts.

Media3 UI includes `roboto_medium_numbers.ttf`, a subset of Roboto Medium 2.137 ("Copyright 2011 Google Inc."). It is distributed with Media3 under the Apache License 2.0. Google published Roboto 2.x under the same licence ([googlefonts/roboto-2](https://github.com/googlefonts/roboto-2)).

The APK also contains player-control icons from Media3 UI and notification icons from AndroidX Core, both under Apache-2.0. HomeTelly does not display Media3's player controls.

## HomeTelly artwork

HomeTelly itself is licensed under the Apache License, Version 2.0 ([LICENSE](LICENSE)). The HomeTelly name, logo, launcher icons and TV banner are covered by [TRADEMARKS.md](TRADEMARKS.md).
