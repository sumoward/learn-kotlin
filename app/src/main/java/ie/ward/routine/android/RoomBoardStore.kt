// Illustrative Android excerpt; app/ is not included in settings.gradle.kts.
package ie.ward.routine.android

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import ie.ward.routine.BoardEntry
import ie.ward.routine.BoardStore
import ie.ward.routine.ChildBoard
import ie.ward.routine.MorningRoutine
import ie.ward.routine.Stars
import ie.ward.routine.StepState

/**
 * Room-backed [BoardStore] for Android: the same interface the JVM file
 * store implements, so swapping persistence touches nothing else.
 * Room calls are blocking here for clarity; call them off the main thread
 * (e.g. `withContext(Dispatchers.IO)`) from the UI layer.
 */
@Entity(tableName = "board_entries", primaryKeys = ["childName", "stepId"])
data class BoardEntryEntity(
    val childName: String,
    val stepId: String,
    val state: String, // "todo" | "doing" | "done"
    val minutes: Int,
    val stars: Int,
)

@Dao
interface BoardDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entries: List<BoardEntryEntity>)

    @Query("SELECT * FROM board_entries WHERE childName = :childName")
    fun entriesFor(childName: String): List<BoardEntryEntity>
}

@Database(entities = [BoardEntryEntity::class], version = 1, exportSchema = false)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun boardDao(): BoardDao
}

class RoomBoardStore(private val dao: BoardDao) : BoardStore {

    override fun save(board: ChildBoard) {
        dao.upsertAll(board.entries.map { e ->
            val (state, minutes, stars) = when (val s = e.state) {
                StepState.Todo -> Triple("todo", 0, 0)
                is StepState.Doing -> Triple("doing", s.startedAtMinute, 0)
                is StepState.Done -> Triple("done", s.tookMinutes, s.stars.count)
            }
            BoardEntryEntity(board.childName, e.step.id, state, minutes, stars)
        })
    }

    override fun load(childName: String): ChildBoard? {
        val rows = dao.entriesFor(childName).associateBy { it.stepId }
        if (rows.isEmpty()) return null
        // Rebuild in routine order; a step with no row is simply still Todo.
        val entries = MorningRoutine.steps.map { step ->
            val row = rows[step.id]
            val state = when (row?.state) {
                "doing" -> StepState.Doing(row.minutes)
                "done" -> StepState.Done(row.minutes, Stars(row.stars))
                else -> StepState.Todo
            }
            BoardEntry(step, state)
        }
        return ChildBoard(childName, entries)
    }
}
