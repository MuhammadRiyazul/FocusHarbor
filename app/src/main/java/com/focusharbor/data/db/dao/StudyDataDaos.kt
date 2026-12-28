package com.focusharbor.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusharbor.data.db.entity.StudyGoalEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.SubjectEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY createdAt ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SubjectEntity>>

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun countAll(): Int

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SubjectEntity)

    @Update
    suspend fun update(entity: SubjectEntity)

    @Query("UPDATE subjects SET archived = 1 WHERE id = :id")
    suspend fun archive(id: String)
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StudySessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: StudySessionEntity): Long

    @Update
    suspend fun update(entity: StudySessionEntity)

    @Delete
    suspend fun delete(entity: StudySessionEntity)
}

@Dao
interface StudyGoalDao {
    @Query("SELECT * FROM study_goal WHERE id = 1 LIMIT 1")
    fun observeGoal(): Flow<StudyGoalEntity?>

    @Query("SELECT * FROM study_goal WHERE id = 1 LIMIT 1")
    suspend fun getGoal(): StudyGoalEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: StudyGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StudyGoalEntity)
}

@Dao
interface TodoTaskDao {
    @Query("SELECT * FROM todo_tasks ORDER BY isCompleted ASC, id ASC")
    fun observeAll(): Flow<List<TodoTaskEntity>>

    @Query("SELECT COUNT(*) FROM todo_tasks")
    suspend fun countAll(): Int

    @Query("SELECT * FROM todo_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TodoTaskEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<TodoTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TodoTaskEntity)

    @Update
    suspend fun update(entity: TodoTaskEntity)

    @Delete
    suspend fun delete(entity: TodoTaskEntity)

    @Query("DELETE FROM todo_tasks WHERE isCompleted = 1")
    suspend fun deleteCompleted()
}
