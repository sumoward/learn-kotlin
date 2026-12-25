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
 * It should be safe to call again if a concurrent update wins first.
 */
class RoutineBoard(
    private val childName: String,
    private val clockMinute: () -> Int,
) {
    private val _state = MutableStateFlow(ChildBoard(childName))
    val state: StateFlow<ChildBoard> = _state.asStateFlow()

    val board: ChildBoard get() = _state.value

    /** Tap a step: Todo → Doing → Done. Returns the committed entry, or null for an unknown step. */
    fun tap(stepId: String): BoardEntry? {
        var committed: BoardEntry? = null
        _state.update { board ->
            val current = board.entry(stepId)
            if (current == null) {
                committed = null
                return@update board
            }
            val updated = when (val state = current.state) {
                StepState.Todo -> current.copy(state = StepState.Doing(startedAtMinute = clockMinute()))
                is StepState.Doing -> {
                    val took = (clockMinute().toLong() - state.startedAtMinute)
                        .coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                    current.copy(state = StepState.Done(took, starsFor(current.step, took)))
                }
                is StepState.Done -> current
            }
            committed = updated
            if (updated == current) board
            else board.copy(entries = board.entries.map { if (it.step.id == stepId) updated else it })
        }
        return committed
    }

    /** Back to a fresh board for tomorrow. */
    fun reset() {
        _state.update { ChildBoard(childName) }
    }

    /** Restore a previously saved board (see [BoardStore]). */
    fun restore(saved: ChildBoard) {
        require(saved.childName == childName) {
            "Saved board is for ${saved.childName}, not $childName"
        }
        val snapshot = saved.copy(entries = saved.entries.toList())
        _state.update { snapshot }
    }
}

/**
 * A ticking elapsed-time flow for the step currently being done — the
 * coroutine behind the Compose timer. Emits once per [interval], starting at
 * zero; cancelling the collector cancels the delay, no thread is blocked.
 */
fun elapsedTicks(interval: Duration = 1.seconds): Flow<Duration> {
    require(interval.isPositive() && interval.isFinite()) { "Tick interval must be positive and finite" }
    return flow {
        var elapsed = Duration.ZERO
        while (true) {
            emit(elapsed)
            delay(interval)
            elapsed += interval
        }
    }
}

/** "3:05" style rendering for a countdown/elapsed display. */
fun Duration.asClock(): String {
    val totalSeconds = inWholeSeconds
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
