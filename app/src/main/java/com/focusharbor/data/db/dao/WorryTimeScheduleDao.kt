package com.focusharbor.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusharbor.data.db.entity.WorryTimeScheduleEntity
import kotlinx.coroutines.flow.Flow

/** One device-local Worry Time schedule (row id 1). */
@Dao
interface WorryTimeScheduleDao {
    @Query("SELECT * FROM worry_time_schedules WHERE id = 1 LIMIT 1")
    fun observeCurrent(): Flow<WorryTimeScheduleEntity?>

    @Query("SELECT * FROM worry_time_schedules WHERE id = 1 LIMIT 1")
    suspend fun getCurrent(): WorryTimeScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: WorryTimeScheduleEntity)
}
