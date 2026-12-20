package com.scgo.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * origin: "custom" | "netschool" | "mosh".
 * Для custom epochDay == null (урок повторяется по дню недели),
 * startMin/endMin == -1 означает «взять время из таблицы звонков».
 */
@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val origin: String,
    val dayOfWeek: Int,
    val epochDay: Long?,
    val number: Int,
    val subject: String,
    val room: String,
    val teacher: String,
    val startMin: Int,
    val endMin: Int,
)

@Entity(tableName = "bells")
data class BellEntity(
    @PrimaryKey val number: Int,
    val startMin: Int,
    val endMin: Int,
)

@Dao
abstract class LessonDao {
    @Query(
        "SELECT * FROM lessons WHERE origin = :origin AND " +
            "((epochDay IS NULL AND dayOfWeek = :dow) OR epochDay = :epochDay) ORDER BY number, startMin"
    )
    abstract fun observeDay(origin: String, dow: Int, epochDay: Long): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE origin = :origin AND epochDay >= :from")
    abstract suspend fun fromDay(origin: String, from: Long): List<LessonEntity>

    @Insert abstract suspend fun insert(l: LessonEntity): Long
    @Insert abstract suspend fun insertAll(list: List<LessonEntity>)
    @Update abstract suspend fun update(l: LessonEntity)

    @Query("DELETE FROM lessons WHERE id = :id") abstract suspend fun delete(id: Long)
    @Query("DELETE FROM lessons WHERE origin = :origin") abstract suspend fun clearOrigin(origin: String)
    @Query("DELETE FROM lessons WHERE origin = :origin AND epochDay BETWEEN :from AND :to")
    abstract suspend fun clearRange(origin: String, from: Long, to: Long)

    @Transaction
    open suspend fun replaceRange(origin: String, from: Long, to: Long, list: List<LessonEntity>) {
        clearRange(origin, from, to)
        insertAll(list)
    }
}

@Dao
abstract class BellDao {
    @Query("SELECT * FROM bells ORDER BY number") abstract fun observeAll(): Flow<List<BellEntity>>
    @Query("SELECT * FROM bells ORDER BY number") abstract suspend fun getAll(): List<BellEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsertAll(list: List<BellEntity>)
    @Query("DELETE FROM bells") abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(list: List<BellEntity>) {
        clear()
        upsertAll(list)
    }
}

@Database(entities = [LessonEntity::class, BellEntity::class], version = 1, exportSchema = false)
abstract class ScgoDatabase : RoomDatabase() {
    abstract fun lessons(): LessonDao
    abstract fun bells(): BellDao
}
