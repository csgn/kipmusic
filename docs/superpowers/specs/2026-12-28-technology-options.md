# kipmusic: technology options

Status: **A. Kotlin + Jetpack Compose** was chosen (28 December 2026). Versions and package contents were checked on 28 December 2026.

## What decides the choice

1. Music, location and microphone work at the same time while the screen is off.
2. The "next" and "previous" commands of the headset get other actions.
3. The YouTube downloader can be updated quickly when it breaks.
4. A scene, a character and a 3D camera move drawn at 60 frames per second.
5. iOS comes later, but the way stays open.

## Options

| | A. Kotlin + Jetpack Compose | B. Flutter | C. React Native + Expo |
|---|---|---|---|
| Music and headset | Media3. Google's own library, headset commands can be intercepted and changed | `audio_service` 0.18.19, `just_audio` 0.10.6. Headset commands can be changed | `react-native-track-player` 4.1.2 (August 2025). Version 5 is still in testing |
| Location, microphone, camera | Android directly | Separate plugins, joining them in one service is extra work | Separate plugins, joining them in one service is extra work |
| YouTube | `youtubedl-android` 0.18.1 directly. The downloader updates from inside the app | `youtube_explode_dart` 3.1.0 or a bridge to the part used in A | A bridge to the part used in A |
| Drawing the scene | Compose Canvas, ported by hand | CustomPainter, ported by hand | Skia. Part of the prototype JavaScript can be reused |
| iOS | Core and interface can be shared with Compose Multiplatform. Sound, location and camera are written again | Most of the code is shared | Most of the code is shared |
| Main weakness | The most extra work for iOS | Background work depends on plugins | The music library is the weakest link |

## Recommendation: A

- The riskiest parts are all Android system services. With A there is no plugin in between.
- The YouTube part is used directly. That is the place that will break most often.
- The way to iOS stays open: the core module is written without Android from the start.

If iOS is wanted soon, B fits better.

## Limits that hold for every option

- Android restricts starting location and microphone services while the app is in the background. A run and a podcast recording start while the app is on screen; the screen can turn off afterwards. ([Android documentation](https://developer.android.com/develop/background-work/services/fgs/service-types))
- YouTube downloads now need a JavaScript engine. ([yt-dlp announcement](https://github.com/yt-dlp/yt-dlp/issues/15012)) That `youtubedl-android` 0.18.1 contains this engine was confirmed from the package contents. A real download was not tried on a phone.
- This downloader contains Python and makes the install file tens of MB larger. It does not work this way on iOS.
- The build needs access to `dl.google.com` (Android SDK and Google libraries).

## After the choice

1. The [roadmap](../plans/2026-12-28-kipmusic-roadmap.md) was updated.
2. The [task plan](../plans/2026-12-28-phase-0-1-skeleton-and-music.md) for phases 0 and 1 was written. The versions were built together in a trial project.
3. Code starts once the plan is approved.
