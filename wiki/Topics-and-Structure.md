# Topics and Structure

| Where | What to look for |
| --- | --- |
| [Routine.kt](https://github.com/sumoward/learn-kotlin/blob/master/src/main/kotlin/ie/ward/routine/Routine.kt) | Sealed step states, value-class stars, duration targets, extension labels |
| [Board.kt](https://github.com/sumoward/learn-kotlin/blob/master/src/main/kotlin/ie/ward/routine/Board.kt) | Data-class snapshots, nullable next step, atomic updates, cold ticker |
| [Main.kt](https://github.com/sumoward/learn-kotlin/blob/master/src/main/kotlin/ie/ward/routine/Main.kt) | Console commands, rendering, injected clock |
| [BoardStore.kt](https://github.com/sumoward/learn-kotlin/blob/master/src/main/kotlin/ie/ward/routine/BoardStore.kt) | Store interface, parser, canonical restore and atomic file replacement |
| [RoutineBoardTest.kt](https://github.com/sumoward/learn-kotlin/blob/master/src/test/kotlin/ie/ward/routine/RoutineBoardTest.kt) | Clock-driven tests, concurrent updates, collectors, CLI and files |
| [build.gradle.kts](https://github.com/sumoward/learn-kotlin/blob/master/build.gradle.kts) | Build-level Kotlin DSL; the sample has no app-level DSL |
| [Compose screen](https://github.com/sumoward/learn-kotlin/blob/master/app/src/main/java/ie/ward/routine/android/RoutineBoardScreen.kt) and [Room store](https://github.com/sumoward/learn-kotlin/blob/master/app/src/main/java/ie/ward/routine/android/RoomBoardStore.kt) | Illustrative excerpts outside the JVM build |

Trace an interactive tap from `Main.kt` to `RoutineBoard.tap` and back
to console rendering. Then compare the Compose excerpt: it consumes the
same `StateFlow` and reads the same clock time base, but its collector and
UI are not built or tested here. Continue with [Learning Notes](Learning-Notes).
