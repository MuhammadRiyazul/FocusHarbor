package com.focusharbor.data.repository

import com.focusharbor.data.db.dao.PomodoroSessionDao
import com.focusharbor.data.db.dao.StudyGoalDao
import com.focusharbor.data.db.dao.StudySessionDao
import com.focusharbor.data.db.dao.SubjectDao
import com.focusharbor.data.db.dao.TodoTaskDao
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudyGoalEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.SubjectEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/** Local-only data operations for the Study dashboard, manual logs, goals, subjects and tasks. */
class StudyDataRepository(
    private val subjectDao: SubjectDao,
    private val studySessionDao: StudySessionDao,
    private val studyGoalDao: StudyGoalDao,
    private val todoTaskDao: TodoTaskDao,
    private val pomodoroSessionDao: PomodoroSessionDao,
) {
    val subjects: Flow<List<SubjectEntity>> = subjectDao.observeAll()
    val manualSessions: Flow<List<StudySessionEntity>> = studySessionDao.observeAll()
    val dailyGoal: Flow<StudyGoalEntity?> = studyGoalDao.observeGoal()
    val todoTasks: Flow<List<TodoTaskEntity>> = todoTaskDao.observeAll()
    val pomodoroHistory: Flow<List<PomodoroSessionEntity>> = pomodoroSessionDao.observeRecent(limit = HISTORY_LIMIT)

    /** Inserts prototype defaults only into empty feature tables; never resets user data. */
    suspend fun ensureDefaults() {
        val now = System.currentTimeMillis()
        val firstStudyBootstrap = studyGoalDao.getGoal() == null
        if (firstStudyBootstrap && subjectDao.countAll() == 0) {
            subjectDao.insertAll(
                PrototypeDefaults.DEFAULT_STUDY_SUBJECTS.mapIndexed { index, spec ->
                    SubjectEntity(
                        id = spec.id,
                        name = spec.name,
                        color = spec.color,
                        createdAt = now + index,
                    )
                },
            )
        }
        if (firstStudyBootstrap && todoTaskDao.countAll() == 0) {
            todoTaskDao.insertAll(
                PrototypeDefaults.DEFAULT_STUDY_TODOS.map { spec ->
                    TodoTaskEntity(id = spec.id, title = spec.title, isCompleted = spec.isCompleted)
                },
            )
        }
        studyGoalDao.insertIfAbsent(
            StudyGoalEntity(dailyGoalMinutes = PrototypeDefaults.STUDY_DAILY_GOAL_MINUTES, updatedAt = now),
        )
    }

    suspend fun addSubject(name: String, color: String): String? {
        val safeName = name.trim().take(MAX_SUBJECT_NAME_LENGTH)
        if (safeName.isBlank()) return null
        val id = UUID.randomUUID().toString()
        subjectDao.insert(
            SubjectEntity(
                id = id,
                name = safeName,
                color = normalizeColor(color),
                createdAt = System.currentTimeMillis(),
            ),
        )
        return id
    }

    suspend fun updateSubject(id: String, name: String, color: String): Boolean {
        val safeName = name.trim().take(MAX_SUBJECT_NAME_LENGTH)
        if (safeName.isBlank()) return false
        val old = subjectDao.getById(id)?.takeUnless { it.archived } ?: return false
        subjectDao.update(old.copy(name = safeName, color = normalizeColor(color)))
        return true
    }

    suspend fun archiveSubject(id: String) {
        subjectDao.archive(id)
    }

    suspend fun setDailyGoal(minutes: Int) {
        val safeGoal = minutes.coerceIn(MIN_DAILY_GOAL_MINUTES, MAX_DAILY_GOAL_MINUTES)
            .let { (it / DAILY_GOAL_STEP_MINUTES) * DAILY_GOAL_STEP_MINUTES }
        studyGoalDao.upsert(
            StudyGoalEntity(
                dailyGoalMinutes = safeGoal,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Adds a manual study log to the selected 4 AM-to-4 AM study day. */
    suspend fun addManualSession(subjectId: String?, minutes: Int, studyDate: LocalDate): Boolean {
        val today = LocalDate.parse(studyDayKey(System.currentTimeMillis()))
        if (studyDate.isAfter(today)) return false
        val safeSubjectId = subjectId?.takeIf { subjectDao.getById(it)?.archived == false }
        val safeMinutes = minutes.coerceIn(1, MAX_MANUAL_SESSION_MINUTES)
        val startedAt = if (studyDate == today) {
            System.currentTimeMillis()
        } else {
            studyDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        val durationSeconds = safeMinutes * 60
        studySessionDao.insert(
            StudySessionEntity(
                subjectId = safeSubjectId,
                durationSeconds = durationSeconds,
                startedAt = startedAt,
                endedAt = startedAt + durationSeconds * 1_000L,
                source = SOURCE_MANUAL,
            ),
        )
        return true
    }

    /** Manual logs can be edited or removed only while they belong to the current study day. */
    suspend fun updateTodayManualSession(id: Long, subjectId: String?, minutes: Int): Boolean {
        val old = studySessionDao.getById(id) ?: return false
        if (old.source != SOURCE_MANUAL || studyDayKey(old.startedAt) != studyDayKey(System.currentTimeMillis())) return false
        val safeSubjectId = subjectId?.takeIf { subjectDao.getById(it)?.archived == false }
        val safeMinutes = minutes.coerceIn(1, MAX_MANUAL_SESSION_MINUTES)
        studySessionDao.update(
            old.copy(
                subjectId = safeSubjectId,
                durationSeconds = safeMinutes * 60,
                endedAt = old.startedAt + safeMinutes * 60_000L,
            ),
        )
        return true
    }

    suspend fun deleteTodayManualSession(id: Long): Boolean {
        val old = studySessionDao.getById(id) ?: return false
        if (old.source != SOURCE_MANUAL || studyDayKey(old.startedAt) != studyDayKey(System.currentTimeMillis())) return false
        studySessionDao.delete(old)
        return true
    }

    suspend fun addTodo(title: String): Boolean {
        val safeTitle = title.trim().take(MAX_TODO_TITLE_LENGTH)
        if (safeTitle.isBlank()) return false
        todoTaskDao.insert(TodoTaskEntity(id = UUID.randomUUID().toString(), title = safeTitle))
        return true
    }

    suspend fun setTodoDone(id: String, isCompleted: Boolean) {
        val current = todoTaskDao.getById(id) ?: return
        todoTaskDao.update(current.copy(isCompleted = isCompleted))
    }

    suspend fun deleteTodo(id: String) {
        todoTaskDao.getById(id)?.let { todoTaskDao.delete(it) }
    }

    suspend fun clearCompletedTodos() {
        todoTaskDao.deleteCompleted()
    }

    companion object {
        const val SOURCE_MANUAL = "manual"
        const val HISTORY_LIMIT = 1_000
        const val MIN_DAILY_GOAL_MINUTES = 60
        const val MAX_DAILY_GOAL_MINUTES = 960
        const val DAILY_GOAL_STEP_MINUTES = 15
        const val MAX_MANUAL_SESSION_MINUTES = 600
        private const val MAX_SUBJECT_NAME_LENGTH = 40
        private const val MAX_TODO_TITLE_LENGTH = 160
        private const val STUDY_DAY_START_HOUR = 4

        /** A study day rolls over at 4:00 AM local time, including for insights and edit rules. */
        fun studyDayKey(timestampMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
            val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestampMs), zoneId)
            val date = if (local.toLocalTime() < LocalTime.of(STUDY_DAY_START_HOUR, 0)) {
                local.toLocalDate().minusDays(1)
            } else {
                local.toLocalDate()
            }
            return date.toString()
        }

        fun studyDayStartMillis(timestampMs: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): Long {
            val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestampMs), zoneId)
            val date = if (local.toLocalTime() < LocalTime.of(STUDY_DAY_START_HOUR, 0)) {
                local.toLocalDate().minusDays(1)
            } else {
                local.toLocalDate()
            }
            return date.atTime(STUDY_DAY_START_HOUR, 0).atZone(zoneId).toInstant().toEpochMilli()
        }

        private fun normalizeColor(color: String): String =
            color.takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) }?.uppercase() ?: "#78947B"
    }
}
