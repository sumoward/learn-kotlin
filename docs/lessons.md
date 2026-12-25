# Learn Kotlin by changing the morning board

Start with the [setup in the README](../README.md#run-it). Run `gradle test`
before making changes. Try each exercise on a scratch branch, rerun the
tests, and undo the exercise before starting the next unless you want to
keep it. Add temporary assertions to [RoutineBoardTest.kt](../src/test/kotlin/ie/ward/routine/RoutineBoardTest.kt)
to check your predictions. Everything in these exercises runs on the JVM;
the Android excerpts are not compiled by this project.

## 1. Let a sealed interface enumerate the states

Read [Routine.kt](../src/main/kotlin/ie/ward/routine/Routine.kt). `StepState`
has three cases with different data: the singleton `Todo`, `Doing` with a
start minute, and `Done` with elapsed time and stars. A step cannot be
`Todo` and have an elapsed time in this model. In `StepState.label()`,
the `Done` branch can use `tookMinutes` because the compiler knows the
receiver's subtype there.

**Try it:** add `data object Skipped : StepState` and run
`gradle compileKotlin`. Find each non-exhaustive `when` the compiler reports.
Compare with the file reader's `when` over strings: it needs an `else`
because any string can arrive on disk. The Android excerpts also have
state switches, but their diagnostics will not appear in this build.

## 2. Make absence explicit with a nullable type

In [Board.kt](../src/main/kotlin/ie/ward/routine/Board.kt),
`entries.firstOrNull { !it.isDone }` gives `nextStep` the type
`BoardEntry?`. The `?` is part of the type. A safe call (`?.`) runs
only when the receiver is not null; the Elvis operator (`?:`) supplies
a fallback. [Main.kt](../src/main/kotlin/ie/ward/routine/Main.kt)
uses those operators to choose between a next-step label and a celebration.

**Try it:** derive `board.nextStep?.step?.title ?: "Nothing left"` for a
fresh board and a completed one. Assert `"Get dressed"` and
`"Nothing left"` respectively. Remove the first `?.` and see why
the compiler rejects the dereference. No `!!` is needed.

## 3. Use `copy` to replace state, not deep-clone it

`BoardEntry` and `ChildBoard` are data classes. Their generated equality
compares constructor properties; their generated `copy` reuses properties
you do not replace. `RoutineBoard.tap` builds a new list with `map` and
replaces one entry instead of editing a published list. A Kotlin `List`
reference is read-only, not a guarantee that no other reference can mutate
the backing collection.

**Try it:** construct a `ChildBoard` with a `MutableList<BoardEntry>`, call
`copy()`, then clear the original mutable list. Both boards see the list
become empty. Repeat with `copy(entries = entries.toList())` and check
that the copied list keeps its entries. The entries are still shared
values; copying the list does not recursively clone them.

## 4. Use a value class for units the compiler can distinguish

`@JvmInline value class Stars(val count: Int)` wraps a single value,
validates it in `init`, and overloads `+` for another `Stars`. The
compiler can often represent a non-null value class as its underlying
type on the JVM. Uses such as `Stars?`, `Any`, or a generic `List<Stars>`
can require boxing; don't promise zero allocations.

**Try it:** check that `Stars(2) + Stars(1)` gives `Stars(3)`, then try
`Stars(2) + 1` and predict the compiler error. Pass `Stars(2)` to
a function accepting `Any` and notice that its type at that boundary
still identifies it as a `Stars`, not an ordinary `Int`.

## 5. Extend types and compare durations without overflowing

`StepState.label()` and `Duration.asClock()` are extension functions:
they have receiver syntax but do not add members to either type. The
standard `5.minutes` extension builds a `Duration`.
`starsFor` compares whole minutes: three stars at or under half the
target, two at or under the full target, one otherwise.

**Try it:** test 5, 10, 11 and `Int.MAX_VALUE` minutes against breakfast's
10-minute target. Expect 3, 2, 1 and 1 stars. In a scratch change, remove
`.toLong()` **before** multiplying by two. The largest elapsed value
wraps to a negative `Int` and wrongly earns three stars. Casting after
multiplication cannot undo the wrap. Also try
`(3.minutes + 5.seconds).asClock()` with the duration companion imports:
it renders `3:05`.

## 6. Inject time to make tests deterministic

`RoutineBoard("Oscar") { minute }` takes a function that reads time
when a tap needs it. The console increments its own simulated time;
the domain does not sleep or read the system clock. An in-progress
step stores its start minute, so the start and the resumed clock must
use the same time base.

**Try it:** start a step with `minute = 10`, set it to `14`, and
finish. Assert four elapsed minutes without waiting. Then try the CLI
with `--save`: enter `+10`, `1`, `+2`, `q`, restart with the same
file, then enter `+2`, `1`, `q`. It should still report four minutes.
Inspect `# clock=14` in the save and compare it with the step's duration.

## 7. Compare cold Flow and hot StateFlow

`elapsedTicks` creates a cold flow: each collector starts at zero, and
`delay` suspends rather than blocking a thread. `RoutineBoard.state` is a
hot `StateFlow`: it always has a current value, even without collectors.
A new collector sees the current snapshot; a slow one may skip
intermediate snapshots. It is not an event log.

**Try it:** in a `runBlocking` test, collect two values twice with
`elapsedTicks(10.milliseconds).take(2).toList()`; both collections start
at zero. Then tap a board before collecting `board.state.first()`:
the first value already reflects the tap. Follow `tap` into
`_state.update`. Predict what two concurrent taps on a Todo step return:
one Doing and one Done. The transition reads the current entry inside
the update, which may retry, so the injected clock must be safe to
sample more than once. The suite coordinates competing writers to
exercise that retry, not just the final snapshot.

## 8. Read the Gradle Kotlin DSL as a build program

[build.gradle.kts](../build.gradle.kts) uses **Gradle's Kotlin DSL**,
not an app-level routine-builder DSL. The `plugins` block applies
Kotlin/JVM and the application plugin; `dependencies` declares
coroutines and test libraries. `tasks.named<JavaExec>("run")`
configures the existing Java execution task. Kotlin backticks let
`` System.`in` `` refer to Java's `in` field, even though `in` is a Kotlin
keyword.

**Try it:** run `gradle tasks --group application` and find `run`.
Temporarily remove its stdin configuration and try entering a step
number with `gradle run`. Restore the configuration and retry. Finally
run `gradle build`: it compiles the Kotlin sources, runs the tests, and
builds the JVM distribution without including `app/`.
