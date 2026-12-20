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
  business logic. This module needs the Android SDK / Android Studio to
  build, so it is source-complete but was not compiled in the environment
  that produced this sample — the core it drives was.
- **`Main.kt`** — a console version of the same board, so the sample runs
  anywhere: scripted demo, or interactive tapping with an optional save file.

## Run it

With Gradle (JDK 21):

```bash
gradle run --args="--demo"     # scripted morning for both boys
gradle run                      # interactive: type a step number to tap it
gradle test                     # 10 kotlin.test / JUnit 5 tests
```

Interactive commands: a step number taps it (tap again to finish), `+5`
advances the clock five minutes, `r` resets, `q` quits. Add
`--args="--save board.txt"` to persist the board between runs.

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
1 star, beating the target earns 2, beating it by half earns 3. Tapping a
finished step does nothing; tapping an unknown step returns a failed
`Result` rather than throwing across the UI boundary.

## Kotlin features on show

- Sealed interface `StepState` (`Todo` / `Doing` / `Done`) with exhaustive
  `when` — add a state and every renderer stops compiling until handled.
- `data class` + `copy()` for immutable board updates published through
  `MutableStateFlow.update`.
- `@JvmInline value class Stars` with an `operator fun plus` — star counts
  that cannot be mixed up with plain `Int`s, at zero runtime cost.
- Null safety: `nextStep: BoardEntry?`, safe calls, `firstOrNull`,
  `toIntOrNull` when parsing the save file.
- Coroutines `Flow` (`elapsedTicks`) for the live step timer — `delay`
  suspends instead of blocking a thread, and cancelling the collector
  (leaving the screen) cancels the timer.
- `kotlin.time.Duration` (`5.minutes`, `inWholeMinutes`), extension
  functions (`StepState.label()`, `Duration.asClock()`), `runCatching` /
  `Result`, destructuring, string templates, and `require` guards in
  `init` blocks.
- Compose: `collectAsStateWithLifecycle`, `LazyColumn` with stable keys,
  `LaunchedEffect` collecting the timer flow, semantics/content
  descriptions for accessibility.
- Room: `@Entity` / `@Dao` / `@Database` implementing the same
  `BoardStore` interface as the JVM file store.

## Tests

10 tests in `src/test/kotlin/ie/ward/routine/RoutineBoardTest.kt`
(kotlin.test on JUnit 5) cover the fresh board, tap start/finish, star
bands, no-op and unknown-step taps, completion/reset, StateFlow
publication, the tick flow, clock formatting, file-store round-trip
(including skipping unknown step ids from an old save), and model
validation. All 10 pass.

## Project layout

```text
src/main/kotlin/ie/ward/routine/   core model, board, store, console UI
src/test/kotlin/ie/ward/routine/   kotlin.test suite
app/src/main/java/.../android/     Compose screen + Room store (Android Studio)
wiki/                              Home, Ideas, AI-Lessons-Learned, Build-Log
docs/github-actions-ci.yml         CI, staged (App cannot write workflows)
examples/demo-output.txt           captured --demo output
```

## Licence

MIT — see [LICENSE](LICENSE). Community files: [CONTRIBUTING](CONTRIBUTING.md),
[CODE_OF_CONDUCT](CODE_OF_CONDUCT.md), [SECURITY](SECURITY.md),
[ACCESSIBILITY](ACCESSIBILITY.md).
