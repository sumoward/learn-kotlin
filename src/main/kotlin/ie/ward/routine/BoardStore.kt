package ie.ward.routine

import java.io.File

/**
 * Persistence boundary. On Android this is backed by Room (see
 * `app/src/main/java/ie/ward/routine/android/RoomBoardStore.kt`); on the JVM
 * a plain-text file keeps the demo and tests dependency-free.
 */
interface BoardStore {
    fun save(board: ChildBoard)
    fun load(childName: String): ChildBoard?
}

/**
 * One line per entry: `child|stepId|state|minutes|stars`.
 * Deliberately boring — the lesson is the interface, not the format.
 * Unknown step ids are skipped on load so an old save survives a renamed step.
 */
class FileBoardStore(private val file: File) : BoardStore {

    override fun save(board: ChildBoard) {
        file.parentFile?.mkdirs()
        file.writeText(board.entries.joinToString("\n") { e ->
            val (state, minutes, stars) = when (val s = e.state) {
                StepState.Todo -> Triple("todo", 0, 0)
                is StepState.Doing -> Triple("doing", s.startedAtMinute, 0)
                is StepState.Done -> Triple("done", s.tookMinutes, s.stars.count)
            }
            "${board.childName}|${e.step.id}|$state|$minutes|$stars"
        } + "\n")
    }

    override fun load(childName: String): ChildBoard? {
        if (!file.exists()) return null
        val byId = MorningRoutine.steps.associateBy { it.id }
        val entries = file.readLines()
            .mapNotNull { line -> parseLine(line, childName, byId) }
        return entries.takeIf { it.isNotEmpty() }?.let { ChildBoard(childName, it) }
    }

    private fun parseLine(
        line: String,
        childName: String,
        byId: Map<String, RoutineStep>,
    ): BoardEntry? {
        val parts = line.split("|")
        if (parts.size != 5 || parts[0] != childName) return null
        val step = byId[parts[1]] ?: return null
        val minutes = parts[3].toIntOrNull() ?: return null
        val stars = parts[4].toIntOrNull() ?: return null
        val state = when (parts[2]) {
            "todo" -> StepState.Todo
            "doing" -> StepState.Doing(minutes)
            "done" -> StepState.Done(minutes, Stars(stars))
            else -> return null
        }
        return BoardEntry(step, state)
    }
}

/** In-memory store for tests and previews. */
class InMemoryBoardStore : BoardStore {
    private val boards = mutableMapOf<String, ChildBoard>()
    override fun save(board: ChildBoard) { boards[board.childName] = board }
    override fun load(childName: String): ChildBoard? = boards[childName]
}
