# Learning Notes

Use the [hands-on Kotlin guide](<https://github.com/sumoward/learn-kotlin/blob/master/docs/lessons.md>)
for eight exercises. Start with [Setup and Build](Setup-and-Build) if you
haven't run the console board.

- **Predict the compiler error.** Add a case to `StepState`. Which
  exhaustive `when` expressions now need a branch?
- **Model absence.** A finished board has no `nextStep`. Render a
  fallback with `?.` and `?:`, not `!!`.
- **Know what a copy shares.** A data-class `copy()` does not clone
  collections. A read-only list reference is not deep immutability.
  `Stars` distinguishes counts from minutes in code, but generic and
  nullable uses can box it.
- **Keep units and time explicit.** Compare duration thresholds as
  `Long` values, and drive the board with a fake minute clock in tests.
- **Separate state from events.** A cold ticker starts for each collector;
  a hot `StateFlow` exposes its latest state. Updates can retry, so
  compute from the snapshot passed to the update.
- **Read the build as Kotlin.** The DSL configures Gradle, not the routine.

After the exercises, try an [extension idea](Ideas) or follow the
[code map](Topics-and-Structure) back to the implementation.
