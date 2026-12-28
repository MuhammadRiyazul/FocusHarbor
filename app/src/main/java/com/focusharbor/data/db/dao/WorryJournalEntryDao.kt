package com.focusharbor.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focusharbor.data.db.entity.WorryJournalEntryEntity
import kotlinx.coroutines.flow.Flow

/** Local-only CRUD for Calm Space Brain Dump entries. No analytics or export path is exposed. */
@Dao
interface WorryJournalEntryDao {
    @Query("SELECT * FROM worry_journal_entries ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<WorryJournalEntryEntity>>

    @Query("SELECT * FROM worry_journal_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorryJournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: WorryJournalEntryEntity): Long

    @Update
    suspend fun update(entry: WorryJournalEntryEntity)

    @Query("DELETE FROM worry_journal_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}
