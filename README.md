# Limusic for iPhone and iPad
THIS IS FULLY VIBECODED, I DO NOT KNOW HOW THIS WORKS
this was fully made with gpt astra 6.3

This personal port targets iOS and iPadOS 17 or later. It runs independently of the desktop app.
SwiftUI provides the phone tab bar, regular-width sidebar and Files library. A single Compose
Multiplatform controller owns Limusic's shared screens, player state and navigation history.
AVPlayer handles playback on iOS.

**Build status** — Source only. Windows checks covered selected Kotlin logic, portable C audio
processing, build configuration and package validation. The Swift and Kotlin/Native app still
needs a Mac build, simulator tests and physical-device verification. No IPA or signing material
is included. The upstream release notes and roadmap files describe earlier versions of the fork.

## Build an unsigned IPA locally

Use a Mac with Xcode 26 selected as the active developer directory, the iOS SDK, JDK 21,
Python 3, XcodeGen and the Android SDK with Platform 37. Gradle configures the Android
modules while building the shared iOS framework. The first build downloads Gradle, Kotlin/Native
and dependencies. The supplied Gradle wrapper and version catalog pin the tool versions.

From the extracted project root, with Xcode and the SDKs installed, run the following commands.
Adjust the SDK path if you installed it elsewhere.

```bash
brew install xcodegen
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
export ANDROID_HOME="$HOME/Library/Android/sdk"
xcodebuild -version
xcrun --sdk iphoneos --show-sdk-version
bash scripts/build-ios.sh base Debug
```

The [build script](scripts/build-ios.sh) generates `iosApp/Limusic.xcodeproj` from
[project.yml](iosApp/project.yml), invokes the Gradle build phase, builds the device target
and checks the bundle, arm64 executable, deployment target and IPA structure.
The expected output is **`dist/Limusic-base-Debug-unsigned.ipa`**. Use `base Release` for the
optimized build. The Release link needs more memory and time.

Sign the IPA with your own identity and provisioning profile before installing it. The unsigned
bundle uses `com.simohypers.limusic`. Choose a unique, stable app identifier when re-signing.
Reusing another installation's identifier may replace its data. On first launch over an older
multi-account installation, the app keeps only the active account and removes other saved
logins. Keep your originals and back up any important data before testing an upgrade.

The [manual macOS workflow](.github/workflows/ios-ipa.yml) runs the same script and collects
the IPA as a build artifact if you later host the project. Select **iOS IPA**, leave Intel
validation off and choose the variant and configuration. Local builds require no Git repository
or remote workflow. The workflow has not been dispatched for this version.

### Optional capabilities

| Command | Additional setup before installation |
| --- | --- |
| `bash scripts/build-ios.sh base Debug` | Main app only. No App Group or CarPlay entitlement. |
| `bash scripts/build-ios.sh widgets Debug` | Sign the app and embedded extension with matching App Group access. |
| `bash scripts/build-ios.sh carplay Debug` | Use an approved CarPlay audio profile. This variant excludes the widget. |

For widgets, replace `group.com.simohypers.limusic` with your registered group in
[the app entitlements](iosApp/Limusic.entitlements), [the widget entitlements](iosApp/LimusicWidget.entitlements)
and [WidgetSnapshot.swift](iosApp/SharedWidget/WidgetSnapshot.swift) before building. The verifier
checks that all three agree. When signing the extension, use the app identifier with the
`.widget` suffix. See [Apple's CarPlay guidance](https://developer.apple.com/carplay/) for
the separate approval process.

## Using this port

- Start signed out for local likes, playlists and history. You can sign into one YouTube Music
  account. Sign out before changing accounts. Sign-out also clears saved account rows and
  WebView cookies. The local library is retained.
- Open **Files → Import Audio**, select one or more files, and tap a song to queue the visible
  list. Files are copied to the app's private `Documents/ImportedAudio` directory. Search or
  group by artist or album. Swipe a song to remove the imported copy. Originals stay in Files.
  AVFoundation must be able to play the file. Uninstalling the app removes its copies.
- Home, Search, artist and album pages, playlists, Library, radio, queue, lyrics, offline
  downloads, background audio, media controls, AirPlay, rooms and desktop linking use the
  shared screens and iOS service adapters. Online catalog and playback requests use the
  upstream direct integration. Provider availability and sign-in can change independently
  of the app. On-device lyrics translation requires iOS 18 or later.
- Fullscreen video uses [Apple’s Picture in Picture controller](https://developer.apple.com/documentation/avkit/adopting-picture-in-picture-in-a-custom-player).
  The control appears when the current player can start Picture in Picture. The app's timed
  lyric and translation overlay stays in the main video view. It is hidden in the floating window.
- Listen Together can display a room QR code and scan one with camera permission.
  The audio controls include a ten-band equalizer, crossfade, normalization and a pitch
  shifter. The shifter uses a 50 ms window and may color the sound.
- In Settings, use the recommendation controls to block artists by name or enable the optional
  AI filter. It uses the AiSList and SoundProof community lists when enabled. Data import
  supports Spotify playlist and library JSON exports and playlist CSV files. Extract archives
  first. Import looks up catalog matches and skips low-confidence results.
- ListenBrainz uses a user token configured in the app. For Last.fm, supply both
  `LASTFM_API_KEY` and `LASTFM_SECRET` in the build environment. The workflow accepts
  secrets with those names. They become part of the compiled client. Keep personal builds
  and diagnostic logs private. Never share raw cookies, tokens or signed URLs.

### Android differences still open

Google Cast and full Android backup/restore are missing. Settings export
does not back up the imported library. Spotify URL import, ZIP ingestion, manual match review
and continuous synchronization are missing. Artist and AI filtering cover recommendations,
radio and dynamic shuffle. Search-result filtering and manual AI classification are incomplete.
Playlist suggestions, individual queue actions and all Android preferences have not been
verified for parity. Sign-in, provider sync, streaming, downloads, rooms, desktop linking,
Discord, scrobbling, Picture in Picture, lock-screen behavior and optional entitlements need live testing.

## Verification

Run portable checks from the root. The C tests use `cc` on macOS or Linux and `zig cc` on Windows.

```bash
(cd ci/apple && python3 -m unittest test_validation test_integrated test_personal_build)
python3 -m unittest discover -s scripts/tests -p 'test_*_dsp.py'
```

On Apple Silicon with an installed iOS 17+ simulator for each family, run the hosted launch,
local file and QR tests. The script prefers a booted simulator, then the newest installed runtime.

```bash
bash scripts/test-ios.sh iPhone
bash scripts/test-ios.sh iPad
./gradlew :composeApp:iosSimulatorArm64Test --tests '*ShellNavigationTest*' --tests '*CaptionTimelineTest*' \
  :data:iosSimulatorArm64Test --tests '*SpotifyExportTest*' \
  :domain:iosSimulatorArm64Test :listenbrainz:iosSimulatorArm64Test
```

In the Windows workspace, 42 Python checks, 8 native C DSP tests and 11 focused JVM tests passed.
The JVM run compiled the navigation, subtitle timing and Spotify parser/matcher sources and their tests with
the available Kotlin 2.0.21 compiler. The project build uses the version in
[libs.versions.toml](gradle/libs.versions.toml). Syntax parsing of Swift and changed Kotlin
files does not check the generated Objective-C bridge or link the app.

On a signed device, first import a file you own while signed out. Play it offline, lock
the phone, skip to a second track, reopen the app and check the saved library. Check iPad
rotation and split view, then camera permission, a room invite and the account sign-in and
sign-out flow. Use separate builds to test the widget and CarPlay.

## Source and attribution

- iOS base — [extremofr4n/limusic-ios v0.3.1](https://github.com/extremofr4n/limusic-ios/tree/3263460d8925d6ae04fc42bf21f3cbded318c141),
  including work from [exlgame/limusic-ios](https://github.com/exlgame/limusic-ios).
- Mobile reference and adapted ListenBrainz, import and recommendation code —
  [SimoHypers/limusic-android at 5bcd2e03](https://github.com/SimoHypers/limusic-android/tree/5bcd2e0306bb80c607d78076244720162e057d2c).
- Desktop behavior reference —
  [SimoHypers/limusic at 24be2c27](https://github.com/SimoHypers/limusic/tree/24be2c27201af53db449f5ab83a5c3ff44528b68).
- [SimpMusic](https://github.com/maxrave-dev/SimpMusic) by maxrave-dev and contributors
  provided the foundation for Limusic Android. The upstream client credits
  [NewPipe](https://github.com/TeamNewPipe/NewPipe) for the PoToken minter.

This modified project retains the [GPL-3.0 license](LICENSE) and upstream copyright notices.
It is independent of YouTube and Google.
