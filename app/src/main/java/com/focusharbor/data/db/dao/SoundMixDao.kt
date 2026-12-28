package com.focusharbor.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusharbor.data.db.entity.SoundMixEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SoundMixDao {
    @Query("SELECT * FROM sound_mixes ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<SoundMixEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mix: SoundMixEntity): Long

    @Query("DELETE FROM sound_mixes WHERE id = :mixId")
    suspend fun deleteById(mixId: Long)
}
