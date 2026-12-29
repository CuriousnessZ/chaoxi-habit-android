package cn.edufy.daily

import android.content.Context
import android.database.Cursor
import androidx.room.*

@Entity(tableName = "habits", indices = [Index(value = ["name"], unique = true)])
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val createdDay: Long
)

// 使用联合主键，同一习惯在同一日不会重复计数。删除习惯时一并删除相关记录。
@Entity(
    tableName = "checkins",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(
        entity = Habit::class, parentColumns = ["id"], childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class CheckIn(val habitId: Long, val day: Long)

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY id")
    suspend fun habits(): List<Habit>

    @Query("SELECT * FROM checkins")
    suspend fun records(): List<CheckIn>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun find(id: Long): Habit?

    @Insert
    suspend fun add(habit: Habit): Long

    @Update
    suspend fun update(habit: Habit): Int

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun remove(id: Long)

    @Insert
    suspend fun check(record: CheckIn)

    @Query("DELETE FROM checkins WHERE habitId = :id AND day = :day")
    suspend fun uncheck(id: Long, day: Long): Int

    @Query("""
        SELECT COUNT(*) FROM habits h WHERE h.createdDay <= :today AND NOT EXISTS (
            SELECT 1 FROM checkins c WHERE c.habitId = h.id AND c.day = :today
        )
    """)
    suspend fun remaining(today: Long): Int

    // 固定列和排序，供另一个进程中的周报应用读取。
    @Query("SELECT id AS _id, name, color, createdDay FROM habits ORDER BY id")
    fun habitCursor(): Cursor

    @Query("SELECT habitId, day FROM checkins ORDER BY habitId, day")
    fun checkCursor(): Cursor
}

@Database(entities = [Habit::class, CheckIn::class], version = 1, exportSchema = true)
abstract class DailyDatabase : RoomDatabase() {
    abstract fun dao(): HabitDao

    companion object {
        @Volatile private var instance: DailyDatabase? = null
        fun get(context: Context): DailyDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, DailyDatabase::class.java, "daily.db"
            ).build().also { instance = it }
        }
    }
}
