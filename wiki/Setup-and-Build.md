# Setup and Build

Install JDK 21 and Gradle 8.12.1, then open a terminal in the repository
root. Check `java -version` and `gradle --version`. There is no wrapper.

```text
gradle build
gradle run --args=--demo
gradle run
gradle run --args="--save board.txt"
```

In the interactive board, enter `1`, `+4`, and `1` on separate lines.
The first tap starts a step, `+4` advances the simulated clock, and the
second tap finishes it. `r` resets, `q` quits. With `--save <file>`,
use the same path when restarting to resume both steps and clock.
The save is local plaintext. Use a UTF-8 terminal for emoji and stars.

If Maven Central responds with HTTP 429, run
`gradle -I .github/maven-central-mirror.init.gradle --no-daemon --console=plain build`.
The [mirror init script](https://github.com/sumoward/learn-kotlin/blob/master/.github/maven-central-mirror.init.gradle)
also works with the run commands. The
[CI workflow](https://github.com/sumoward/learn-kotlin/blob/master/.github/workflows/ci.yml)
builds/tests the JVM project and compares the demo with
[the checked-in output](https://github.com/sumoward/learn-kotlin/blob/master/examples/demo-output.txt).

No Android SDK is needed for this build. The excerpts under `app/`
have no Activity, manifest, or Gradle module registration in this repo.
See [Topics and Structure](Topics-and-Structure) for how they relate to the core.
