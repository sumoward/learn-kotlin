# learn-kotlin — Kids' morning routine board

Day 4 of a 63-day series of small sample apps, one per language
([plan](https://github.com/sumoward/learn-rust) started 2026-12-17).
Kotlin's sample is a real family app: Oscar and Padraig tap through their
school-morning routine — get dressed, breakfast, brush teeth, pack bag,
shoes and coat — against a target time for each step, earning stars.

## Why this app for Kotlin

Kotlin is the modern Android language, and Jetpack Compose is its UI
toolkit. The interesting design point is the split this repo demonstrates:

- **`src/main/kotlin/ie/ward/routine/`** — the whole brain, plain Kotlin
  with no Android dependency: the step model, a sealed `StepState`, the
  board held in a coroutines `StateFlow`, star scoring, and a persistence
  interface. It compiles and is tested on any JVM.
- **`app/src/main/java/ie/ward/routine/android/`** — the Compose screen
  (`RoutineBoardScreen.kt`) and a Room-backed store (`RoomBoardStore.kt`).
  The UI only collects the `StateFlow` and sends taps back; it contains no
  business logic. These are illustrative excerpts, not a runnable Android
  module, and are not wired into `settings.gradle.kts`.
- **`Main.kt`** — a console version of the same board, so the sample runs
  anywhere: scripted demo, or interactive tapping with an optional save file.

## Run it

Install **JDK 21** and **Gradle 8.12.1** (the versions used by CI). This
repository does not include a Gradle wrapper. Check them with
`java -version` and `gradle --version`, then run from the repo root:

```bash
gradle run --args=--demo
gradle run
gradle run --args="--save board.txt"
gradle build
```

The demo is scripted and needs no input. In interactive mode, type
`1`, `+4`, then `1` again (press Enter after each): Get dressed finishes
in four simulated minutes and earns two stars. Use `r` to reset the board
or `q` to quit. `--save <file>` persists one board and its clock in a local
plaintext file. Run again with the same path to resume. Older saves
without a clock resume at the latest in-progress start minute, or zero
if nothing is in progress. Use a UTF-8 terminal for emoji and stars.

If Maven Central responds with HTTP 429, CI's [mirror init script](.github/maven-central-mirror.init.gradle)
redirects Gradle's Maven Central repositories to Google's mirror:

```bash
gradle -I .github/maven-central-mirror.init.gradle --no-daemon --console=plain build
```

The same `-I` option works with the other commands above.

## Terminal demo (real output)

```text
🌅 Oscar's morning board — 0/5 done, 0%, ☆
  1. ⬜ 👕 Get dressed (target 5m) — to do
  2. ⬜ 🥣 Eat breakfast (target 10m) — to do
  3. ⬜ 🪥 Brush teeth (target 2m) — to do
  4. ⬜ 🎒 Pack school bag (target 3m) — to do
  5. ⬜ 👟 Shoes and coat (target 3m) — to do
  Next up: 👕 Get dressed

...

Padraig finished with ★★★★★★★★ (8 stars)
```

Full captured output: [`examples/demo-output.txt`](examples/demo-output.txt).

## How scoring works

Each step has a target (teeth: 2 minutes, breakfast: 10). Finishing earns
1 star, finishing at or under the target earns 2, and taking at most half
the target earns 3.
Tapping a finished step does nothing; tapping an unknown step returns `null`.

## Kotlin features on show

Work through the [hands-on Kotlin lessons](docs/lessons.md), then use the
[wiki source pages](wiki/) for setup, a code map, and notes from the AI-assisted
review. The wiki pages are kept in the repository because a published
[GitHub wiki](https://github.com/sumoward/learn-kotlin/wiki) was not available.

- Sealed interface `StepState` (`Todo` / `Doing` / `Done`) with exhaustive
  `when` — add a state and every renderer stops compiling until handled.
- `data class` + `copy()` for immutable board updates published through
  `MutableStateFlow.update`.
- `@JvmInline value class Stars` with an `operator fun plus` — star counts
  that cannot be mixed up with plain `Int`s; nullable and generic usages
  can still box a value class.
- Null safety: `nextStep: BoardEntry?`, safe calls, `firstOrNull`,
  `toIntOrNull` when parsing the save file.
- Coroutines `Flow` (`elapsedTicks`) for the live step timer — `delay`
  suspends instead of blocking a thread, and cancelling the collector
  (leaving the screen) cancels the timer.
- `kotlin.time.Duration` (`5.minutes`, `inWholeMinutes`), extension
  functions (`StepState.label()`, `Duration.asClock()`), destructuring,
  string templates, and `require` guards in
  `init` blocks.
- Compose: `collectAsStateWithLifecycle`, `LazyColumn` with stable keys,
  `LaunchedEffect` collecting the timer flow, semantics/content
  descriptions for accessibility.
- Room: `@Entity` / `@Dao` / `@Database` implementing the same
  `BoardStore` interface as the JVM file store.

## Tests

The suite in `src/test/kotlin/ie/ward/routine/RoutineBoardTest.kt`
(kotlin.test on JUnit 5) covers board transitions and concurrent updates,
scoring boundaries, StateFlow collection, timer validation, file
round-trips and invalid rows, CLI input errors, and resuming a saved clock.

## Project layout

```text
src/main/kotlin/ie/ward/routine/   core model, board, store, console UI
src/test/kotlin/ie/ward/routine/   kotlin.test suite
app/src/main/java/.../android/     illustrative Compose and Room excerpts
wiki/                              wiki source pages
docs/lessons.md                     guided Kotlin exercises
.github/workflows/ci.yml           pinned JVM build and demo verification
examples/demo-output.txt           captured --demo output
```

## Licence

MIT — see [LICENSE](LICENSE). Community files: [CONTRIBUTING](CONTRIBUTING.md),
[CODE_OF_CONDUCT](CODE_OF_CONDUCT.md), [SECURITY](SECURITY.md),
[ACCESSIBILITY](ACCESSIBILITY.md).
