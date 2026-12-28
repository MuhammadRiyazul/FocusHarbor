package com.focusharbor.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusharbor.FocusHarborApplication
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.repository.AllowanceFundingSource
import com.focusharbor.data.repository.AllowanceStartCommand
import com.focusharbor.data.repository.AllowanceStartResult
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.PauseAllowanceRepository
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.data.repository.FocusToolsPolicy
import com.focusharbor.data.repository.LockPhoneState
import com.focusharbor.ui.clock.ClockRouteScreen
import com.focusharbor.ui.clock.ClockViewModel
import com.focusharbor.ui.calm.BrainDumpScreen
import com.focusharbor.ui.calm.BreathingExerciseScreen
import com.focusharbor.ui.calm.CalmSpaceHomeScreen
import com.focusharbor.ui.calm.CalmSpaceSettingsScreen
import com.focusharbor.ui.calm.GroundingExerciseScreen
import com.focusharbor.ui.calm.MindfulPauseScreen
import com.focusharbor.ui.calm.PanicModeScreen
import com.focusharbor.ui.calm.ThoughtLabelingScreen
import com.focusharbor.ui.calm.WorryTimeScreen
import com.focusharbor.study.PomodoroPhase
import com.focusharbor.study.StudyPauseResult
import com.focusharbor.study.StudySessionUiState
import com.focusharbor.ui.study.StudyRouteScreen
import com.focusharbor.ui.study.StudySessionRouteScreen
import com.focusharbor.ui.study.StudySettingsRouteScreen
import com.focusharbor.ui.wave.WaveCatalog
import com.focusharbor.ui.wave.WaveFloatingMixer
import com.focusharbor.ui.wave.WaveMiniPlayerBar
import com.focusharbor.ui.wave.WaveQuranDialog
import com.focusharbor.ui.wave.WaveRouteScreen
import com.focusharbor.service.media.WavePlaybackKind
import com.focusharbor.service.media.WavePlaybackState
import com.focusharbor.ui.allowance.AllowanceRequestDialog
import com.focusharbor.ui.allowance.AllowanceRequestUiModel
import com.focusharbor.ui.allowance.PauseAllowanceRouteScreen
import com.focusharbor.platform.AccessibilityBlockingGuard
import com.focusharbor.platform.LaunchableAppInfo
import com.focusharbor.service.accessibility.AccessibilitySurfaceDetector
import com.focusharbor.platform.AccessibilityGateState
import com.focusharbor.platform.DailyUsageBreakdown
import com.focusharbor.platform.HomeUsageSummary
import com.focusharbor.platform.UsageHistorySnapshot
import com.focusharbor.platform.ProtectionEnvironmentStatus
import com.focusharbor.security.PinLockoutPolicy
import com.focusharbor.ui.security.PinModal
import com.focusharbor.ui.security.RecoveryOrSetPinFlow
import com.focusharbor.ui.security.SetNewPinScreen
import com.focusharbor.platform.ProtectionMonitor
import com.focusharbor.platform.ProtectionStatusChecker
import com.focusharbor.platform.ProtectionToggleAction
import com.focusharbor.platform.TamperCause
import com.focusharbor.platform.UsageStatsReader
import com.focusharbor.service.accessibility.ReelsShortsConfigParser
import com.focusharbor.ui.focusprofile.FocusProfileRouteScreen
import com.focusharbor.ui.focushub.ReflectPauseRouteScreen
import com.focusharbor.ui.focushub.FocusHubScreen
import com.focusharbor.ui.focushub.focusHubLayoutFromJson
import com.focusharbor.ui.focushub.HonestyReminderRouteScreen
import com.focusharbor.ui.focushub.KeepMeOutRouteScreen
import com.focusharbor.ui.focushub.LockPhoneRouteScreen
import com.focusharbor.ui.focushub.LockPhoneSessionScreen
import com.focusharbor.ui.focushub.MindfulScrollRouteScreen
import com.focusharbor.ui.health.ProtectionHealthRouteScreen
import com.focusharbor.ui.home.HomeHeroStatRow
import com.focusharbor.ui.home.homeBackgroundOption
import com.focusharbor.ui.home.HomeProtectionSection
import com.focusharbor.ui.home.HomeQuickAccessGrid
import com.focusharbor.ui.home.HomeCustomizationScreen
import com.focusharbor.ui.home.HomeGreetingCard
import com.focusharbor.ui.home.dashboardGreetingFromJson
import com.focusharbor.ui.home.HomeStudyGoalBanner
import com.focusharbor.ui.home.UsageAccessRationaleDialog
import com.focusharbor.ui.navigation.FocusHarborBottomBar
import com.focusharbor.ui.navigation.FocusHarborRoutes
import com.focusharbor.ui.navigation.FocusHarborTab
import com.focusharbor.ui.reels.ReelsShortsRouteScreen
import com.focusharbor.ui.reels.ReelsShortsUiBuilder
import com.focusharbor.ui.reports.ReportsRouteScreen
import com.focusharbor.ui.reports.calculateMonthlyTimeSavedSeconds
import com.focusharbor.ui.settings.CommitmentSecurityRouteScreen
import com.focusharbor.ui.settings.HomeBackgroundPickerRouteScreen
import com.focusharbor.ui.settings.AppearancePickerRouteScreen
import com.focusharbor.ui.settings.LanguagePickerRouteScreen
import com.focusharbor.ui.settings.NotificationSettingsScreen
import com.focusharbor.ui.settings.SessionBackgroundPickerRouteScreen
import com.focusharbor.ui.settings.SettingsRouteScreen
import com.focusharbor.ui.setup.SetupFlowRules
import com.focusharbor.ui.setup.SetupScreen
import com.focusharbor.ui.permissions.PermissionsScreen
import com.focusharbor.ui.privacy.PrivacyPolicyScreen
import com.focusharbor.ui.tutorial.TutorialGuideScreen
import com.focusharbor.ui.setup.SetupViewModel
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

private enum class ActivePinVerifyPurpose {
    TURN_PROTECTION_OFF,
    ALLOWANCE_ACTION,
    STRICT_FOCUS_BYPASS,
    CHANGE_SELF_LOCK_PIN,
    LOCK_PHONE_EXIT,
}

private enum class ActivePinSetupPurpose {
    PROTECTION_OFF_FIRST_SETUP,
    ALLOWANCE_ACTION_FIRST_PIN_SETUP,
    STRICT_BYPASS_FIRST_PIN_SETUP,
    LOCK_PHONE_EXIT_FIRST_SETUP,
    SETTINGS_SET_NEW_PIN,
    SETTINGS_CHANGE_PIN,
}

/**
 * Root Compose shell (`06_Plan.md` Task 1.5–1.7):
 * - Always launches Home-first (`FocusHarborTab.HOME.route`), even on a fresh install (1 Dec 2026 human decision).
 * - Checks Private DNS / Display-over / Accessibility on every resume and collects live tamper events.
 * - Renders the 5-tab frosted bottom bar (hidden during immersive routes, full-screen overlays,
 *   first-time/Settings Set New PIN, and Recovery flows) and the compact prototype capsule `.toast` pill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusHarborApp(
    preferences: AppPreferencesEntity,
    preferencesRepository: AppPreferencesRepository,
    protectionMonitor: ProtectionMonitor,
    isFullScreenOverlayActive: Boolean = false,
    onVerifyPinOverride: (suspend (String) -> Boolean)? = null,
    onBiometricSuccessOverride: (suspend () -> Unit)? = null,
    onSavePinOverride: (suspend (String) -> Result<Unit>)? = null,
    testPinModalBiometricAvailabilityOverride: Boolean? = null,
    externalAllowanceRequest: AllowanceRequestUiModel? = null,
    onConsumeExternalAllowanceRequest: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val clockViewModel: ClockViewModel = viewModel()
    val clockStyleSaveMutex = remember { Mutex() }
    val hubLayoutSaveMutex = remember { Mutex() }
    val quickAccessOrderSaveMutex = remember { Mutex() }
    val dashboardHeaderSaveMutex = remember { Mutex() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: FocusHarborTab.HOME.route
    val selectedTab = FocusHarborRoutes.tabForRoute(currentRoute)

    var activePinVerifyPurpose by rememberSaveable { mutableStateOf<ActivePinVerifyPurpose?>(null) }
    var activePinSetupPurpose by rememberSaveable { mutableStateOf<ActivePinSetupPurpose?>(null) }
    var showPinRecoveryOverlay by rememberSaveable { mutableStateOf(false) }
    var pinPurposeAfterSetup by rememberSaveable { mutableStateOf<ActivePinVerifyPurpose?>(null) }
    var pendingAllowanceRequest by remember { mutableStateOf<AllowanceRequestUiModel?>(null) }
    var pendingAllowanceCommand by remember { mutableStateOf<AllowanceStartCommand?>(null) }
    var pendingStudyBreakSegmentRowId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingLockPhoneSessionState by remember { mutableStateOf<LockPhoneState?>(null) }

    LaunchedEffect(externalAllowanceRequest) {
        if (externalAllowanceRequest != null) {
            pendingAllowanceRequest = externalAllowanceRequest
            onConsumeExternalAllowanceRequest()
        }
    }

    val openWaveRequested by com.focusharbor.service.media.WaveOpenRequest.pending.collectAsStateWithLifecycle()
    LaunchedEffect(openWaveRequested) {
        if (openWaveRequested) {
            navController.navigate(FocusHarborTab.WAVE.route) { launchSingleTop = true }
            com.focusharbor.service.media.WaveOpenRequest.consume()
        }
    }

    val isPinFullScreenActive = activePinSetupPurpose != null || showPinRecoveryOverlay
    val showBottomBar = FocusHarborRoutes.shouldShowBottomBar(
        route = currentRoute,
        isFullScreenOverlayActive = isFullScreenOverlayActive || isPinFullScreenActive,
    ) && !WindowInsets.isImeVisible

    val environment by protectionMonitor.environmentFlow.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findActivity() }
    DisposableEffect(hostActivity, currentRoute) {
        val clockIsOpen = currentRoute == FocusHarborRoutes.ROUTE_CLOCK
        val studySessionIsOpen = currentRoute == FocusHarborRoutes.ROUTE_STUDY_SESSION
        val immersiveIsOpen = clockIsOpen || studySessionIsOpen
        val window = hostActivity?.window
        val barsController = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        val oldBarsBehavior = barsController?.systemBarsBehavior
        if (immersiveIsOpen && hostActivity != null && barsController != null) {
            // Clock and immersive Study session both follow the device sensor; the in-screen rotate
            // controls remain available for an explicit portrait/landscape switch.
            hostActivity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            barsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            barsController.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (immersiveIsOpen && hostActivity != null) {
                hostActivity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                barsController?.show(WindowInsetsCompat.Type.systemBars())
                if (oldBarsBehavior != null && barsController != null) {
                    barsController.systemBarsBehavior = oldBarsBehavior
                }
            }
        }
    }
    val focusHarborApplication = remember(context) {
        context.applicationContext as? FocusHarborApplication
    }
    val blockedAttemptLogsFlow = remember(focusHarborApplication) {
        focusHarborApplication?.database?.blockedAttemptLogDao()?.observeAll()
    }
    val blockedAttemptLogsState = blockedAttemptLogsFlow
        ?.collectAsStateWithLifecycle(initialValue = emptyList())
    val blockedAttemptLogs = blockedAttemptLogsState?.value.orEmpty()
    val wavePlaybackController = focusHarborApplication?.wavePlaybackController
    val wavePlaybackState = wavePlaybackController?.state?.collectAsStateWithLifecycle()?.value ?: WavePlaybackState()
    val waveRepository = focusHarborApplication?.waveRepository
    val waveSavedMixes = waveRepository?.savedMixes
        ?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    var waveMixerOpen by rememberSaveable { mutableStateOf(false) }
    var showWaveSaveMixDialog by rememberSaveable { mutableStateOf(false) }
    var showWaveReplaceMixDialog by rememberSaveable { mutableStateOf(false) }
    var waveMixName by rememberSaveable { mutableStateOf("") }
    var waveMixLayersToSave by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var showMixerQuranDialog by rememberSaveable { mutableStateOf(false) }
    var mixerQuranSelectedSurah by rememberSaveable { mutableIntStateOf(1) }
    var mixerQuranSelectedReciter by remember(preferences.quranReciter) { mutableStateOf(preferences.quranReciter) }
    var mixerQuranQuery by rememberSaveable { mutableStateOf("") }
    var waveMixerMasterVolume by remember(preferences.waveMasterVolume) {
        mutableIntStateOf(preferences.waveMasterVolume.coerceIn(0, 100))
    }
    LaunchedEffect(currentRoute) { waveMixerOpen = false }
    val allowanceRepository = focusHarborApplication?.pauseAllowanceRepository
    val calmSpaceRepository = focusHarborApplication?.calmSpaceRepository
    val calmJournalEntries = calmSpaceRepository?.journalEntries
        ?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val calmWorrySchedule = calmSpaceRepository?.worrySchedule
        ?.collectAsStateWithLifecycle(initialValue = null)?.value
    val allowanceSnapshotState = allowanceRepository?.snapshotFlow?.collectAsStateWithLifecycle(initialValue = null)
    val allowanceSnapshot = allowanceSnapshotState?.value
    val studySessionController = focusHarborApplication?.studySessionController
    val studyStateFlow = studySessionController?.state?.collectAsStateWithLifecycle()
    val studySessionState = studyStateFlow?.value ?: StudySessionUiState()
    val studyDataRepository = focusHarborApplication?.studyDataRepository
    DisposableEffect(hostActivity, currentRoute, clockViewModel.timerRunning, clockViewModel.stopwatchRunning, studySessionState.isRunning) {
        val window = hostActivity?.window
        val alreadyKeptAwake = window?.attributes?.flags
            ?.and(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        val keepAwake = clockViewModel.timerRunning || clockViewModel.stopwatchRunning ||
            (currentRoute == FocusHarborRoutes.ROUTE_STUDY_SESSION && studySessionState.isRunning)
        if (keepAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (!alreadyKeptAwake) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val studySubjects = studyDataRepository?.subjects?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val studyManualSessions = studyDataRepository?.manualSessions?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val studyDailyGoal = studyDataRepository?.dailyGoal?.collectAsStateWithLifecycle(initialValue = null)?.value
    val studyTodoTasks = studyDataRepository?.todoTasks?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val studyPomodoroHistory = studyDataRepository?.pomodoroHistory?.collectAsStateWithLifecycle(initialValue = emptyList())?.value.orEmpty()
    val installedAppsSnapshot = focusHarborApplication?.installedAppsCatalog?.snapshot
        ?.collectAsStateWithLifecycle(initialValue = null)?.value
    val studyInstalledApps = installedAppsSnapshot?.launchableApps.orEmpty()
    val silencedNotificationPackages = focusHarborApplication?.notificationSilenceRepository
        ?.observeSilencedPackages()
        ?.collectAsStateWithLifecycle(initialValue = emptySet<String>())
        ?.value
        .orEmpty()
    // TikTok is intentionally omitted from App Blocker choices because Reels & Shorts has its own
    // full-app policy, but timed Focus Hub tools can still target it explicitly.
    val focusToolInstalledApps = remember(installedAppsSnapshot) {
        val tiktokApps = installedAppsSnapshot?.allInstalledLabels.orEmpty()
            .filterKeys { it in AccessibilitySurfaceDetector.TIKTOK_PACKAGES }
            .map { (packageName, displayName) -> LaunchableAppInfo(packageName, displayName) }
        (studyInstalledApps + tiktokApps).distinctBy { it.packageName }
            .sortedBy { it.displayName.lowercase() }
    }
    val trackedAppsState = focusHarborApplication?.appBlockRulesRepository?.trackedAppsFlow
        ?.collectAsStateWithLifecycle(initialValue = emptyList())
    val trackedApps = trackedAppsState?.value.orEmpty()
    val focusHubLayout = remember(preferences.hubJson) { focusHubLayoutFromJson(preferences.hubJson) }
    var studyNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val untilNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(untilNextMinute)
            studyNowMs = System.currentTimeMillis()
        }
    }
    val studyTodayKey = remember(studyNowMs / 60_000L) {
        StudyDataRepository.studyDayKey(studyNowMs)
    }
    val studyHomeGoalMinutes = studyDailyGoal?.dailyGoalMinutes
        ?: com.focusharbor.data.repository.PrototypeDefaults.STUDY_DAILY_GOAL_MINUTES
    val studyHomeTodayMinutes = remember(studyManualSessions, studyPomodoroHistory, studySessionState, studyTodayKey) {
        calculateStudyTodayMinutes(
            manualSessions = studyManualSessions,
            pomodoroHistory = studyPomodoroHistory,
            liveSession = studySessionState,
            studyDayKey = studyTodayKey,
        )
    }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastToken by remember { mutableStateOf(0) }
    var showUsageRationaleDialog by remember { mutableStateOf(false) }
    var usageRefreshTick by remember { mutableStateOf(0) }
    val restrictedHintVisitedStepsFlow = remember { MutableStateFlow<Set<Int>>(emptySet()) }
    var heroUsageSummary by remember {
        mutableStateOf(
            UsageStatsReader.computeHeroUsageSummary(
                usageAccessGranted = environment.usageAccessGranted,
                todaySeconds = 0L,
                yesterdaySeconds = 0L,
                timeSavedThisMonthSeconds = 0L,
                hasAnyRecordedUsage = false,
            ),
        )
    }
    var dailyUsageBreakdown by remember {
        mutableStateOf(
            DailyUsageBreakdown(
                usageAccessGranted = environment.usageAccessGranted,
                todayTotalSeconds = 0L,
                yesterdayTotalSeconds = 0L,
                topApps = emptyList(),
            ),
        )
    }
    var reportsUsageHistory by remember {
        mutableStateOf(UsageHistorySnapshot(environment.usageAccessGranted, emptyList()))
    }

    LaunchedEffect(environment.usageAccessGranted, usageRefreshTick) {
        val (hero, breakdown) = withContext(Dispatchers.IO) {
            UsageStatsReader.readTodayAndYesterdayUsage(context = context)
        }
        heroUsageSummary = hero
        dailyUsageBreakdown = breakdown
    }
    val monthlyTimeSavedSeconds = remember(reportsUsageHistory, trackedApps, blockedAttemptLogs, usageRefreshTick) {
        calculateMonthlyTimeSavedSeconds(
            usageHistory = reportsUsageHistory,
            trackedApps = trackedApps,
            blockedAttemptLogs = blockedAttemptLogs,
            currentTimeMillis = System.currentTimeMillis(),
        )
    }

    LaunchedEffect(currentRoute, usageRefreshTick, environment.usageAccessGranted) {
        if (currentRoute == FocusHarborRoutes.ROUTE_REPORTS || currentRoute == FocusHarborTab.HOME.route) {
            reportsUsageHistory = withContext(Dispatchers.IO) {
                UsageStatsReader.readHistory(context = context, dayCount = 31)
            }
        }
    }

    LaunchedEffect(currentRoute, pendingAllowanceRequest, allowanceRepository) {
        if (currentRoute == FocusHarborRoutes.ROUTE_PAUSE_ALLOWANCE || pendingAllowanceRequest != null) {
            runCatching { allowanceRepository?.reconcileNow() }
        }
    }

    fun showCapsuleToast(message: String) {
        toastMessage = message
        toastToken += 1
    }

    LaunchedEffect(toastToken) {
        if (toastMessage != null) {
            delay(2_800)
            toastMessage = null
        }
    }

    val tamperPrefix = stringResource(R.string.toast_tamper_prefix)
    val dnsReason = stringResource(R.string.tamper_reason_dns)
    val accReason = stringResource(R.string.tamper_reason_accessibility)
    val displayReason = stringResource(R.string.tamper_reason_display)

    LaunchedEffect(protectionMonitor) {
        protectionMonitor.tamperEvents.collect { cause ->
            val reason = when (cause) {
                TamperCause.DNS -> dnsReason
                TamperCause.ACCESSIBILITY -> accReason
                TamperCause.DISPLAY -> displayReason
            }
            showCapsuleToast(tamperPrefix + reason)
        }
    }

    DisposableEffect(lifecycleOwner, protectionMonitor) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch {
                    protectionMonitor.checkNow()
                    usageRefreshTick += 1
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val guardToastText = stringResource(R.string.setup_enable_guard_error)
    val protectionOnToastText = stringResource(R.string.prot_card_title_on)
    val allowanceStartedText = stringResource(R.string.allowance_started_pause)
    val allowanceStartFailedText = stringResource(R.string.allowance_start_failed)
    val allowanceProtectionOffText = stringResource(R.string.allowance_quick_pause_protection_off)
    val recheckedToastText = stringResource(R.string.toast_rechecked_now)
    val repairToastText = stringResource(R.string.toast_repair_rechecked)
    val studyPauseBlockedText = stringResource(R.string.study_strict_pause_blocked)
    val studySessionStartFailedText = stringResource(R.string.study_review_start_failed)
    val studyFocusStoppedFreeText = stringResource(R.string.study_focus_stopped_free_toast)
    val studyBreakEarlyExitDoneText = stringResource(R.string.study_break_early_exit_done)
    val studyStrictBypassDoneText = stringResource(R.string.study_strict_bypass_done_toast)
    val studyStrictBypassUsedText = stringResource(R.string.study_strict_bypass_used)

    fun openSetupAt(step: Int, recordedTamper: TamperCause? = null) {
        coroutineScope.launch {
            if (recordedTamper != null) {
                preferencesRepository.updateProtectionState(
                    enabled = false,
                    tamperFlag = recordedTamper.flag,
                )
            }
            preferencesRepository.updateSetupState(
                step = step,
                completed = preferences.setupCompleted,
            )
            navController.navigate(FocusHarborRoutes.ROUTE_SETUP) {
                launchSingleTop = true
            }
        }
    }

    fun navigateToAllowance() {
        navController.navigate(FocusHarborRoutes.ROUTE_PAUSE_ALLOWANCE) {
            launchSingleTop = true
        }
    }

    fun handleProtectionCardToggle() {
        coroutineScope.launch {
            val latestEnv = protectionMonitor.checkNow()
            val latestPreferences = preferencesRepository.getSnapshot()
            val latestAllowanceSnapshot = if (latestPreferences.protectionEnabled) {
                allowanceRepository?.reconcileNow()
            } else {
                null
            }
            val protectionPauseActive = latestPreferences.protectionEnabled && (
                latestAllowanceSnapshot?.protectionPauseActive == true ||
                    allowanceSnapshot?.protectionPauseActive == true
                )
            when (
                val action = ProtectionMonitor.resolveToggleAction(
                    protectionEnabled = latestPreferences.protectionEnabled,
                    setupCompleted = latestPreferences.setupCompleted,
                    setupStep = latestPreferences.setupStep,
                    env = latestEnv,
                    protectionPauseActive = protectionPauseActive,
                )
            ) {
                is ProtectionToggleAction.OpenSetupAtStep -> openSetupAt(
                    step = action.step,
                    recordedTamper = action.recordedTamper,
                )
                ProtectionToggleAction.ResumeProtection -> {
                    val activeProtectionPause = latestAllowanceSnapshot?.activePauses?.firstOrNull {
                        it.sourceAction == PauseAllowanceRepository.SOURCE_PROTECTION_PAUSE
                    }
                    if (activeProtectionPause != null) {
                        allowanceRepository?.endPause(activeProtectionPause.id)
                    }
                    showCapsuleToast(protectionOnToastText)
                }
                ProtectionToggleAction.TurnProtectionOn -> {
                    preferencesRepository.updateProtectionState(enabled = true, tamperFlag = null)
                    showCapsuleToast(protectionOnToastText)
                }
                ProtectionToggleAction.RouteToPauseFlow -> navigateToAllowance()
            }
        }
    }

    fun showAllowanceStartResult(result: AllowanceStartResult) {
        when (result) {
            is AllowanceStartResult.Started -> showCapsuleToast(allowanceStartedText)
            AllowanceStartResult.ProtectionOff -> showCapsuleToast(allowanceProtectionOffText)
            AllowanceStartResult.ProtectionPaused,
            AllowanceStartResult.InsufficientAllowance,
            AllowanceStartResult.NoGrantAvailable,
            AllowanceStartResult.InvalidRequest,
            AllowanceStartResult.AlreadyActive -> showCapsuleToast(allowanceStartFailedText)
        }
    }

    fun requestAllowanceAction(
        request: AllowanceRequestUiModel,
        minutes: Int,
        fundingSource: AllowanceFundingSource,
    ) {
        pendingAllowanceCommand = AllowanceStartCommand(
            sourceAction = request.sourceAction,
            scopeDescription = request.scopeDescription,
            durationMinutes = minutes,
            fundingSource = fundingSource,
            targetPackageName = request.targetPackageName,
            targetId = request.targetId,
        )
        pendingStudyBreakSegmentRowId = request.expectedStudyBreakSegmentRowId
        pendingAllowanceRequest = null
        if (preferences.pinHash.isNullOrBlank()) {
            pinPurposeAfterSetup = ActivePinVerifyPurpose.ALLOWANCE_ACTION
            activePinSetupPurpose = ActivePinSetupPurpose.ALLOWANCE_ACTION_FIRST_PIN_SETUP
        } else {
            activePinVerifyPurpose = ActivePinVerifyPurpose.ALLOWANCE_ACTION
        }
    }

    fun requestCompleteOffPin() {
        if (preferences.pinHash.isNullOrBlank()) {
            pinPurposeAfterSetup = ActivePinVerifyPurpose.TURN_PROTECTION_OFF
            activePinSetupPurpose = ActivePinSetupPurpose.PROTECTION_OFF_FIRST_SETUP
        } else {
            activePinVerifyPurpose = ActivePinVerifyPurpose.TURN_PROTECTION_OFF
        }
    }

    fun requestStrictFocusBypassPin() {
        val controller = studySessionController ?: return
        if (!controller.canUseStrictBypassToday(preferences.strictBypassDay)) {
            showCapsuleToast(studyStrictBypassUsedText)
            return
        }
        if (preferences.pinHash.isNullOrBlank()) {
            pinPurposeAfterSetup = ActivePinVerifyPurpose.STRICT_FOCUS_BYPASS
            activePinSetupPurpose = ActivePinSetupPurpose.STRICT_BYPASS_FIRST_PIN_SETUP
        } else {
            activePinVerifyPurpose = ActivePinVerifyPurpose.STRICT_FOCUS_BYPASS
        }
    }

    fun requestLockPhoneExit() {
        if (preferences.pinHash.isNullOrBlank()) {
            pinPurposeAfterSetup = ActivePinVerifyPurpose.LOCK_PHONE_EXIT
            activePinSetupPurpose = ActivePinSetupPurpose.LOCK_PHONE_EXIT_FIRST_SETUP
        } else {
            activePinVerifyPurpose = ActivePinVerifyPurpose.LOCK_PHONE_EXIT
        }
    }

    fun startWaveSurpriseMix() {
        val controller = wavePlaybackController ?: return
        val layerCount = Random.nextInt(2, 4)
        val layers = WaveCatalog.sounds.shuffled().take(layerCount).associate { it.id to Random.nextInt(30, 71) }
        coroutineScope.launch {
            controller.playAmbient(layers, WaveCatalog.titleForLayers(layers), preferences.waveMasterVolume)
        }
    }

    fun toggleWavePlayer() {
        if (wavePlaybackState.isPlaying) wavePlaybackController?.pause()
        else if (wavePlaybackState.kind == WavePlaybackKind.NONE) startWaveSurpriseMix()
        else wavePlaybackController?.resume()
    }

    fun toggleCalmSound() {
        val current = wavePlaybackState
        val isForestWalkLoaded = current.layers.isNotEmpty() &&
            (current.ambientTitle == "Forest Walk" ||
                (current.kind == WavePlaybackKind.AMBIENT && current.title == "Forest Walk"))
        if (isForestWalkLoaded) {
            wavePlaybackController?.toggleAmbientPlayback()
        } else {
            val forestWalk = WaveCatalog.presets.first { it.name == "Forest Walk" }
            coroutineScope.launch {
                wavePlaybackController?.playAmbient(
                    layers = forestWalk.layers,
                    title = forestWalk.name,
                    masterVolume = preferences.waveMasterVolume,
                )
            }
        }
    }

    fun toggleWaveMixerFromPlayer() {
        waveMixerOpen = !waveMixerOpen
    }

    fun openWaveSaveMixDialog() {
        waveMixLayersToSave = wavePlaybackState.layers.toMap()
        waveMixName = (wavePlaybackState.ambientTitle.ifBlank {
            wavePlaybackState.title.takeIf { wavePlaybackState.kind == WavePlaybackKind.AMBIENT }.orEmpty()
        }).ifBlank { WaveCatalog.titleForLayers(waveMixLayersToSave) }
        waveMixerOpen = false
        showWaveSaveMixDialog = true
    }

    fun persistWaveMix(existingId: Long?) {
        val repository = waveRepository ?: return
        val layers = waveMixLayersToSave.toMap()
        if (layers.isEmpty()) return
        val name = waveMixName.trim().ifBlank { WaveCatalog.titleForLayers(layers) }.take(48)
        coroutineScope.launch { repository.saveMix(name, layers, existingId) }
    }

    fun openMixerQuranDialog() {
        mixerQuranSelectedSurah = wavePlaybackState.quranSurahNumber ?: mixerQuranSelectedSurah
        mixerQuranSelectedReciter = wavePlaybackState.quranReciterId ?: preferences.quranReciter
        mixerQuranQuery = ""
        waveMixerOpen = false
        showMixerQuranDialog = true
    }

    fun playMixerQuran(surahNumber: Int, reciterId: String) {
        val safeSurah = surahNumber.coerceIn(1, WaveCatalog.surahNames.size)
        val surahName = WaveCatalog.surahNames[safeSurah - 1]
        wavePlaybackController?.playQuran(
            ayahUris = WaveCatalog.quranAyahUrls(safeSurah, reciterId),
            title = "Surah $safeSurah · $surahName",
            masterVolume = waveMixerMasterVolume,
            surahNumber = safeSurah,
            reciterId = reciterId,
        )
    }

    val hasWaveMedia = wavePlaybackState.kind != WavePlaybackKind.NONE
    // Prototype parity: a loaded (even paused) player stays available on Wave; elsewhere it
    // appears only while audio is actually playing. An idle player is never pinned on Home.
    val showWaveMiniPlayer = showBottomBar && hasWaveMedia &&
        (currentRoute == FocusHarborTab.WAVE.route || wavePlaybackState.isPlaying || waveMixerOpen)
    val metrics = FocusHarborTheme.metrics
    val contentBottomPadding = if (showBottomBar) {
        metrics.bottomNavHeight + metrics.bottomNavBottomMargin + 16.dp +
            if (showWaveMiniPlayer) 60.dp else 0.dp
    } else {
        0.dp
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = FocusHarborTheme.colors.background,
        contentColor = FocusHarborTheme.colors.primaryText,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val contentInsets = PaddingValues(
                start = metrics.screenHorizontalPadding,
                end = metrics.screenHorizontalPadding,
                bottom = contentBottomPadding,
            )

            NavHost(
                navController = navController,
                startDestination = FocusHarborTab.HOME.route,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (waveMixerOpen && currentRoute != FocusHarborTab.WAVE.route) Modifier.blur(12.dp) else Modifier),
                enterTransition = { fadeIn(androidx.compose.animation.core.tween(180)) },
                exitTransition = { fadeOut(androidx.compose.animation.core.tween(120)) },
                popEnterTransition = { fadeIn(androidx.compose.animation.core.tween(180)) },
                popExitTransition = { fadeOut(androidx.compose.animation.core.tween(120)) },
            ) {
                composable(FocusHarborRoutes.ROUTE_CLOCK) {
                    ClockRouteScreen(
                        clockStyleJson = preferences.clockStyleJson,
                        onClockStylesChanged = { updated ->
                            coroutineScope.launch {
                                clockStyleSaveMutex.withLock {
                                    preferencesRepository.updateClockStyle(updated)
                                }
                            }
                        },
                        viewModel = clockViewModel,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborTab.HOME.route) {
                                    launchSingleTop = true
                                }
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_LOCK_PHONE) {
                    val lockState = remember(preferences.lockphoneJson) {
                        FocusToolsPolicy.parseLockPhone(preferences.lockphoneJson)
                    }
                    LockPhoneRouteScreen(
                        state = lockState,
                        installedApps = focusToolInstalledApps,
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentPadding = contentInsets,
                        onBack = {
                            pendingLockPhoneSessionState = null
                            if (!navController.popBackStack()) navController.navigate(FocusHarborTab.FOCUS.route) { launchSingleTop = true }
                        },
                        onStart = { next ->
                            pendingLockPhoneSessionState = next
                            coroutineScope.launch {
                                preferencesRepository.updateLockPhoneState(next)
                                navController.navigate(FocusHarborRoutes.ROUTE_LOCK_SCREEN) { launchSingleTop = true }
                            }
                        },
                        onRequestExit = { requestLockPhoneExit() },
                        onOpenRunningSession = {
                            navController.navigate(FocusHarborRoutes.ROUTE_LOCK_SCREEN) { launchSingleTop = true }
                        },
                        onOpenQuickFix = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                        },
                        onSelectMascot = { mascotId ->
                            coroutineScope.launch {
                                preferencesRepository.updateLockPhoneState(lockState.copy(mascot = mascotId))
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_LOCK_SCREEN) {
                    val persistedLockState = remember(preferences.lockphoneJson) {
                        FocusToolsPolicy.parseLockPhone(preferences.lockphoneJson)
                    }
                    val lockState = pendingLockPhoneSessionState ?: persistedLockState
                    LockPhoneSessionScreen(
                        state = lockState,
                        installedApps = focusToolInstalledApps,
                        onBack = {
                            pendingLockPhoneSessionState = null
                            if (!navController.popBackStack(FocusHarborTab.FOCUS.route, false)) {
                                navController.navigate(FocusHarborTab.FOCUS.route) { launchSingleTop = true }
                            }
                        },
                        onRequestExit = { requestLockPhoneExit() },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_KEEP_ME_OUT) {
                    val entries = remember(preferences.keepMeOutJson) {
                        FocusToolsPolicy.parseKeepMeOut(preferences.keepMeOutJson)
                    }
                    KeepMeOutRouteScreen(
                        entries = entries,
                        installedApps = focusToolInstalledApps,
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onUpdateEntries = { next ->
                            coroutineScope.launch { preferencesRepository.updateKeepMeOutEntries(next) }
                        },
                        onOpenQuickFix = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_HONESTY_REMINDER) {
                    val honestyState = remember(preferences.honestyReminderJson) {
                        FocusToolsPolicy.parseHonestyReminder(preferences.honestyReminderJson)
                    }
                    HonestyReminderRouteScreen(
                        state = honestyState,
                        installedApps = focusToolInstalledApps,
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSave = { next -> coroutineScope.launch { preferencesRepository.updateHonestyReminderState(next) } },
                        onOpenQuickFix = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                        },
                        usedMinutesFor = { pkg -> focusHarborApplication?.dailyUsageMeter?.usedMinutesToday(pkg) ?: 0 },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_REFLECT_PAUSE) {
                    val reflectState = remember(preferences.reflectPauseJson) {
                        FocusToolsPolicy.parseReflectPause(preferences.reflectPauseJson)
                    }
                    ReflectPauseRouteScreen(
                        state = reflectState,
                        installedApps = focusToolInstalledApps,
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSave = { next -> coroutineScope.launch { preferencesRepository.updateReflectPauseState(next) } },
                        onOpenQuickFix = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                        },
                        usedMinutesFor = { pkg -> focusHarborApplication?.dailyUsageMeter?.usedMinutesToday(pkg) ?: 0 },
                        language = preferences.language,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_MINDFUL_SCROLL) {
                    MindfulScrollRouteScreen(
                        preferences = preferences,
                        installedApps = focusToolInstalledApps,
                        trackedApps = trackedApps,
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSaveSettings = { enabled, threshold, seconds ->
                            coroutineScope.launch { preferencesRepository.updateMindfulScrollSettings(enabled, threshold, seconds) }
                        },
                        onSetAppTarget = { packageName, displayName, enabled ->
                            coroutineScope.launch {
                                focusHarborApplication?.appBlockRulesRepository?.setScrollDelayTarget(
                                    packageName,
                                    displayName,
                                    enabled,
                                )
                            }
                        },
                        onOpenQuickFix = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_HOME_CUSTOMIZE) {
                    HomeCustomizationScreen(
                        dashboardCardOrder = preferences.dashboardCardOrder,
                        dashboardTopCard = preferences.dashboardTopCard,
                        dashboardGreetingJson = preferences.dashboardGreetingJson,
                        contentPadding = contentInsets,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborTab.HOME.route) { launchSingleTop = true }
                            }
                        },
                        onSaveDashboardHeader = { topCard, greeting ->
                            coroutineScope.launch {
                                dashboardHeaderSaveMutex.withLock {
                                    preferencesRepository.updateDashboardHeader(topCard, greeting)
                                }
                            }
                        },
                        onUpdateOrder = { order ->
                            coroutineScope.launch {
                                quickAccessOrderSaveMutex.withLock {
                                    preferencesRepository.updateDashboardCardOrder(order)
                                }
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_HUB_CUSTOMIZE) {
                    FocusHubScreen(
                        preferences = preferences,
                        layout = focusHubLayout,
                        environment = environment,
                        contentPadding = contentInsets,
                        customizing = true,
                        onBack = { navController.popBackStack() },
                        onUpdateLayout = { layout ->
                            coroutineScope.launch {
                                hubLayoutSaveMutex.withLock { preferencesRepository.updateHubLayout(layout) }
                            }
                        },
                        onFeatureClick = {},
                        onFixAccessibility = { gate ->
                            when (gate) {
                                AccessibilityGateState.PERMISSION_REVOKED -> openSetupAt(SetupFlowRules.STEP_ACCESSIBILITY)
                                AccessibilityGateState.SERVICE_STOPPED -> navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                                AccessibilityGateState.OPERATIONAL -> Unit
                            }
                        },
                        onShowMessage = ::showCapsuleToast,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_SPACE) {
                    CalmSpaceHomeScreen(
                        preferences = preferences,
                        wavePlayback = wavePlaybackState,
                        onToggleCalmSound = ::toggleCalmSound,
                        contentPadding = contentInsets,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborTab.HOME.route) { launchSingleTop = true }
                            }
                        },
                        onOpenPanicMode = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_PANIC) { launchSingleTop = true }
                        },
                        onOpenBreathing = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_BREATHING) { launchSingleTop = true }
                        },
                        onOpenMindfulPause = { minutes ->
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_MINDFUL_PAUSE.replace("{minutes}", minutes.toString())) {
                                launchSingleTop = true
                            }
                        },
                        onOpenGrounding = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_GROUNDING) { launchSingleTop = true }
                        },
                        onOpenBrainDump = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_BRAIN_DUMP) { launchSingleTop = true }
                        },
                        onOpenThoughtLabeling = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_THOUGHT_LABELING) { launchSingleTop = true }
                        },
                        onOpenWorryTime = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_WORRY_TIME) { launchSingleTop = true }
                        },
                        onOpenSettings = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_SETTINGS) { launchSingleTop = true }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_BREATHING) {
                    BreathingExerciseScreen(
                        onClose = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                    )
                }
                composable(
                    route = FocusHarborRoutes.ROUTE_CALM_MINDFUL_PAUSE,
                    arguments = listOf(navArgument("minutes") { type = NavType.IntType; defaultValue = 1 }),
                ) { entry ->
                    MindfulPauseScreen(
                        minutes = entry.arguments?.getInt("minutes") ?: 1,
                        onClose = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_GROUNDING) {
                    GroundingExerciseScreen(
                        onClose = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                        onBackToCalm = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_BRAIN_DUMP) {
                    BrainDumpScreen(
                        entries = calmJournalEntries,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onCreate = { text -> coroutineScope.launch { calmSpaceRepository?.createJournalEntry(text) } },
                        onUpdate = { id, text -> coroutineScope.launch { calmSpaceRepository?.updateJournalEntry(id, text) } },
                        onDelete = { id -> coroutineScope.launch { calmSpaceRepository?.deleteJournalEntry(id) } },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_THOUGHT_LABELING) {
                    ThoughtLabelingScreen(
                        contentPadding = contentInsets,
                        onClose = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                        onBackToCalm = {
                            if (!navController.popBackStack()) {
                                navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_WORRY_TIME) {
                    WorryTimeScreen(
                        preferences = preferences,
                        schedule = calmWorrySchedule,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSaveWorry = { text -> coroutineScope.launch { calmSpaceRepository?.setSavedWorryText(text) } },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_SETTINGS) {
                    CalmSpaceSettingsScreen(
                        preferences = preferences,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onThoughtLabelingChanged = { enabled ->
                            coroutineScope.launch { calmSpaceRepository?.setThoughtLabelingEnabled(enabled) }
                        },
                        onWorryTimeEnabledChanged = { enabled ->
                            coroutineScope.launch { calmSpaceRepository?.setWorryTimeEnabled(enabled) }
                        },
                        onWorryTimeChanged = { time ->
                            coroutineScope.launch { calmSpaceRepository?.setWorryTime(time) }
                        },
                        onWorryDurationChanged = { minutes ->
                            coroutineScope.launch { calmSpaceRepository?.setWorryDuration(minutes) }
                        },
                        onReminderChanged = { enabled ->
                            coroutineScope.launch { calmSpaceRepository?.setWorryReminderEnabled(enabled) }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_CALM_PANIC) {
                    PanicModeScreen(
                        onComplete = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_BREATHING) {
                                popUpTo(FocusHarborRoutes.ROUTE_CALM_PANIC) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_SETUP) {
                    val setupViewModel: SetupViewModel = viewModel(
                        factory = SetupViewModel.Factory(
                            preferencesRepository = preferencesRepository,
                            visitedSettingsStepsFlow = restrictedHintVisitedStepsFlow,
                        ),
                    )
                    SetupScreen(
                        viewModel = setupViewModel,
                        onVerificationGuardToast = {
                            showCapsuleToast(guardToastText)
                        },
                        onSetupFinished = {
                            navController.navigate(FocusHarborTab.HOME.route) {
                                popUpTo(FocusHarborRoutes.ROUTE_SETUP) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                            showCapsuleToast(protectionOnToastText)
                        },
                        onBackFromTutorial = { navController.popBackStack() },
                        bottomContentPadding = if (showBottomBar) contentBottomPadding else 28.dp,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_TUTORIAL) {
                    TutorialGuideScreen(
                        onBack = { navController.popBackStack() },
                        languagePreference = preferences.language,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_PERMISSIONS) {
                    PermissionsScreen(
                        onBack = { navController.popBackStack() },
                        contentBottomPadding = contentInsets,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_NOTIFICATION_SETTINGS) {
                    LaunchedEffect(focusHarborApplication) {
                        focusHarborApplication?.notificationSilenceRepository?.ensureSeeded()
                    }
                    NotificationSettingsScreen(
                        preferences = preferences,
                        installedApps = focusToolInstalledApps,
                        silencedPackages = silencedNotificationPackages,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onMasterChanged = { enabled ->
                            coroutineScope.launch { preferencesRepository.setNotifMasterEnabled(enabled) }
                        },
                        onSilenceDuringFocusChanged = { enabled ->
                            coroutineScope.launch { preferencesRepository.setSilenceDuringFocusSessionEnabled(enabled) }
                        },
                        onAppSilencedChanged = { packageName, silenced ->
                            coroutineScope.launch {
                                focusHarborApplication?.notificationSilenceRepository
                                    ?.setSilenced(packageName, silenced)
                            }
                        },
                        onCalmAlertsChanged = { enabled ->
                            coroutineScope.launch { preferencesRepository.setNotifCalmAlertsEnabled(enabled) }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_PRIVACY_POLICY) {
                    PrivacyPolicyScreen(
                        onBack = { navController.popBackStack() },
                        languagePreference = preferences.language,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_HEALTH) {
                    ProtectionHealthRouteScreen(
                        protectionEnabled = preferences.protectionEnabled,
                        environment = environment,
                        contentBottomPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onRecheck = {
                            coroutineScope.launch {
                                protectionMonitor.checkNow()
                                showCapsuleToast(recheckedToastText)
                            }
                        },
                        onRepairAccessibility = {
                            coroutineScope.launch {
                                showCapsuleToast(repairToastText)
                                delay(700)
                                protectionMonitor.checkNow()
                            }
                        },
                        onOpenSetupStep = { step -> openSetupAt(step) },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_REPORTS) {
                    ReportsRouteScreen(
                        summary = heroUsageSummary,
                        breakdown = dailyUsageBreakdown,
                        usageHistory = reportsUsageHistory,
                        blockedAttemptLogs = blockedAttemptLogs,
                        manualStudySessions = studyManualSessions,
                        pomodoroHistory = studyPomodoroHistory,
                        todoTasks = studyTodoTasks,
                        trackedApps = trackedApps,
                        dailyStudyGoalMinutes = studyHomeGoalMinutes,
                        liveFocusSeconds = if (studySessionState.phase == PomodoroPhase.FOCUS) {
                            studySessionState.elapsedSeconds
                        } else {
                            0
                        },
                        liveFocusStartedAtMillis = if (studySessionState.phase == PomodoroPhase.FOCUS) {
                            studySessionState.startedAtMs
                        } else {
                            null
                        },
                        languagePreference = preferences.language,
                        currentTimeMillis = studyNowMs,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onRequestUsageAccess = { showUsageRationaleDialog = true },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_REELS) {
                    val reelsBypassScope = stringResource(R.string.reels_title)
                    ReelsShortsRouteScreen(
                        reelsShortsTogglesJson = preferences.reelsShortsToggles,
                        environment = environment,
                        protectionEnabled = preferences.protectionEnabled,
                        protectionTemporarilyPaused = allowanceSnapshot?.protectionPauseActive == true,
                        temporaryBypassActive = allowanceSnapshot?.reelsShortsBypassActive == true,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onOpenProtectionSetupAccessibility = {
                            openSetupAt(SetupFlowRules.STEP_ACCESSIBILITY)
                        },
                        onRequestTemporaryBypass = {
                            pendingAllowanceRequest = AllowanceRequestUiModel.reelsShorts(reelsBypassScope)
                        },
                        onToggleOptionalSurface = { rowKey, newEnabled ->
                            coroutineScope.launch {
                                val latestToggles = ReelsShortsConfigParser.parseToggles(
                                    preferencesRepository.getSnapshot().reelsShortsToggles,
                                )
                                val updated = ReelsShortsUiBuilder.withOptionalToggle(
                                    toggles = latestToggles,
                                    rowKey = rowKey,
                                    enabled = newEnabled,
                                )
                                preferencesRepository.updateReelsShortsToggles(updated)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_APP_BLOCKER) {
                    com.focusharbor.ui.appblocker.AppBlockerRouteScreen(
                        environment = environment,
                        protectionEnabled = preferences.protectionEnabled,
                        redirectUrl = preferences.websiteBlockerRedirectUrl,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onOpenSetupAccessibility = {
                            openSetupAt(SetupFlowRules.STEP_ACCESSIBILITY)
                        },
                        onSaveRedirectUrl = { url ->
                            coroutineScope.launch {
                                preferencesRepository.updateWebsiteBlockerRedirectUrl(url)
                            }
                        },
                        onShowToast = ::showCapsuleToast,
                        onRequestTemporaryUnlock = { packageName, displayName ->
                            pendingAllowanceRequest = AllowanceRequestUiModel(
                                sourceAction = PauseAllowanceRepository.SOURCE_APP_BLOCKER,
                                scopeDescription = displayName,
                                targetPackageName = packageName,
                            )
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_PAUSE_ALLOWANCE) {
                    PauseAllowanceRouteScreen(
                        snapshot = allowanceSnapshot,
                        protectionEnabled = preferences.protectionEnabled,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onStartQuickPause = { minutes ->
                            coroutineScope.launch {
                                val result = allowanceRepository?.startQuickPause(minutes)
                                    ?: AllowanceStartResult.InvalidRequest
                                showAllowanceStartResult(result)
                            }
                        },
                        onEndPause = { id ->
                            coroutineScope.launch { allowanceRepository?.endPause(id) }
                        },
                        onSetDailyAllowance = { minutes ->
                            coroutineScope.launch {
                                preferencesRepository.setDailyPauseAllowanceMinutes(minutes)
                                allowanceRepository?.requestReconcile()
                            }
                        },
                        onSetResetTime = { time ->
                            coroutineScope.launch {
                                preferencesRepository.setEmergencyAllowanceResetTime(time)
                                allowanceRepository?.requestReconcile()
                            }
                        },
                        onClearHistory = {
                            coroutineScope.launch { allowanceRepository?.clearHistory() }
                        },
                        onCompleteOff = ::requestCompleteOffPin,
                    )
                }
                composable(FocusHarborRoutes.ROUTE_FOCUS_PROFILE) {
                    FocusProfileRouteScreen(
                        contentPadding = contentInsets,
                        protectionEnabled = preferences.protectionEnabled,
                        protectionTemporarilyPaused = allowanceSnapshot?.protectionPauseActive == true,
                        accessibilityOperational = AccessibilityBlockingGuard.classifyAccessibilityState(environment) ==
                            AccessibilityGateState.OPERATIONAL,
                        activeTemporaryBypassProfileIds = allowanceSnapshot?.activeFocusProfileBypassIds.orEmpty(),
                        onBack = { navController.popBackStack() },
                        onShowToast = ::showCapsuleToast,
                        onRequestTemporaryBypass = { profileId, profileName ->
                            pendingAllowanceRequest = AllowanceRequestUiModel.focusProfile(profileId, profileName)
                        },
                    )
                }
                composable(FocusHarborTab.HOME.route) {
                    HomeTabDestinationHost(
                        preferences = preferences,
                        protectionPaused = allowanceSnapshot?.protectionPauseActive == true,
                        environment = environment,
                        usageSummary = heroUsageSummary.copy(
                            timeSavedThisMonthSeconds = monthlyTimeSavedSeconds,
                        ),
                        studyTodayMinutes = studyHomeTodayMinutes,
                        studyGoalMinutes = studyHomeGoalMinutes,
                        currentTimeMillis = studyNowMs,
                        onOpenStudy = {
                            navController.navigate(FocusHarborTab.STUDY.route) { launchSingleTop = true }
                        },
                        onRequestUsageAccess = { showUsageRationaleDialog = true },
                        onOpenReports = {
                            navController.navigate(FocusHarborRoutes.ROUTE_REPORTS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenReelsShorts = {
                            navController.navigate(FocusHarborRoutes.ROUTE_REELS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAppBlocker = {
                            navController.navigate(FocusHarborRoutes.ROUTE_APP_BLOCKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenFocusProfile = {
                            navController.navigate(FocusHarborRoutes.ROUTE_FOCUS_PROFILE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenClock = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CLOCK) {
                                launchSingleTop = true
                            }
                        },
                        onOpenCalm = {
                            navController.navigate(FocusHarborRoutes.ROUTE_CALM_SPACE) { launchSingleTop = true }
                        },
                        onOpenQuickAccessCustomization = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HOME_CUSTOMIZE) { launchSingleTop = true }
                        },
                        onOpenTutorial = {
                            navController.navigate(FocusHarborRoutes.ROUTE_TUTORIAL) { launchSingleTop = true }
                        },
                        onQuickAccessUnavailable = ::showCapsuleToast,
                        onToggleProtection = ::handleProtectionCardToggle,
                        onClickDnsStatus = {
                            openSetupAt(SetupFlowRules.STEP_PRIVATE_DNS)
                        },
                        onClickPermissionsStatus = {
                            if (!environment.displayOverOtherAppsGranted || !environment.isAccessibilityOperational) {
                                val target = if (!environment.displayOverOtherAppsGranted) {
                                    SetupFlowRules.STEP_OVERLAY
                                } else {
                                    SetupFlowRules.STEP_ACCESSIBILITY
                                }
                                openSetupAt(target)
                            } else {
                                openSetupAt(SetupFlowRules.STEP_VERIFICATION)
                            }
                        },
                        onFixTamper = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) {
                                launchSingleTop = true
                            }
                        },
                        onSetTheme = { theme ->
                            coroutineScope.launch { preferencesRepository.setTheme(theme) }
                        },
                        onSetLanguage = { language ->
                            coroutineScope.launch { preferencesRepository.setLanguage(language) }
                        },
                        contentPadding = contentInsets,
                    )
                }
                composable(FocusHarborTab.FOCUS.route) {
                    FocusHubScreen(
                        preferences = preferences,
                        layout = focusHubLayout,
                        environment = environment,
                        contentPadding = contentInsets,
                        customizing = false,
                        onOpenCustomization = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HUB_CUSTOMIZE) { launchSingleTop = true }
                        },
                        onUpdateLayout = { layout ->
                            coroutineScope.launch {
                                hubLayoutSaveMutex.withLock { preferencesRepository.updateHubLayout(layout) }
                            }
                        },
                        onFeatureClick = { id ->
                            val route = when (id) {
                                "profiles" -> FocusHarborRoutes.ROUTE_FOCUS_PROFILE
                                "strict", "study" -> FocusHarborTab.STUDY.route
                                "calm" -> FocusHarborRoutes.ROUTE_CALM_SPACE
                                "lockphone" -> FocusHarborRoutes.ROUTE_LOCK_PHONE
                                "clock" -> FocusHarborRoutes.ROUTE_CLOCK
                                "keepmeout" -> FocusHarborRoutes.ROUTE_KEEP_ME_OUT
                                "honesty" -> FocusHarborRoutes.ROUTE_HONESTY_REMINDER
                                "reflectpause" -> FocusHarborRoutes.ROUTE_REFLECT_PAUSE
                                "mindful" -> FocusHarborRoutes.ROUTE_MINDFUL_SCROLL
                                "appblocker" -> FocusHarborRoutes.ROUTE_APP_BLOCKER
                                "quickfix" -> FocusHarborRoutes.ROUTE_HEALTH
                                else -> null
                            }
                            route?.let { destination ->
                                navController.navigate(destination) { launchSingleTop = true }
                            }
                        },
                        onFixAccessibility = { gate ->
                            when (gate) {
                                AccessibilityGateState.PERMISSION_REVOKED -> openSetupAt(SetupFlowRules.STEP_ACCESSIBILITY)
                                AccessibilityGateState.SERVICE_STOPPED -> navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) { launchSingleTop = true }
                                AccessibilityGateState.OPERATIONAL -> Unit
                            }
                        },
                        onShowMessage = ::showCapsuleToast,
                    )
                }
                composable(FocusHarborTab.STUDY.route) {
                    StudyRouteScreen(
                        preferences = preferences,
                        installedApps = studyInstalledApps,
                        sessionState = studySessionState,
                        subjects = studySubjects,
                        manualSessions = studyManualSessions,
                        dailyGoalMinutes = studyDailyGoal?.dailyGoalMinutes ?: com.focusharbor.data.repository.PrototypeDefaults.STUDY_DAILY_GOAL_MINUTES,
                        todoTasks = studyTodoTasks,
                        pomodoroHistory = studyPomodoroHistory,
                        protectionEnabled = preferences.protectionEnabled,
                        canUseStrictBypassToday = studySessionController?.canUseStrictBypassToday(
                            preferences.strictBypassDay,
                        ) ?: (preferences.strictBypassDay != LocalDate.now().toString()),
                        contentPadding = contentInsets,
                        onToggleNotificationBlock = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setSilenceDuringFocusSessionEnabled(enabled)
                            }
                        },
                        onOpenStudySettings = {
                            navController.navigate(FocusHarborRoutes.ROUTE_STUDY_SETTINGS) { launchSingleTop = true }
                        },
                        onOpenSessionScreen = {
                            navController.navigate(FocusHarborRoutes.ROUTE_STUDY_SESSION) { launchSingleTop = true }
                        },
                        onStartFocusSession = { subjectId, focusMinutes, strictFocus ->
                            coroutineScope.launch {
                                val controller = studySessionController
                                val started = controller?.startFocusSession(
                                    preferences = preferencesRepository.getSnapshot(),
                                    subjectId = subjectId,
                                    strictFocusOverride = strictFocus,
                                    focusMinutesOverride = focusMinutes,
                                ) == true
                                if (started || controller?.state?.value?.isRunning == true) {
                                    navController.navigate(FocusHarborRoutes.ROUTE_STUDY_SESSION) {
                                        launchSingleTop = true
                                    }
                                } else {
                                    showCapsuleToast(studySessionStartFailedText)
                                }
                            }
                        },
                        onPauseOrBlockedClick = {
                            coroutineScope.launch {
                                if (studySessionController?.pause() == StudyPauseResult.BLOCKED_BY_STRICT_FOCUS) {
                                    showCapsuleToast(studyPauseBlockedText)
                                }
                            }
                        },
                        onResume = {
                            coroutineScope.launch {
                                studySessionController?.resume()
                            }
                        },
                        onCompleteFocusToBreak = {
                            coroutineScope.launch {
                                studySessionController?.completeUnrestrictedFocusToBreak()
                            }
                        },
                        onStopUnrestrictedFocusEarly = {
                            coroutineScope.launch {
                                if (studySessionController?.stopUnrestrictedFocusEarly() == true) {
                                    showCapsuleToast(studyFocusStoppedFreeText)
                                }
                            }
                        },
                        onRequestStrictBypass = ::requestStrictFocusBypassPin,
                        onRequestBreakEarlyExit = { remainingMinutes, scopeDescription ->
                            val request = AllowanceRequestUiModel.studyBreakEarlyExit(
                                remainingMinutes = remainingMinutes,
                                expectedSegmentRowId = studySessionState.activeRowId,
                                scopeDescription = scopeDescription,
                            )
                            if (request == null) {
                                showCapsuleToast(allowanceStartFailedText)
                            } else {
                                pendingAllowanceRequest = request
                            }
                        },
                        onAddSubject = { name, color, onCreated ->
                            coroutineScope.launch {
                                onCreated(studyDataRepository?.addSubject(name, color))
                            }
                        },
                        onShowToast = ::showCapsuleToast,
                        onUpdateSubject = { id, name, color ->
                            coroutineScope.launch { studyDataRepository?.updateSubject(id, name, color) }
                        },
                        onArchiveSubject = { id ->
                            coroutineScope.launch { studyDataRepository?.archiveSubject(id) }
                        },
                        onAddManualSession = { subjectId, minutes, studyDate ->
                            coroutineScope.launch { studyDataRepository?.addManualSession(subjectId, minutes, studyDate) }
                        },
                        onUpdateManualSession = { id, subjectId, minutes ->
                            coroutineScope.launch { studyDataRepository?.updateTodayManualSession(id, subjectId, minutes) }
                        },
                        onDeleteManualSession = { id ->
                            coroutineScope.launch { studyDataRepository?.deleteTodayManualSession(id) }
                        },
                        onAddTodo = { title ->
                            coroutineScope.launch { studyDataRepository?.addTodo(title) }
                        },
                        onToggleTodo = { id, done ->
                            coroutineScope.launch { studyDataRepository?.setTodoDone(id, done) }
                        },
                        onDeleteTodo = { id ->
                            coroutineScope.launch { studyDataRepository?.deleteTodo(id) }
                        },
                        onClearCompletedTodos = {
                            coroutineScope.launch { studyDataRepository?.clearCompletedTodos() }
                        },
                        onUpdatePomodoroSettings = { focus, shortBreak, longBreak, every ->
                            coroutineScope.launch {
                                preferencesRepository.updateStudyTimerSettings(focus, shortBreak, longBreak, every)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_STUDY_SESSION) {
                    StudySessionRouteScreen(
                        sessionState = studySessionState,
                        sessionBackgroundOption = preferences.sessionBackgroundOption,
                        manualSessions = studyManualSessions,
                        pomodoroHistory = studyPomodoroHistory,
                        subjectName = studySessionState.linkedSubjectId?.let { id ->
                            studySubjects.firstOrNull { it.id == id }?.name
                        },
                        canUseStrictBypassToday = studySessionController?.canUseStrictBypassToday(
                            preferences.strictBypassDay,
                        ) ?: (preferences.strictBypassDay != LocalDate.now().toString()),
                        studyAudioIsPlaying = wavePlaybackState.isPlaying,
                        onToggleStudyAudio = ::toggleCalmSound,
                        onSessionBackgroundSelected = { option ->
                            coroutineScope.launch {
                                preferencesRepository.setSessionBackgroundOption(option)
                            }
                        },
                        onGoHome = {
                            navController.navigate(FocusHarborTab.HOME.route) {
                                popUpTo(FocusHarborTab.HOME.route) { inclusive = false }
                                launchSingleTop = true
                                restoreState = false
                            }
                        },
                        onBack = { navController.popBackStack() },
                        onPauseOrBlockedClick = {
                            coroutineScope.launch {
                                if (studySessionController?.pause() == StudyPauseResult.BLOCKED_BY_STRICT_FOCUS) {
                                    showCapsuleToast(studyPauseBlockedText)
                                }
                            }
                        },
                        onResume = {
                            coroutineScope.launch { studySessionController?.resume() }
                        },
                        onCompleteFocusToBreak = {
                            coroutineScope.launch { studySessionController?.completeUnrestrictedFocusToBreak() }
                        },
                        onStopUnrestrictedFocusEarly = {
                            coroutineScope.launch {
                                if (studySessionController?.stopUnrestrictedFocusEarly() == true) {
                                    showCapsuleToast(studyFocusStoppedFreeText)
                                }
                            }
                        },
                        onRequestStrictBypass = ::requestStrictFocusBypassPin,
                        onRequestBreakEarlyExit = { remainingMinutes, scopeDescription ->
                            val request = AllowanceRequestUiModel.studyBreakEarlyExit(
                                remainingMinutes = remainingMinutes,
                                expectedSegmentRowId = studySessionState.activeRowId,
                                scopeDescription = scopeDescription,
                            )
                            if (request == null) {
                                showCapsuleToast(allowanceStartFailedText)
                            } else {
                                pendingAllowanceRequest = request
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_STUDY_SETTINGS) {
                    StudySettingsRouteScreen(
                        preferences = preferences,
                        dailyGoalMinutes = studyDailyGoal?.dailyGoalMinutes
                            ?: com.focusharbor.data.repository.PrototypeDefaults.STUDY_DAILY_GOAL_MINUTES,
                        installedApps = studyInstalledApps,
                        sessionRunning = studySessionState.isRunning,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSetDailyGoal = { minutes ->
                            coroutineScope.launch { studyDataRepository?.setDailyGoal(minutes) }
                        },
                        onUpdatePomodoroSettings = { focus, shortBreak, longBreak, every ->
                            coroutineScope.launch {
                                preferencesRepository.updateStudyTimerSettings(focus, shortBreak, longBreak, every)
                            }
                        },
                        onUpdateStudyAllowedApps = { appIds ->
                            coroutineScope.launch { preferencesRepository.setStudyAllowedApps(appIds) }
                        },
                        onResetStudySettings = {
                            coroutineScope.launch {
                                preferencesRepository.resetStudyTimerAndAllowedApps()
                                studyDataRepository?.setDailyGoal(com.focusharbor.data.repository.PrototypeDefaults.STUDY_DAILY_GOAL_MINUTES)
                            }
                        },
                    )
                }
                composable(FocusHarborTab.WAVE.route) {
                    WaveRouteScreen(
                        preferences = preferences,
                        repository = focusHarborApplication?.waveRepository,
                        playbackController = focusHarborApplication?.wavePlaybackController,
                        contentPadding = contentInsets,
                        onSetMasterVolume = { volume ->
                            coroutineScope.launch { preferencesRepository.setWaveMasterVolume(volume) }
                        },
                        onSetMyAudioVolume = { volume ->
                            coroutineScope.launch { preferencesRepository.setMyAudioVolume(volume) }
                        },
                        onSetLovedIds = { ids ->
                            coroutineScope.launch { preferencesRepository.setWaveLovedIds(ids) }
                        },
                        onSetQuranReciter = { reciter ->
                            coroutineScope.launch { preferencesRepository.setQuranReciter(reciter) }
                        },
                        mixerOpen = waveMixerOpen,
                        onToggleMixer = ::toggleWaveMixerFromPlayer,
                        onMixerVisibilityChanged = { isOpen -> waveMixerOpen = isOpen },
                    )
                }
                composable(FocusHarborTab.SETTINGS.route) {
                    val comingSoonFmt = stringResource(R.string.settings_coming_soon)
                    SettingsRouteScreen(
                        preferences = preferences,
                        environment = environment,
                        contentPadding = contentInsets,
                        onOpenProtectionOverview = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HEALTH) {
                                launchSingleTop = true
                            }
                        },
                        onOpenPauseAllowance = ::navigateToAllowance,
                        onOpenCommitmentSecurity = {
                            navController.navigate(FocusHarborRoutes.ROUTE_COMMITMENT_SECURITY) {
                                launchSingleTop = true
                            }
                        },
                        onToggleSplashAnimation = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setSplashAnimationEnabled(enabled)
                            }
                        },
                        onOpenHomeBackgroundPicker = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HOME_BACKGROUND_PICKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSessionBackgroundPicker = {
                            navController.navigate(FocusHarborRoutes.ROUTE_SESSION_BACKGROUND_PICKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAppearancePicker = {
                            navController.navigate(FocusHarborRoutes.ROUTE_APPEARANCE_PICKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenLanguagePicker = {
                            navController.navigate(FocusHarborRoutes.ROUTE_LANGUAGE_PICKER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenFocusHubCustomization = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HUB_CUSTOMIZE) { launchSingleTop = true }
                        },
                        onOpenStudySettings = {
                            navController.navigate(FocusHarborRoutes.ROUTE_STUDY_SETTINGS) { launchSingleTop = true }
                        },
                        onOpenDashboardCustomization = {
                            navController.navigate(FocusHarborRoutes.ROUTE_HOME_CUSTOMIZE) { launchSingleTop = true }
                        },
                        onOpenPrivacyPolicy = {
                            navController.navigate(FocusHarborRoutes.ROUTE_PRIVACY_POLICY) { launchSingleTop = true }
                        },
                        onOpenPermissions = {
                            navController.navigate(FocusHarborRoutes.ROUTE_PERMISSIONS) { launchSingleTop = true }
                        },
                        onOpenNotificationSettings = {
                            navController.navigate(FocusHarborRoutes.ROUTE_NOTIFICATION_SETTINGS) { launchSingleTop = true }
                        },
                        onShowComingSoon = { featureName ->
                            showCapsuleToast(comingSoonFmt.format(featureName))
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_HOME_BACKGROUND_PICKER) {
                    HomeBackgroundPickerRouteScreen(
                        selectedOptionNumber = preferences.homeBackgroundOption,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSelect = { option ->
                            coroutineScope.launch {
                                preferencesRepository.setHomeBackgroundOption(option)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_LANGUAGE_PICKER) {
                    LanguagePickerRouteScreen(
                        selectedLanguage = preferences.language,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSelect = { language ->
                            coroutineScope.launch {
                                preferencesRepository.setLanguage(language)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_APPEARANCE_PICKER) {
                    AppearancePickerRouteScreen(
                        selectedTheme = preferences.theme,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSelect = { theme ->
                            coroutineScope.launch {
                                preferencesRepository.setTheme(theme)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_SESSION_BACKGROUND_PICKER) {
                    SessionBackgroundPickerRouteScreen(
                        selectedOptionNumber = preferences.sessionBackgroundOption,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSelect = { option ->
                            coroutineScope.launch {
                                preferencesRepository.setSessionBackgroundOption(option)
                            }
                        },
                    )
                }
                composable(FocusHarborRoutes.ROUTE_COMMITMENT_SECURITY) {
                    val noPinToast = stringResource(R.string.cs_forgot_pin_need_pin_toast)
                    val lockedCountdownFmt = stringResource(R.string.pin_modal_locked_countdown)
                    CommitmentSecurityRouteScreen(
                        preferences = preferences,
                        contentPadding = contentInsets,
                        onBack = { navController.popBackStack() },
                        onSetOrChangePin = {
                            if (!preferences.pinHash.isNullOrBlank()) {
                                activePinVerifyPurpose = ActivePinVerifyPurpose.CHANGE_SELF_LOCK_PIN
                            } else {
                                pinPurposeAfterSetup = null
                                activePinSetupPurpose = ActivePinSetupPurpose.SETTINGS_SET_NEW_PIN
                            }
                        },
                        onToggleBiometricUnlock = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setFingerprintUnlockEnabled(enabled)
                            }
                        },
                        onSelectUnlockFirstMethod = { method ->
                            coroutineScope.launch {
                                preferencesRepository.setPinUnlockFirstMethod(method)
                            }
                        },
                        onForgotPin = {
                            val now = System.currentTimeMillis()
                            if (preferences.pinHash.isNullOrBlank()) {
                                showCapsuleToast(noPinToast)
                            } else if (PinLockoutPolicy.isLockedOut(preferences.pinLockoutUntil, now)) {
                                val sec = PinLockoutPolicy.remainingLockoutSeconds(preferences.pinLockoutUntil, now)
                                showCapsuleToast(lockedCountdownFmt.format(sec))
                            } else {
                                pinPurposeAfterSetup = null
                                showPinRecoveryOverlay = true
                            }
                        },
                    )
                }
            }

            if (waveMixerOpen && currentRoute != FocusHarborTab.WAVE.route) {
                WaveFloatingMixer(
                    playback = wavePlaybackState,
                    sounds = WaveCatalog.sounds,
                    masterVolume = waveMixerMasterVolume,
                    bottomBarHeight = metrics.bottomNavHeight,
                    bottomBarMargin = metrics.bottomNavBottomMargin,
                    hasMiniPlayer = showWaveMiniPlayer,
                    onDismiss = { waveMixerOpen = false },
                    onMasterVolumeChange = { value ->
                        waveMixerMasterVolume = value.toInt().coerceIn(0, 100)
                        wavePlaybackController?.setMasterVolume(waveMixerMasterVolume)
                    },
                    onMasterVolumeChangeFinished = {
                        coroutineScope.launch { preferencesRepository.setWaveMasterVolume(waveMixerMasterVolume) }
                    },
                    onSourceVolumeChange = { value ->
                        wavePlaybackController?.setSourceVolume(value.toInt().coerceIn(0, 100))
                    },
                    onSourceVolumeChangeFinished = { value ->
                        if (wavePlaybackState.kind == WavePlaybackKind.MY_AUDIO) {
                            coroutineScope.launch { preferencesRepository.setMyAudioVolume(value) }
                        }
                    },
                    onSaveMix = ::openWaveSaveMixDialog,
                    onClear = {
                        wavePlaybackController?.clear()
                        waveMixerOpen = false
                    },
                    onApply = { layers ->
                        if (layers.isEmpty()) wavePlaybackController?.clearAmbient()
                        else wavePlaybackController?.setLayerVolumes(layers)
                    },
                    onRemove = { updated ->
                        if (updated.isEmpty()) wavePlaybackController?.clearAmbient()
                        else coroutineScope.launch {
                            wavePlaybackController?.playAmbient(
                                updated,
                                WaveCatalog.titleForLayers(updated),
                                waveMixerMasterVolume,
                            )
                        }
                    },
                    onToggleSource = { wavePlaybackController?.toggleSourcePlayback() },
                    onRemoveSource = { wavePlaybackController?.clearSource() },
                    onOpenQuran = ::openMixerQuranDialog,
                )
            }

            if (showWaveSaveMixDialog) {
                AlertDialog(
                    onDismissRequest = { showWaveSaveMixDialog = false },
                    title = { Text(stringResource(R.string.wave_save_mix_title)) },
                    text = {
                        androidx.compose.material3.OutlinedTextField(
                            value = waveMixName,
                            onValueChange = { waveMixName = it.take(48) },
                            label = { Text(stringResource(R.string.wave_mix_name)) },
                            singleLine = true,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (waveSavedMixes.size >= 3) {
                                showWaveSaveMixDialog = false
                                showWaveReplaceMixDialog = true
                            } else {
                                persistWaveMix(null)
                                showWaveSaveMixDialog = false
                            }
                        }) { Text(stringResource(R.string.wave_save)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showWaveSaveMixDialog = false }) {
                            Text(stringResource(R.string.wave_cancel))
                        }
                    },
                )
            }

            if (showWaveReplaceMixDialog) {
                AlertDialog(
                    onDismissRequest = { showWaveReplaceMixDialog = false },
                    title = { Text(stringResource(R.string.wave_mix_limit_title)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.wave_mix_replace_hint), color = FocusHarborTheme.colors.secondaryText)
                            waveSavedMixes.forEach { mix ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        persistWaveMix(mix.id)
                                        showWaveReplaceMixDialog = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = FocusHarborTheme.colors.surface,
                                    border = BorderStroke(1.dp, FocusHarborTheme.colors.outline.copy(alpha = 0.5f)),
                                ) {
                                    Text(
                                        mix.name,
                                        modifier = Modifier.padding(12.dp),
                                        color = FocusHarborTheme.colors.primaryText,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showWaveReplaceMixDialog = false }) {
                            Text(stringResource(R.string.wave_cancel))
                        }
                    },
                )
            }

            if (showMixerQuranDialog) {
                val quranSelectionLoaded = wavePlaybackState.kind == WavePlaybackKind.QURAN &&
                    wavePlaybackState.quranSurahNumber == mixerQuranSelectedSurah &&
                    wavePlaybackState.quranReciterId == mixerQuranSelectedReciter
                WaveQuranDialog(
                    selectedSurah = mixerQuranSelectedSurah,
                    selectedReciter = mixerQuranSelectedReciter,
                    query = mixerQuranQuery,
                    isLoaded = quranSelectionLoaded,
                    isPlaying = quranSelectionLoaded && wavePlaybackState.sourceIsPlaying,
                    onQueryChange = { mixerQuranQuery = it },
                    onSurahChange = { nextSurah ->
                        mixerQuranSelectedSurah = nextSurah.coerceIn(1, WaveCatalog.surahNames.size)
                        if (wavePlaybackState.kind == WavePlaybackKind.QURAN && wavePlaybackState.sourceIsPlaying) {
                            playMixerQuran(mixerQuranSelectedSurah, mixerQuranSelectedReciter)
                        }
                    },
                    onReciterChange = { nextReciter ->
                        mixerQuranSelectedReciter = nextReciter
                        coroutineScope.launch { preferencesRepository.setQuranReciter(nextReciter) }
                        if (wavePlaybackState.kind == WavePlaybackKind.QURAN && wavePlaybackState.sourceIsPlaying) {
                            playMixerQuran(mixerQuranSelectedSurah, nextReciter)
                        }
                    },
                    onTogglePlayback = {
                        if (quranSelectionLoaded) wavePlaybackController?.toggleSourcePlayback()
                        else playMixerQuran(mixerQuranSelectedSurah, mixerQuranSelectedReciter)
                    },
                    onPrevious = {
                        mixerQuranSelectedSurah = if (mixerQuranSelectedSurah <= 1) {
                            WaveCatalog.surahNames.size
                        } else {
                            mixerQuranSelectedSurah - 1
                        }
                        if (wavePlaybackState.kind == WavePlaybackKind.QURAN && wavePlaybackState.sourceIsPlaying) {
                            playMixerQuran(mixerQuranSelectedSurah, mixerQuranSelectedReciter)
                        }
                    },
                    onNext = {
                        mixerQuranSelectedSurah = if (mixerQuranSelectedSurah >= WaveCatalog.surahNames.size) {
                            1
                        } else {
                            mixerQuranSelectedSurah + 1
                        }
                        if (wavePlaybackState.kind == WavePlaybackKind.QURAN && wavePlaybackState.sourceIsPlaying) {
                            playMixerQuran(mixerQuranSelectedSurah, mixerQuranSelectedReciter)
                        }
                    },
                    onRemove = {
                        wavePlaybackController?.clearSource()
                        showMixerQuranDialog = false
                    },
                    onDismiss = { showMixerQuranDialog = false },
                )
            }

            pendingAllowanceRequest?.let { request ->
                AllowanceRequestDialog(
                    request = request,
                    snapshot = allowanceSnapshot,
                    onDismiss = { pendingAllowanceRequest = null },
                    onContinue = { minutes, funding ->
                        requestAllowanceAction(request, minutes, funding)
                    },
                )
            }

            if (activePinVerifyPurpose != null) {
                val app = focusHarborApplication
                val purpose = activePinVerifyPurpose!!
                val requestedScope = pendingAllowanceCommand?.scopeDescription.orEmpty()
                val requestSourceAction = pendingAllowanceCommand?.sourceAction
                val modalTitle = when {
                    purpose == ActivePinVerifyPurpose.TURN_PROTECTION_OFF ->
                        stringResource(R.string.allowance_complete_off_title)
                    purpose == ActivePinVerifyPurpose.CHANGE_SELF_LOCK_PIN ->
                        stringResource(R.string.cs_self_lock_pin_title)
                    purpose == ActivePinVerifyPurpose.LOCK_PHONE_EXIT ->
                        stringResource(R.string.lock_ui_exit_pin_title)
                    purpose == ActivePinVerifyPurpose.STRICT_FOCUS_BYPASS ->
                        stringResource(R.string.study_strict_bypass_pin_title)
                    requestSourceAction == PauseAllowanceRepository.SOURCE_FOCUS_SESSION_EARLY_EXIT ->
                        stringResource(R.string.allowance_break_exit_pin_title)
                    requestSourceAction == PauseAllowanceRepository.SOURCE_FOCUS_PROFILE ||
                        requestSourceAction == PauseAllowanceRepository.SOURCE_REELS_SHORTS ->
                        stringResource(R.string.allowance_bypass_pin_title)
                    else -> stringResource(R.string.allowance_pin_title)
                }
                val modalSubtitle = when {
                    purpose == ActivePinVerifyPurpose.TURN_PROTECTION_OFF ->
                        stringResource(R.string.allowance_complete_off_pin_subtitle)
                    purpose == ActivePinVerifyPurpose.CHANGE_SELF_LOCK_PIN ->
                        stringResource(R.string.cs_pin_change_prompt)
                    purpose == ActivePinVerifyPurpose.LOCK_PHONE_EXIT ->
                        stringResource(R.string.lock_ui_exit_pin_subtitle)
                    purpose == ActivePinVerifyPurpose.STRICT_FOCUS_BYPASS ->
                        stringResource(R.string.study_strict_bypass_pin_subtitle)
                    requestSourceAction == PauseAllowanceRepository.SOURCE_FOCUS_SESSION_EARLY_EXIT ->
                        stringResource(R.string.allowance_break_exit_pin_subtitle)
                    requestSourceAction == PauseAllowanceRepository.SOURCE_FOCUS_PROFILE ||
                        requestSourceAction == PauseAllowanceRepository.SOURCE_REELS_SHORTS ->
                        stringResource(R.string.allowance_bypass_pin_subtitle, requestedScope)
                    else -> stringResource(R.string.allowance_pin_subtitle, requestedScope)
                }
                PinModal(
                    title = modalTitle,
                    subtitle = modalSubtitle,
                    retryCount = preferences.pinRetryCount,
                    lockoutUntilMs = preferences.pinLockoutUntil,
                    fingerprintEnabled = preferences.fingerprintUnlockEnabled,
                    unlockFirstMethod = preferences.pinUnlockFirstMethod,
                    testBiometricAvailabilityOverride = testPinModalBiometricAvailabilityOverride,
                    onDismiss = {
                        activePinVerifyPurpose = null
                        if (purpose == ActivePinVerifyPurpose.ALLOWANCE_ACTION) {
                            pendingAllowanceCommand = null
                            pendingStudyBreakSegmentRowId = null
                        }
                    },
                    onPinSuccess = {
                        activePinVerifyPurpose = null
                        when (purpose) {
                            ActivePinVerifyPurpose.TURN_PROTECTION_OFF -> {
                                coroutineScope.launch {
                                    allowanceRepository?.endAllActivePauses()
                                    preferencesRepository.updateProtectionState(
                                        enabled = false,
                                        tamperFlag = null,
                                    )
                                }
                            }
                            ActivePinVerifyPurpose.ALLOWANCE_ACTION -> {
                                val command = pendingAllowanceCommand
                                val expectedBreakRowId = pendingStudyBreakSegmentRowId
                                pendingAllowanceCommand = null
                                pendingStudyBreakSegmentRowId = null
                                if (command == null) {
                                    showCapsuleToast(allowanceStartFailedText)
                                } else {
                                    coroutineScope.launch {
                                        val isBreakEarlyExit = command.sourceAction ==
                                            PauseAllowanceRepository.SOURCE_FOCUS_SESSION_EARLY_EXIT
                                        val result = if (isBreakEarlyExit) {
                                            val expectedRowId = expectedBreakRowId
                                            if (expectedRowId == null) {
                                                AllowanceStartResult.InvalidRequest
                                            } else {
                                                studySessionController?.startBreakEarlyExitWithAllowance(
                                                    expectedSegmentRowId = expectedRowId,
                                                    startAllowance = { remainingMinutes ->
                                                        allowanceRepository?.startRequest(
                                                            command.copy(durationMinutes = remainingMinutes),
                                                        ) ?: AllowanceStartResult.InvalidRequest
                                                    },
                                                ) ?: AllowanceStartResult.InvalidRequest
                                            }
                                        } else {
                                            allowanceRepository?.startRequest(command)
                                                ?: AllowanceStartResult.InvalidRequest
                                        }

                                        if (isBreakEarlyExit && result is AllowanceStartResult.Started) {
                                            showCapsuleToast(studyBreakEarlyExitDoneText)
                                        } else {
                                            showAllowanceStartResult(result)
                                        }
                                    }
                                }
                            }
                            ActivePinVerifyPurpose.STRICT_FOCUS_BYPASS -> {
                                coroutineScope.launch {
                                    val bypassed = studySessionController?.completeStrictFocusBypass(
                                        strictBypassDay = preferences.strictBypassDay,
                                        persistStrictBypassDay = { day ->
                                            preferencesRepository.recordStrictBypassDay(day)
                                        },
                                    ) == true
                                    if (bypassed) {
                                        showCapsuleToast(studyStrictBypassDoneText)
                                    } else {
                                        showCapsuleToast(studyStrictBypassUsedText)
                                    }
                                }
                            }
                            ActivePinVerifyPurpose.LOCK_PHONE_EXIT -> {
                                val current = FocusToolsPolicy.parseLockPhone(preferences.lockphoneJson)
                                val endedState = current.copy(on = false, until = null, startedAt = null)
                                pendingLockPhoneSessionState = endedState
                                coroutineScope.launch { preferencesRepository.updateLockPhoneState(endedState) }
                            }
                            ActivePinVerifyPurpose.CHANGE_SELF_LOCK_PIN -> {
                                pinPurposeAfterSetup = null
                                activePinSetupPurpose = ActivePinSetupPurpose.SETTINGS_CHANGE_PIN
                            }
                        }
                    },
                    onVerifyPin = { pin ->
                        onVerifyPinOverride?.invoke(pin)
                            ?: requireNotNull(app).pinVerifier.verifyOrThrow(pin)
                    },
                    onBiometricSuccess = {
                        onBiometricSuccessOverride?.invoke()
                            ?: requireNotNull(app).pinVerifier.recordBiometricSuccessOrThrow()
                    },
                    onRecoveryRequested = {
                        activePinVerifyPurpose = null
                        pinPurposeAfterSetup = purpose.takeUnless {
                            it == ActivePinVerifyPurpose.CHANGE_SELF_LOCK_PIN
                        }
                        showPinRecoveryOverlay = true
                    },
                )
            }

            if (activePinSetupPurpose != null) {
                val app = focusHarborApplication
                val setupPurpose = activePinSetupPurpose!!
                val setupSubtitle = when (setupPurpose) {
                    ActivePinSetupPurpose.PROTECTION_OFF_FIRST_SETUP ->
                        stringResource(R.string.protection_gate_title)
                    ActivePinSetupPurpose.ALLOWANCE_ACTION_FIRST_PIN_SETUP ->
                        stringResource(R.string.allowance_pin_setup_subtitle)
                    ActivePinSetupPurpose.STRICT_BYPASS_FIRST_PIN_SETUP ->
                        stringResource(R.string.study_strict_pin_setup_subtitle)
                    ActivePinSetupPurpose.LOCK_PHONE_EXIT_FIRST_SETUP ->
                        stringResource(R.string.lock_ui_exit_setup_subtitle)
                    ActivePinSetupPurpose.SETTINGS_SET_NEW_PIN,
                    ActivePinSetupPurpose.SETTINGS_CHANGE_PIN ->
                        stringResource(R.string.set_pin_subtitle)
                }
                SetNewPinScreen(
                    subtitle = setupSubtitle,
                    onPinSaved = {
                        activePinSetupPurpose = null
                        val resumePurpose = pinPurposeAfterSetup
                        pinPurposeAfterSetup = null
                        if (resumePurpose != null) activePinVerifyPurpose = resumePurpose
                    },
                    onSavePin = { pin ->
                        onSavePinOverride?.invoke(pin)
                            ?: requireNotNull(app).pinManager.setPin(pin)
                    },
                    onCancel = {
                        activePinSetupPurpose = null
                        val cancelledPurpose = pinPurposeAfterSetup
                        pinPurposeAfterSetup = null
                        if (cancelledPurpose == ActivePinVerifyPurpose.ALLOWANCE_ACTION) {
                            pendingAllowanceCommand = null
                            pendingStudyBreakSegmentRowId = null
                        }
                    },
                )
            }

            if (showPinRecoveryOverlay) {
                val app = focusHarborApplication
                RecoveryOrSetPinFlow(
                    needsRecovery = true,
                    onPinSaved = {
                        showPinRecoveryOverlay = false
                        val resumePurpose = pinPurposeAfterSetup
                        pinPurposeAfterSetup = null
                        if (resumePurpose != null) activePinVerifyPurpose = resumePurpose
                    },
                    onSavePin = { pin ->
                        onSavePinOverride?.invoke(pin)
                            ?: requireNotNull(app).pinManager.setPin(pin)
                    },
                    onCancelRecovery = {
                        showPinRecoveryOverlay = false
                        val cancelledPurpose = pinPurposeAfterSetup
                        pinPurposeAfterSetup = null
                        if (cancelledPurpose == ActivePinVerifyPurpose.ALLOWANCE_ACTION) {
                            pendingAllowanceCommand = null
                            pendingStudyBreakSegmentRowId = null
                        }
                    },
                )
            }

            if (showWaveMiniPlayer) {
                WaveMiniPlayerBar(
                    state = wavePlaybackState,
                    onPlayPause = ::toggleWavePlayer,
                    onShuffle = ::startWaveSurpriseMix,
                    onClear = { wavePlaybackController?.clear() },
                    // The whole artwork/title area toggles the mixer; transport buttons stay separate.
                    onOpenMixer = ::toggleWaveMixerFromPlayer,
                    mixerOpen = waveMixerOpen,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = metrics.bottomNavHeight + metrics.bottomNavBottomMargin + 8.dp),
                )
            }

            if (showBottomBar) {
                FocusHarborBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { target ->
                        if (target == FocusHarborTab.HOME) {
                            // Home is the start destination: pop back to it directly instead of
                            // save/restore navigation, which left Study on screen after other tabs.
                            if (currentRoute != FocusHarborTab.HOME.route &&
                                !navController.popBackStack(FocusHarborTab.HOME.route, inclusive = false)
                            ) {
                                navController.navigate(FocusHarborTab.HOME.route) { launchSingleTop = true }
                            }
                        } else if (FocusHarborRoutes.shouldPopCurrentTabToRoot(selectedTab, currentRoute, target)) {
                            val popped = navController.popBackStack(target.route, inclusive = false)
                            if (!popped) {
                                navController.navigate(target.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            }
                        } else if (currentRoute != target.route) {
                            navController.navigate(target.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (showBottomBar) {
                            metrics.bottomNavHeight + metrics.bottomNavBottomMargin + 14.dp +
                                if (showWaveMiniPlayer) 60.dp else 0.dp
                        } else {
                            28.dp
                        },
                    ),
            ) {
                val activeToast = toastMessage.orEmpty()
                val pillShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .shadow(8.dp, pillShape)
                        .clip(pillShape)
                        .background(Color(0xFF2F3D34))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = activeToast,
                        style = FocusHarborTheme.typography.sub.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 15.6.sp,
                        ),
                        color = Color(0xFFF1F0E6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showUsageRationaleDialog) {
                UsageAccessRationaleDialog(
                    onOpenSettings = {
                        showUsageRationaleDialog = false
                        ProtectionStatusChecker.openUsageAccessSettings(context)
                    },
                    onDismiss = { showUsageRationaleDialog = false },
                )
            }
        }
    }
}

private fun calculateStudyTodayMinutes(
    manualSessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    liveSession: StudySessionUiState,
    studyDayKey: String,
): Int {
    val manualMinutes = manualSessions.asSequence()
        .filter { it.source == StudyDataRepository.SOURCE_MANUAL }
        .filter { StudyDataRepository.studyDayKey(it.startedAt) == studyDayKey }
        .sumOf { (it.durationSeconds / 60).coerceAtLeast(1) }
    val timedMinutes = pomodoroHistory.asSequence()
        .filter { it.segmentType == "focus" && it.status != "running" }
        .filter { StudyDataRepository.studyDayKey(it.startedAt) == studyDayKey }
        .sumOf { session ->
            val seconds = session.actualDurationSeconds
                ?: if (session.status == "completed") session.plannedDurationSeconds else 0
            if (seconds <= 0) 0 else (seconds / 60).coerceAtLeast(1)
        }
    val liveMinutes = if (
        liveSession.phase == PomodoroPhase.FOCUS &&
        liveSession.elapsedSeconds >= 60 &&
        StudyDataRepository.studyDayKey(liveSession.startedAtMs) == studyDayKey
    ) {
        liveSession.elapsedSeconds / 60
    } else {
        0
    }
    return manualMinutes + timedMinutes + liveMinutes
}

@Composable
private fun HomeTabDestinationHost(
    preferences: AppPreferencesEntity,
    protectionPaused: Boolean,
    environment: ProtectionEnvironmentStatus,
    usageSummary: HomeUsageSummary,
    studyTodayMinutes: Int,
    studyGoalMinutes: Int,
    currentTimeMillis: Long,
    onOpenStudy: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenReelsShorts: () -> Unit,
    onOpenAppBlocker: () -> Unit,
    onOpenFocusProfile: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenCalm: () -> Unit,
    onOpenQuickAccessCustomization: () -> Unit,
    onOpenTutorial: () -> Unit,
    onQuickAccessUnavailable: (String) -> Unit,
    onToggleProtection: () -> Unit,
    onClickDnsStatus: () -> Unit,
    onClickPermissionsStatus: () -> Unit,
    onFixTamper: (TamperCause) -> Unit,
    onSetTheme: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val tamperCause = TamperCause.fromFlag(preferences.dnsTamperFlag)
    val colors = FocusHarborTheme.colors
    val configuration = LocalConfiguration.current
    val effectiveLanguage = when (preferences.language) {
        "bn" -> "bn"
        "en" -> "en"
        else -> if (configuration.locales[0]?.language?.equals("bn", ignoreCase = true) == true) "bn" else "en"
    }
    val appName = stringResource(R.string.app_name)
    val brandFirst = appName.substringBefore(' ')
    val brandSecond = appName.substringAfter(' ', "").trim()
    val wordmarkStyle = FocusHarborTheme.typography.wordmark.copy(fontWeight = FontWeight.ExtraBold)
    val headerControlShape = RoundedCornerShape(9.dp)
    val homeBackground = homeBackgroundOption(preferences.homeBackgroundOption)
    val dashboardGreeting = remember(preferences.dashboardGreetingJson) {
        dashboardGreetingFromJson(preferences.dashboardGreetingJson)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // A low-opacity, blurred crop fills the tall-screen margins without enlarging the crisp artwork.
        Image(
            painter = painterResource(homeBackground.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.22f,
            modifier = Modifier
                .fillMaxSize()
                .blur(24.dp),
        )
        // Fit preserves each illustration's full composition instead of stretching/zooming it to the screen.
        Image(
            painter = painterResource(homeBackground.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alpha = 0.82f,
            modifier = Modifier.fillMaxSize(),
        )
        // A soft theme-tinted veil keeps the Home labels readable over every illustration.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = 0.32f)),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(brandFirst, style = wordmarkStyle, color = colors.forestText)
                        if (brandSecond.isNotBlank()) {
                            Text(
                                brandSecond,
                                modifier = Modifier.padding(start = 5.dp),
                                style = wordmarkStyle,
                                color = colors.sageText,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = FocusHarborTheme.typography.tagline,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    Surface(
                        modifier = Modifier.size(32.dp).clip(headerControlShape).clickable {
                            onSetLanguage(if (effectiveLanguage == "bn") "en" else "bn")
                        },
                        shape = headerControlShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.8f)),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (effectiveLanguage == "bn") "BN" else "EN",
                                style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.forestText,
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.size(32.dp).clip(headerControlShape).clickable {
                            onSetTheme(
                                when (preferences.theme) {
                                    "mocha_light" -> "mocha_dark"
                                    "mocha_dark" -> "mocha_light"
                                    else -> if (colors.isDark) "light" else "dark"
                                }
                            )
                        },
                        shape = headerControlShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.8f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(colors.themeHeaderIconRes),
                                contentDescription = stringResource(R.string.settings_row_appearance),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (preferences.dashboardTopCard == "greet") {
                HomeGreetingCard(
                    greeting = dashboardGreeting,
                    language = effectiveLanguage,
                    currentTimeMillis = currentTimeMillis,
                )
            } else {
                HomeHeroStatRow(
                    summary = usageSummary,
                    onRequestUsageAccess = onRequestUsageAccess,
                    onOpenReports = onOpenReports,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            HomeProtectionSection(
                protectionEnabled = preferences.protectionEnabled,
                protectionPaused = protectionPaused,
                tamperCause = tamperCause,
                environment = environment,
                onToggleProtection = onToggleProtection,
                onClickDnsStatus = onClickDnsStatus,
                onClickPermissionsStatus = onClickPermissionsStatus,
                onFixTamper = onFixTamper,
            )
            Spacer(modifier = Modifier.height(14.dp))
            HomeStudyGoalBanner(
                todayMinutes = studyTodayMinutes,
                goalMinutes = studyGoalMinutes,
                onClick = onOpenStudy,
            )
            Spacer(modifier = Modifier.height(14.dp))
            HomeQuickAccessGrid(
                dashboardCardOrder = preferences.dashboardCardOrder,
                onCustomizeClick = onOpenQuickAccessCustomization,
                onCardClick = { id, title ->
                    when (id) {
                        "schedule" -> onOpenFocusProfile()
                        "reels" -> onOpenReelsShorts()
                        "appblocker" -> onOpenAppBlocker()
                        "clock" -> onOpenClock()
                        "calm" -> onOpenCalm()
                        "tutorial" -> onOpenTutorial()
                        else -> onQuickAccessUnavailable(title)
                    }
                },
            )
        }
    }
}

@Composable
private fun StandardTabDestinationHost(
    title: String,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(contentPadding)
            .padding(top = 12.dp),
    ) {
        Text(
            text = title,
            style = FocusHarborTheme.typography.h2,
            color = FocusHarborTheme.colors.primaryText,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
