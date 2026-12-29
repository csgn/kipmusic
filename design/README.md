# kipmusic: approved design

Approved on 28 December 2026. Chosen direction: A "Beach". The rules for behaviour are in the [product document](../docs/superpowers/specs/2026-12-28-kipmusic-design.md), the build order in the [roadmap](../docs/superpowers/plans/2026-12-28-kipmusic-roadmap.md).

Clickable prototype: https://claude.ai/artifact/TQqCyKXGzBdhiJithQop6M (open to its owner only, in Turkish)

## Folders

| Path | Content | Use in the app |
|---|---|---|
| `screens/` | 60 screenshots, 390x844 phone, double resolution | Comparing the look |
| `values.json` | Colours, day and weather values, speed and stride tables, wardrobe choices, durations | Taken over as data |
| `texts.json` | Interface texts in Turkish, English, German and Spanish (home screen, run, settings) | Start of the translation files |
| `prototype/` | Main pages of the prototype and the index of its boards | Drawing paths and motion formulas come from here |
| `source/` | Scripts that build the prototype | Only for building the prototype again |

`values.json` and `texts.json` were extracted from the prototype. When a value changes, the prototype is changed first, then these files.

## Screens

| Section | Screens |
|---|---|
| Music | [Run screen](screens/Main.jpg), [Player](screens/Player.jpg), [Library](screens/Library.jpg), [Add music](screens/Add.jpg), [Headphones](screens/Headphones.jpg) |
| Character, weather, speed | [Character](screens/Character.jpg), [Weather unknown](screens/Scene.jpg), [Morning, rain, walk](screens/Morning.jpg), [Day, clear, sprint](screens/Day.jpg), [Sunset, snow, run](screens/Snow.jpg) |
| Theme | [Theme settings](screens/Theme.jpg), [Night](screens/Night.jpg), [Solid colour](screens/Solid.jpg) |
| Full screen and lock | [Full screen, buttons hidden](screens/Full.jpg), [Full screen, buttons shown](screens/FullButtons.jpg), [Full screen, locked](screens/Lock.jpg) |
| New run, summary, settings | [New run](screens/NewRun.jpg), [Calendar](screens/Calendar.jpg), [Run summary](screens/Summary.jpg), [Settings](screens/Settings.jpg) |
| Places to run | [Place picker](screens/Place.jpg), [Forest](screens/Forest.jpg), [Coast road, sunset](screens/Road.jpg), [City, night, rain](screens/City.jpg), [Mountain, morning, snow](screens/Mountain.jpg), [Desert](screens/Desert.jpg) |
| Wardrobe | [Sex](screens/Sex.jpg), [Tops](screens/Top.jpg), [Bottoms](screens/Bottom.jpg), [Headwear](screens/Headwear.jpg), [Headphones, cable choice](screens/HeadphonePick.jpg), [Bags](screens/Bags.jpg), [Jewellery](screens/Jewellery.jpg) |
| Home screen | [Home screen](screens/Menu.jpg), [Home screen during a run](screens/MenuRun.jpg) |
| Calendar, gallery, memories | [Calendar, week](screens/CalendarWeek.jpg), [Calendar, year](screens/CalendarYear.jpg), [Gallery](screens/Gallery.jpg), [Photo](screens/Photo.jpg), [Run memory](screens/Memory.jpg), [Real camera during a run](screens/Camera.jpg), [Choice after a shot](screens/Capture.jpg) |
| Streak, awards, water | [Awards and streak](screens/Awards.jpg), [Weekly recap](screens/Week.jpg), [Water](screens/Water.jpg), [Water, reminder](screens/WaterReminder.jpg) |
| Album, tag, mood | [Albums](screens/Album.jpg), [Song, album and tag](screens/Song.jpg), [Moods](screens/Moods.jpg), [New mood](screens/NewMood.jpg) |
| Podcast | [Recording on the run](screens/PodRecord.jpg), [Podcast](screens/Podcast.jpg), [Episode](screens/Episode.jpg) |
| Units, clock, language | [Units](screens/Units.jpg), [Clock, location, daylight saving](screens/Time.jpg), [Language](screens/Language.jpg) |
| Light and break | [One day, sped up](screens/DayLapse.jpg), [Morning light](screens/Light9.jpg), [Late afternoon light](screens/Light16.jpg), [Break](screens/Break.jpg) |

## What is only a stand-in

- The character in photos and videos is a placeholder. The app opens the real camera of the phone.
- Location, speed, weather, microphone and notifications are imitated. Songs, runs and numbers are samples.
- Boards do not share information.
- The translations were not checked by native speakers.

## Parts to carry over from the prototype

Places in `prototype/Main.dc.html`:

| Name | Purpose |
|---|---|
| `GP`, `CAD`, `STR`, `gait` | Stride by speed. The planted foot stays fixed on the ground |
| `lightAt`, `phase`, `TIMES` | Sun, moon, shadow and sky colour by the clock |
| `zoneOf`, `setZone` | Time zone, daylight saving, sunrise and sunset |
| `PLACES`, `draw3` | Six places, the same drawing from the side and at eye level |
| `self` | Motion of the selfie character during a run |
| `fl*`, `ft*`, `fh*`, `th*`, `sn*` in `defs` | Drawings of the wardrobe pieces, front and side |

## Building the prototype again

```bash
cd design/source && mkdir -p project && sh build.sh
```

Needs Python 3 and Node. The output goes to `project/` and is not added to the repository. The scripts patch each other in order and are no example for app code. The boards of directions B and C are only in the online prototype.
