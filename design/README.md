# kipmusic: design

The rules for behaviour are in the [product document](../docs/superpowers/specs/2026-12-28-kipmusic-design.md), the build order in the [roadmap](../docs/superpowers/plans/2026-12-28-kipmusic-roadmap.md).

| Path | Content | Used by |
|---|---|---|
| `screens/` | Pictures of the app, 390x844 phone, double resolution | Comparing the look |
| `values.json` | Colours, day and weather values, speed and stride tables, wardrobe choices, durations | A test compares them with the app |
| `texts.json` | First interface texts in Turkish, English, German and Spanish | A test compares them with the app |
| `source/app_icons.py` | Writes the app icons of all colours | Run it after a change to the icon |

The clickable prototype of December 2026 showed the menus on a phone in the hand of the character. The app no longer looks like that, so the prototype and its build scripts were removed. They are in the git history before version 0.22.0.

## Screens

| Section | Screens |
|---|---|
| Home | [Home](screens/Home.jpg), [Home during a run](screens/HomeRun.jpg), [More](screens/More.jpg), [Settings](screens/Settings.jpg) |
| Music | [Library](screens/Music.jpg), [Player](screens/Player.jpg), [Add music](screens/AddMusic.jpg), [Sound](screens/Sound.jpg), [Headphones](screens/Headphones.jpg) |
| Run | [New run](screens/NewRun.jpg), [City, night](screens/RunCity.jpg), [Coast road, sunset](screens/RunRoad.jpg), [Mountain, snow](screens/RunMountain.jpg), [Full screen](screens/FullScreen.jpg), [Locked](screens/Locked.jpg), [Break](screens/Break.jpg), [Summary](screens/Summary.jpg) |
| Character | [Clothes](screens/Character.jpg), [Scenery](screens/Scenery.jpg), [Theme](screens/Theme.jpg) |
| History | [Calendar](screens/Calendar.jpg), [Progress](screens/Progress.jpg), [Awards](screens/Awards.jpg), [Weekly recap](screens/Recap.jpg), [Gallery](screens/Gallery.jpg), [Memory](screens/Memory.jpg) |
| Other | [Water](screens/Water.jpg), [Podcast](screens/Podcast.jpg) |
