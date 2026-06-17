# SubTime ⚽

A mobile **Android** app for tracking soccer substitutions and fair playing time in
**9v9** matches, built around the standard **goalkeeper + 3‑3‑2** formation
(1 keeper, 3 defenders, 3 midfielders, 2 forwards).

Built with **Kotlin** and **Jetpack Compose** (Material 3).

## What it does

- **Match clock** with start/pause, configurable half length, and a "Next half" button.
  Playing time is only accrued while the clock is running.
- **Live field view** showing the 3‑3‑2 formation on a pitch, colour‑coded by role
  (GK / defense / midfield / forward). Each slot shows the player's number, name, and
  minutes played this game.
- **One‑tap substitutions** — tap a field slot, then tap a bench player to swap them in
  (or tap two field slots to swap positions). The outgoing player goes straight to the bench.
- **Fair‑time tracking** — every player accumulates field time across the whole game,
  surviving halves. The bench is sorted by least time played, and the freshest player is
  highlighted so it's easy to see who's due to come on.
- **Suggest** button — instantly swaps the player who has been on longest for the bench
  player who has played the least.
- **Roster management** — add, edit, and remove players (name + optional jersey number).
- **Auto‑fill line‑up** — fill empty slots with the least‑played bench players.
- **Persistent** — roster, line‑up, clock, and playing time are saved automatically
  (SharedPreferences), so the game survives the app being closed.

## How to use it during a game

1. On the **Roster** tab, add your squad.
2. On the **Game** tab, set the half length (⋮ menu → *Set half length*).
3. Tap **Auto‑fill line‑up** (⋮ menu) to seed the 3‑3‑2, or place players manually.
4. Press **Start** when the whistle blows.
5. To substitute: tap a player on the field, then tap a bench player — or just press
   **Suggest** to rotate your most‑tired player for your freshest.
6. Press **Next half** at the break; playing‑time totals carry over.

## Building

This is a standard Gradle Android project. Requirements:

- Android Studio (Koala or newer) **or** the Android command‑line SDK
- JDK 17
- Android SDK with **API 34** (`compileSdk = 34`, `minSdk = 24`)

Then:

```bash
# from the project root
./gradlew assembleDebug      # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug       # install on a connected device/emulator
```

Or simply open the project in Android Studio and press **Run**.

> Note: the project ships with the Gradle wrapper (Gradle 8.9). You'll need a local
> Android SDK; Android Studio creates `local.properties` with its location automatically,
> or set `ANDROID_HOME` / `sdk.dir`.

## Project layout

```
app/src/main/java/com/subtime/
├── MainActivity.kt        # Compose host + bottom-nav (Game / Roster)
├── Model.kt               # Player, Role, Position, Formation (3-3-2), GameState
├── GameViewModel.kt       # clock, time accrual, subs, JSON persistence
└── ui/
    ├── Theme.kt           # Material 3 theme (pitch colours)
    ├── GameScreen.kt      # pitch, line-up, bench, substitution flow
    └── RosterScreen.kt    # add / edit / remove players
```

## Formation

```
            LF        RF          ← forwards (2)

      LM        CM        RM      ← midfield (3)

      LB        CB        RB      ← defense (3)

                GK                ← goalkeeper (1)
```
