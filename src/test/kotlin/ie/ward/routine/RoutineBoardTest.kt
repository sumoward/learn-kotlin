package ie.ward.routine

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
        board.tap("teeth").getOrThrow()
        assertTrue(board.board.entry("teeth")?.state is StepState.Doing)
        minute += 2 // exactly the 2-minute target
        val done = board.tap("teeth").getOrThrow()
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
    fun `tapping a finished step is a no-op and unknown steps fail as Result`() {
        var minute = 0
        val board = RoutineBoard("Padraig") { minute }
        board.tap("bag"); minute += 3; board.tap("bag")
        val before = board.board
        board.tap("bag").getOrThrow()
        assertEquals(before, board.board)
        assertTrue(board.tap("homework").isFailure)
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
}
