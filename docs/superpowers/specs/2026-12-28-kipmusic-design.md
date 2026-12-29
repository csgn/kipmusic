# kipmusic: product plan

Status: the design was approved on 28 December 2026. Screens and values: [design/](../../../design/README.md). Build order: [roadmap](../plans/2026-12-28-kipmusic-roadmap.md). Technology: [Kotlin + Jetpack Compose](2026-12-28-technology-options.md).

## Context

A personal music app for running. One user, no store release. The repository had no code when this was written.

The app keeps every run as a memory: distance, music, photos, videos, podcast.

Two problems it solves:
- Controlling music is hard while running.
- Music, run tracking and timer are in separate apps.

Order of work: **features (this plan) → visual design → technology → code.**
Approving this plan does not start the coding.

## Decisions

| Topic | Decision |
|---|---|
| Distribution | Personal use only |
| Platform | Android first. iOS comes later |
| Music source | Import of local files + download from a YouTube link |
| Headset | Standard control + customisation |
| Running features | Run screen, interval training, GPS tracking, BPM matching |
| BPM behaviour and feature order | Postponed |
| Look | Modern, on black. A character runs in the chosen place, in an endless loop |
| Scene | Changes with the time and the weather. If the weather is unknown it is picked by hand |
| Places to run | Beach, coast road, forest, mountain, city, desert. Picked by hand. Mountain, city and desert are proposals |
| Weather on the ground | Rain wets the road, snow covers it |
| Character | Fully customisable |
| Theme | Button colours are chosen. Buttons are always solid |
| Full screen | Opens with a tap on the scene in the run screen. Buttons are hidden and appear on touch |
| Lock | Available in full screen |
| Character motion | Follows the real speed: stands, walks, runs. Motion is smooth |
| Camera | Menus are seen through the character's eyes, on the phone in the right hand. The run is seen from the side. A 3D camera move joins them |
| Editing character and surroundings | Laid out like a camera app: a selfie for clothes, an outside shot for surroundings. The save button is the shutter at the bottom centre |
| Player picture | Album cover. The character is seen from afar only in the run and its preview |
| Animations | In the whole app. Can be turned off, follow the phone setting at first |
| Calendar and goals | Runs are saved and shown day by day in the calendar. Goals can be set |
| Home screen | Like the home screen of a phone: every section is its own app icon. No bottom bar |
| Own photos and videos | Taken with the real camera of the phone. The character is not in them. The user decides what goes into the memory and can delete it later |
| Gallery and calendar | A photo shows its run, the calendar shows the memories of the day. Calendar by week, month and year |
| Light | Sun, moon and shadow follow the clock |
| Break | Does not finish the run. It pauses and goes on where it stopped |
| Streak | Rest days do not break the streak |
| Podcast | Voice recording on the run, with music behind it if wanted. The music volume can be set; the podcast section plays it later |
| Music order | Album, tag and mood. A song can be in several albums |
| Settings | Units, languages, time zone, daylight saving, settings by location |
| Start of a run | "New run": goal, music and look are chosen, then it starts. Music can be added later |

## Phase 1: Music core

Items marked "Proposal" are not decisions of the user and can change.

**1. Library**
- One or more audio files are picked from the phone and added to the app.
- Playlists are created, sorted and deleted.
- Proposal: Files are copied into the app. Music plays even if the original is deleted.

**2. YouTube link**
- A link is pasted, the audio is downloaded and added to the library.
- The state is visible: waiting, downloading, ready, error. A failed download can be tried again.
- Downloaded music plays without internet.
- Proposal: Send directly from the "Share" menu of the YouTube app.
- Proposal: One video at a time in the first version. Playlist links come later.

**3. Player**
- Plays while the screen is off and while the app is in the background.
- Controls on the lock screen and in the notification.
- Shuffle and repeat are supported.
- The album cover is at the top. Proposal: The cover of the file is used if it has one, otherwise a drawn cover.
- Stops for a call and goes on afterwards. Stops when the headphones are unplugged (proposal).

**4. Headset**
- Default: play/pause, next, previous.
- In settings the next and previous commands get other actions: 15 s forward/back, change list, favourite.
- Limit: The app only sees the command the headset sends. Presses for the assistant or noise cancelling of the headset itself cannot be changed.

**5. Run screen**
- Song name and remaining time at the top, the scene in the middle, previous and next buttons at the bottom.
- The sky reaches the top of the screen, the title stands on it. Text is black or white depending on the sky.
- Tapping the scene opens full screen. Play/pause is a separate, large button.
- Only giant buttons, high contrast, touch lock.

**Full screen**
- The scene fills the screen, the status bar of the phone is hidden.
- No buttons are visible. While hidden none of them works: the first touch only shows them.
- Visible buttons: play/pause, previous, next, lock, exit full screen.
- Proposal: Buttons hide after 4 seconds without a touch. A tap on an empty spot hides them at once.
- Proposal: Distance, time and pace are always visible in full screen.
- Distance, time and pace are shown with icons, without unit text: location mark, stopwatch, gauge. The same on the run screen.

**Lock**
- While locked a touch shows no music button, only "Hold to unlock".
- Proposal: The lock opens after holding for about 1 second.
- Headset buttons work while locked.
- Limit: The lock only blocks touches inside the app. The Android home gesture and the power button cannot be turned off by the app.

**6. Scene**
- There are six places, all of them endless. The beach is chosen at first.
  - Beach: waves, sand, palms.
  - Coast road: sea, railing, road with lanes, passing cars. The character runs on the pavement.
  - Forest: pine, oak, fern, dirt trail.
  - Mountain: snowy peaks, fence, meadow.
  - City: buildings, street lamps, passing cars. Windows are lit at night.
  - Desert: rocky hills, cactus, sand.
- Sun and moon move with the real time. At night a crescent takes the place of the sun.
- Direction and length of the shadow follow the light: long in the morning and evening, short at noon. Character, trees and objects share one light.
- Sunrise and sunset are computed from the location. Shadows get weaker in clouds and fog.
- Day colours blend softly between morning, day, sunset and night. They come from the phone clock and can be fixed by hand.
- Weather: clear, cloudy, rain, storm, snow, fog. Automatic by location.
- In rain and storm the ground gets darker, puddles form and drops leave rings.
- In snow the ground and plants are covered. Tyre tracks stay on asphalt, footprints behind the runner.
- If there is no weather data the scene shows "Weather unknown, pick one" and it is picked by hand. Missing internet does not block music or the run.
- Proposal: The last known weather is used for a short while, then it counts as unknown.

**7. Character**
- Body: sex, skin, build, hair, hair colour, beard.
- Clothes: T-shirt, tank, long sleeve, jacket, shorts, trousers, tights, socks, gloves, shoes and their colours.
- Accessories: hats and bands, glasses, bag, jewellery, headphones. Headphones are over-ear or in-ear, wired or Bluetooth.
- Every colour has ready tones and a free choice. Choices are stored on the phone.

**8. Motion by speed**
- The character follows the real speed, not the music. A person who runs is shown running even if the music stops.
- Thresholds (proposal): stands below 1 km/h, walks below 6.5, runs up to 14, sprints above. Changes are smooth.
- Measuring speed needs location or a step sensor. That is why live speed is part of phase 1.
- If the speed is unknown the character stands (proposal).
- The planted foot stays fixed on the ground and the ground moves at the same speed. The body does not jump when the foot changes.

**9. Theme**
- Buttons are solid. Glass and transparent options were tried and removed.
- Main button, side button and accent colour are chosen separately. Ready tones and a free colour are available.
- Proposal: Three corner shapes (round, soft, square).
- Text and icon colour turn black or white by themselves for readability.
- Proposal: The theme applies to all screens and is stored on the phone. The app background stays black.

**10. Camera**
- Every screen except the run is a first person view: the phone in the character's hand and the chosen place behind it. The hand has the skin colour of the character.
- The phone is held in the right hand alone: the thumb along the right edge, four fingertips on the left edge. Fingers hardly cover the screen.
- When the home screen opens during a run, the place behind the phone keeps moving at running speed. It stops during a break.
- When a run starts the phone drops and the gaze lifts to the horizon. The camera moves out to the side, turns and stops on the running character.
- The transition has real depth: road, trees, buildings and waves turn in the same 3D space. No cut, no circle effect.
- Opening settings during a run plays the same way backwards. The recording goes on, "Back to run" returns.
- Proposal: The transition takes about 2 seconds.
- Limit: The frame of the phone in the hand makes the usable area of the menus smaller. The run screen is not affected.

**11. Editing with the camera**
- Body, clothes and accessories: front camera, a selfie. The character holds the phone with one hand, high and tilted. The whole body shows from head to shoe.
- In the selfie the phone goes up, so both views change: on the screen the ground is seen from above, behind the phone the gaze lifts to the sky.
- During a run the character runs in the selfie too: legs, body and arms follow the speed, the place moves away behind. Standing and during a break it poses.
- Switching between front and back camera turns and blurs like on phones.
- Icons for the settings are on top of the picture, choices below as thumbnails. Sections that scroll at the bottom: Body, Clothes, Accessories, Scene, Theme, Speed.
- Surroundings (place, weather and day): back camera, outside view.
- The shutter at the bottom centre saves the choice. Proposal: "Cancel" goes back to how it was, the button beside it turns the camera.
- The speed trial and the theme are shown on the run view.

**12. New run**
- Goal: distance, time or free. Music: a list or "Add later". Look: a ready theme or editing.
- "Start run" plays the transition. Proposal: then it counts 3, 2, 1.
- The percentage of the goal shows during the run. Music is added or changed from the run screen.
- Proposal: "Finish" is on the Break screen and is held for about 1 second. The run is saved and the summary opens, with a selfie of the character on top.
- "Pause music" stops the music only. Time and distance go on.
- Time and distance are not interrupted by opening settings.
- A time above one hour is written as hours:minutes:seconds. Long names are shortened on one line.

**13. Calendar and goals**
- Every run is stored on the phone with distance, time, pace, clock time and the list of songs.
- Three views: week (daily distance bars), month (marks for run, goal, memory and rest), year (12 small months). A tap on a month opens it.
- A tap on a day opens its runs, and from there the memory of the run.
- Proposal: Daily and weekly distance goals are set separately.

**14. Animations**
- The switch in settings follows the motion setting of the phone until it is set. A choice by hand is kept, and it can go back to the phone setting.
- Proposal: When off, transitions are instant, character and scene stand still.

**15. Home screen**
- Ten apps: Run, Music, Player, Calendar, Gallery, Awards, Podcast, Water, Character, Settings.
- An app grows out of its icon and shrinks back into it.
- Clock, date, weather and streak are at the top. "Back to run" shows during a run.

**16. Break**
- "Break" stops time and distance but does not finish the run. A breathe in, breathe out rhythm and the time of the break are shown.
- "Continue run" goes on with the same run. Number and total time of breaks are written to the run.
- Proposal: Music keeps playing during a break.

**17. Camera, gallery and memories**
- The camera button on the run screen opens the real camera of the phone inside the app. The character in the prototype is only a placeholder.
- After every shot it asks: "Add to memory", "Keep in gallery" or "Delete". Proposal: If it is closed without a decision, the picture stays in the gallery and does not enter the memory.
- The photo page has a "Show in the run's memory" switch. The decision can change later.
- Photos and videos can always be deleted. Proposal: "Undo" shows for 6 seconds.
- The photo page shows the date, distance and time of the run and the song that played at that moment.
- Run memory: numbers, breaks, photos and videos, podcast episodes, songs played, a note.
- The character screen is separate. Its shutter only saves the look of the character.

**18. Awards and goals**
- Total distance, time, calories and number of runs. Medals for distance and runs.
- Weekly goals: distance, number of runs, water. When the week ends a recap of five pages opens and a new goal is chosen.
- Calories are an estimate from weight and distance.

**19. Streak**
- Days with a run count. A rest day neither adds to the count nor breaks it.
- Proposal: At most 2 rest days in a row. The limit can be set; past it the streak starts over.

**20. Water**
- Glass, mug and bottle are added with one tap. A wrong entry can be undone or deleted.
- Daily goal, last 7 days and a reminder. Interval and hours of the reminder can be chosen, it stops once the goal is met.

**21. Album, tag, mood**
- Albums are created with a name and a cover colour. A song can be added to several albums.
- Songs get ready or new tags. Songs can be filtered by tag.
- A mood is a way of playing made of tags (assumption). A new song with the tag joins by itself. "Run with this mood" opens the run with that music.

**22. Podcast**
- The microphone on the run screen starts a recording. It can be paused and minimised, and goes on in full screen.
- The volume of the music behind it is set during the recording and afterwards. For that, voice and music are stored apart.
- Episodes are grouped under podcast titles. Every episode belongs to its run; it can be renamed, deleted and restored.
- Proposal: An open recording is saved by itself when the run finishes.
- Limit: Without headphones the microphone also hears the music from the speaker.

**23. Units, language, clock and location**
- Units: km or miles, pace or speed, °C or °F, kg or lb, ml or fl oz.
- The language comes from the phone and can be changed by hand. The prototype has Turkish, English, German and Spanish as samples.
- 24 or 12-hour clock and the first day of the week can be chosen.
- The time zone comes from the location or from a chosen city. Daylight saving is automatic and the date of the next change is shown. It can be turned on and off by hand.

## Stored data

Everything stays on the phone. There is no account or server.

| Data | Content |
|---|---|
| Run | Start and end in UTC, time zone, distance, time, pace, calories, place, weather, breaks, goal, note |
| Played | Run, song, start moment |
| Song | File, name, artist, length, cover, tags |
| Album and mood | Name, colour, song order. A list of tags for a mood |
| Photo and video | File, run, moment of capture, whether it shows in the memory |
| Podcast | Voice file, times of the music that played, music volume, title, run |
| Water | Time and amount, daily goal, reminder |
| Awards and streak | Computed from the runs. Only goals, rest limit and weight are stored |
| Settings | Character, theme, units, language, clock, animation, headset buttons |

- The time of a run is stored in UTC with its own time zone. Daylight saving or travel does not change the day of an old run.
- Distance, temperature, weight and water are stored in one unit and converted only on display.
- When a song is deleted, old runs keep its name.
- Proposal: All data can be exported to one file and restored. Memories are not lost with a new phone.

## Next phases (order open)

- **Interval training:** warm-up/fast/slow times, spoken cues over the music.
- **GPS tracking:** route and map. Distance, time, speed and run history are part of phase 1, because goals and calendar depend on them.
- **BPM matching:** picking a fitting song, adjusting the speed, or both. Postponed.

The design keeps space for these three on the run screen. Each gets its own plan.

## Out of scope

Accounts, cloud sync, social features, store release, ads, searching inside YouTube.

## Risks

- **YouTube terms:** Downloading without permission breaks the terms, for personal use too. The risk is the user's.
- **YouTube changes:** Downloads break from time to time. This part is kept apart from the others. When it breaks, the player and file import are not affected.
- **Android install rule:** Google's developer verification rolls out step by step around the world from January 2027. Ways for personal use stay open: a free limited distribution account, installing from a computer with ADB, or a one-time advanced flow (24 hour wait). The way is chosen in the technology phase.
- **Battery:** Constant animation and speed measurement use battery. Proposal: animation stops completely while the screen is off.
- **Pausing in full screen:** Two taps are needed while the buttons are hidden. The headset is the quick way.
- **Permissions:** Location for weather, speed and time zone; camera, microphone and notifications are asked on first use. A permission that is not given turns off only its own feature.
- **Storage:** Video and podcast take a lot of space. Proposal: The space used is shown in settings.
- **Camera while running:** Looking at the screen is dangerous. Proposal: A break is offered when the camera opens.
- **Scope:** The number of features grew. Phase 1 is split into parts after the technology step.

## Next steps

1. Product document: done.
2. Visual design: done, direction A "Beach" was approved.
3. Technology: done. Kotlin + Jetpack Compose was chosen.
4. Implementation plan: [Phases 0 and 1](../plans/2026-12-28-phase-0-1-skeleton-and-music.md) and the [roadmap](../plans/2026-12-28-kipmusic-roadmap.md). The current state is in the roadmap.

## Verification

Design phase: every draft is checked with a screenshot in phone size.

The app counts as done with these scenarios on a real phone. The roadmap says which one is tried in which phase:
1. A local file is added, the original is deleted, the music still plays.
2. Audio downloads from a YouTube link and plays in airplane mode.
3. An invalid link gives a clear error and the app goes on working.
4. Plays for 60 minutes without a gap while the screen is off.
5. Pause, next and previous work from the headset while the phone is in the pocket.
6. An assigned action works from the headset and survives reopening the app.
7. With the internet off the weather is picked by hand and the scene changes.
8. The scene changes by itself when the clock reaches sunset.
9. The character follows standing, walking and running within a few seconds.
10. Character choices survive closing and opening the app.
11. The theme applies to all screens and survives closing and opening the app.
12. The first touch in full screen does not change the music, it only shows the buttons.
13. The animation switch follows the phone setting on first start, a choice by hand survives reopening.
14. The camera move at the start of a run and into settings does not stutter on a real phone.
15. A finished run shows on the right day in the calendar and survives reopening the app.
16. Music is added to a run that started without it, the recording is not interrupted.
17. Settings are opened and closed during a run, time and distance lose nothing.
18. The shutter saves the choice, "Cancel" brings back the earlier look.
19. The run screen buttons can be pressed without looking or at a glance. While locked no touch is taken in the pocket.
20. Settings are opened and closed during a run, the time still matches a stopwatch.
21. An open sheet closes with the back button of the phone.
22. A long song name, a run above one hour and the darkest skin tone stay readable.
23. The chosen place applies to the run, behind the menus and in the selfie, and survives reopening the app.
24. Rain and snow change the ground in all six places.
25. Time and distance stop during a break, the same run goes on afterwards.
26. A photo does not enter the memory unless chosen. A deleted photo leaves the gallery and the memory.
27. A day in the calendar leads to the memory, a photo in the gallery leads to the run.
28. A rest day does not break the streak, past the limit it starts over.
29. A podcast recording goes on while the screen is off, the music volume can change later.
30. The water reminder comes while the app is closed and never outside the chosen hours.
31. A song shows in two albums; removed from one it stays in the other.
32. Old runs stay on the same day when the time zone or daylight saving changes.
33. During a run the place behind the home screen moves and does not stutter.
