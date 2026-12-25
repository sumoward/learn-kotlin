package ie.ward.routine

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class RoutineBoardTest {

    @Test
    fun `fresh board starts all todo with the first step next`() {
        val board = ChildBoard("Oscar")
        assertEquals(5, board.entries.size)
        assertEquals(0, board.doneCount)
        assertEquals(0, board.progressPercent)
        assertFalse(board.isComplete)
        assertEquals("dressed", board.nextStep?.step?.id)
        assertEquals(Stars(0), board.totalStars)
    }

    @Test
    fun `tapping starts then finishes a step and awards stars`() {
        var minute = 450
        val board = RoutineBoard("Oscar") { minute }
        assertNotNull(board.tap("teeth"))
        assertTrue(board.board.entry("teeth")?.state is StepState.Doing)
        minute += 2 // exactly the 2-minute target
        val done = assertNotNull(board.tap("teeth"))
        assertEquals(StepState.Done(tookMinutes = 2, stars = Stars(2)), done.state)
        assertEquals(Stars(2), board.board.totalStars)
        assertEquals(20, board.board.progressPercent)
    }

    @Test
    fun `star bands reward beating the target`() {
        val breakfast = MorningRoutine.steps.first { it.id == "breakfast" } // 10m
        assertEquals(Stars(3), starsFor(breakfast, 5))  // half the target
        assertEquals(Stars(2), starsFor(breakfast, 10)) // on target
        assertEquals(Stars(1), starsFor(breakfast, 11)) // over target
        assertFailsWith<IllegalArgumentException> { starsFor(breakfast, -1) }
    }

    @Test
    fun `tapping a finished step is a no-op and unknown steps return null`() {
        var minute = 0
        val board = RoutineBoard("Padraig") { minute }
        board.tap("bag"); minute += 3; board.tap("bag")
        val before = board.board
        assertEquals(before.entry("bag"), board.tap("bag"))
        assertEquals(before, board.board)
        assertNull(board.tap("homework"))
    }

    @Test
    fun `completing every step completes the board and clears nextStep`() {
        var minute = 0
        val board = RoutineBoard("Oscar") { minute }
        for (entry in board.board.entries) {
            board.tap(entry.step.id); minute += 1; board.tap(entry.step.id)
        }
        assertTrue(board.board.isComplete)
        assertEquals(100, board.board.progressPercent)
        assertNull(board.board.nextStep)
        board.reset()
        assertEquals(0, board.board.doneCount)
    }

    @Test
    fun `state flow publishes a new board on every tap`() {
        var minute = 0
        val board = RoutineBoard("Oscar") { minute }
        val seen = mutableListOf<ChildBoard>()
        // StateFlow always has a current value; collect the transitions by hand
        // here to keep the test free of timing, the flow itself is exercised
        // by the elapsedTicks test below.
        seen += board.state.value
        board.tap("dressed"); seen += board.state.value
        minute += 4; board.tap("dressed"); seen += board.state.value
        assertEquals(listOf(0, 0, 1), seen.map { it.doneCount })
    }

    @Test
    fun `elapsed ticks emit from zero at the requested interval`() = runBlocking {
        val ticks = elapsedTicks(10.milliseconds).take(3).toList()
        assertEquals(
            listOf(Duration.ZERO, 10.milliseconds, 20.milliseconds),
            ticks,
        )
    }

    @Test
    fun `clock formatting pads seconds`() {
        assertEquals("0:00", Duration.ZERO.asClock())
        assertEquals("3:05", (3.minutes + 5_000.milliseconds).asClock())
    }

    @Test
    fun `file store round-trips a board and skips unknown steps`() {
        val file = File.createTempFile("routine-board", ".txt")
        try {
            var minute = 100
            val board = RoutineBoard("Oscar") { minute }
            board.tap("dressed"); minute += 4; board.tap("dressed")
            board.tap("breakfast") // left Doing
            FileBoardStore(file).save(board.board)

            val loaded = FileBoardStore(file).load("Oscar")
            assertEquals(board.board, loaded)
            assertNull(FileBoardStore(file).load("Padraig"))

            file.appendText("Oscar|homework|done|5|3\n")
            assertEquals(board.board, FileBoardStore(file).load("Oscar"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `invalid model values are rejected at construction`() {
        assertFailsWith<IllegalArgumentException> { Stars(-1) }
        assertFailsWith<IllegalArgumentException> {
            RoutineStep("x", "X", "❓", Duration.ZERO)
        }
        assertEquals("★★", Stars(2).toString())
        assertEquals("☆", Stars(0).toString())
    }

    @Test
    fun `collecting state observes tap restore and reset`() = runBlocking {
        val board = RoutineBoard("Oscar") { 0 }
        val seen = mutableListOf<ChildBoard>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { board.state.take(4).toList(seen) }
        val saved = ChildBoard("Oscar", MorningRoutine.freshBoard().map {
            it.copy(state = StepState.Done(1, Stars(3)))
        })
        board.tap("dressed")
        yield()
        board.restore(saved)
        yield()
        board.reset()
        yield()
        collector.cancel()
        assertEquals(listOf(0, 0, 5, 0), seen.map { it.doneCount })
        assertEquals(StepState.Doing(0), seen[1].entry("dressed")?.state)
        assertFailsWith<IllegalArgumentException> { board.restore(ChildBoard("Padraig")) }
        assertEquals(ChildBoard("Oscar"), board.state.value)
    }

    @Test
    fun `concurrent taps return consecutive committed states`() {
        val bothReading = CountDownLatch(2)
        val samples = AtomicInteger()
        val board = RoutineBoard("Oscar") {
            if (samples.incrementAndGet() <= 2) {
                bothReading.countDown()
                check(bothReading.await(5, SECONDS))
            }
            4
        }
        val workers = Executors.newFixedThreadPool(2)
        try {
            val first = workers.submit<BoardEntry?> { board.tap("dressed") }
            val second = workers.submit<BoardEntry?> { board.tap("dressed") }
            val done = StepState.Done(0, Stars(3))
            assertEquals(setOf(StepState.Doing(4), done), setOf(first.get(5, SECONDS)?.state, second.get(5, SECONDS)?.state))
            assertEquals(done, board.board.entry("dressed")?.state)
        } finally {
            workers.shutdownNow()
        }
    }

    @Test
    fun `tap recomputes after a concurrent reset or restore`() {
        for (replace in listOf<(RoutineBoard) -> Unit>(
            { it.reset() },
            { it.restore(ChildBoard("Oscar", emptyList())) },
        )) {
            val finishing = CountDownLatch(1)
            val resume = CountDownLatch(1)
            val samples = AtomicInteger()
            val board = RoutineBoard("Oscar") {
                if (samples.incrementAndGet() == 2) {
                    finishing.countDown()
                    check(resume.await(5, SECONDS))
                }
                7
            }
            board.tap("dressed")
            val worker = Executors.newSingleThreadExecutor()
            try {
                val pending = worker.submit<BoardEntry?> { board.tap("dressed") }
                assertTrue(finishing.await(5, SECONDS))
                replace(board)
                resume.countDown()
                val committed = pending.get(5, SECONDS)
                assertEquals(board.board.entry("dressed")?.let { StepState.Doing(7) }, committed?.state)
                assertEquals(board.board.entry("dressed"), committed)
            } finally {
                resume.countDown()
                worker.shutdownNow()
            }
        }
    }

    @Test
    fun `large elapsed times and targets do not overflow scoring`() {
        val breakfast = MorningRoutine.steps[1]
        assertEquals(Stars(1), starsFor(breakfast, Int.MAX_VALUE))
        val hugeTarget = breakfast.copy(target = (Int.MAX_VALUE.toLong() * 2).minutes)
        assertEquals(Stars(3), starsFor(hugeTarget, Int.MAX_VALUE))
        assertEquals(Stars(2), starsFor(hugeTarget.copy(target = hugeTarget.target - 1.minutes), Int.MAX_VALUE))
    }

    @Test
    fun `ticks reject zero negative and infinite intervals`() {
        for (interval in listOf(Duration.ZERO, -1.minutes, Duration.INFINITE)) {
            assertFailsWith<IllegalArgumentException> { elapsedTicks(interval) }
        }
    }

    @Test
    fun `file load skips malformed rows and restores canonical order and defaults`() = withSaveFile { file ->
        val store = FileBoardStore(file)
        assertNull(store.loadSnapshot("Oscar"))
        file.writeText("""
            # clock=-1
            Oscar|shoes|done|3|2
            Oscar|bag|done|1|-1
            Oscar|dressed|done|4|2
            Oscar|breakfast|done|1|2147483647
            Oscar|teeth|doing|-1|0
            Oscar|dressed|done|2|3
            Oscar|dressed|done|-1|2
            Oscar|teeth|unknown|1|0
            Oscar|teeth|doing|1|2
            Oscar|teeth|todo|1|0
            Oscar|teeth|done|NaN|1
            Oscar|teeth|done|1|2|extra
            Oscar|teeth|done|1
            Padraig|teeth|done|1|3
        """.trimIndent())
        val loaded = assertNotNull(store.loadSnapshot("Oscar"))
        assertNull(loaded.clockMinute)
        assertEquals(MorningRoutine.steps, loaded.board.entries.map { it.step })
        assertEquals(listOf(StepState.Done(2, Stars(3)), StepState.Todo, StepState.Todo, StepState.Todo, StepState.Done(3, Stars(2))),
            loaded.board.entries.map { it.state })
        assertFalse(loaded.board.isComplete)
        assertNull(store.load("Another child"))
    }

    @Test
    fun `file save replaces an earlier snapshot and round trips the clock and escaped name`() = withSaveFile { file ->
        val store = FileBoardStore(file)
        val child = "Óscar|\r\n%7C"
        val routine = RoutineBoard(child) { 10 }
        store.save(routine.board, 10)
        routine.tap("dressed")
        store.save(routine.board, 13)
        assertEquals(FileBoardStore.Snapshot(routine.board, 13), store.loadSnapshot(child))
        assertNull(store.load("Óscar%7C%0D%0A%257C"))
        assertEquals(file.name, file.parentFile.list()?.single())
        assertEquals(7, file.readLines().size)
    }

    @Test
    fun `saving through a symlink updates its target without replacing the link`() = withSaveFile { file ->
        val target = File(file.parentFile, "target.txt")
        val store = FileBoardStore(target)
        store.save(ChildBoard("Oscar"), 2)
        Files.createSymbolicLink(file.toPath(), target.toPath().fileName)

        val linkedStore = FileBoardStore(file)
        assertEquals(2, linkedStore.loadSnapshot("Oscar")?.clockMinute)
        linkedStore.save(ChildBoard("Oscar"), 5)
        assertTrue(Files.isSymbolicLink(file.toPath()))
        assertEquals(5, store.loadSnapshot("Oscar")?.clockMinute)
    }

    @Test
    fun `saving through a dangling symlink creates its target without replacing the link`() = withSaveFile { file ->
        val target = File(file.parentFile, "saves/target.txt")
        val relativeTarget = file.toPath().parent.relativize(target.toPath())
        Files.createSymbolicLink(file.toPath(), relativeTarget)

        val board = ChildBoard("Oscar")
        FileBoardStore(file).save(board, 7)
        assertTrue(Files.isSymbolicLink(file.toPath()))
        assertEquals(FileBoardStore.Snapshot(board, 7), FileBoardStore(target).loadSnapshot("Oscar"))
    }

    @Test
    fun `failed file replacement leaves the target intact and removes the temporary file`() = withSaveFile { file ->
        assertTrue(file.mkdir())
        File(file, "keep.txt").writeText("unchanged")
        assertFailsWith<IOException> { FileBoardStore(file).save(ChildBoard("Oscar")) }
        assertEquals("unchanged", File(file, "keep.txt").readText())
        assertEquals(file.name, file.parentFile.list()?.single())
    }

    @Test
    fun `CLI rejects bad arguments and runs the demo without input`() {
        for (args in listOf(arrayOf("--save"), arrayOf("--save", "--demo"), arrayOf("--other"),
            arrayOf("--demo", "extra"), arrayOf("--save", "board.txt", "extra"))) {
            val result = cli(args)
            assertEquals(2, result.status)
            assertTrue("Usage:" in result.errors)
            assertEquals("", result.output)
        }
        val demo = cli(arrayOf("--demo"))
        assertEquals(0, demo.status)
        assertTrue("Oscar finished with" in demo.output)
        assertTrue("Padraig finished with" in demo.output)
        assertEquals(0, cli(emptyArray()).status)
    }

    @Test
    fun `CLI rejects malformed negative and overflowing advances without changing the clock`() {
        val result = cli(emptyArray(), "1", "+", "+-1", "++2", "+wrong", "+2147483648", "+2147483647", "+1", "1", "q")
        assertEquals(0, result.status)
        assertEquals(6, result.output.lineSequence().count { "Use +N" in it })
        assertTrue("done in 2147483647m ★" in result.output)
    }

    @Test
    fun `CLI resumes a doing step with elapsed time carried across restarts`() = withSaveFile { file ->
        val args = arrayOf("--save", file.path)
        assertEquals(0, cli(args, "+10", "1", "+2", "q").status)
        val resumed = cli(args, "+2", "1", "q")
        assertEquals(0, resumed.status)
        assertTrue("(restored saved board)" in resumed.output)
        assertTrue("done in 4m ★★" in resumed.output)
        file.writeText("Oscar|dressed|doing|10|0\n")
        assertTrue("done in 4m ★★" in cli(args, "+4", "1", "q").output)
    }

    @Test
    fun `CLI reports load and save errors without a stack trace`() = withSaveFile { file ->
        assertTrue(file.mkdir())
        val loadError = cli(arrayOf("--save", file.path))
        assertEquals(1, loadError.status)
        assertTrue(loadError.errors.trim().startsWith("Could not load saved board:"))
        assertEquals(1, loadError.errors.trim().lines().size)
        val path = File(file, "board.txt")
        val saveError = cli(arrayOf("--save", path.path), "1", beforeInput = { assertTrue(path.mkdir()) })
        assertEquals(1, saveError.status)
        assertTrue(saveError.errors.trim().startsWith("Could not save board:"))
        assertEquals(1, saveError.errors.trim().lines().size)
    }

    private fun withSaveFile(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("routine-test").toFile()
        try {
            block(File(directory, "board.txt"))
        } finally {
            directory.deleteRecursively()
        }
    }

    private data class CliResult(val status: Int, val output: String, val errors: String)

    private fun cli(args: Array<String>, vararg inputs: String, beforeInput: () -> Unit = {}): CliResult {
        val input = inputs.iterator()
        val output = ByteArrayOutputStream()
        val errors = ByteArrayOutputStream()
        val status = runCli(args, {
            beforeInput()
            if (input.hasNext()) input.next() else null
        }, PrintStream(output, true, Charsets.UTF_8), PrintStream(errors, true, Charsets.UTF_8))
        return CliResult(status, output.toString(Charsets.UTF_8), errors.toString(Charsets.UTF_8))
    }
}
