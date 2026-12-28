package com.focusharbor.data.repository

import android.content.Context
import com.focusharbor.data.db.dao.WorryJournalEntryDao
import com.focusharbor.data.db.dao.WorryTimeScheduleDao
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.WorryJournalEntryEntity
import com.focusharbor.data.db.entity.WorryTimeScheduleEntity
import com.focusharbor.service.notification.WorryTimeReminderScheduler
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow

/**
 * Calm Space's narrow persistence boundary.
 * Only Brain Dump entries and the Worry Time schedule reach Room; exercise and thought-labeling
 * state intentionally has no storage API here.
 */
class CalmSpaceRepository(
    context: Context,
    private val journalDao: WorryJournalEntryDao,
    private val scheduleDao: WorryTimeScheduleDao,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val appContext = context.applicationContext

    val journalEntries: Flow<List<WorryJournalEntryEntity>> = journalDao.observeAll()
    val worrySchedule: Flow<WorryTimeScheduleEntity?> = scheduleDao.observeCurrent()

    suspend fun ensureDefaultSchedule(preferences: AppPreferencesEntity) {
        val existing = scheduleDao.getCurrent()
        scheduleDao.upsert(
            WorryTimeScheduleEntity(
                id = 1L,
                scheduledTime = normaliseTime(preferences.worryTime),
                durationMinutes = normaliseDuration(preferences.worryDurationMinutes),
                reminderEnabled = preferences.worryReminderEnabled,
                savedWorryText = existing?.savedWorryText,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            ),
        )
        WorryTimeReminderScheduler.sync(appContext, preferences)
    }

    suspend fun createJournalEntry(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        journalDao.insert(
            WorryJournalEntryEntity(
                text = clean,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun updateJournalEntry(id: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val existing = journalDao.getById(id) ?: return
        journalDao.update(existing.copy(text = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteJournalEntry(id: Long) {
        journalDao.deleteById(id)
    }

    suspend fun setThoughtLabelingEnabled(enabled: Boolean) {
        preferencesRepository.setCalmSpaceThoughtLabelingEnabled(enabled)
    }

    suspend fun setWorryTimeEnabled(enabled: Boolean) {
        preferencesRepository.setCalmSpaceWorryTimeEnabled(enabled)
        val preferences = preferencesRepository.getSnapshot()
        saveScheduleFromPreferences(preferences)
        WorryTimeReminderScheduler.sync(appContext, preferences)
    }

    suspend fun setWorryTime(time: String) {
        val preferences = preferencesRepository.getSnapshot()
        preferencesRepository.setCalmSpaceWorrySchedule(
            time = normaliseTime(time),
            durationMinutes = preferences.worryDurationMinutes,
            reminderEnabled = preferences.worryReminderEnabled,
        )
        val updated = preferencesRepository.getSnapshot()
        saveScheduleFromPreferences(updated)
        WorryTimeReminderScheduler.sync(appContext, updated)
    }

    suspend fun setWorryDuration(minutes: Int) {
        val preferences = preferencesRepository.getSnapshot()
        preferencesRepository.setCalmSpaceWorrySchedule(
            time = preferences.worryTime,
            durationMinutes = normaliseDuration(minutes),
            reminderEnabled = preferences.worryReminderEnabled,
        )
        val updated = preferencesRepository.getSnapshot()
        saveScheduleFromPreferences(updated)
        WorryTimeReminderScheduler.sync(appContext, updated)
    }

    suspend fun setWorryReminderEnabled(enabled: Boolean) {
        val preferences = preferencesRepository.getSnapshot()
        preferencesRepository.setCalmSpaceWorrySchedule(
            time = preferences.worryTime,
            durationMinutes = preferences.worryDurationMinutes,
            reminderEnabled = enabled,
        )
        val updated = preferencesRepository.getSnapshot()
        saveScheduleFromPreferences(updated)
        WorryTimeReminderScheduler.sync(appContext, updated)
    }

    suspend fun setSavedWorryText(text: String?) {
        val preferences = preferencesRepository.getSnapshot()
        val current = scheduleDao.getCurrent()
        scheduleDao.upsert(
            WorryTimeScheduleEntity(
                id = 1L,
                scheduledTime = normaliseTime(preferences.worryTime),
                durationMinutes = normaliseDuration(preferences.worryDurationMinutes),
                reminderEnabled = preferences.worryReminderEnabled,
                savedWorryText = text?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = current?.createdAt ?: System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun saveScheduleFromPreferences(preferences: AppPreferencesEntity) {
        val existing = scheduleDao.getCurrent()
        scheduleDao.upsert(
            WorryTimeScheduleEntity(
                id = 1L,
                scheduledTime = normaliseTime(preferences.worryTime),
                durationMinutes = normaliseDuration(preferences.worryDurationMinutes),
                reminderEnabled = preferences.worryReminderEnabled,
                savedWorryText = existing?.savedWorryText,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            ),
        )
    }

    private fun normaliseDuration(minutes: Int): Int = minutes.coerceIn(5, 60).let { (it / 5) * 5 }

    private fun normaliseTime(time: String): String = runCatching {
        LocalTime.parse(time).format(DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrDefault("18:00")
}
