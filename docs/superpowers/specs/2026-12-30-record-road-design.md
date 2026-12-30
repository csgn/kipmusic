# Record road: design

Status: waiting for approval. No code is written before that.

## Intent

Running earns something to look forward to. The user picks a road, runs its distance, does small tasks with music on the way and opens a record at the end. Looking back along the road shows what was lived on it.

**Goals:** a reason for the next run, an exciting opening, a past worth scrolling through.
**Not goals:** real coupons, sponsors, accounts, a server, clothes as rewards. All clothes stay free.
**Must not happen:** pressure to run on rest days, a second distance counter on the run screen, places drawn on the map. Places are scenery and belong to the theme.

## Approaches

| Approach | For | Against |
|---|---|---|
| Daily task list with chests | Simple | A list to work off, punishes rest days |
| One fixed journey through places | Clear picture | Ends, and mixes places with scenery |
| **Forked, endless road of records (chosen)** | A choice every time, grows with the runner, holds the past | More rules |

## Rules

**Roads**
1. From where the runner stands, three roads lead to the same next target.
2. The usual run is the mean distance of the counting runs of the last 28 days, at least 2 km. Without any it is 3 km.
3. Lengths are rounded to half a kilometre: single 1 x, EP 2.2 x, album 3.6 x the usual run.
4. Lengths are set when the target appears and do not change afterwards.
5. A new target appears when a road is finished. There is no last one. Beyond the target only dotted lines are seen.
6. There is no time limit.

**Running**
1. Only distance run after a road was chosen counts. Runs without a road are recorded as before.
2. The whole distance has to be run. What is run beyond the end is not carried over.
3. Giving up asks first. It sets the distance and the tasks of the road to zero. The next road, or the same one chosen again, starts at zero.
4. Runs, totals, medals and memories are never touched by giving up.
5. Deleting a run takes its distance off an unfinished road. A finished road stays finished.

**Tasks**
1. A single has one task, an EP two, an album three. Each belongs to one equal part of the road.
2. The task of the current part is active. Passing the end of the part without it misses it, the road goes on.
3. The kinds need only what the app already records:

| Kind | Done when |
|---|---|
| Warm-up | The first song of a run is run at least 10 % slower than the usual pace |
| No stop | Three songs in a row without pausing the run |
| New sound | A song is heard to the end that was never played in a run before |
| Lift | One whole song is run at least 5 % faster than the usual pace |
| Favourite | A favourite song is heard to the end |

4. The same kind does not come twice on one road. A kind that cannot be done, such as Favourite without favourites, is not offered.

**Coupons**
1. A record holds one coupon and one more for each task done: at most 2, 3 and 4.
2. The longer the road, the more valuable the pool it draws from. One record holds no coupon twice.
3. There is no sponsor yet. The coupons are made up: coffee, running shoes, a healthy meal, a sports drink and the like, without brands and codes.
4. Each one says "Sample" wherever it is shown, so nobody tries to use it in a shop.
5. What a record holds is decided and saved when the road is finished, not during the animation. Closing the app loses nothing.

## Screens

1. **Record road:** the map on the background of the app, colours from the theme. Three roads with sleeves and lengths, note marks for tasks, a panel with "Take this road". On a road under way: distance so far, "Give up", "Start run".
2. **Tasks:** opens from a note mark, lists the tasks of the road.
3. **Run:** the distance stays the only one. The goal bar becomes the parts of the road with the sleeve at its end. A run with a goal of its own keeps its bar. The active task is a small label, counted in songs.
4. **Opening:** the sleeve shakes. On a touch the record shoots out spinning, one beam rises for each coupon, notes fly, the pictures at the ends of the beams spin and stop one after another, then a flash, confetti and the coupons. About five seconds, "Skip" at any time. With animations off the coupons are shown at once. A rising sound goes with it and is silent when the phone is.
5. **Coupons:** new ones on top, used ones below. A touch marks one as used.
6. **Past:** scrolling down the map. Each finished record has a photo of its runs as sleeve, or their place if there is none. Its title is the most special thing about it: a personal record, else rain or snow, else the place. Roads not taken stay dotted.
7. **A record:** its runs, the songs, the coupons and the way into the memories.

Runs from before this feature are not on a road. They stand below the first one as the beginning: the first run, the longest and those with photos.

The map opens from the home screen in both styles. The run summary offers the opening when a road was finished. A record not opened yet waits on the map.

## Building

- The rules are plain Kotlin in `core` (`Road.kt`) and tested there: lengths, progress, parts, tasks, what a record holds. Chance is passed in.
- `data` gets tables for roads, the distance of each run on a road, tasks and coupons, with an automatic migration from version 4 to 5. They belong to the backup.
- `RunRecorder` feeds distance, songs and pauses to the road. A run that is resumed after the app was closed goes on with its task.
- The interface texts come in Turkish, English, German and Spanish.

Left to the builder: exact tables, the drawing of the roads, the number and the values of the sample coupons.

## Done when

- Every rule above has a test that failed first, and the whole suite is green.
- All seven screens are looked at in four languages, on a small screen and with large text.
- An update from 0.21.0 keeps all runs, and a backup brings back roads and coupons.
