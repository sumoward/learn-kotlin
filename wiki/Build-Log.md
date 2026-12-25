# Build Log — learn-kotlin (Day 4, 2026-12-20)

1. Verified live repo first: scaffold-only at `523acd3` (ACCESSIBILITY.md
   already added by the community-standards fill job on 2026-12-19).
2. Environment had no JDK/Kotlin: fetched Temurin JDK 21.0.13 and Kotlin
   compiler 2.1.21, plus kotlinx-coroutines 1.10.2 and the JUnit Platform
   console launcher from Maven Central.
3. Wrote the core (`Routine.kt`, `Board.kt`, `BoardStore.kt`), console UI
   (`Main.kt`), 10 kotlin.test tests, and the Android Compose screen +
   Room store under `app/`.
4. Compiled with `kotlinc`; ran tests via JUnit Platform console:
   **10 found, 10 successful, 0 failed**. Ran `--demo` and an interactive
   session with `--save` for real; captured demo output to
   `examples/demo-output.txt` (UTF-8 encoding fix needed, see
   AI-Lessons-Learned).
5. README rewritten with real demo output; ACCESSIBILITY.md already
   present; LICENSE / CODE_OF_CONDUCT (untouched) / CONTRIBUTING /
   SECURITY / templates already in scaffold. CI was originally staged
   outside the workflow directory; the review added the real
   [CI workflow](https://github.com/sumoward/learn-kotlin/blob/master/.github/workflows/ci.yml).
   About/topics were not exposed by the original connector.
6. Wiki Home / Ideas / AI-Lessons-Learned / Build-Log written under
   `wiki/`; GitHub wiki UI publish still pending a browser session, same
   as Days 1–3.
7. Head re-checked immediately before pushing; single snapshot push.
