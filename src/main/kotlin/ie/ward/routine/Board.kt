package ie.ward.routine

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One child's board for one morning. */
data class ChildBoard(
    val childName: String,
    val entries: List<BoardEntry> = MorningRoutine.freshBoard(),
) {
    val doneCount: Int get() = entries.count { it.isDone }
    val totalStars: Stars get() = entries.fold(Stars(0)) { acc, e -> acc + e.stars }
    val isComplete: Boolean get() = entries.all { it.isDone }
    val progressPercent: Int
        get() = if (entries.isEmpty()) 100 else doneCount * 100 / entries.size

    /** The next step to tap, or null when the board is complete (null safety). */
    val nextStep: BoardEntry? get() = entries.firstOrNull { !it.isDone }

    fun entry(stepId: String): BoardEntry? = entries.find { it.step.id == stepId }
}

/**
 * Holds the board in a [StateFlow] — the same shape Compose collects with
 * `collectAsStateWithLifecycle()`. Every mutation publishes a brand-new
 * immutable [ChildBoard]; the UI never sees a half-updated list.
 *
 * [clockMinute] is injected so tests control time instead of sleeping.
 */
class RoutineBoard(
    childName: String,
    private val clockMinute: () -> Int,
) {
    private val _state = MutableStateFlow(ChildBoard(childName))
    val state: StateFlow<ChildBoard> = _state.asStateFlow()

    val board: ChildBoard get() = _state.value

    /** Tap a step: Todo → Doing (starts its timer), Doing → Done (awards stars). */
    fun tap(stepId: String): Result<BoardEntry> = runCatching {
        val current = board.entry(stepId)
            ?: throw NoSuchElementException("No step '$stepId' on ${board.childName}'s board")
        val now = clockMinute()
        val updated = when (val s = current.state) {
            StepState.Todo -> current.copy(state = StepState.Doing(startedAtMinute = now))
            is StepState.Doing -> {
                val took = (now - s.startedAtMinute).coerceAtLeast(0)
                current.copy(state = StepState.Done(took, starsFor(current.step, took)))
            }
            is StepState.Done -> current // tapping a finished step is a no-op
        }
        _state.update { b ->
            b.copy(entries = b.entries.map { if (it.step.id == stepId) updated else it })
        }
        updated
    }

    /** Back to a fresh board for tomorrow. */
    fun reset() {
        _state.value = ChildBoard(board.childName)
    }

    /** Restore a previously saved board (see [BoardStore]). */
    fun restore(saved: ChildBoard) {
        require(saved.childName == board.childName) {
            "Saved board is for ${saved.childName}, not ${board.childName}"
        }
        _state.value = saved
    }
}

/**
 * A ticking elapsed-time flow for the step currently being done — the
 * coroutine behind the Compose timer. Emits once per [tick], starting at
 * zero; cancelling the collector cancels the delay, no thread is blocked.
 */
fun elapsedTicks(tick: Duration = 1.seconds): Flow<Duration> = flow {
    var elapsed = Duration.ZERO
    while (true) {
        emit(elapsed)
        delay(tick)
        elapsed += tick
    }
}

/** "3:05" style rendering for a countdown/elapsed display. */
fun Duration.asClock(): String {
    val totalSeconds = inWholeSeconds
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
