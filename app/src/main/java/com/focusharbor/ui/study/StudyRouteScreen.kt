package com.focusharbor.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.SubjectEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.platform.LaunchableAppInfo
import com.focusharbor.study.PomodoroPhase
import com.focusharbor.ui.components.AppIcon
import com.focusharbor.ui.components.WheelDatePickerDialog
import com.focusharbor.study.StudyEarlyExitPolicy
import com.focusharbor.study.StudySessionUiState
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun StudyRouteScreen(
    preferences: AppPreferencesEntity,
    installedApps: List<LaunchableAppInfo>,
    sessionState: StudySessionUiState,
    subjects: List<SubjectEntity>,
    manualSessions: List<StudySessionEntity>,
    dailyGoalMinutes: Int,
    todoTasks: List<TodoTaskEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    protectionEnabled: Boolean,
    canUseStrictBypassToday: Boolean,
    contentPadding: PaddingValues,
    onToggleNotificationBlock: (Boolean) -> Unit,
    onOpenStudySettings: () -> Unit,
    onOpenSessionScreen: () -> Unit,
    onStartFocusSession: (subjectId: String?, focusMinutes: Int, strictFocus: Boolean) -> Unit,
    onPauseOrBlockedClick: () -> Unit,
    onResume: () -> Unit,
    onCompleteFocusToBreak: () -> Unit,
    onStopUnrestrictedFocusEarly: () -> Unit,
    onRequestStrictBypass: () -> Unit,
    onRequestBreakEarlyExit: (remainingMinutes: Int, scopeDescription: String) -> Unit,
    onAddSubject: (name: String, color: String, onCreated: (String?) -> Unit) -> Unit,
    onShowToast: (String) -> Unit,
    onUpdateSubject: (id: String, name: String, color: String) -> Unit,
    onArchiveSubject: (id: String) -> Unit,
    onAddManualSession: (subjectId: String?, minutes: Int, studyDate: LocalDate) -> Unit,
    onUpdateManualSession: (id: Long, subjectId: String?, minutes: Int) -> Unit,
    onDeleteManualSession: (id: Long) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (id: String, isCompleted: Boolean) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onClearCompletedTodos: () -> Unit,
    onUpdatePomodoroSettings: (focus: Int, shortBreak: Int, longBreak: Int, longBreakEvery: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val activeSubjects = subjects.filterNot { it.archived }
    var selectedSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var studyTab by rememberSaveable { mutableStateOf("insights") }
    var insightRange by rememberSaveable { mutableStateOf("today") }
    var todoDraft by rememberSaveable { mutableStateOf("") }
    var showSubjectPicker by remember { mutableStateOf(false) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var subjectEditorOpenedFromPicker by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var subjectPendingArchive by remember { mutableStateOf<SubjectEntity?>(null) }
    var showManualLogDialog by remember { mutableStateOf(false) }
    var editingManualSession by remember { mutableStateOf<StudySessionEntity?>(null) }
    var manualSessionPendingDelete by remember { mutableStateOf<StudySessionEntity?>(null) }
    var showSessionReview by rememberSaveable { mutableStateOf(false) }
    var reviewFocusMinutes by rememberSaveable {
        mutableStateOf(preferences.pomodoroFocusMinutes.coerceIn(5, 90))
    }
    var reviewStrictFocus by rememberSaveable { mutableStateOf(preferences.strictFocusDefault) }

    LaunchedEffect(activeSubjects.map { it.id }) {
        if (selectedSubjectId != null && activeSubjects.none { it.id == selectedSubjectId }) {
            selectedSubjectId = null
        }
    }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val untilNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(untilNextMinute)
            nowMs = System.currentTimeMillis()
        }
    }
    val todayStudyDate = remember(nowMs / 60_000L) {
        LocalDate.parse(StudyDataRepository.studyDayKey(nowMs))
    }
    val todayKey = todayStudyDate.toString()
    val todayManualSessions = remember(manualSessions, todayKey) {
        manualSessions
            .filter { it.source == StudyDataRepository.SOURCE_MANUAL && StudyDataRepository.studyDayKey(it.startedAt) == todayKey }
            .sortedByDescending { it.startedAt }
    }
    val allRecords = remember(manualSessions, pomodoroHistory) {
        buildStudyRecords(manualSessions, pomodoroHistory)
    }
    val liveFocusRecord = if (
        sessionState.phase == PomodoroPhase.FOCUS &&
        sessionState.elapsedSeconds >= 60
    ) {
        StudyRecord(
            startedAtMs = sessionState.startedAtMs,
            minutes = sessionState.elapsedSeconds / 60,
            subjectId = sessionState.linkedSubjectId,
            isManual = false,
            completed = false,
        )
    } else {
        null
    }
    val recordsWithLive = remember(allRecords, liveFocusRecord) {
        if (liveFocusRecord == null) allRecords else allRecords + liveFocusRecord
    }
    val todayMinutes = remember(recordsWithLive, todayKey) {
        recordsWithLive
            .filter { StudyDataRepository.studyDayKey(it.startedAtMs) == todayKey }
            .sumOf { it.minutes }
    }
    val weekDateKeys = remember(todayStudyDate) {
        (6 downTo 0).map { todayStudyDate.minusDays(it.toLong()).toString() }.toSet()
    }
    val sevenDayPoints = remember(recordsWithLive, todayStudyDate) {
        (6 downTo 0).map { offset ->
            val date = todayStudyDate.minusDays(offset.toLong())
            val minutes = recordsWithLive
                .filter { StudyDataRepository.studyDayKey(it.startedAtMs) == date.toString() }
                .sumOf { it.minutes }
            StudyDayPoint(date = date, minutes = minutes)
        }
    }
    val weekMinutes = sevenDayPoints.sumOf { it.minutes }
    val todaySubjectMinutes = remember(recordsWithLive, todayKey) {
        recordsWithLive
            .filter { StudyDataRepository.studyDayKey(it.startedAtMs) == todayKey }
            .groupBy { it.subjectId }
            .mapValues { (_, records) -> records.sumOf { it.minutes } }
    }
    val weekSubjectMinutes = remember(recordsWithLive, weekDateKeys) {
        recordsWithLive
            .filter { StudyDataRepository.studyDayKey(it.startedAtMs) in weekDateKeys }
            .groupBy { it.subjectId }
            .mapValues { (_, records) -> records.sumOf { it.minutes } }
    }
    val timelineRecords = remember(manualSessions, pomodoroHistory) {
        buildStudyTimelineRecords(manualSessions, pomodoroHistory)
    }
    val recentTimeline = remember(timelineRecords, weekDateKeys) {
        timelineRecords
            .filter { StudyDataRepository.studyDayKey(it.startedAtMs) in weekDateKeys }
            .sortedByDescending { it.startedAtMs }
    }
    val selectedSubject = activeSubjects.firstOrNull { it.id == selectedSubjectId }
    val selectedAllowedAppIds = remember(preferences.studyAllowedAppsJson) {
        AppPreferencesRepository.parseStudyAllowedApps(preferences.studyAllowedAppsJson)
    }
    val selectedAllowedAppLabels = remember(installedApps, selectedAllowedAppIds) {
        val selected = selectedAllowedAppIds.toSet()
        buildAllowedAppOptions(installedApps, selectedAllowedAppIds)
            .filter { option -> option.identifiers.any(selected::contains) }
            .map { option -> option.label }
    }
    val goalMinutes = dailyGoalMinutes.coerceIn(
        StudyDataRepository.MIN_DAILY_GOAL_MINUTES,
        StudyDataRepository.MAX_DAILY_GOAL_MINUTES,
    )
    val rangeOffset = when (insightRange) {
        "7d" -> 6
        "30d" -> 29
        else -> 0
    }
    val insightDateKeys = remember(todayStudyDate, rangeOffset) {
        (rangeOffset downTo 0).map { todayStudyDate.minusDays(it.toLong()).toString() }.toSet()
    }
    val insightRecords = remember(recordsWithLive, insightDateKeys) {
        recordsWithLive.filter { StudyDataRepository.studyDayKey(it.startedAtMs) in insightDateKeys }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(
                start = FocusHarborTheme.metrics.screenHorizontalPadding,
                end = FocusHarborTheme.metrics.screenHorizontalPadding,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StudyHeader(onOpenSettings = onOpenStudySettings)
        StudySummaryHero(
            todayMinutes = todayMinutes,
            goalMinutes = goalMinutes,
            subjectMinutes = todaySubjectMinutes,
            subjectMap = subjects.associateBy { it.id },
        )

        if (!sessionState.isRunning) {
            StudyPomodoroCard(
                preferences = preferences,
                selectedSubject = selectedSubject,
                todaySubjectMinutes = todaySubjectMinutes,
                onChooseSubject = { showSubjectPicker = true },
                onOpenSettings = onOpenStudySettings,
                onToggleNotificationBlock = onToggleNotificationBlock,
                onUpdatePomodoroSettings = onUpdatePomodoroSettings,
                onStartFocusSession = { focusMinutes ->
                    reviewFocusMinutes = focusMinutes
                    reviewStrictFocus = preferences.strictFocusDefault
                    showSessionReview = true
                },
            )
        } else {
            ActiveStudyCard(
                sessionState = sessionState,
                onOpenSessionScreen = onOpenSessionScreen,
                subjectName = selectedSubject?.name ?: sessionState.linkedSubjectId?.let { id -> subjects.firstOrNull { it.id == id }?.name },
                protectionEnabled = protectionEnabled,
                canUseStrictBypassToday = canUseStrictBypassToday,
                onPauseOrBlockedClick = onPauseOrBlockedClick,
                onResume = onResume,
                onCompleteFocusToBreak = onCompleteFocusToBreak,
                onStopUnrestrictedFocusEarly = onStopUnrestrictedFocusEarly,
                onRequestStrictBypass = onRequestStrictBypass,
                onRequestBreakEarlyExit = onRequestBreakEarlyExit,
            )
        }

        StudyManualLogAction(onClick = {
            editingManualSession = null
            showManualLogDialog = true
        })
        StudySegmentedTabs(selected = studyTab, onSelect = { studyTab = it })
        when (studyTab) {
            "goals" -> StudyGoalsTab(
                todayMinutes = todayMinutes,
                goalMinutes = goalMinutes,
                weekMinutes = weekMinutes,
                points = sevenDayPoints,
                weekSubjectMinutes = weekSubjectMinutes,
                subjectMap = subjects.associateBy { it.id },
                focusMinutes = preferences.pomodoroFocusMinutes,
                onChangeGoal = onOpenStudySettings,
            )
            "subjects" -> StudySubjectsTab(
                subjects = activeSubjects,
                todaySubjectMinutes = todaySubjectMinutes,
                todayMinutes = todayMinutes,
                onAddSubject = {
                    editingSubject = null
                    subjectEditorOpenedFromPicker = false
                    showSubjectDialog = true
                },
                onEditSubject = { subject ->
                    editingSubject = subject
                    subjectEditorOpenedFromPicker = false
                    showSubjectDialog = true
                },
            )
            "todo" -> StudyTodoTab(
                tasks = todoTasks,
                draft = todoDraft,
                onDraftChange = { todoDraft = it },
                onAddTask = {
                    val task = todoDraft.trim()
                    if (task.isNotEmpty()) {
                        onAddTodo(task)
                        todoDraft = ""
                    }
                },
                onToggleTask = onToggleTodo,
                onDeleteTask = onDeleteTodo,
                onClearCompleted = onClearCompletedTodos,
            )
            else -> StudyInsightsTab(
                todayStudyDate = todayStudyDate,
                range = insightRange,
                onRangeChange = { insightRange = it },
                insightRecords = insightRecords,
                weekPoints = sevenDayPoints,
                weekMinutes = weekMinutes,
                timelineRecords = recentTimeline,
                subjectMap = subjects.associateBy { it.id },
                onEditManualLog = { session ->
                    editingManualSession = session
                    showManualLogDialog = true
                },
                onDeleteManualLog = { id ->
                    manualSessionPendingDelete = todayManualSessions.firstOrNull { it.id == id }
                },
            )
        }
    }

    if (showSessionReview) {
        StudySessionReviewDialog(
            subjectName = selectedSubject?.name ?: stringResource(R.string.study_freeform),
            focusMinutes = reviewFocusMinutes,
            shortBreakMinutes = preferences.pomodoroShortBreakMinutes,
            longBreakMinutes = preferences.pomodoroLongBreakMinutes,
            longBreakEvery = preferences.pomodoroLongBreakEvery,
            allowedAppLabels = selectedAllowedAppLabels,
            onEditAllowedApps = {
                showSessionReview = false
                onOpenStudySettings()
            },
            strictFocus = reviewStrictFocus,
            onStrictFocusChange = { reviewStrictFocus = it },
            onDismiss = { showSessionReview = false },
            onBegin = {
                showSessionReview = false
                onStartFocusSession(selectedSubjectId, reviewFocusMinutes, reviewStrictFocus)
            },
        )
    }
    if (showSubjectPicker) {
        StudySubjectPickerDialog(
            subjects = activeSubjects,
            selectedSubjectId = selectedSubjectId,
            todaySubjectMinutes = todaySubjectMinutes,
            onDismiss = { showSubjectPicker = false },
            onSelect = { subjectId ->
                selectedSubjectId = subjectId
                showSubjectPicker = false
            },
            onAddSubject = {
                showSubjectPicker = false
                editingSubject = null
                subjectEditorOpenedFromPicker = true
                showSubjectDialog = true
            },
        )
    }
    if (showSubjectDialog) {
        SubjectEditorDialog(
            subject = editingSubject,
            onDismiss = {
                showSubjectDialog = false
                subjectEditorOpenedFromPicker = false
            },
            onSave = { name, color ->
                val editing = editingSubject
                val selectAfterCreate = subjectEditorOpenedFromPicker
                if (editing == null) {
                    onAddSubject(name, color) { createdId ->
                        if (selectAfterCreate && createdId != null) selectedSubjectId = createdId
                    }
                } else {
                    onUpdateSubject(editing.id, name, color)
                }
                showSubjectDialog = false
                subjectEditorOpenedFromPicker = false
            },
            onArchive = {
                editingSubject?.let { subject ->
                    subjectPendingArchive = subject
                    showSubjectDialog = false
                    subjectEditorOpenedFromPicker = false
                }
            },
        )
    }
    subjectPendingArchive?.let { subject ->
        AlertDialog(
            onDismissRequest = { subjectPendingArchive = null },
            title = { Text(stringResource(R.string.study_archive_subject_title)) },
            text = { Text(stringResource(R.string.study_archive_subject_body, subject.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onArchiveSubject(subject.id)
                    if (selectedSubjectId == subject.id) selectedSubjectId = null
                    subjectPendingArchive = null
                }) { Text(stringResource(R.string.study_archive_action)) }
            },
            dismissButton = {
                TextButton(onClick = { subjectPendingArchive = null }) { Text(stringResource(R.string.calm_cancel)) }
            },
        )
    }
    manualSessionPendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { manualSessionPendingDelete = null },
            title = { Text(stringResource(R.string.study_manual_delete_entry_title)) },
            text = { Text(stringResource(R.string.study_manual_delete_entry_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteManualSession(entry.id)
                    if (editingManualSession?.id == entry.id) editingManualSession = null
                    manualSessionPendingDelete = null
                }) { Text(stringResource(R.string.calm_delete), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { manualSessionPendingDelete = null }) { Text(stringResource(R.string.calm_cancel)) }
            },
        )
    }
    if (showManualLogDialog) {
        ManualSessionDialog(
            subjects = activeSubjects,
            todayStudyDate = todayStudyDate,
            initialSession = editingManualSession,
            todayManualSessions = todayManualSessions,
            onShowToast = onShowToast,
            onDismiss = {
                showManualLogDialog = false
                editingManualSession = null
            },
            onCancelEdit = { editingManualSession = null },
            onEditEntry = { editingManualSession = it },
            onDeleteEntry = { id ->
                manualSessionPendingDelete = todayManualSessions.firstOrNull { it.id == id }
            },
            onSave = { subjectId, minutes, date ->
                val existing = editingManualSession
                if (existing == null) onAddManualSession(subjectId, minutes, date)
                else onUpdateManualSession(existing.id, subjectId, minutes)
                showManualLogDialog = false
                editingManualSession = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudySessionReviewDialog(
    subjectName: String,
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    longBreakEvery: Int,
    allowedAppLabels: List<String>,
    onEditAllowedApps: () -> Unit,
    strictFocus: Boolean,
    onStrictFocusChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onBegin: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.75f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.study_review_before_start).uppercase(Locale.getDefault()),
                        style = typography.tinyLabel.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
                        color = colors.secondaryText,
                    )
                    Text(
                        stringResource(R.string.study_review_focus_summary, subjectName, focusMinutes),
                        style = typography.h3,
                        color = colors.primaryText,
                    )
                }

                Text(
                    stringResource(
                        R.string.study_review_break_summary,
                        shortBreakMinutes,
                        longBreakMinutes,
                        longBreakEvery,
                    ),
                    style = typography.xs,
                    color = colors.secondaryText,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (allowedAppLabels.isEmpty()) {
                        Text(
                            stringResource(R.string.study_review_no_apps),
                            modifier = Modifier.padding(vertical = 7.dp),
                            style = typography.xs,
                            color = colors.secondaryText,
                        )
                    } else {
                        allowedAppLabels.forEach { appLabel ->
                            Surface(
                                shape = CircleShape,
                                color = colors.primarySage.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.4f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FocusHarborIcon(
                                        key = FocusHarborIcons.ACTION_CHECK,
                                        contentDescription = null,
                                        size = 13.dp,
                                        tint = colors.forestText,
                                    )
                                    Text(
                                        appLabel,
                                        style = typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onEditAllowedApps),
                        shape = CircleShape,
                        color = colors.primarySage.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            stringResource(R.string.study_review_edit_apps),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.forestText,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        stringResource(R.string.study_review_strict_note),
                        modifier = Modifier.weight(1f),
                        style = typography.sm,
                        color = colors.primaryText,
                    )
                    Switch(
                        checked = strictFocus,
                        onCheckedChange = onStrictFocusChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.background,
                            checkedTrackColor = colors.primarySage,
                            checkedBorderColor = colors.primarySage,
                            uncheckedThumbColor = colors.background,
                            uncheckedTrackColor = colors.outline.copy(alpha = 0.7f),
                            uncheckedBorderColor = colors.outline.copy(alpha = 0.7f),
                        ),
                    )
                }

                Button(
                    onClick = onBegin,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.forestText,
                        contentColor = colors.background,
                    ),
                ) {
                    Text(stringResource(R.string.study_review_begin), style = typography.btn)
                }
            }
        }
    }
}

@Composable
private fun StudyGoalCard(
    todayMinutes: Int,
    goalMinutes: Int,
    weekMinutes: Int,
    onGoalChange: (Int) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val progress = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_daily_goal), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_goal_boundary), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                Text(
                    text = stringResource(R.string.study_goal_progress, formatMinutes(todayMinutes), formatMinutes(goalMinutes)),
                    style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.forestText,
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = colors.primarySage,
                trackColor = colors.outline.copy(alpha = 0.35f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.study_week_total, formatMinutes(weekMinutes)),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onGoalChange((goalMinutes - StudyDataRepository.DAILY_GOAL_STEP_MINUTES).coerceAtLeast(StudyDataRepository.MIN_DAILY_GOAL_MINUTES)) }) {
                    Text("−", color = colors.forestText, fontSize = 18.sp)
                }
                Text(
                    text = stringResource(R.string.study_goal_step, StudyDataRepository.DAILY_GOAL_STEP_MINUTES),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
                TextButton(onClick = { onGoalChange((goalMinutes + StudyDataRepository.DAILY_GOAL_STEP_MINUTES).coerceAtMost(StudyDataRepository.MAX_DAILY_GOAL_MINUTES)) }) {
                    Text("+", color = colors.forestText, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun IdleStudyCard(
    preferences: AppPreferencesEntity,
    subjects: List<SubjectEntity>,
    selectedSubjectId: String?,
    onSelectedSubjectChange: (String?) -> Unit,
    onToggleStrictDefault: (Boolean) -> Unit,
    onStartFocusSession: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.75f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(colors.primarySage.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.POMODORO, null, size = 20.dp, tint = colors.forestText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_timer_card_title), style = typography.h3, color = colors.primaryText)
                    Text(
                        stringResource(R.string.study_config_summary, preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery),
                        style = typography.xs,
                        color = colors.secondaryText,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(R.string.study_link_subject), style = typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    FilterChip(
                        selected = selectedSubjectId == null,
                        onClick = { onSelectedSubjectChange(null) },
                        label = { Text(stringResource(R.string.study_no_subject)) },
                    )
                    subjects.forEach { subject ->
                        FilterChip(
                            selected = selectedSubjectId == subject.id,
                            onClick = { onSelectedSubjectChange(subject.id) },
                            label = { Text(subject.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Box(Modifier.size(9.dp).clip(CircleShape).background(parseColor(subject.color)))
                            },
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusHarborIcon(
                        key = FocusHarborIcons.STRICT_FOCUS,
                        contentDescription = null,
                        size = 18.dp,
                        tint = if (preferences.strictFocusDefault) colors.forestText else colors.secondaryText,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.study_strict_default_title), style = typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                        Text(stringResource(R.string.study_strict_default_sub), style = typography.xs, color = colors.secondaryText)
                    }
                    Switch(
                        checked = preferences.strictFocusDefault,
                        onCheckedChange = onToggleStrictDefault,
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.background, checkedTrackColor = colors.forestText),
                    )
                }
            }

            Button(
                onClick = onStartFocusSession,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusHarborIcon(FocusHarborIcons.PLAY, null, size = 16.dp, tint = colors.background)
                    Text(stringResource(R.string.study_start_focus), style = typography.btn)
                }
            }
            Text(stringResource(R.string.study_idle_break_note), style = typography.xs, color = colors.secondaryText)
        }
    }
}

@Composable
internal fun ActiveStudyCard(
    sessionState: StudySessionUiState,
    onOpenSessionScreen: (() -> Unit)?,
    subjectName: String?,
    protectionEnabled: Boolean,
    canUseStrictBypassToday: Boolean,
    onPauseOrBlockedClick: () -> Unit,
    onResume: () -> Unit,
    onCompleteFocusToBreak: () -> Unit,
    onStopUnrestrictedFocusEarly: () -> Unit,
    onRequestStrictBypass: () -> Unit,
    onRequestBreakEarlyExit: (remainingMinutes: Int, scopeDescription: String) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val isBreak = sessionState.isBreakPhase
    val phaseTitle = when (sessionState.phase) {
        PomodoroPhase.FOCUS -> stringResource(R.string.study_phase_focus)
        PomodoroPhase.SHORT_BREAK -> stringResource(R.string.study_phase_short_break)
        PomodoroPhase.LONG_BREAK -> stringResource(R.string.study_phase_long_break)
        PomodoroPhase.IDLE -> ""
    }
    val presetTitle = when (sessionState.focusMinutesSetting) {
        25 -> stringResource(R.string.study_preset_pomodoro)
        90 -> stringResource(R.string.study_preset_deep)
        else -> stringResource(R.string.study_preset_focus)
    }
    val headerTitle = when {
        sessionState.phase == PomodoroPhase.FOCUS && subjectName != null -> "$presetTitle · $subjectName"
        sessionState.isBreakPhase -> "$presetTitle · $phaseTitle"
        else -> presetTitle
    }
    val fixedBreakMinutes = if (isBreak) StudyEarlyExitPolicy.remainingBreakMinutes(sessionState.remainingSeconds) else null
    val breakScopeDescription = if (isBreak) stringResource(R.string.study_break_early_exit_scope, phaseTitle) else ""
    val focusCanFinish = sessionState.phase == PomodoroPhase.FOCUS && !sessionState.strict
    val startBreakColor = Color(0xFFD9A441)
    val startBreakText = Color(0xFF22302A)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.75f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(headerTitle, style = typography.btn.copy(fontSize = 15.sp), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.study_cycle_label, sessionState.cycleIndex, sessionState.completedFocusCount), style = typography.xs, color = colors.secondaryText)
                    if (sessionState.strict) {
                        Text(stringResource(R.string.study_strict_badge), style = typography.tinyLabel, color = colors.error)
                    } else if (sessionState.paused) {
                        Text(stringResource(R.string.study_paused_badge), style = typography.tinyLabel, color = colors.secondaryText)
                    }
                }
                onOpenSessionScreen?.let { openSession ->
                    Button(
                        onClick = openSession,
                        modifier = Modifier.height(36.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryForest, contentColor = colors.background),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.study_session_button), style = typography.btn)
                            FocusHarborIcon(key = FocusHarborIcons.SESSION_SPLIT, contentDescription = null, size = 15.dp, tint = colors.background)
                        }
                    }
                }
            }
            val longEvery = sessionState.longBreakEverySetting.coerceAtLeast(1)
            val segmentCount = longEvery * 2
            val rawSegment = if (sessionState.isBreakPhase) {
                2 * ((sessionState.completedFocusCount - 1).coerceAtLeast(0) % longEvery) + 1
            } else {
                2 * (sessionState.completedFocusCount.coerceAtLeast(0) % longEvery)
            }
            val currentSegment = rawSegment.coerceIn(0, segmentCount - 1)
            val windowSize = minOf(4, segmentCount)
            val windowStart = currentSegment.coerceIn(0, segmentCount - windowSize)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatCountdown(sessionState.remainingSeconds),
                    style = typography.pomoBig.copy(fontSize = 46.sp, fontWeight = FontWeight.Bold),
                    color = colors.forestText,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (idx in windowStart until windowStart + windowSize) {
                        val isNow = idx == currentSegment
                        val isDone = idx < currentSegment
                        val label = when {
                            idx % 2 == 0 -> stringResource(R.string.study_segment_focus, idx / 2 + 1)
                            idx == segmentCount - 1 -> stringResource(R.string.study_phase_long_break)
                            else -> stringResource(R.string.study_phase_short_break)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            isDone -> colors.primaryForest
                                            isNow -> colors.clay
                                            else -> colors.outline.copy(alpha = 0.6f)
                                        },
                                    ),
                            )
                            Text(
                                label,
                                style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isNow) colors.clay else colors.secondaryText,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (sessionState.paused) onResume() else onPauseOrBlockedClick() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    val pauseTextColor = if (sessionState.phase == PomodoroPhase.FOCUS && sessionState.strict) colors.disabled else colors.primaryText
                    Row(
                        modifier = Modifier.wrapContentWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FocusHarborIcon(
                            key = if (sessionState.paused) FocusHarborIcons.STUDY_RESUME else FocusHarborIcons.STUDY_PAUSE,
                            contentDescription = null,
                            size = 16.dp,
                            tint = pauseTextColor,
                        )
                        Text(
                            stringResource(if (sessionState.paused) R.string.study_resume_btn else R.string.study_pause_btn),
                            style = typography.btn,
                            maxLines = 1,
                            softWrap = false,
                            color = pauseTextColor,
                        )
                    }
                }
                if (isBreak && fixedBreakMinutes != null) {
                    Button(
                        onClick = { onRequestBreakEarlyExit(fixedBreakMinutes, breakScopeDescription) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                    ) { Text(stringResource(R.string.study_end_break_early), style = typography.btn) }
                } else if (focusCanFinish) {
                    OutlinedButton(
                        onClick = onStopUnrestrictedFocusEarly,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, colors.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.error.copy(alpha = 0.14f),
                            contentColor = colors.primaryText,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.wrapContentWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FocusHarborIcon(key = FocusHarborIcons.STUDY_STOP_EARLY, contentDescription = null, size = 16.dp, tint = colors.error)
                            Text(stringResource(R.string.study_stop_early_short), style = typography.btn, maxLines = 1, softWrap = false, color = colors.primaryText)
                        }
                    }
                }
            }
            if (focusCanFinish) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Both halves call the same flow: finishing a focus block starts the break.
                    Button(
                        onClick = onCompleteFocusToBreak,
                        modifier = Modifier.weight(1f).height(58.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.clay, contentColor = colors.primaryText),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.wrapContentWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FocusHarborIcon(key = FocusHarborIcons.STUDY_FINISH_FLAG, contentDescription = null, size = 16.dp, tint = colors.primaryText)
                            Text(stringResource(R.string.study_finish_focus_short), style = typography.btn, maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = onCompleteFocusToBreak,
                        modifier = Modifier.weight(1f).height(58.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = startBreakColor, contentColor = startBreakText),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.wrapContentWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FocusHarborIcon(key = FocusHarborIcons.BREAK_COFFEE, contentDescription = null, size = 16.dp, tint = startBreakText)
                            Text(stringResource(R.string.study_start_break_short), style = typography.btn, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            if (sessionState.phase == PomodoroPhase.FOCUS && sessionState.strict) {
                Text(
                    stringResource(if (canUseStrictBypassToday) R.string.study_strict_bypass_note else R.string.study_strict_bypass_used),
                    style = typography.xs,
                    color = colors.secondaryText,
                )
                OutlinedButton(onClick = onRequestStrictBypass, enabled = canUseStrictBypassToday, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.study_strict_bypass_btn), style = typography.btn, color = if (canUseStrictBypassToday) colors.error else colors.disabled)
                }
            }
            if (isBreak && sessionState.sessionStrictEnabled) {
                Text(stringResource(R.string.study_break_lifted_note), style = typography.xs, color = colors.secondaryText)
            }
            if (isBreak && fixedBreakMinutes != null) {
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.study_break_early_exit_cost_note, fixedBreakMinutes), style = typography.xs, color = colors.secondaryText)
                if (!protectionEnabled) Text(stringResource(R.string.study_protection_off_early_exit_note), style = typography.xs, color = colors.error)
            }
        }
    }
}

@Composable
private fun StudyInsightsCard(points: List<StudyDayPoint>, goalMinutes: Int, weekMinutes: Int) {
    val colors = FocusHarborTheme.colors
    val maxMinutes = maxOf(goalMinutes, points.maxOfOrNull { it.minutes } ?: 0, 60)
    val goalDays = points.count { it.minutes >= goalMinutes }
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.glass, border = BorderStroke(1.dp, colors.glassBorder)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_insights_title), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_insights_subtitle), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                Text(stringResource(R.string.study_goal_days, goalDays), style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold), color = colors.forestText)
            }
            Row(modifier = Modifier.fillMaxWidth().height(118.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                points.forEachIndexed { index, point ->
                    val heightPx = (70f * (point.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)).coerceAtLeast(if (point.minutes > 0) 4f else 2f)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(formatChartMinutes(point.minutes), style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 1)
                        Box(modifier = Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 7.dp).clip(RoundedCornerShape(6.dp)).background(colors.outline.copy(alpha = 0.28f)))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 7.dp)
                                    .height(heightPx.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (index == points.lastIndex) colors.forestText else colors.primarySage),
                            )
                        }
                        Text(
                            point.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = FocusHarborTheme.typography.tinyLabel,
                            color = if (index == points.lastIndex) colors.forestText else colors.secondaryText,
                            maxLines = 1,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.study_week_total, formatMinutes(weekMinutes)), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.study_goal_target, formatMinutes(goalMinutes)), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            }
        }
    }
}

@Composable
private fun StudySubjectsCard(
    subjects: List<SubjectEntity>,
    records: List<StudyRecord>,
    todayStudyDate: LocalDate,
    selectedSubjectId: String?,
    onSelectSubject: (String?) -> Unit,
    onAddSubject: () -> Unit,
    onEditSubject: (SubjectEntity) -> Unit,
    onArchiveSubject: (SubjectEntity) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val weekStart = todayStudyDate.minusDays(6)
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.surface, border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_subjects_title), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_subjects_subtitle), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                TextButton(onClick = onAddSubject) { Text(stringResource(R.string.study_add_subject), color = colors.forestText) }
            }
            if (subjects.isEmpty()) {
                Text(stringResource(R.string.study_subjects_empty), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
            } else {
                subjects.forEach { subject ->
                    val minutes = records.filter { it.subjectId == subject.id && StudyDataRepository.studyDayKey(it.startedAtMs) >= weekStart.toString() && StudyDataRepository.studyDayKey(it.startedAtMs) <= todayStudyDate.toString() }
                        .sumOf { it.minutes }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.size(13.dp).clip(CircleShape).background(parseColor(subject.color)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(subject.name, style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.study_subject_week_minutes, formatMinutes(minutes)), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                        }
                        TextButton(onClick = { onSelectSubject(if (selectedSubjectId == subject.id) null else subject.id) }) {
                            Text(stringResource(if (selectedSubjectId == subject.id) R.string.study_selected else R.string.study_select), style = FocusHarborTheme.typography.xs, color = colors.forestText)
                        }
                        TextButton(onClick = { onEditSubject(subject) }) { Text(stringResource(R.string.calm_edit), style = FocusHarborTheme.typography.xs, color = colors.secondaryText) }
                        TextButton(onClick = { onArchiveSubject(subject) }) { Text(stringResource(R.string.study_archive_action), style = FocusHarborTheme.typography.xs, color = colors.error) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyTodoCard(
    tasks: List<TodoTaskEntity>,
    onAddTask: () -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val completedCount = tasks.count { it.isCompleted }
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.glass, border = BorderStroke(1.dp, colors.glassBorder)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_todo_title), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_todo_count, tasks.count { !it.isCompleted }, tasks.size), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                TextButton(onClick = onAddTask) { Text(stringResource(R.string.study_add_task), color = colors.forestText) }
            }
            if (tasks.isEmpty()) {
                Text(stringResource(R.string.study_todo_empty), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
            } else {
                tasks.forEach { task ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { onToggleTask(task.id, it) },
                            colors = CheckboxDefaults.colors(checkedColor = colors.forestText),
                        )
                        Text(
                            task.title,
                            modifier = Modifier.weight(1f),
                            style = FocusHarborTheme.typography.sm.copy(textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None),
                            color = if (task.isCompleted) colors.secondaryText else colors.primaryText,
                        )
                        TextButton(onClick = { onDeleteTask(task.id) }) { Text("×", color = colors.secondaryText, fontSize = 20.sp) }
                    }
                }
            }
            if (completedCount > 0) {
                TextButton(onClick = onClearCompleted, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.study_clear_completed), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
            }
        }
    }
}

@Composable
private fun StudyHistoryCard(
    records: List<StudyRecord>,
    subjectMap: Map<String, SubjectEntity>,
    todayStudyDate: LocalDate,
    historyExpanded: Boolean,
    hasMore: Boolean,
    onToggleHistory: () -> Unit,
    onAddManualLog: () -> Unit,
    onEditManualLog: (StudySessionEntity) -> Unit,
    onDeleteManualLog: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.surface, border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_history_title), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_history_subtitle), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                TextButton(onClick = onAddManualLog) { Text(stringResource(R.string.study_log_session), color = colors.forestText) }
            }
            if (records.isEmpty()) {
                Text(stringResource(R.string.study_history_empty), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
            } else {
                records.forEach { record ->
                    val dateTime = Instant.ofEpochMilli(record.startedAtMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d · h:mm a", Locale.getDefault()))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(if (record.isManual) colors.clay.copy(alpha = 0.2f) else colors.primarySage.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                            Text(if (record.isManual) "✎" else "●", style = FocusHarborTheme.typography.xs, color = if (record.isManual) colors.clay else colors.forestText)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val subject = record.subjectId?.let { subjectMap[it]?.name }
                            Text(
                                subject ?: stringResource(if (record.isManual) R.string.study_manual_log else R.string.study_focus_session),
                                style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "$dateTime · ${formatMinutes(record.minutes)} · ${stringResource(if (record.isManual) R.string.study_manual_log else if (record.completed) R.string.study_session_completed else R.string.study_session_stopped)}",
                                style = FocusHarborTheme.typography.xs,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (record.manualEntity != null && record.studyDate == todayStudyDate) {
                            TextButton(onClick = { onEditManualLog(record.manualEntity) }) { Text(stringResource(R.string.calm_edit), style = FocusHarborTheme.typography.xs, color = colors.forestText) }
                            TextButton(onClick = { onDeleteManualLog(record.manualEntity.id) }) { Text("×", style = FocusHarborTheme.typography.xs, color = colors.error) }
                        }
                    }
                }
                if (hasMore || historyExpanded) {
                    TextButton(onClick = onToggleHistory, modifier = Modifier.align(Alignment.End)) {
                        Text(
                            stringResource(if (historyExpanded) R.string.study_history_show_less else R.string.study_history_show_more),
                            style = FocusHarborTheme.typography.xs,
                            color = colors.forestText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudySettingsCard(
    preferences: AppPreferencesEntity,
    installedApps: List<LaunchableAppInfo>,
    onUpdatePomodoroSettings: (Int, Int, Int, Int) -> Unit,
    onManageAllowedApps: () -> Unit,
    onReset: () -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val selectedAppCount = AppPreferencesRepository.parseStudyAllowedApps(preferences.studyAllowedAppsJson).size
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = colors.surface, border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onExpandedChange(!expanded) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_settings_title), style = FocusHarborTheme.typography.h3, color = colors.primaryText)
                    Text(stringResource(R.string.study_settings_summary, installedApps.size), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                Text(if (expanded) "−" else "+", style = FocusHarborTheme.typography.h3, color = colors.forestText)
            }
            if (expanded) {
                StudySettingStepper(
                    label = stringResource(R.string.study_setting_focus), value = preferences.pomodoroFocusMinutes, unit = stringResource(R.string.study_minutes_unit),
                    onMinus = { onUpdatePomodoroSettings((preferences.pomodoroFocusMinutes - 5).coerceAtLeast(5), preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                    onPlus = { onUpdatePomodoroSettings((preferences.pomodoroFocusMinutes + 5).coerceAtMost(90), preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                )
                StudySettingStepper(
                    label = stringResource(R.string.study_setting_short_break), value = preferences.pomodoroShortBreakMinutes, unit = stringResource(R.string.study_minutes_unit),
                    onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, (preferences.pomodoroShortBreakMinutes - 1).coerceAtLeast(1), preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                    onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, (preferences.pomodoroShortBreakMinutes + 1).coerceAtMost(14), preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                )
                StudySettingStepper(
                    label = stringResource(R.string.study_setting_long_break), value = preferences.pomodoroLongBreakMinutes, unit = stringResource(R.string.study_minutes_unit),
                    onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, (preferences.pomodoroLongBreakMinutes - 1).coerceAtLeast(15), preferences.pomodoroLongBreakEvery) },
                    onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, (preferences.pomodoroLongBreakMinutes + 1).coerceAtMost(30), preferences.pomodoroLongBreakEvery) },
                )
                StudySettingStepper(
                    label = stringResource(R.string.study_setting_long_every), value = preferences.pomodoroLongBreakEvery, unit = stringResource(R.string.study_sessions_unit),
                    onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, (preferences.pomodoroLongBreakEvery - 1).coerceAtLeast(2)) },
                    onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, (preferences.pomodoroLongBreakEvery + 1).coerceAtMost(6)) },
                )
                Surface(shape = RoundedCornerShape(14.dp), color = colors.surfaceVariant, border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f))) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.study_allowed_apps), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                                Text(stringResource(R.string.study_allowed_apps_count, selectedAppCount), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                            }
                            OutlinedButton(onClick = onManageAllowedApps, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                                Text(stringResource(R.string.study_manage), style = FocusHarborTheme.typography.xs, color = colors.forestText)
                            }
                        }
                        Text(stringResource(R.string.study_always_allowed_apps), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                    }
                }
                TextButton(onClick = onReset, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.study_reset_settings), style = FocusHarborTheme.typography.xs, color = colors.error)
                }
            }
        }
    }
}

@Composable
internal fun StudySettingStepper(label: String, value: Int, unit: String, onMinus: () -> Unit, onPlus: () -> Unit, enabled: Boolean = true) {
    val colors = FocusHarborTheme.colors
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm, color = colors.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        OutlinedButton(onClick = onMinus, enabled = enabled, modifier = Modifier.size(38.dp), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(10.dp)) { Text("−", color = colors.forestText) }
        Text("$value $unit", modifier = Modifier.widthIn(min = 62.dp), textAlign = TextAlign.Center, style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold), color = if (enabled) colors.primaryText else colors.disabled)
        OutlinedButton(onClick = onPlus, enabled = enabled, modifier = Modifier.size(38.dp), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(10.dp)) { Text("+", color = colors.forestText) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SubjectEditorDialog(
    subject: SubjectEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onArchive: () -> Unit,
) {
    var name by remember(subject?.id, subject?.name) { mutableStateOf(subject?.name.orEmpty()) }
    var color by remember(subject?.id, subject?.color) {
        mutableStateOf(subject?.color ?: STUDY_SUBJECT_COLORS.first())
    }
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(if (subject == null) R.string.study_add_subject_title else R.string.study_edit_subject_title),
                        style = typography.h3.copy(fontSize = 18.sp),
                        color = colors.primaryText,
                    )
                    Text(stringResource(R.string.study_subject_dialog_help), style = typography.xs, color = colors.secondaryText)
                }
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.calm_cancel), size = 18.dp, tint = colors.secondaryText)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .border(1.dp, colors.outline.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FocusHarborIcon(FocusHarborIcons.NAV_STUDY, null, size = 18.dp, tint = colors.secondaryText)
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = typography.body.copy(color = colors.primaryText),
                    decorationBox = { innerTextField ->
                        if (name.isEmpty()) {
                            Text(stringResource(R.string.study_subject_name), style = typography.body, color = colors.secondaryText)
                        }
                        innerTextField()
                    },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.study_subject_color),
                        modifier = Modifier.weight(1f),
                        style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                    )
                    Box(Modifier.size(24.dp).clip(CircleShape).background(parseColor(color)))
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    STUDY_SUBJECT_COLORS.forEach { swatch ->
                        val isSelected = color.equals(swatch, ignoreCase = true)
                        Box(
                            modifier = Modifier.size(48.dp).selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { color = swatch },
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(colors.outline))
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(parseColor(swatch))
                                    .then(if (isSelected) Modifier else Modifier.border(1.dp, colors.outline.copy(alpha = 0.55f), CircleShape)),
                            )
                        }
                    }
                }
            }

            if (subject == null) {
                Button(
                    onClick = { onSave(name.trim(), color) },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                ) {
                    Text(stringResource(R.string.study_add_subject))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onArchive) { Text(stringResource(R.string.study_archive_action), color = colors.error) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.calm_cancel), color = colors.secondaryText) }
                    Button(
                        onClick = { onSave(name.trim(), color) },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                    ) {
                        Text(stringResource(R.string.study_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoEditorDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.study_add_task_title)) },
        text = { OutlinedTextField(value = title, onValueChange = { title = it.take(160) }, label = { Text(stringResource(R.string.study_task_name)) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onSave(title.trim()) }, enabled = title.isNotBlank()) { Text(stringResource(R.string.study_add_task)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.calm_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualSessionDialog(
    subjects: List<SubjectEntity>,
    todayStudyDate: LocalDate,
    initialSession: StudySessionEntity?,
    todayManualSessions: List<StudySessionEntity>,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    onCancelEdit: () -> Unit,
    onEditEntry: (StudySessionEntity) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onSave: (subjectId: String?, minutes: Int, studyDate: LocalDate) -> Unit,
) {
    var durationText by remember(initialSession?.id, todayStudyDate) {
        mutableStateOf(
            (initialSession?.durationSeconds?.div(60) ?: 45)
                .coerceIn(1, StudyDataRepository.MAX_MANUAL_SESSION_MINUTES)
                .toString(),
        )
    }
    val minutes = durationText.toIntOrNull() ?: 0
    val editableMinutes = minutes.takeIf { it in 1..StudyDataRepository.MAX_MANUAL_SESSION_MINUTES } ?: 45
    val focusManager = LocalFocusManager.current
    var subjectId by remember(initialSession?.id) {
        mutableStateOf(if (initialSession != null) initialSession.subjectId else subjects.firstOrNull()?.id)
    }
    var selectedDate by remember(initialSession?.id, todayStudyDate) {
        mutableStateOf(initialSession?.let { LocalDate.parse(StudyDataRepository.studyDayKey(it.startedAt)) } ?: todayStudyDate)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val configuration = LocalConfiguration.current
    val isBengali = configuration.locales.size() > 0 && configuration.locales[0].language.equals("bn", ignoreCase = true)
    val monthShortNames = listOf(
        stringResource(R.string.fp_month_short_1),
        stringResource(R.string.fp_month_short_2),
        stringResource(R.string.fp_month_short_3),
        stringResource(R.string.fp_month_short_4),
        stringResource(R.string.fp_month_short_5),
        stringResource(R.string.fp_month_short_6),
        stringResource(R.string.fp_month_short_7),
        stringResource(R.string.fp_month_short_8),
        stringResource(R.string.fp_month_short_9),
        stringResource(R.string.fp_month_short_10),
        stringResource(R.string.fp_month_short_11),
        stringResource(R.string.fp_month_short_12),
    )
    val manualDateFutureMessage = stringResource(R.string.study_manual_date_future)
    val selectedMonthName = monthShortNames.getOrElse(selectedDate.monthValue - 1) { selectedDate.month.name.take(3) }
    val selectedDateLabel = if (isBengali) {
        "${selectedDate.dayOfMonth} $selectedMonthName ${selectedDate.year}"
    } else {
        "$selectedMonthName ${selectedDate.dayOfMonth}, ${selectedDate.year}"
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.primarySage.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.PENCIL, null, size = 18.dp, tint = colors.forestText)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(if (initialSession == null) R.string.study_log_session_title else R.string.study_edit_session_title),
                        style = typography.h3.copy(fontSize = 18.sp),
                        color = colors.primaryText,
                    )
                    Text(
                        stringResource(if (initialSession == null) R.string.study_manual_log_help else R.string.study_manual_edit_info),
                        style = typography.xs,
                        color = colors.secondaryText,
                    )
                }
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.calm_cancel), size = 18.dp, tint = colors.secondaryText)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.study_manual_duration),
                    style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = { durationText = (editableMinutes - 5).coerceAtLeast(1).toString() },
                        modifier = Modifier.size(38.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("−", color = colors.forestText) }
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = normalizeManualMinutesInput(it) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = typography.sm.copy(
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            color = colors.primaryText,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primarySage,
                            unfocusedBorderColor = colors.outline,
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            cursorColor = colors.forestText,
                        ),
                    )
                    Text(
                        stringResource(R.string.study_minutes_unit),
                        style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.secondaryText,
                    )
                    OutlinedButton(
                        onClick = {
                            durationText = (editableMinutes + 5)
                                .coerceAtMost(StudyDataRepository.MAX_MANUAL_SESSION_MINUTES)
                                .toString()
                        },
                        modifier = Modifier.size(38.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("+", color = colors.forestText) }
                }
                Text(
                    stringResource(R.string.study_manual_duration_range),
                    style = typography.tinyLabel,
                    color = colors.secondaryText,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.study_date_label), style = typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .then(if (initialSession == null) Modifier.clickable { showDatePicker = true } else Modifier),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.elevatedSurface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                stringResource(R.string.study_date_label).uppercase(Locale.ROOT),
                                style = typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                                color = colors.secondaryText,
                            )
                            Text(
                                text = if (initialSession == null) selectedDateLabel else stringResource(R.string.study_today),
                                style = typography.body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (initialSession == null) {
                            FocusHarborIcon(FocusHarborIcons.CALENDAR, stringResource(R.string.study_date_label), size = 20.dp, tint = colors.forestText)
                        }
                    }
                }
                if (initialSession == null) {
                    Text(stringResource(R.string.study_day_boundary_note), style = typography.tinyLabel, color = colors.secondaryText)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(stringResource(R.string.study_link_subject), style = typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                if (subjects.isEmpty()) {
                    Text(stringResource(R.string.study_subjects_empty), style = typography.xs, color = colors.secondaryText)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        FilterChip(
                            selected = subjectId == null,
                            onClick = { subjectId = null },
                            label = { Text(stringResource(R.string.study_no_subject), maxLines = 1) },
                        )
                        subjects.forEach { subject ->
                            FilterChip(
                                selected = subjectId == subject.id,
                                onClick = { subjectId = subject.id },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(parseColor(subject.color)))
                                        Text(subject.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.info.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, colors.info.copy(alpha = 0.22f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FocusHarborIcon(FocusHarborIcons.INFO, null, size = 16.dp, tint = colors.info)
                    Text(
                        stringResource(if (initialSession == null) R.string.study_manual_saved_as_info else R.string.study_manual_edit_info),
                        style = typography.xs,
                        color = colors.secondaryText,
                    )
                }
            }

            if (todayManualSessions.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.glass,
                    border = BorderStroke(1.dp, colors.glassBorder),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.study_manual_entries_today),
                                modifier = Modifier.weight(1f),
                                style = typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                                color = colors.secondaryText,
                            )
                            Text(todayManualSessions.size.toString(), style = typography.tinyLabel, color = colors.secondaryText)
                        }
                        todayManualSessions.forEach { entry ->
                            val entrySubject = subjects.firstOrNull { it.id == entry.subjectId }
                            val entryMinutes = (entry.durationSeconds / 60).coerceAtLeast(1)
                            val entryTime = Instant.ofEpochMilli(entry.startedAt)
                                .atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (initialSession?.id == entry.id) colors.primarySage.copy(alpha = 0.12f) else Color.Transparent)
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier.size(10.dp).clip(CircleShape)
                                        .background(entrySubject?.let { parseColor(it.color) } ?: colors.outline),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        entrySubject?.name ?: stringResource(R.string.study_freeform),
                                        style = typography.sm.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "$entryTime · ${stringResource(R.string.study_minutes_only, entryMinutes)}",
                                        style = typography.xs,
                                        color = colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                                        .background(colors.primarySage.copy(alpha = 0.18f))
                                        .clickable { onEditEntry(entry) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FocusHarborIcon(FocusHarborIcons.PENCIL, stringResource(R.string.calm_edit), size = 15.dp, tint = colors.forestText)
                                }
                                Box(
                                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                                        .background(colors.error.copy(alpha = 0.14f))
                                        .clickable { onDeleteEntry(entry.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.calm_delete), size = 15.dp, tint = colors.error)
                                }
                            }
                        }
                    }
                }
            }

            if (initialSession == null) {
                Button(
                    onClick = { onSave(subjectId, minutes, selectedDate) },
                    enabled = minutes in 1..StudyDataRepository.MAX_MANUAL_SESSION_MINUTES,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                ) {
                    Text(stringResource(R.string.study_manual_save_entry))
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onSave(subjectId, minutes, selectedDate) },
                        enabled = minutes in 1..StudyDataRepository.MAX_MANUAL_SESSION_MINUTES,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                    ) {
                        Text(stringResource(R.string.study_manual_update_entry))
                    }
                    OutlinedButton(
                        onClick = onCancelEdit,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.calm_cancel), color = colors.forestText)
                    }
                }
            }
        }
    }

    if (showDatePicker && initialSession == null) {
        val currentYear = LocalDate.now().year
        WheelDatePickerDialog(
            title = stringResource(R.string.wheel_pick_date_title),
            initialDateIso = selectedDate.toString(),
            minYear = currentYear - 5,
            maxYear = currentYear,
            monthShortNames = monthShortNames,
            isBengali = isBengali,
            dayColumnLabel = stringResource(R.string.wheel_day_label),
            monthColumnLabel = stringResource(R.string.wheel_month_label),
            yearColumnLabel = stringResource(R.string.wheel_year_label),
            cancelLabel = stringResource(R.string.calm_cancel),
            doneLabel = stringResource(R.string.wheel_done),
            onDismiss = { showDatePicker = false },
            onConfirm = { pickedIso ->
                val pickedDate = runCatching { LocalDate.parse(pickedIso) }.getOrNull()
                if (pickedDate == null || pickedDate.isAfter(todayStudyDate)) {
                    onShowToast(manualDateFutureMessage)
                } else {
                    selectedDate = pickedDate
                    showDatePicker = false
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllowedAppsDialog(
    installedApps: List<LaunchableAppInfo>,
    selectedApps: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val options = remember(installedApps, selectedApps) { buildAllowedAppOptions(installedApps, selectedApps) }
    var selectedIds by remember(installedApps, selectedApps, options) {
        val normalized = selectedApps.mapTo(linkedSetOf()) { id ->
            options.firstOrNull { id in it.identifiers }?.id ?: id
        }
        mutableStateOf<Set<String>>(normalized)
    }
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(options, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isEmpty()) options else options.filter { it.label.lowercase(Locale.getDefault()).contains(query) }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.study_allowed_apps_title),
                style = typography.h3.copy(fontSize = 17.sp),
                color = colors.primaryText,
            )
            Text(stringResource(R.string.study_allowed_apps_help), style = typography.xs, color = colors.secondaryText)
            Text(
                stringResource(R.string.study_always_allowed_apps),
                style = typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                color = colors.forestText,
            )

            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FocusHarborIcon(FocusHarborIcons.SEARCH, null, size = 16.dp, tint = colors.secondaryText)
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = typography.body.copy(color = colors.primaryText, fontSize = 13.5.sp),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(stringResource(R.string.search_installed_apps), style = typography.body.copy(color = colors.secondaryText, fontSize = 13.5.sp))
                        }
                        innerTextField()
                    },
                )
                if (selectedIds.isNotEmpty()) {
                    Text(
                        stringResource(R.string.study_allowed_apps_count, selectedIds.size),
                        style = typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.forestText,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (filtered.isEmpty()) {
                    item(key = "study_allowed_apps_empty") {
                        Text(
                            stringResource(R.string.no_apps_match),
                            style = typography.sm,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(items = filtered, key = { it.id }) { option ->
                        val checked = option.identifiers.any { it in selectedIds }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) colors.primarySage.copy(alpha = 0.12f) else Color.Transparent)
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = { isChecked ->
                                        selectedIds = if (isChecked) selectedIds + option.id
                                        else selectedIds - option.identifiers.toSet()
                                    },
                                )
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AppIcon(
                                packageName = option.id.takeIf { it.contains('.') },
                                size = 36.dp,
                                cornerRadius = 10.dp,
                                fallbackAbbr = option.label.take(2).uppercase(Locale.getDefault()),
                            )
                            Text(
                                option.label,
                                modifier = Modifier.weight(1f),
                                style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = colors.forestText),
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) { Text(stringResource(R.string.calm_cancel), color = colors.forestText) }
                Button(
                    onClick = { onSave(selectedIds.toList().sorted()) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                ) { Text(stringResource(R.string.study_save)) }
            }
        }
    }
}

private fun normalizeManualMinutesInput(raw: String): String = buildString {
    raw.forEach { char ->
        char.digitToIntOrNull()?.let { digit -> append(('0'.code + digit).toChar()) }
    }
}.take(4)

@Composable
internal fun formatMinutes(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hours = safe / 60
    val remainder = safe % 60
    return when {
        hours > 0 && remainder > 0 -> stringResource(R.string.study_hours_minutes, hours, remainder)
        hours > 0 -> stringResource(R.string.study_hours_only, hours)
        else -> stringResource(R.string.study_minutes_only, remainder)
    }
}

@Composable
private fun formatChartMinutes(minutes: Int): String = when {
    minutes <= 0 -> stringResource(R.string.study_minutes_short, 0)
    minutes < 60 -> stringResource(R.string.study_minutes_short, minutes)
    minutes % 60 == 0 -> stringResource(R.string.study_hours_short, minutes / 60)
    else -> stringResource(R.string.study_hours_short, minutes / 60)
}

internal data class StudyDayPoint(val date: LocalDate, val minutes: Int)

internal data class StudyRecord(
    val startedAtMs: Long,
    val minutes: Int,
    val subjectId: String?,
    val isManual: Boolean,
    val completed: Boolean,
    val manualEntity: StudySessionEntity? = null,
) {
    val studyDate: LocalDate
        get() = LocalDate.parse(StudyDataRepository.studyDayKey(startedAtMs))
}

private data class AllowedAppOption(val id: String, val label: String, val identifiers: List<String>)

private fun buildStudyRecords(
    manualSessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
): List<StudyRecord> {
    val manual = manualSessions.mapNotNull { session ->
        if (session.durationSeconds <= 0) return@mapNotNull null
        StudyRecord(
            startedAtMs = session.startedAt,
            minutes = (session.durationSeconds / 60).coerceAtLeast(1),
            subjectId = session.subjectId,
            isManual = true,
            completed = true,
            manualEntity = session.takeIf { session.source == StudyDataRepository.SOURCE_MANUAL },
        )
    }
    val pomodoro = pomodoroHistory.mapNotNull { session ->
        if (session.segmentType != "focus" || session.status == "running") return@mapNotNull null
        val seconds = session.actualDurationSeconds ?: if (session.status == "completed") session.plannedDurationSeconds else 0
        if (seconds <= 0) return@mapNotNull null
        StudyRecord(
            startedAtMs = session.startedAt,
            minutes = (seconds / 60).coerceAtLeast(1),
            subjectId = session.linkedSubjectId,
            isManual = false,
            completed = session.status == "completed",
        )
    }
    return (manual + pomodoro).sortedByDescending { it.startedAtMs }
}

private fun buildAllowedAppOptions(installedApps: List<LaunchableAppInfo>, selectedApps: List<String>): List<AllowedAppOption> {
    val matchedDefaultIds = mutableSetOf<String>()
    val defaults = listOf("calculator" to "Calculator", "notion" to "Notion").map { (legacyId, label) ->
        val match = installedApps.firstOrNull { it.displayName.contains(label, ignoreCase = true) }
        if (match != null) {
            matchedDefaultIds += match.packageName
            AllowedAppOption(match.packageName, match.displayName, listOf(match.packageName, legacyId))
        } else {
            AllowedAppOption(legacyId, label, listOf(legacyId))
        }
    }
    val installed = installedApps
        .filterNot { it.packageName in matchedDefaultIds }
        .map { app -> AllowedAppOption(app.packageName, app.displayName, listOf(app.packageName)) }
    val knownIds = (defaults + installed).flatMap { it.identifiers }.toSet()
    val stale = selectedApps.filterNot { it in knownIds }.map { id ->
        AllowedAppOption(id, id.substringAfterLast('.').replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }, listOf(id))
    }
    return (defaults + installed + stale).distinctBy { it.id }.sortedBy { it.label.lowercase(Locale.getDefault()) }
}

private val STUDY_SUBJECT_COLORS = listOf(
    "#405D46", "#78947B", "#B58B70", "#A8C3C0", "#87936A", "#B54743",
    "#5B7C99", "#C9A24A", "#8E6C9E", "#C77B8A", "#4F8A8B", "#7A6A58",
)

internal fun parseColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF78947B))

private fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
}
