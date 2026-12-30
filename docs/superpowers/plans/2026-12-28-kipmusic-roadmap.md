# kipmusic roadmap

> **For the implementer:** This is the master plan. Every phase gets a step by step task plan under `docs/superpowers/plans/` (file paths, signatures, tests, commands). The first one: [Phases 0 and 1](2026-12-28-phase-0-1-skeleton-and-music.md). Code starts when the plan of its phase is approved. Task plans are carried out with superpowers:executing-plans or superpowers:subagent-driven-development.

**Goal:** A personal Android app that plays music and records the run in one place, and keeps every run as a memory.

**Architecture:** Four layers. *Core* is pure calculation and rules, tested without a phone. *Data* is what is stored on the phone. *Device* wraps sound, location, camera, microphone, notifications and downloads. *Interface* only shows core and data. Run, music and recording live in a background service and go on when the interface closes.

**Technology:** Kotlin + Jetpack Compose. Reasons: [technology document](../specs/2026-12-28-technology-options.md).

| Layer | Where | Tools |
|---|---|---|
| Core | `:core` module, pure Kotlin | Cannot see Android classes. The same code moves to iOS later |
| Data | `:app`, `data` package | Room, DataStore |
| Device | `:app`, `device` package | Media3 (sound, headset), youtubedl-android in phase 2 |
| Interface | `:app`, `ui` package | Jetpack Compose, the scene with Compose Canvas |

Exact versions are in the first task plan. Tools for location, camera and podcast are picked in the plan of their own phase.

**Sources:** [Product document](../specs/2026-12-28-kipmusic-design.md), [design](../../../design/README.md).

## Fixed rules

- Personal use only. No account, server, ads or tracking. All data stays on the phone.
- Music, run recording and podcast work without internet. Internet is only needed for weather and YouTube downloads.
- A permission that is not given turns off only its own feature. The app does not crash, no screen stays empty.
- Time is stored in UTC with the name of the time zone. Durations come from a steadily growing counter, not from the wall clock.
- Stored units: metre, second, °C, kg, ml. Conversion happens only on display.
- Touch targets are at least 44 dp, the main buttons on the run screen at least 100 dp high.
- Text has a contrast of at least 4.5:1 with its background. Button text is black or white depending on the background.
- App background `#000000`, typeface Geist. The source of colours and tables is `design/values.json`, the source of texts is `design/texts.json`. Tests tie the code to these files.
- Transitions and the scene aim at 60 frames per second. Nothing is drawn while the screen is off.
- The animation switch follows the motion setting of the phone until it is set.
- User data such as music, photos and runs is deleted only when the user asks.

## Data model

The names are used as they are in the code.

| Record | Fields |
|---|---|
| `Song` | id, file, title, artist, durationSec, coverFile?, source (`file`, `youtube`), sourceUrl?, favorite, addedAt |
| `Tag`, `SongTag` | id, name; songId, tagId |
| `Album`, `AlbumSong` | id, name, color; albumId, songId, position |
| `Kip`, `KipTag` | id, name, color; kipId, tagId (a mood) |
| `Download` | id, url, status (`queued`, `running`, `done`, `failed`), progress, error?, songId? |
| `Run` | id, startUtc, endUtc?, zoneId, distanceM, activeSec, kcal, place, weather, tempC?, goalType (`distance`, `time`, `free`), goalValue?, note, state (`active`, `paused`, `finished`) |
| `RunPoint` | runId, tSec, lat, lon, speedMps, accuracyM |
| `Breather` | runId, startSec, durationSec |
| `Play` | runId?, songId?, title, artist, startUtc |
| `Media` | id, runId?, type (`photo`, `video`), file, takenUtc, zoneId, durationSec?, inMemory |
| `Show`, `Episode` | id, name, color; id, showId, runId?, title, voiceFile, durationSec, musicVolume, recordedUtc |
| `EpisodeMusic` | episodeId, songId?, offsetSec, songPositionSec, durationSec |
| `Water` | id, utc, zoneId, ml |
| `Settings` | character, theme, units, language, clock, location, animation, headset, goals, rest limit, water reminder, weight |

- `Song.file` is the SHA-256 digest of the content and is unique. That is how the same file is recognised.
- `Play.title` and `Play.artist` are copies. The list of an old run stays readable after a song is deleted.
- Awards, streak, totals and recaps are not stored, they are computed from `Run` records.
- Deleting a song removes its album and tag links, `Play` stays.

## Core rules and sample results

The tests in the phase plans are written from these rows.

**Speed → motion** `gaitOf(kmh)`

| Input | Result |
|---|---|
| 0.9 | standing |
| 1.0 and 6.4 | walking |
| 6.5 and 14.0 | running |
| 14.1 | sprint |

**Pace and time** `paceText(meters, seconds, unit)`, `timeText(seconds)`

| Input | Result |
|---|---|
| 6400 m, 2189 s, km | `5:42` |
| 6400 m, 2189 s, mile | `9:10` |
| 5 m, 10 s | `--:--` (shorter than 10 metres) |
| 59 s, 1758 s, 3661 s | `0:59`, `29:18`, `1:01:01` |

**Calories** `kcal(meters, kg) = km × kg × 1.036`, rounded to a whole number. 6400 m and 70 kg → 464.

**Break** Start 10:00, break 10:10-10:12, finish 10:30 → active time 28:00, break 2:00. Distance covered during a break does not count.

**Streak** `streak(runDays, today, maxRest)`, `maxRest` is 2 by default

| Run days | Today | Result |
|---|---|---|
| 1, 2, 4, 7 December | 9 December | 4 |
| 1, 2, 4, 7 December | 10 December | 4 (two rest days used up) |
| 1, 2, 4, 7 December | 11 December | 0 |
| 1, 5, 6 December | 6 December | 2 (3 rest days in between) |
| Two runs on one day | same day | 1 |

**Day and time zone** The day of a run follows its own `zoneId`.

| Input | Result |
|---|---|
| 2026-12-28 22:30 UTC, Europe/Istanbul | 29 December |
| Same run, phone later in New York | still 29 December |
| Berlin, 28 March 2027, 01:30-03:30 local | duration 1:00:00 (clock change) |

**Mood** Every song with at least one of the chosen tags is in. A mood without tags cannot be created.

**Headset** Double press arrives as `next`, triple press as `previous`. Actions that can be assigned: change song, skip 15 s, change list, favourite. Single press is always play/pause.

**Water reminder** 09:00-22:00, every 2 hours → 09, 11, 13, 15, 17, 19, 21, seven a day. Once the goal is met it stops for that day.

**Light** `lightAt(hour, sunrise, sunset)`: the sun is on the left at sunrise and on the right at sunset. The shadow falls away from the light and is shortest at noon. A crescent shows while the sun is down. Day length is limited for polar days.

**Medals** 100, 500, 1000 km; 10 km and 21.1 km in one run; 4 runs in a week; first and 200th run; 100,000 kcal; a run in the rain, in the snow and at night (19:00 and later).

**Location filter (proposal)** Points with an accuracy worse than 30 metres and jumps above 30 km/h are dropped. Distance does not grow while the speed is below 1 km/h.

## Phases

Every phase delivers a version that installs on the phone and is useful by itself. The order is a proposal: first usable on a run, then visual richness and memories on top.

| Phase | Delivers | Needs |
|---|---|---|
| 0. Skeleton | An empty app opens on the phone, tests and the install file are produced on GitHub | Technology |
| 1. Music | Adding files, player, background, lock screen, headset | 0 |
| 2. YouTube | Audio from a link, queue, errors and retry | 1 |
| 3. Run recording | Distance from location, time, pace, break, run screen (plain background), calendar list | 1 |
| 4. Scene | Six places, weather, day, light, a character that follows the speed, full screen, lock | 3 |
| 5. First person camera (removed) | Home screen with icons, phone in the hand, 3D transition. Replaced by menus at the bottom | 4 |
| 6. Character and theme | Wardrobe, selfie, outside camera, theme | 5 |
| 7. Goals and history | New run, calendar views, streak, awards, weekly recap | 3 |
| 8. Camera and memories | Real camera, memory choice, gallery, run memory | 7 |
| 9. Music order | Album, tag, mood | 1 |
| 10. Podcast | Recording on the run, music mix, episodes | 3, 8 |
| 11. Water | Entries, goal, reminder | 0 |
| 12. World settings | Units, language, time zone, daylight saving, automatic weather | 4, 7 |
| 13. Backup and field | Export, restore, battery and a real run | all |

Left for later: interval training, map, BPM matching, iOS. Each gets its own plan.

### Phase 0: Skeleton

Task plan: [Phases 0 and 1](2026-12-28-phase-0-1-skeleton-and-music.md).

- Core is a separate module and cannot depend on device code.
- Every push runs the tests and produces an APK. The signing key does not enter the repository.
- Design values and texts live in one place in the code, a test compares them with the files in `design/`.
- **Done:** The APK installs on the phone, Geist text shows on black.

### Phase 1: Music

Status: code and automated tests done, waiting for the [phone trial](../../trials/phase-1.md).

- Files are copied into the app folder, tags and cover are read. The same file is not added twice.
- Queue, shuffle, repeat and position survive closing the app.
- Music stops for a call and goes on afterwards. It stops when the headphones are unplugged and does not start by itself.
- Screens: Library, Add, Player, Headphones.
- **Done:** Verification 1, 4, 5, 6, 22 of the product document.

Status of phases 2-13: code and automated tests done, waiting for the [phone trial](../../trials/phase-2-13.md). No separate task plan was written; this document and the approved screens were implemented.

### Phase 2: YouTube
- Downloading hides behind one interface: `download(url) → progress → file or error`. When it breaks, only this part changes.
- The downloader updates without reinstalling the app.
- The error text gives the reason: connection, invalid link, removed video, outdated downloader.
- **Done:** Verification 2, 3.

### Phase 3: Run recording
- Run states: `active → paused → active → finished`. Every point is saved at once.
- If the app or the phone shuts down, the unfinished run is found on the next start: "Resume" or "Save".
- The run service starts while the app is visible and keeps taking the location after the screen turns off.
- **Done:** Verification 16, 17, 20, 25 and at most 3% off on a known 1 km course (proposal).

### Phase 4: Scene
- The drawing and stride formulas of the prototype are ported, the tables of `values.json` are used.
- Ground speed and stride run on the same clock. The planted foot does not slide, the body does not jump.
- Weather and day are first picked by hand. Automatic weather is in phase 12.
- **Done:** Verification 7, 8, 9, 12, 19, 24.

### Phase 5: First person camera (removed)
- The first person view, the home screen with icons and the home screen mode were built, switched off and then removed. Menus at the bottom and a fade took their place.

### Phase 6: Character and theme
- Wardrobe pieces are defined once: front, side and thumbnail come from the same source.
- **Done:** Verification 10, 11, 13, 18, 23.

### Phase 7: Goals and history
- **Done:** Verification 15, 28 and the streak, calorie and day tables above.

### Phase 8: Camera and memories
- The real camera of the phone opens inside the app. Music and run recording are not interrupted.
- A shot is saved with `inMemory=false`; only "Add to memory" changes that.
- Deleting can be undone for 6 seconds, then the file is really removed.
- **Done:** Verification 26, 27.

### Phase 9: Music order
- **Done:** Verification 31.

### Phase 10: Podcast
- The voice is its own file. Music is not recorded; `EpisodeMusic` keeps which song played from where. That is why the music volume can change later.
- The recording is written to disk piece by piece. A crash loses the last few seconds at most.
- If a song was deleted, the episode plays with the voice only.
- **Done:** Verification 29.

### Phase 11: Water
- **Done:** Verification 30.

### Phase 12: World settings
- A weather provider is picked. The location that is sent is rounded to about 1 km (proposal).
- **Done:** Verification 7, 32.

### Phase 13: Backup and field
- All data and media in one file. Restoring asks before it deletes existing data.
- **Done:** The backup is restored on an empty phone and all memories open. A real 60 minute run, screen mostly off, completes without a gap.

## Risky inputs

The most likely problems that the documents do not spell out. Each row goes into the tests of its phase.

1. The system closes the app during a run → the run is not lost, it can be resumed (phase 3).
2. No location in a tunnel or between buildings → time goes on, distance does not jump, then recovers (phase 3).
3. Storage fills up during a download, video or podcast → a clear notice, existing data is not damaged (phases 2, 8, 10).
4. A broken, untagged or unsupported audio file → the file name is shown or it is refused with a reason, the queue does not stop (phase 1).
5. A call, alarm or navigation voice during a run → music gets quieter or stops, the podcast recording is not damaged (phases 1, 10).

## Assumptions waiting for approval

- A mood is a way of playing made of tags.
- The streak allows at most 2 rest days in a row.
- A shot closed without a decision stays in the gallery only.
- The "Finish" button is on the Break screen.
