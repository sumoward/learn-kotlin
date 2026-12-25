package ie.ward.routine

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Core model for the kids' morning routine board.
 *
 * Everything in this file is plain Kotlin with no Android dependency, so the
 * exact code the Compose UI drives can be unit-tested on the JVM.
 */

/** A star count that cannot be confused with a plain [Int] at call sites. */
@JvmInline
value class Stars(val count: Int) {
    init { require(count >= 0) { "Stars cannot be negative: $count" } }
    operator fun plus(other: Stars): Stars = Stars(count + other.count)
    override fun toString(): String = "★".repeat(count).ifEmpty { "☆" }
}

/** One step on the board, e.g. "Brush teeth" with a two-minute target. */
data class RoutineStep(
    val id: String,
    val title: String,
    val emoji: String,
    val target: Duration,
) {
    init {
        require(id.isNotBlank()) { "Step id must not be blank" }
        require(target.isPositive()) { "Step target must be positive: $target" }
    }
}

/**
 * Where a step is in its life. A sealed interface means a `when` over it is
 * exhaustive: add a fourth state and every renderer stops compiling until it
 * handles it — the compiler keeps a checklist for you.
 */
sealed interface StepState {
    data object Todo : StepState
    data class Doing(val startedAtMinute: Int) : StepState
    data class Done(val tookMinutes: Int, val stars: Stars) : StepState
}

/** A step plus its current state; immutable, replaced rather than mutated. */
data class BoardEntry(val step: RoutineStep, val state: StepState = StepState.Todo) {
    val isDone: Boolean get() = state is StepState.Done

    /** Smart cast: inside this branch [state] is known to be [StepState.Done]. */
    val stars: Stars get() = (state as? StepState.Done)?.stars ?: Stars(0)
}

/** The default school-morning board, in order. */
object MorningRoutine {
    val steps: List<RoutineStep> = listOf(
        RoutineStep("dressed", "Get dressed", "👕", 5.minutes),
        RoutineStep("breakfast", "Eat breakfast", "🥣", 10.minutes),
        RoutineStep("teeth", "Brush teeth", "🪥", 2.minutes),
        RoutineStep("bag", "Pack school bag", "🎒", 3.minutes),
        RoutineStep("shoes", "Shoes and coat", "👟", 3.minutes),
    )

    fun freshBoard(): List<BoardEntry> = steps.map(::BoardEntry)
}

/**
 * Stars for finishing [step] in [tookMinutes]: one for finishing at all,
 * a bonus star for beating the target. Beating it by half earns a third.
 */
fun starsFor(step: RoutineStep, tookMinutes: Int): Stars {
    require(tookMinutes >= 0) { "tookMinutes cannot be negative: $tookMinutes" }
    val targetMinutes = step.target.inWholeMinutes
    return when {
        tookMinutes.toLong() * 2 <= targetMinutes -> Stars(3)
        tookMinutes <= targetMinutes -> Stars(2)
        else -> Stars(1)
    }
}

/** Human label for a state — the exhaustive `when` the sealed type buys us. */
fun StepState.label(): String = when (this) {
    StepState.Todo -> "to do"
    is StepState.Doing -> "doing…"
    is StepState.Done -> "done in ${tookMinutes}m $stars"
}
