package ie.ward.routine

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption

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
 * Optional metadata records the simulated clock and whether child names are escaped.
 * Missing or invalid rows leave their step at Todo; the last valid row wins.
 */
class FileBoardStore(private val file: File) : BoardStore {
    data class Snapshot(val board: ChildBoard, val clockMinute: Int?)

    override fun save(board: ChildBoard) = save(board, null)

    fun save(board: ChildBoard, clockMinute: Int?) {
        require(clockMinute == null || clockMinute >= 0) { "Clock minute cannot be negative" }
        val escapedName = escapeName(board.childName)
        val content = buildString {
            if (escapedName != board.childName) appendLine("# names=escaped")
            if (clockMinute != null) appendLine("# clock=$clockMinute")
            for (entry in board.entries) {
                val (state, minutes, stars) = when (val s = entry.state) {
                    StepState.Todo -> Triple("todo", 0, 0)
                    is StepState.Doing -> Triple("doing", s.startedAtMinute, 0)
                    is StepState.Done -> Triple("done", s.tookMinutes, s.stars.count)
                }
                val stepId = entry.step.id
                require(stepId.none { it == '|' || it == '\r' || it == '\n' }) { "Invalid step ID: $stepId" }
                appendLine("$escapedName|$stepId|$state|$minutes|$stars")
            }
        }
        val target = saveTarget()
        val directory = target.parent
        Files.createDirectories(directory)
        val temp = Files.createTempFile(directory, ".routine-board-", ".tmp")
        try {
            Files.writeString(temp, content)
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun saveTarget(): Path {
        var target = file.toPath().toAbsolutePath()
        if (!Files.isSymbolicLink(target)) return target
        try {
            return target.toRealPath()
        } catch (_: NoSuchFileException) {
            // Follow dangling links as well so saving can create their target.
            repeat(40) {
                if (!Files.isSymbolicLink(target)) return target
                target = target.parent.resolve(Files.readSymbolicLink(target))
            }
            throw IOException("Too many symbolic links resolving $file")
        }
    }

    override fun load(childName: String): ChildBoard? = loadSnapshot(childName)?.board

    fun loadSnapshot(childName: String): Snapshot? {
        val byId = MorningRoutine.steps.associateBy { it.id }
        val entries = mutableMapOf<String, BoardEntry>()
        var clockMinute: Int? = null
        var expectedName = childName
        try {
            Files.newBufferedReader(file.toPath()).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    when {
                        line == "# names=escaped" -> expectedName = escapeName(childName)
                        line.startsWith("# clock=") && '|' !in line -> {
                            line.removePrefix("# clock=").toIntOrNull()?.takeIf { it >= 0 }?.let { clockMinute = it }
                        }
                        else -> parseLine(line, expectedName, byId)?.let { entries[it.step.id] = it }
                    }
                }
            }
        } catch (_: NoSuchFileException) {
            return null
        }
        if (entries.isEmpty()) return null
        val board = ChildBoard(childName, MorningRoutine.steps.map { entries[it.id] ?: BoardEntry(it) })
        return Snapshot(board, clockMinute)
    }

    private fun parseLine(
        line: String,
        childName: String,
        byId: Map<String, RoutineStep>,
    ): BoardEntry? {
        val parts = line.split('|', limit = 6)
        if (parts.size != 5 || parts[0] != childName) return null
        val step = byId[parts[1]] ?: return null
        val minutes = parts[3].toIntOrNull() ?: return null
        val stars = parts[4].toIntOrNull() ?: return null
        if (minutes < 0 || stars !in 0..3) return null
        val state = when (parts[2]) {
            "todo" -> if (minutes == 0 && stars == 0) StepState.Todo else return null
            "doing" -> if (stars == 0) StepState.Doing(minutes) else return null
            "done" -> StepState.Done(minutes, Stars(stars))
            else -> return null
        }
        return BoardEntry(step, state)
    }

    private fun escapeName(name: String): String = name.replace("%", "%25")
        .replace("|", "%7C").replace("\r", "%0D").replace("\n", "%0A")
}

/** In-memory store for tests and previews. */
class InMemoryBoardStore : BoardStore {
    private val boards = mutableMapOf<String, ChildBoard>()
    override fun save(board: ChildBoard) { boards[board.childName] = board }
    override fun load(childName: String): ChildBoard? = boards[childName]
}
