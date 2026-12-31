# kipmusic

Music, distance, time and pace on one screen while you run. A personal running and music app for Android.

<p>
  <img src="docs/images/home.jpg" width="19%" alt="First page with the weather, the current song and the goals of the week">
  <img src="docs/images/run.jpg" width="19%" alt="Run screen with the running character, distance, pace and music keys">
  <img src="docs/images/player.jpg" width="19%" alt="Player with the song, the progress bar and the keys">
  <img src="docs/images/calendar.jpg" width="19%" alt="Calendar with the runs of the month">
  <img src="docs/images/summary.jpg" width="19%" alt="Run summary with distance, time, pace and calories">
</p>

- [For users](#for-users)
- [For developers](#for-developers)

## For users

### Requirements

- A phone or tablet with Android 10 or later and a 64-bit ARM (arm64) processor.
- Location permission to measure distance. Without it only the time is measured.

### Installation

1. On GitHub, open **Actions → APK** and choose the latest green run.
2. Download `kipmusic-apk` under **Artifacts** and extract the APK from the zip file.
3. Open the APK on the phone and allow the installation of unknown apps.

A new version installs over the old one and keeps your data, as long as both APKs are signed with the same key. If Android reports a signature conflict, make a backup under **Settings → Backup** before you remove the app. Details: [docs/install.md](docs/install.md).

### Your first run

The app opens with a short greeting, a tap skips it. Then four short stops ask for your name and measures, dress your character, offer a few settings and ask for the permissions. Every stop can be skipped and everything can be changed later. The setup opens again after **Settings → Reset settings** and **Delete all data**; updating the app does not open it.

1. Open **Music → Add music** and choose where the music comes from: a playlist, one song or a podcast from the internet, files on the phone, or another app. You can also run without music.
2. Open **Run** and choose a goal: distance, a route drawn on the map, time or free. A route starts where you are. Tap to add checkpoints, drag them, leave a note on them, and choose one way, out and back or a loop.
3. Press **Start run**. The run starts after a countdown of three seconds. The phone can already go into your pocket.
4. **Pause run** starts a break. The key to finish the run appears during the break.

### Controls during a run

| Where | What you can do |
|---|---|
| Run screen | Run and music keys, camera, podcast recording, full screen, touch lock |
| Notification | See distance, time, pace and goal. Pause or resume the run and control the music |
| Headset | One press plays or pauses, two presses play the next song, three presses the previous one. The double and triple press can be changed in the settings |

Some headsets do not send a triple press.

### More features

- **Music:** albums, favorites and moods built from tags. The player stands above the menus on every page, and one tap on the first page plays all songs shuffled if nothing was played yet.
- **Playlists:** paste the link of a YouTube or YouTube Music playlist, or share it with kipmusic to open it at once, and choose the songs. They become an album and are downloaded one after another, also with the screen off. The album can look for songs that were added to the playlist later.
- **Gestures:** in the player swipe left for the next song and right for the one before, touch the cover twice to start the song over, pull down to close it. Swiping works on the strip above the menus too. The menus and the weeks, months and years of the calendar are swiped the same way.
- **Several songs at once:** hold a song under **Songs**, touch the others, then add them to albums or move them, give them tags, make them favourites, download or delete them. A delete can be undone.
- **Deleting an album:** either only the album goes and its songs stay in the library, or the songs that are in no other album go with it.
- **Mixer:** five bands from bass to treble, ready mixes and your own under a name. A tag can have its own mix, it is used while a song with that tag plays. The key is under the player.
- **Songs that are not here yet:** a mark stands at a song without a file, a tap downloads it. If that fails, the list says why. Only downloaded songs play, so music never needs a connection during a run.
- **Another app:** the music of apps such as Spotify and YT Music is controlled from the run screen. The song title is not shown.
- **Calendar and awards:** week, month and year views, streaks, medals and a weekly recap.
- **Progress:** the weeks as hills with your runner on them, how many kilometres more you run than at the beginning, and how the pace changed. For 4 weeks, 12 weeks or a year.
- **Record road:** choose a single, an EP or an album as the next record and run its distance, over as many runs as you like. Songs on the way bring small tasks, and each done task adds a coupon to the record. Giving up sets the road back to zero. The coupons are made-up samples and not valid anywhere. Finished records stay on the road with their runs and photos.
- **Profile:** your name and measures, totals, records, medals and the collages you shared. Touch the face on the first page.
- **Memories:** photos and videos taken during a run, notes and a collage to share.
- **Podcast:** record your voice while running, or download and listen to podcasts from an RSS address, an Apple Podcasts link or a YouTube playlist. An episode goes on where you left it.
- **Water and calories:** a daily water goal, reminders and an evening report. Calories are estimates.
- **Character and scene:** a runner in 3D whom you turn with a finger, clothes, body measures, six places to run, weather and theme colors. With **Place → Automatic** the scenery follows the map during a run: beach, coast road, woods and fields, town, mountain or desert. One fades slowly into the next.
- **Weather background:** the app wears the weather outside, from the sky to the menus: sun, clouds, rain, lightning, snow or fog, by day and by night. **Vivid** and **Calm** are in the settings, and turning animations off keeps it still.
- **Screen guide:** the first time a screen opens, its parts are explained one after another. One tap closes it, and the settings turn it off or start it over.
- **App icon:** 12 colours for the shoes and 8 for the background under **Settings → App icon**. The phone shows the new icon once you leave the app. The icons are written by `design/source/app_icons.py`.
- **Updates:** a notification and the first page tell about a new version. **Settings → Update** downloads and installs it. The download goes on outside the app with its progress in a notification and above the menus. The file is kept until it is installed and a broken download goes on where it stopped. Android asks once whether kipmusic may install apps.
- **Languages:** English, Turkish, German and Spanish.

### Data and internet

There is no account. Runs, music and photos stay on the phone and are not backed up to the cloud. **Settings → Backup** writes everything to one ZIP file and restores it. **Settings → Delete all data** empties the app, as after a new installation. Make a backup before you change phones or remove the app.

The internet is used only for this:

| Purpose | Service | What is sent |
|---|---|---|
| New versions of the app | GitHub | Nothing about you |
| Weather | Open-Meteo | Location rounded to about 1 km |
| District and city name | The address service of the phone | Location rounded to about 100 m |
| Route map | OpenFreeMap | The map area you look at |
| Automatic scenery, only when chosen | OpenFreeMap | The map squares of about 2 km you run through |
| Drawing a route | OpenStreetMap walking route service | Your location as the start and the points you tap on the map |
| YouTube link or playlist | YouTube | The requested list and videos |
| Podcast | The host of the podcast, Apple for an Apple Podcasts link | The requested podcast and episodes |

Downloading from YouTube without permission is against its terms. You are responsible for how you use it. Private playlists do not open, unlisted ones do. Downloading can break when YouTube changes. Music that was already downloaded keeps playing.

### Troubleshooting

| Problem | Solution |
|---|---|
| The distance does not increase | Turn on location and allow it for the app. The warning on the run screen opens the right setting |
| No notification appears | Allow notifications for kipmusic in the settings of the phone |
| The weather is unknown | Turn on the internet and location, or choose the weather on the character screen |
| A song does not play and has a download mark | Tap it to download it. If it fails, the reason stands above the list |
| A short run does not count for the streak | A run needs at least 100 meters or 5 minutes |

## For developers

### Requirements

- JDK 21
- Android SDK Platform 37.2, found through `ANDROID_HOME` or `sdk.dir` in `local.properties`
- No separate Gradle installation, use `./gradlew`

### Commands

```bash
./gradlew :core:test :app:testDebugUnitTest             # all tests
./gradlew :app:testDebugUnitTest --tests '*BootTest*'   # one test class
./gradlew :app:lintDebug                                # Android lint
./gradlew :app:assembleRelease                          # APK in app/build/outputs/apk/release/
adb install -r app/build/outputs/apk/release/app-release.apk
```

Use the release build to try the app on a phone. The debug build is noticeably slower.

### Structure

| Path | Purpose |
|---|---|
| `core/` | Rules in plain Kotlin: run measuring, streaks, units, headset presses, light and motion. A test makes sure it does not use Android |
| `app/.../data` | Room database, DataStore settings, songs, downloads, backup |
| `app/.../device` | Services and the phone: playback, runs, notifications, headset, location, weather, YouTube |
| `app/.../ui` | Compose screens. `Root.kt` handles the transitions, `Pages.kt` connects the screens to the data |
| `app/.../ui/scene` | Drawing of the runner and the scenery |
| `app/schemas/` | Schemas of the database versions |
| `design/` | Screenshots, color and motion values, script of the app icons |
| `docs/` | Installation, product document, plans, checklists for real phones |

`app/...` stands for `app/src/main/kotlin/dev/kipmusic`. Shared objects are created in the `Graph` class in `KipApp.kt`.

Main libraries: Jetpack Compose, Media3, Room, DataStore, CameraX, Coil, MapLibre, Filament and youtubedl-android. Their versions are in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

### Background services

- `PlaybackService`: music. The interface talks to it only through `PlayerClient`.
- `RunService`: location, time and the notification during a run.
- `EpisodeService`: playback of your own recordings. Downloaded podcasts play in `PlaybackService`.
- `DownloadService`: keeps a list of downloads going with the screen off.
- `UpdateService`: the same for a new version of the app.

### Tests

The tests run on the computer with Robolectric and need no phone. Screenshots are written to `app/build/shots/`. `AuditTest` checks the screens in different languages and sizes for cut texts and small keys. `WalkTest` wanders through the app at random.

Location, headsets, the camera and smoothness have to be tried on a real phone. The checklists are in `docs/trials/`.

### Conventions

- Source code, comments and test names are in English. Other languages belong only in the string resources.
- Add every text on screen in all four languages: `values`, `values-tr`, `values-de`, `values-es`.
- Write a failing test before the code.
- When the database changes, raise its version, add a migration and commit the new schema.
- Signing keys and passwords never enter the repository.

### Releases

1. Raise `versionName` in `app/build.gradle.kts`.
2. Push the change to the default branch. GitHub Actions runs the tests and builds the APK. Commits that change only documents, the license or the workflow are left out. **Actions → APK → Run workflow** starts it by hand.
3. An APK signed with the key of the app is put on the [releases page](https://github.com/csgn/kipmusic/releases) as `v` and the version. The installed apps find it there within a few hours.

Signing needs the secrets `KIP_KEYSTORE_BASE64`, `KIP_KEYSTORE_PASSWORD` and `KIP_KEY_ALIAS`. Without them the APK gets a test key, cannot be installed over an older version and is not released. `APP_CERT` in `.github/workflows/apk.yml` is the fingerprint of the right key. See [docs/install.md](docs/install.md).

### Licenses

Copyright (c) 2026 csgn. kipmusic is free software under the [GNU General Public License, version 3](LICENSE). Anyone may use, change and share it. Whoever passes it on, changed or not, has to keep this license and offer the source code. It comes without any warranty.

Parts made by others keep their own licenses. The Geist font uses the [OFL](docs/licenses/geist-OFL.txt). The open source tools are listed on the **About** screen of the app.
