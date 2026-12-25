# AI Lessons Learned

## Verify the build, not just the source

The original build log records testing with `kotlinc` and the JUnit
console when Java and Gradle were not initially available. In the review,
JDK 21 and Gradle 8.12.1 ran the repository build. Maven Central returned
HTTP 429; Google's mirror served the same dependency. The
[init script](https://github.com/sumoward/learn-kotlin/blob/master/.github/maven-central-mirror.init.gradle)
handles Maven Central repositories declared in settings or in a project.
CI also checks the console transcript: the original capture needed a
UTF-8 stdout fix before its emoji and stars rendered correctly.

## A passing demo didn't verify an interactive app

The demo never reads stdin. The review piped a tap sequence into
`gradle run` and got an unchanged board, while the generated launcher
processed the inputs. The JavaExec task now assigns standard input from
Java's `System.in` field (escaped with backticks in Kotlin). Test the
documented entry point as well as the underlying program.

## Atomic publication alone isn't an atomic transition

`StateFlow.update` originally published a new list, but the tap decided
the new entry before entering the update. Two taps could read the same
Todo entry. The fix computes from the snapshot supplied to `update`
instead; the regression test coordinates two writers so it exercises a
retry. A collector test checks what a reader sees rather than treating
the stream as a log of all events.

## A file round-trip isn't a restart test

The original round-trip kept a Doing step but didn't check what happened
when the CLI clock restarted. The review compared a continuous run with
a resumed one: the original app scored four minutes as zero after a
restart. The save now records the clock as well as the board, and the
test finishes a step across two CLI invocations.

## Be precise about what Android code proves

The Compose and Room files illustrate how an Android host could consume
the core. They are not an Android build: `app/` is not registered in
`settings.gradle.kts` and there is no Activity or manifest. A JVM pass
doesn't verify Compose rendering or Room integration. The timer excerpt
reads the host's clock relative to the recorded start instead of treating
time since composition as time since the tap.

See the [original build log](Build-Log) or return to [Learning Notes](Learning-Notes).
