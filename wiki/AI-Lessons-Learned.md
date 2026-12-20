# AI Lessons Learned — learn-kotlin

## What the AI got wrong

- **Assumed a JDK existed.** The build environment had no Java at all, so
  the first plan (just run Gradle) was dead on arrival. Fix: downloaded
  Temurin JDK 21 and the Kotlin 2.1.21 compiler into the workspace and
  compiled/tested directly with `kotlinc` + the JUnit Platform console
  launcher, while still shipping a normal `build.gradle.kts` for humans.
- **Emoji turned into `?` in the demo capture.** The JVM's default stdout
  encoding in that shell was not UTF-8, so every emoji/star printed as `?`
  even though the strings were correct. Fix: `-Dstdout.encoding=UTF-8`
  (and `LANG=C.UTF-8`) when capturing; a reminder that "the code is right"
  and "the terminal shows it right" are different claims.
- **PATH export silently failed** (`java: command not found` after
  exporting `JAVA_HOME=~/...` and prepending to `PATH` in the same command),
  while `kotlinc` still worked because it reads `JAVA_HOME` itself. Using
  the full `java` path removed the ambiguity.
- **The Android half cannot be compiled here** (no Android SDK). Rather
  than pretend, the Compose/Room code is kept small, uses only stable APIs,
  and is labelled source-complete-but-uncompiled in the README and file
  header. The tested core is what the UI renders, which is the part that
  can actually be verified.

## What Kotlin taught

- **Sealed types make the compiler a checklist.** `StepState` as a sealed
  interface means every `when` (console marker, Compose button, save-file
  writer, Room mapper) is exhaustive; adding a `Skipped` state would break
  compilation in exactly the places that must handle it.
- **StateFlow is the Compose contract.** Publishing a fresh immutable
  `ChildBoard` per tap (`MutableStateFlow.update` + `copy`) is precisely
  what `collectAsStateWithLifecycle` wants — the same state object is
  trivially assertable in JVM tests, no UI test needed for logic.
- **Value classes are free type safety.** `@JvmInline value class Stars`
  with `operator fun plus` stops star counts being added to minutes, with
  no wrapper object at runtime.
- **Null safety shapes the API.** `nextStep: BoardEntry?` forces the
  "all done" branch to exist in both UIs; `toIntOrNull` + `mapNotNull`
  makes save-file parsing total — corrupt lines are skipped, never thrown.
- **Coroutines replace timer threads.** `elapsedTicks` is a cold `Flow`
  built on `delay`; the Compose `LaunchedEffect` collector cancelling on
  leaving composition is the whole lifecycle story.
- **Injected clock beats sleeping in tests.** `RoutineBoard` takes a
  `() -> Int` minute clock, so star-band tests are instant and exact.
