# Minigames architecture

`minigames` is one Android app that holds several small offline games behind a game picker. The first four are:

| Game | Kind | Source |
|---|---|---|
| Slide puzzle | Turn-based, grid | Port from `../slidepuzzle` |
| Minesweeper | Turn-based, grid | New |
| Asteroids | Real-time, vector | New |
| Space Invaders | Real-time, sprites | New |

This document says how the code is split, what a game must provide to plug in, and in what order to build things. Each game still gets its own scope doc (like `slidepuzzle/MVP.md`) before work starts on it.

## Constraints

These carry over from slidepuzzle and apply to every game.

- **Offline.** No `INTERNET` permission. Generate or bundle all content on the device.
- **No game engine.** Kotlin and Jetpack Compose only. Asteroids and Space Invaders draw at most a few hundred shapes per frame, and a Compose `Canvas` driven by `withFrameNanos` handles that at 60 fps. An engine would add 30 to 40 MB and a second UI stack for four small games.
- **Game rules stay Android-free.** Every game's rules and simulation live in plain Kotlin with no `android.*` or `androidx.*` imports. They can be unit-tested on the JVM and moved to Kotlin Multiplatform later.
- **No new dependencies** unless something needs one. The only additions so far are `lifecycle-viewmodel-compose` (for `viewModel()` inside a game) and `lifecycle-runtime-compose` (for `ForegroundEffect`). Navigation 3 comes only if we need it. See "Navigation".
- **No saved progress in new games for now.** A game in progress is lost when the app process dies. High scores are always saved. The slide puzzle keeps the save it already had.
- **Build:** AGP 9.4.1, Kotlin 2.2.10, Compose BOM 2026.02.01, `compileSdk`/`targetSdk` 37, `minSdk` 32, Java 11. The JDK is the Android Studio JBR at `/Applications/Android Studio.app/Contents/jbr/Contents/Home`.

## Module layout

```
minigames/
├── build-logic/              included build with convention plugins
├── app/                      the shell: picker, navigation, theme, game catalog
├── core/
│   ├── engine/               pure Kotlin (JVM module): loop, math, collision, RNG, clock
│   ├── ui/                   Compose: design system, game canvas, touch controls, confetti
│   └── data/                 per-game key-value storage and leaderboards
└── games/
    ├── slidepuzzle/
    ├── minesweeper/
    ├── asteroids/
    └── invaders/
```

Dependency rules:

- `app` depends on every `games:*` module and on `core:*`.
- A `games:*` module depends on `core:*` only. **Games never depend on each other.** Anything two games share moves down into `core`.
- `core:engine` is a `kotlin("jvm")` module, so the compiler rejects Android imports there.
- `core:ui` and `core:data` are Android libraries.

Why modules and not packages in `app`: four games with their own screens, state, and tests will pass 10,000 lines. Module boundaries enforce the "games don't import each other" rule, give incremental builds, and let a game be deleted or added by editing `settings.gradle.kts` and the catalog.

### Inside a game module

```
games/minesweeper/src/main/java/pe/net/libre/minigames/minesweeper/
├── logic/        pure Kotlin rules and state. No Android imports.
├── ui/           Compose screens and components for this game
├── MinesweeperViewModel.kt
└── MinesweeperGame.kt     the MiniGame entry point
```

`logic/` sits inside an Android library, so nothing stops an Android import landing there. Keep it out by review, plus one unit test per game that scans `logic/` sources for `import android`. If that turns out to be too loose, split `logic/` into its own JVM module (`games:minesweeper:logic`). It costs an extra module per game, which is why it isn't the default.

### Convention plugins

Seven Android modules would each repeat the same `android {}` block. `build-logic` provides:

- `minigames.android.library`: compileSdk, minSdk, Java 11, test runner.
- `minigames.android.compose`: Compose plugin, BOM, Material 3, tooling.
- `minigames.game`: both of the above, plus `core:ui`, `core:data`, `core:engine`, and JUnit.
- `minigames.jvm.library`: for `core:engine`.

A game's `build.gradle.kts` is then three lines.

## The game contract

`core:ui` defines what the shell needs from a game:

```kotlin
interface MiniGame {
    /** Stable id. Used as the route and as the storage namespace. Never rename it. */
    val id: String
    val title: String
    val tagline: String

    /** Small live or static preview for the picker card. Must be cheap to draw. */
    @Composable fun Thumbnail(modifier: Modifier)

    /** The whole game, including its own start, play, and result screens. */
    @Composable fun Content(host: GameHost)
}

interface GameHost {
    /** This game's storage, namespaced by id. */
    val storage: GameStorage
    /** Leave the game and go back to the picker. */
    fun exit()
}
```

To pause, a game calls `ForegroundEffect(onForeground, onBackground)` from `core:ui` rather than reading a state from the host. The callbacks run synchronously on the lifecycle event, which matters: Compose stops producing frames once the app is hidden, so a state change would never be seen in time to save or stop a clock. `onBackground` also fires when the player closes the game.

`app` keeps the list:

```kotlin
val Catalog: List<MiniGame> = listOf(SlidePuzzleGame, MinesweeperGame, AsteroidsGame, InvadersGame)
```

No DI framework. Each game builds its ViewModel from `host.storage` with a small factory, as slidepuzzle's `MainActivity` does today.

Each game owns its internal screens (start, play, result) and its own back handling. The shell owns only the picker and the switch between picker and game. This keeps the contract small and lets turn-based and arcade games structure their flows differently.

## Two kinds of games

### Turn-based: slide puzzle, Minesweeper

Same pattern slidepuzzle already uses:

- Immutable state (`data class`) with pure transition functions: `state.reveal(cell)` returns a new state.
- The ViewModel holds the state in `mutableStateOf`, saves after each move, and runs a wall-clock timer that counts only while the game is in front (`GameClock` driven by `ForegroundEffect`).
- Compose recomposes on each state change. That's fine at human input rates.

The timer logic in slidepuzzle's `GameViewModel` (`onAppResumed`, `onAppPaused`, `tickClock`) moves to `core:engine` as `GameClock` so both games share it.

### Real-time: Asteroids, Space Invaders

Immutable copies at 60 fps would allocate thousands of objects per second, so real-time games use a different shape:

```kotlin
// core:engine
interface Simulation<Input> {
    /** Advance exactly one fixed step. */
    fun step(input: Input)
}

class FixedStepLoop(val stepNanos: Long = 16_666_667) {
    /** Runs as many fixed steps as the elapsed time covers, capped to avoid a spiral after a long pause. */
    fun advance(frameNanos: Long, step: () -> Unit)
}
```

- **The simulation is mutable and owned by one class** (`AsteroidsWorld`). It holds entities in plain arrays or lists and mutates them in `step`. It stays pure Kotlin, so tests can run 10,000 steps on the JVM and check rules: a bullet hitting a large rock spawns two medium rocks, the invader march speeds up as the count drops.
- **Fixed timestep.** Rules behave the same on 60, 90, and 120 Hz screens, and tests are deterministic given a seed.
- **World units, not pixels.** Each game picks a virtual size (Space Invaders 224 x 256, Asteroids 1000 x 1000 with wraparound). The renderer scales to fit and letterboxes. Rules never see screen size.
- **Rendering.** `core:ui` provides `GameCanvas(loop, world, onFrame) { drawScope -> ... }`. It runs `withFrameNanos` in a `LaunchedEffect`, advances the loop, bumps a frame counter that only the draw phase reads, and calls the game's draw lambda. Composition and layout don't rerun per frame, only drawing does.
- **Input** is a small value the UI fills and the sim reads each step (`AsteroidsInput(rotate: Float, thrust: Boolean, fire: Boolean)`). Touch controls, a keyboard, or a gamepad all write the same value.
- **Pause** stops the loop on `ForegroundEffect`'s `onBackground` and shows a pause overlay. Resume needs a tap, so the player isn't dropped into a live wave.
- **Saving.** Arcade runs aren't saved across process death, the same as a real cabinet. High scores are.

### Shared pieces in `core:engine`

Only what two games actually use. Don't build ahead.

- `Vec2` (value class or two floats), wrap and clamp helpers.
- Collision: circle vs circle (Asteroids), axis-aligned box vs box (Invaders).
- Seeded `Random` helpers so a seed reproduces a run in tests.
- `FixedStepLoop`, `GameClock`.

## Look and feel

- `core:ui` holds the shared components taken from slidepuzzle: `Backdrop`, `PuzzleButton` (renamed `GameButton`), `Stat`, `ConfettiBurst`, `formatTime`. Each component takes its colors as parameters with defaults, so a game can restyle them without forking.
- The picker and turn-based games use the slidepuzzle palette (mint ground, bright tiles) as the house style.
- Arcade games run full-screen on a dark ground with their own colors: vector white for Asteroids, the classic green and white for Space Invaders. They wrap `Content` in their own `MaterialTheme` and switch system bar icons to light while showing.
- All art is drawn in code. Asteroids is vector lines. Space Invaders sprites are small pixel grids written as string arrays in `logic/` and turned into `ImageBitmap`s once at startup. No image assets and no licensed artwork.
- Sound is not in the first version. When it arrives, use `SoundPool` behind a `Sfx` interface in `core:ui`, with short generated or CC0 clips, and a mute toggle in the shell.

## Persistence

`core:data`:

```kotlin
interface GameStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)   // null removes
    fun getInt(key: String, default: Int): Int
    fun putInt(key: String, value: Int)
    fun leaderboard(name: String, order: Order, capacity: Int = 10): Leaderboard
}

enum class Order { LOWER_IS_BETTER, HIGHER_IS_BETTER }

class Leaderboard {
    val entries: List<Long>               // best first
    val best: Long?
    fun submit(value: Long): Int?         // rank, 0 = new best, null if it didn't place
}
```

A tie ranks after the existing entry, so matching the best isn't a new best. `InMemoryGameStorage` backs unit tests. Add more value types (dates on scores, `getLong`) when a game needs them.

- Backed by one `SharedPreferences` file per game (`game.<id>`), so games can't collide on keys and clearing one game is easy.
- Each game encodes its own save format, as slidepuzzle's `Store.encode`/`decode` does, and returns null on anything unreadable so a bad save never crashes launch.
- Planned boards: slide puzzle "time" and "moves" per size, Minesweeper "time" per difficulty, Asteroids and Invaders "score".
- SharedPreferences is enough for this. Move to DataStore only if writes start showing up on the main thread in traces.

## Navigation

The shell has two places: the picker and one running game. Two options:

1. **Hand-rolled (recommended to start).** A `mutableStateOf<String?>` for the open game id, saved with `rememberSaveable`, plus a `BackHandler`. This is what slidepuzzle does now and it needs no dependency.
2. **Navigation 3** if we later want deep links (open a daily Minesweeper board from a notification) or ViewModels that are cleared when the player leaves a game.

With option 1, a game's ViewModel is scoped to the activity and survives after leaving the game. That's harmless here because ViewModels hold state only and real-time loops live in composition. Key them by game id with `viewModel(key = game.id)`.

## Game notes

Short notes to feed each game's own scope doc.

### Slide puzzle (port)

- Move `game/` to `games/slidepuzzle/.../logic/` and the screens to `ui/`. Rename the package to `pe.net.libre.minigames.slidepuzzle`.
- Move generic components to `core:ui`. Keep `Tile`, `PuzzleBoard`, and `SizePicker` in the game.
- Replace `Store` with `GameStorage` and two leaderboards. The app id changes, so there is no saved data to migrate.
- Replace `MainActivity`'s screen switch with `SlidePuzzleGame.Content(host)`.
- Carry over the three existing test files unchanged except for packages.

### Minesweeper

- Difficulties: 9x9 with 10 mines, 16x16 with 40, 16x30 with 99 (taller than wide, to suit portrait).
- Place mines after the first tap, so the first tap never hits a mine and opens an area. Seed placement so tests can reproduce a board.
- Reveal with tap, flag with long-press, and add a reveal/flag mode toggle for one-handed play. Tapping a revealed number whose flags are all placed clears its neighbors (chording).
- Expert doesn't fit a phone at a readable cell size, so the board needs pinch-zoom and pan. Build that as a `ZoomableBoard` in the game. Move it to `core:ui` only if a second game wants it.
- Flood fill must be iterative, not recursive, to stay safe on large empty areas.
- Tests: first tap is safe on every seed, flood fill reveals exactly the connected zero region and its border, win when all safe cells are open, loss on a mine.

### Asteroids

- Build this one before Space Invaders. It's the better first test of the real-time stack: few entity types, all vector drawing, circle collision, and wraparound.
- Controls: rotate left and right, thrust, and fire as on-screen buttons. Offer a virtual stick as a later option.
- Rules to cover in tests: screen wrap, rock splitting (large to two medium to two small), bullet lifetime, extra life every 10,000 points, wave cleared spawns the next wave, short spawn protection after a respawn.
- The UFO and hyperspace come after the first playable version.

### Space Invaders

- Grid of 5 x 11 invaders that steps sideways and drops a row at each edge. The step rate rises as invaders die. That rule makes the game, so test it.
- One player shot on screen at a time, as in the original. Invaders drop bombs from the lowest invader in a column.
- Four bunkers made of small cells that erode on hit. Store them as a bitmask per bunker, not as entities.
- Controls: drag anywhere in the lower part of the screen to move, tap or hold to fire. Decide during the build whether auto-fire is more fun on a phone.
- The mystery ship comes after the first playable version.

## Build order

Each step ends with `./gradlew test assembleDebug` passing and the app running with networking off.

1. **Skeleton.** Done. `build-logic`, `core:*`, the `MiniGame` contract, and a working picker. The picker look is temporary until the design pass.
2. **Port slide puzzle.** Done. It plays the same as the standalone app, the timer pauses in the background, and the in-progress board and best scores survive a force-stop. Checked on the Pixel 8 emulator.

Every game from here on is designed before it's built. Each one gets a scope doc and screen designs first.

3. **Minesweeper.** Second turn-based game. It shows which shared pieces were really shared and which were slidepuzzle-specific. Done. `PauseOverlay` moved into `core:ui` and the slide puzzle uses it too. `ZoomableBoard` stayed in the game as `Minefield`, since no second game wants it yet.
4. **Real-time stack and Asteroids.** `FixedStepLoop`, `GameCanvas`, touch controls, pause overlay. Done when a full game runs at a steady 60 fps on a mid-range device in a release build, measured with the GPU rendering profile, and pauses when backgrounded. Built, apart from the frame-rate check on a mid-range device: `FixedStepLoop` and the geometry helpers are in `core:engine`, `GameCanvas`, `ControlPad`, `ArcadeStat`, `ArcadeButton` and `LightSystemBarIcons` are in `core:ui`, and the game is `games:asteroids`. The world is 1000 x 2000 units and letterboxes to fit. There is no start screen: the picker opens straight into a run, and the top 5 scores show on game over.
5. **Space Invaders.** Reuses step 4. Most of the work is rules and sprites.
6. **Polish.** Picker thumbnails, app icon, sound, haptics.

Steps 2 and 3 can run in parallel after step 1, and so can steps 3 and 4. Step 5 needs step 4.

## Decisions

Confirmed:

- One app with a picker, not separate apps sharing a library.
- Each game is a Gradle module, and game rules stay in pure Kotlin.
- New games don't save a run in progress, only high scores.
- The slidepuzzle palette is the house style for the picker, and arcade games use their own dark looks. Both get a design pass before development.
- The standalone `slidepuzzle` project is frozen at its first git commit. Bug fixes happen in `minigames`.

Assumed, raise it if wrong:

- Hand-rolled navigation now, Navigation 3 only if we need deep links.

## Future work

Leave room for these. Don't build them yet.

- More games: 2048, Snake, Breakout, Sudoku, Klotski (from slidepuzzle's future list). Breakout and Snake reuse the real-time stack. Sudoku reuses the grid and zoom work from Minesweeper.
- Daily challenges with a date-based seed, for every game that takes a seed.
- Gamepad and keyboard input for Chromebooks and TVs. The `Input` value types already allow it.
- Kotlin Multiplatform. `core:engine` and each `logic/` package are the parts that move.
- Optional Play Games leaderboards. The game must still work fully offline.
