package com.focusharbor.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusharbor.data.db.entity.NotificationSilenceRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationSilenceRuleDao {

    @Query("SELECT * FROM notification_silence_rules")
    fun observeAll(): Flow<List<NotificationSilenceRuleEntity>>

    @Query("SELECT * FROM notification_silence_rules WHERE packageName = :packageName")
    suspend fun get(packageName: String): NotificationSilenceRuleEntity?

    @Query("SELECT COUNT(*) FROM notification_silence_rules")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NotificationSilenceRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<NotificationSilenceRuleEntity>)
}
