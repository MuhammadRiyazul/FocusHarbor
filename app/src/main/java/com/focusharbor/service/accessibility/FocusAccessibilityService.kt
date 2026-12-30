package com.focusharbor.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.focusharbor.R
import com.focusharbor.FocusHarborApplication
import com.focusharbor.MainActivity
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.ScheduleEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.data.repository.AppBlockRulesRepository
import com.focusharbor.data.repository.FocusToolsPolicy
import com.focusharbor.platform.LockPhoneAllowList
import com.focusharbor.platform.UsageStatsReader
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.platform.AccessibilityBlockingGuard
import com.focusharbor.platform.BlockingGateDecision
import com.focusharbor.platform.BlockingNoOpReason
import com.focusharbor.platform.InstalledAppsResolver
import com.focusharbor.platform.ProtectionEnvironmentStatus
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Accessibility service backbone with Task 1.8 fail-safe enforcement, Task 2.1 surface detection,
 * Task 2.4 App Blocker foreground policy evaluation, Task 2.5 Website Blocker redirect-in-place,
 * and Task 2.10 runtime enforcement overlays & 10-second Hard Lock:
 * - Tracks live bind/connection state (`isConnected`) for `ProtectionStatusChecker` and `ProtectionMonitor`.
 * - Before evaluating or rendering any blocker trigger, consults [AccessibilityBlockingGuard];
 *   if Accessibility permission is revoked or the service was stopped, blocking strictly no-ops
 *   and any active overlays are dismissed.
 * - Filters to candidate platforms or resolved browser packages before reading the node tree and
 *   throttles content-change bursts to keep navigation responsive (`07_BugFixes.md` §16a).
 */
class FocusAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private var overlayController: FocusEnforcementOverlayController? = null
    private var prefsCollectorJob: Job? = null
    private var environmentCollectorJob: Job? = null
    private var blockedWebsitesCollectorJob: Job? = null
    private var schedulesCollectorJob: Job? = null
    private var trackedAppsCollectorJob: Job? = null
    private var allowanceCollectorJob: Job? = null
    private var profileBoundaryJob: Job? = null
    private var websiteRedirectJob: Job? = null
    private var timedBlockExpiryJob: Job? = null

    private val warningDeduplicator = RuntimeWarningDeduplicator()

    private val _activeProfilePackages = MutableStateFlow<Set<String>>(emptySet())
    val activeProfilePackages: StateFlow<Set<String>> = _activeProfilePackages.asStateFlow()

    @Volatile
    private var latestPreferences: AppPreferencesEntity? = null

    /** Repeating Reflect Pause timer for the app in the foreground. Cancelled when the user leaves it. */
    private var reflectPauseJob: Job? = null

    @Volatile
    private var latestBlockedDomains: List<String> = emptyList()

    @Volatile
    private var latestSchedules: List<ScheduleEntity> = emptyList()

    @Volatile
    private var latestTrackedAppsByPackage: Map<String, TrackedAppEntity>? = null

    @Volatile
    private var latestWhitelistedPackages: Set<String> = emptySet()

    @Volatile
    private var latestTemporaryUnlockPackages: Set<String> = emptySet()

    @Volatile
    private var latestFocusProfileBypassIds: Set<String> = emptySet()

    @Volatile
    private var isReelsShortsBypassActive: Boolean = false

    @Volatile
    private var isProtectionTemporarilyPaused: Boolean = false

    @Volatile
    private var browserPackages: Set<String> = emptySet()

    @Volatile
    private var launcherPackages: Set<String> = emptySet()

    @Volatile
    private var activeHardLockMeta: HardLockMeta? = null
    private var lastHardLockHomeRequestMs: Long = 0L

    @Volatile
    private var lastContentInspectAtMs: Long = 0L

    @Volatile
    private var lastBrowserInspectAtMs: Long = 0L

    @Volatile
    private var lastLoggedKey: String? = null

    @Volatile
    private var lastLoggedBlockedUrl: String? = null

    @Volatile
    private var pendingRedirectUrl: String? = null

    private val mindfulScrollCounts = mutableMapOf<String, Int>()
    private val mindfulScrollLastEventAtMs = mutableMapOf<String, Long>()

    @Volatile
    private var lastForegroundPackage: String? = null

    /** Package whose Honesty Reminder already showed in the current foreground session. */
    private var honestyReminderShownPackage: String? = null

    /**
     * Stops the Reflect Pause timer when the screen turns off, so no reminder is counted while the phone is locked.
     * On unlock, the timer restarts if the picked app is still the foreground app.
     */
    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    cancelReflectPause()
                    overlayController?.dismissReflectPause()
                }
                Intent.ACTION_USER_PRESENT -> {
                    val app = applicationContext as? FocusHarborApplication ?: return
                    val foregroundPackage = lastForegroundPackage ?: return
                    val prefs = latestPreferences ?: return
                    scheduleReflectPause(app, foregroundPackage, prefs)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_EXPORTED,
        )

        val app = applicationContext as? FocusHarborApplication ?: return
        overlayController = FocusEnforcementOverlayController(this)
        // Do the first-time costs now, while nothing is blocked, instead of at the moment a Hard Lock starts:
        // the app-level lazy dependency used by the lock, and the overlay's first Compose composition.
        runCatching { app.protectionMonitor }
        overlayController?.prewarm()
        startMainStallWatch()
        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + kotlinx.coroutines.CoroutineExceptionHandler { _, t ->
                Log.e("FHEvent", "scope_error", t)
            },
        ).also { serviceScope = it }
        prefsCollectorJob = scope.launch {
            app.appPreferencesRepository.preferencesFlow.collect { prefs ->
                latestPreferences = prefs
                app.attemptCounter.onProtectionEnabledChanged(prefs.protectionEnabled)
                overlayController?.updateThemeAndLanguage(prefs.theme, prefs.language)
                if (!prefs.protectionEnabled) {
                    activeHardLockMeta = null
                    lastLoggedKey = null
                    warningDeduplicator.clearAll()
                }
                reconcileActiveOverlays(app, prefsOverride = prefs)
            }
        }
        environmentCollectorJob = scope.launch {
            app.protectionMonitor.environmentFlow.collect { env ->
                reconcileActiveOverlays(app, envOverride = env)
            }
        }
        allowanceCollectorJob = scope.launch {
            runCatching { app.pauseAllowanceRepository.reconcileNow() }
            var previousUnlockPackages = latestTemporaryUnlockPackages
            var previousProfileBypassIds = latestFocusProfileBypassIds
            var previousReelsBypass = isReelsShortsBypassActive
            var previousProtectionPause = isProtectionTemporarilyPaused
            app.pauseAllowanceRepository.snapshotFlow.collect { snapshot ->
                val nextUnlockPackages = snapshot?.activeAppUnlockPackages.orEmpty()
                val nextProfileBypassIds = snapshot?.activeFocusProfileBypassIds.orEmpty()
                val nextReelsBypass = snapshot?.reelsShortsBypassActive == true
                val nextProtectionPause = snapshot?.protectionPauseActive == true
                latestTemporaryUnlockPackages = nextUnlockPackages
                latestFocusProfileBypassIds = nextProfileBypassIds
                isReelsShortsBypassActive = nextReelsBypass
                if (previousReelsBypass != nextReelsBypass) {
                    // Re-evaluate a still-visible surface after a temporary bypass starts or expires.
                    lastLoggedKey = null
                }
                isProtectionTemporarilyPaused = nextProtectionPause
                val allowancePolicyChanged =
                    previousUnlockPackages != nextUnlockPackages ||
                        previousProfileBypassIds != nextProfileBypassIds ||
                        previousReelsBypass != nextReelsBypass ||
                        previousProtectionPause != nextProtectionPause
                if (allowancePolicyChanged) {
                    if (nextProtectionPause) {
                        lastLoggedKey = null
                    }
                    recomputeActiveProfileUnion(app)
                    reconcileActiveOverlays(app)
                    if (!nextProtectionPause) {
                        val prefs = latestPreferences
                        val target = lastForegroundPackage
                        if (prefs?.protectionEnabled == true && !target.isNullOrBlank()) {
                            val env = app.protectionMonitor.environmentFlow.value
                            evaluateAppBlockerOnTransition(
                                app = app,
                                targetPackage = target,
                                protectionEnabled = prefs.protectionEnabled,
                                env = env,
                            )
                        }
                    }
                }
                previousUnlockPackages = nextUnlockPackages
                previousProfileBypassIds = nextProfileBypassIds
                previousReelsBypass = nextReelsBypass
                previousProtectionPause = nextProtectionPause
            }
        }
        blockedWebsitesCollectorJob = scope.launch {
            app.blockedWebsiteRepository.observeAll().collect { entries ->
                latestBlockedDomains = entries.map { it.domainOrUrlPattern }
            }
        }
        schedulesCollectorJob = scope.launch {
            app.scheduleRepository.observeAll().collect { schedules ->
                latestSchedules = schedules
                recomputeActiveProfilesAndScheduleBoundary(app)
                reconcileActiveOverlays(app)
            }
        }
        trackedAppsCollectorJob = scope.launch {
            app.appBlockRulesRepository.trackedAppsFlow.collect { rules ->
                latestTrackedAppsByPackage = rules.associateBy { it.packageName }
                latestWhitelistedPackages = rules
                    .filter { it.blockMode == AppBlockRulesRepository.BLOCK_MODE_WHITELIST }
                    .mapTo(mutableSetOf()) { it.packageName }
                recomputeActiveProfilesAndScheduleBoundary(app)
                reconcileActiveOverlays(app)
            }
        }
        scope.launch {
            val browserLookupStartedAt = SystemClock.uptimeMillis()
            browserPackages = InstalledAppsResolver.resolveBrowserPackages(this@FocusAccessibilityService)
            Log.d(
                APP_BLOCK_TAG,
                "browser_packages_loaded count=${browserPackages.size} " +
                    "elapsedMs=${SystemClock.uptimeMillis() - browserLookupStartedAt}",
            )
            launcherPackages = resolveHomePackages()
            Log.i(
                OVERLAY_PROBE_TAG,
                "service_ready launchers=${launcherPackages.sorted().joinToString()} " +
                    "trackedRulesReady=${latestTrackedAppsByPackage != null} uptimeMs=${SystemClock.uptimeMillis()}",
            )
            app.protectionMonitor.checkNow()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val targetPackage = event.packageName?.toString() ?: return
        if (AccessibilitySurfaceDetector.isCandidatePackage(targetPackage)) Log.i("FHEvent", "recv pkg=$targetPackage type=${event.eventType}")
        if (targetPackage == packageName) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                // Returning to Focus Harbor breaks the previous external-app foreground chain.
                // Clear the dedupe target so a timed block can fire when that same app is reopened.
                lastForegroundPackage = null
                // Do not cancel Reflect Pause here. Focus Harbor's own reminder window can emit events under
                // this package, which would cancel the timer right after it shows. The timer checks
                // lastForegroundPackage before showing, so leaving to Focus Harbor still stops the reminder.
            }
            return
        }

        val isForegroundTransition =
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                targetPackage != RuntimeEnforcementPolicy.SYSTEM_UI_PACKAGE &&
                targetPackage != lastForegroundPackage
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            Log.d(
                APP_BLOCK_TAG,
                "window_state pkg=$targetPackage foregroundTransition=$isForegroundTransition " +
                    "browserMatch=${targetPackage in browserPackages} " +
                    "uptimeMs=${SystemClock.uptimeMillis()}",
            )
        }

        if (isForegroundTransition) {
            Log.i(
                OVERLAY_PROBE_TAG,
                "foreground_transition pkg=$targetPackage uptimeMs=${SystemClock.uptimeMillis()}",
            )
            lastForegroundPackage = targetPackage
            cancelReflectPause()
            overlayController?.dismissReflectPause()
            if (honestyReminderShownPackage != targetPackage) honestyReminderShownPackage = null
            lastLoggedKey = null
            lastLoggedBlockedUrl = null
            if (RuntimeEnforcementPolicy.shouldDismissWarningOnPackageSwitch(
                    warningPackageName = overlayController?.currentWarningAction()?.packageName,
                    newForegroundPackage = targetPackage,
                )
            ) {
                overlayController?.dismissWarning()
            }
        }

        val app = applicationContext as? FocusHarborApplication ?: return
        val env = app.protectionMonitor.environmentFlow.value
        val prefs = latestPreferences ?: run {
            if (AccessibilitySurfaceDetector.isCandidatePackage(targetPackage)) Log.i("FHEvent", "no_prefs pkg=$targetPackage")
            return
        }
        if (targetPackage == LITE_PACKAGE_NAME) {
            startLitePlayingPoll(app = app, targetPackage = targetPackage)
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
            (targetPackage in launcherPackages || targetPackage.contains("launcher", ignoreCase = true))
        ) {
            val clickedLabels = collectLauncherClickLabels(event)
            val clickAction = resolveFullBlockActionFromLauncherClick(event, clickedLabels)
            Log.i(
                OVERLAY_PROBE_TAG,
                "launcher_click pkg=$targetPackage knownLauncher=${targetPackage in launcherPackages} " +
                    "labels=${clickedLabels.joinToString("|").take(240)} " +
                    "ruleCount=${latestTrackedAppsByPackage?.size ?: -1} match=${clickAction?.packageName ?: "none"} " +
                    "uptimeMs=${SystemClock.uptimeMillis()}",
            )
            if (clickAction != null) {
                serviceScope?.launch(Dispatchers.Main.immediate) {
                    Log.i(
                        OVERLAY_PROBE_TAG,
                        "launcher_click_dispatch_start pkg=${clickAction.packageName} uptimeMs=${SystemClock.uptimeMillis()}",
                    )
                    dispatchEnforcementAction(app = app, action = clickAction)
                }
            }
        }

        if (targetPackage == FACEBOOK_PACKAGE_NAME) {
            // Facebook block attempts count only within one visit: after 30 minutes with no Facebook events, start again.
            val nowElapsedMs = SystemClock.elapsedRealtime()
            if (lastFacebookEventElapsedMs != 0L && nowElapsedMs - lastFacebookEventElapsedMs >= FACEBOOK_ATTEMPT_RESET_IDLE_MS) {
                app.attemptCounter.reset()
            }
            lastFacebookEventElapsedMs = nowElapsedMs
        }

        if (enforceActiveHardLockIfNeeded(app = app, targetPackage = targetPackage, env = env, prefs = prefs)) {
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            maybeStartMindfulScrollPause(app, targetPackage, env, prefs)
        ) {
            return
        }

        if (targetPackage in AccessibilitySurfaceDetector.TIKTOK_PACKAGES) {
            // TikTok's full block takes priority: no Honesty or Reflect Pause card should show on top of it.
            val tiktokGate = AccessibilityBlockingGuard.evaluateBlockingGate(
                protectionEnabled = prefs.protectionEnabled,
                env = env,
                isPaused = isProtectionTemporarilyPaused,
                packageName = targetPackage,
                systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
            )
            if (tiktokGate is BlockingGateDecision.Enforce) {
                redirectTikTokToHome(targetPackage)
                return
            }
        }

        if (AccessibilitySurfaceDetector.isCandidatePackage(targetPackage)) {
            inspectReelsAndShortsSurface(
                event = event,
                targetPackage = targetPackage,
                app = app,
                env = env,
                prefs = prefs,
            )
        }

        if (isForegroundTransition) {
            recomputeActiveProfileUnion(app)
            scheduleReflectPause(app, targetPackage, prefs)
            if (maybeShowFocusToolInterruption(app, targetPackage, prefs, env)) {
                return
            }
            evaluateAppBlockerOnTransition(
                app = app,
                targetPackage = targetPackage,
                protectionEnabled = prefs.protectionEnabled,
                env = env,
            )
        }

        if (
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            val isBrowserPackage = targetPackage in browserPackages
            if (isBrowserPackage) {
                if (overlayController?.isBlockingOverlayVisibleFor(targetPackage) == true) {
                    Log.d(APP_BLOCK_TAG, "browser_inspection_skipped_blocked_overlay pkg=$targetPackage")
                } else {
                    val inspectStartedAt = SystemClock.uptimeMillis()
                    Log.d(APP_BLOCK_TAG, "browser_inspection_start pkg=$targetPackage")
                    inspectBrowserUrlBar(
                        event = event,
                        targetPackage = targetPackage,
                        app = app,
                        env = env,
                        prefs = prefs,
                    )
                    Log.d(
                        APP_BLOCK_TAG,
                        "browser_inspection_end pkg=$targetPackage " +
                            "elapsedMs=${SystemClock.uptimeMillis() - inspectStartedAt}",
                    )
                }
            }
        }
    }

    /** Applies timed app lockouts and the intention prompt at the first foreground transition. */
    private fun cancelReflectPause() {
        reflectPauseJob?.cancel()
        reflectPauseJob = null
    }

    /**
     * Starts the Reflect Pause timer when a picked app comes to the foreground. After each interval
     * the reminder shows if the user is still in that app. The timer repeats every interval until
     * the user leaves the app. Nothing is blocked.
     */
    private fun scheduleReflectPause(
        app: FocusHarborApplication,
        targetPackage: String,
        prefs: AppPreferencesEntity,
    ) {
        cancelReflectPause()
        val displayName = resolveAppLabel(
            app = app,
            packageName = targetPackage,
            fallback = latestTrackedAppsByPackage?.get(targetPackage)?.displayName,
        )
        val initial = FocusToolsPolicy.parseReflectPause(prefs.reflectPauseJson)
        if (!FocusToolsPolicy.reflectPauseAppPicked(initial, targetPackage, displayName)) {
            if (initial.on) Log.i(REFLECT_PAUSE_TAG, "not_picked pkg=$targetPackage label=$displayName apps=${initial.apps}")
            return
        }
        val scope = serviceScope ?: run {
            Log.w(REFLECT_PAUSE_TAG, "no_scope pkg=$targetPackage")
            return
        }
        Log.i(REFLECT_PAUSE_TAG, "scheduled pkg=$targetPackage minutes=${initial.minutes} style=${initial.style}")
        reflectPauseJob = scope.launch {
            var previousMessage: String? = null
            while (isActive) {
                // Re-read settings each round so changes in the Focus Hub apply without restarting.
                val current = FocusToolsPolicy.parseReflectPause(
                    latestPreferences?.reflectPauseJson ?: prefs.reflectPauseJson,
                )
                if (!FocusToolsPolicy.reflectPauseAppPicked(current, targetPackage, displayName)) {
                    Log.i(REFLECT_PAUSE_TAG, "stop_settings_changed pkg=$targetPackage")
                    break
                }
                delay(current.minutes * 60_000L)
                val message = FocusToolsPolicy.pickReflectPauseMessage(current, previousMessage)
                if (message == null) {
                    Log.i(REFLECT_PAUSE_TAG, "no_message_on pkg=$targetPackage")
                    break
                }
                val todayMinutes = withContext(Dispatchers.IO) { reflectPauseTodayMinutes(app, targetPackage) }
                val stillInApp = withContext(Dispatchers.Main.immediate) {
                    if (lastForegroundPackage != targetPackage) {
                        Log.i(REFLECT_PAUSE_TAG, "left_app pkg=$targetPackage")
                        return@withContext false
                    }
                    val livePrefs = latestPreferences ?: return@withContext true
                    val env = app.protectionMonitor.environmentFlow.value
                    val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
                        protectionEnabled = livePrefs.protectionEnabled,
                        env = env,
                        isPaused = isProtectionTemporarilyPaused,
                        packageName = targetPackage,
                        systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
                    )
                    val overlays = overlayController
                    if (gate !is BlockingGateDecision.Enforce) {
                        Log.i(REFLECT_PAUSE_TAG, "skip_gate pkg=$targetPackage gate=$gate")
                    } else if (overlays == null) {
                        Log.w(REFLECT_PAUSE_TAG, "skip_no_overlay pkg=$targetPackage")
                    } else if (overlays.isFullScreenOverlayVisible()) {
                        Log.i(REFLECT_PAUSE_TAG, "skip_blocking_visible pkg=$targetPackage")
                    }
                    if (gate is BlockingGateDecision.Enforce && overlays != null && !overlays.isFullScreenOverlayVisible()) {
                        Log.i(REFLECT_PAUSE_TAG, "show pkg=$targetPackage style=${current.style}")
                        previousMessage = message
                        overlays.showReflectPause(
                            notice = ReflectPauseNotice(
                                packageName = targetPackage,
                                appLabel = displayName,
                                message = message,
                                minutes = current.minutes,
                                bottomCard = current.style == FocusToolsPolicy.REFLECT_PAUSE_STYLE_CARD,
                                language = livePrefs.language,
                                todayMinutes = todayMinutes,
                            ),
                            onStop = { performGlobalAction(GLOBAL_ACTION_HOME) },
                        )
                    }
                    true
                }
                if (!stillInApp) break
            }
        }
    }

    /** Minutes used in [packageName] today, or null when usage access is off. */
    private suspend fun reflectPauseTodayMinutes(app: FocusHarborApplication, packageName: String): Int? =
        runCatching {
            val nowMillis = System.currentTimeMillis()
            val summary = UsageStatsReader.readTodayAndYesterdayUsage(context = app, nowMillis = nowMillis).first
            if (summary.usageAccessGranted == true) {
                app.dailyUsageMeter.usedMinutesToday(packageName, nowMillis)
            } else {
                null
            }
        }.getOrNull()

    private fun maybeShowFocusToolInterruption(
        app: FocusHarborApplication,
        targetPackage: String,
        prefs: AppPreferencesEntity,
        env: ProtectionEnvironmentStatus,
    ): Boolean {
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate !is BlockingGateDecision.Enforce) return false

        val now = System.currentTimeMillis()
        val displayName = resolveAppLabel(
            app = app,
            packageName = targetPackage,
            fallback = latestTrackedAppsByPackage?.get(targetPackage)?.displayName,
        )
        val lockPhone = FocusToolsPolicy.parseLockPhone(prefs.lockphoneJson)
        val keepMeOutEntries = FocusToolsPolicy.parseKeepMeOut(prefs.keepMeOutJson)
        val timedBlock = when {
            FocusToolsPolicy.lockPhoneBlocks(
                lockPhone,
                targetPackage,
                now,
                LockPhoneAllowList.exemptPackages(this, app.appBlockRulesRepository.systemPackagesSnapshot()),
            ) -> RuntimeEnforcementAction.ShowTimedBlockCard(
                packageName = targetPackage,
                appLabel = displayName,
                source = TimedBlockSource.LOCK_PHONE,
                untilMillis = requireNotNull(lockPhone.until),
                remainingMinutes = kotlin.math.ceil((requireNotNull(lockPhone.until) - now).coerceAtLeast(0L) / 60_000.0)
                    .toInt().coerceAtLeast(1),
            )
            FocusToolsPolicy.activeKeepMeOutEntry(keepMeOutEntries, targetPackage, now) != null -> {
                val entry = requireNotNull(FocusToolsPolicy.activeKeepMeOutEntry(keepMeOutEntries, targetPackage, now))
                RuntimeEnforcementAction.ShowTimedBlockCard(
                    packageName = targetPackage,
                    appLabel = displayName,
                    source = TimedBlockSource.KEEP_ME_OUT,
                    untilMillis = entry.until,
                    remainingMinutes = kotlin.math.ceil((entry.until - now).coerceAtLeast(0L) / 60_000.0)
                        .toInt().coerceAtLeast(1),
                )
            }
            else -> null
        }
        if (timedBlock != null) {
            serviceScope?.launch { dispatchEnforcementAction(app, timedBlock) }
            return true
        }

        // The reminder belongs to the app opening. Dismissing it returns focus to the same app, which must not re-trigger it.
        if (honestyReminderShownPackage == targetPackage) return false
        val honesty = FocusToolsPolicy.parseHonestyReminder(prefs.honestyReminderJson)
        val opened = FocusToolsPolicy.recordHonestyAppOpen(honesty, targetPackage, displayName, now)
        val studyActive = app.studySessionController.state.value.isRunning
        val shouldShow = FocusToolsPolicy.honestyReminderShouldShow(opened, targetPackage, displayName, now, studyActive)
        val pauseSeconds = opened.seconds
        val updated = if (shouldShow) {
            FocusToolsPolicy.recordHonestyReminderShown(opened, targetPackage, now, pauseSeconds)
        } else {
            opened
        }
        if (updated != honesty) {
            serviceScope?.launch(Dispatchers.IO) {
                runCatching { app.appPreferencesRepository.updateHonestyReminderState(updated) }
            }
        }
        if (shouldShow) {
            honestyReminderShownPackage = targetPackage
            val todayKey = java.time.Instant.ofEpochMilli(now)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
            val isToday = updated.day == todayKey
            val pausesToday = if (isToday) updated.count else 0
            val opensToday = if (isToday) updated.dayOpens[targetPackage] ?: 0 else 0
            val action = RuntimeEnforcementAction.ShowHonestyReminder(
                packageName = targetPackage,
                appLabel = displayName,
                prompt = honesty.text,
                reflectionSeconds = pauseSeconds,
                pausesToday = pausesToday,
                opensToday = opensToday,
                overlayTheme = honesty.overlayTheme,
                afterPause = honesty.after,
            )
            // The card shows at once with the counts already in memory. The usage numbers come from a
            // UsageStatsManager query that can take seconds, so they are pushed into the card afterwards.
            // The action is dispatched only once, so the countdown and the Continue lock are not reset.
            serviceScope?.launch(Dispatchers.Main.immediate) { dispatchEnforcementAction(app, action) }
            serviceScope?.launch(Dispatchers.IO) {
                val usage = readHonestyUsage(app, targetPackage, now)
                withContext(Dispatchers.Main.immediate) {
                    val controller = overlayController
                    // Only fill in the numbers while this same reminder is still on screen.
                    if (controller != null &&
                        honestyReminderShownPackage == targetPackage &&
                        controller.isBlockingOverlayVisibleFor(targetPackage)
                    ) {
                        controller.setHonestyUsage(usage)
                    }
                }
            }
            return true
        }

        return false
    }

    /**
     * Today's usage for the Honesty card. Runs off the main thread. A failed read or ungranted access
     * returns "not tracked" (null numbers), never a fake zero.
     */
    private fun readHonestyUsage(
        app: FocusHarborApplication,
        packageName: String,
        nowMillis: Long,
    ): HonestyUsageNumbers {
        val notTracked = HonestyUsageNumbers(
            packageName = packageName,
            usageAccessGranted = false,
            appTodaySeconds = null,
            totalTodaySeconds = null,
        )
        return runCatching {
            val summary = UsageStatsReader.readTodayAndYesterdayUsage(context = app, nowMillis = nowMillis).first
            if (!summary.usageAccessGranted) return notTracked
            HonestyUsageNumbers(
                packageName = packageName,
                usageAccessGranted = true,
                appTodaySeconds = app.dailyUsageMeter.usedMinutesToday(packageName, nowMillis).toLong() * 60L,
                totalTodaySeconds = summary.todayScreenTimeSeconds,
            )
        }.getOrDefault(notTracked)
    }

    /** Counts scroll events only for explicitly selected apps; every Nth swipe starts a timed pause. */
    private fun maybeStartMindfulScrollPause(
        app: FocusHarborApplication,
        targetPackage: String,
        env: ProtectionEnvironmentStatus,
        prefs: AppPreferencesEntity,
    ): Boolean {
        if (!prefs.scrollDelayEnabled) return false
        val rule = latestTrackedAppsByPackage?.get(targetPackage) ?: return false
        if (!rule.isScrollDelayTarget) return false
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate !is BlockingGateDecision.Enforce) return false

        val now = SystemClock.elapsedRealtime()
        val last = mindfulScrollLastEventAtMs[targetPackage] ?: 0L
        if (now - last < MIN_MINDFUL_SCROLL_EVENT_GAP_MS) return false
        mindfulScrollLastEventAtMs[targetPackage] = now
        val nextCount = (mindfulScrollCounts[targetPackage] ?: 0) + 1
        val threshold = prefs.scrollDelayThreshold.coerceIn(1, 20)
        if (nextCount < threshold) {
            mindfulScrollCounts[targetPackage] = nextCount
            return false
        }
        mindfulScrollCounts[targetPackage] = 0
        val seconds = prefs.scrollDelayMinDurationSeconds.coerceIn(5, 180)
        val hardLock = app.attemptCounter.startHardLock(seconds)
        activeHardLockMeta = HardLockMeta(
            sourceLabel = MINDFUL_SCROLL_SOURCE,
        )
        lastLoggedKey = null
        serviceScope?.launch {
            dispatchEnforcementAction(
                app,
                RuntimeEnforcementAction.ShowHardLock(
                    remainingSeconds = hardLock.remainingSeconds,
                    untilElapsedRealtimeMs = hardLock.untilElapsedRealtimeMs,
                    sourceLabel = MINDFUL_SCROLL_SOURCE,
                ),
            )
        }
        return true
    }

    private fun enforceActiveHardLockIfNeeded(
        app: FocusHarborApplication,
        targetPackage: String,
        env: ProtectionEnvironmentStatus,
        prefs: AppPreferencesEntity,
    ): Boolean {
        val remainingSeconds = app.attemptCounter.hardLockRemainingSeconds()
        if (!RuntimeEnforcementPolicy.shouldProcessHardLock(
                remainingSeconds = remainingSeconds,
                hardLockMetadataPresent = activeHardLockMeta != null,
                hardLockOverlayVisible = overlayController?.isHardLockOverlayVisible() == true,
            )
        ) {
            // Do not let an idle Hard Lock check clear an unrelated App Blocker/Reels block card.
            return false
        }
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        val homes = launcherPackages.ifEmpty {
            resolveHomePackages().also { launcherPackages = it }
        }
        return when (
            RuntimeEnforcementPolicy.resolveHardLockDisposition(
                targetPackage = targetPackage,
                gate = gate,
                launcherPackages = homes,
                remainingSeconds = remainingSeconds,
            )
        ) {
            HardLockTargetDisposition.ABORT_HARD_LOCK_AND_CLEAR_OVERLAY -> {
                activeHardLockMeta = null
                overlayController?.clearAll()
                false
            }
            HardLockTargetDisposition.ALLOW_SYSTEM_EXEMPT_APP -> {
                // Standing exempt system apps (Dialer, Contacts, Messages, Camera) stay unobstructed
                // while preserving the active hard-lock countdown for non-exempt apps.
                overlayController?.clearAll()
                true
            }
            HardLockTargetDisposition.KEEP_OVERLAY_WITHOUT_HOME_ACTION,
            HardLockTargetDisposition.KEEP_AT_HOME_AND_SHOW_OVERLAY -> {
                val action = RuntimeEnforcementPolicy.resolveOngoingHardLockAction(
                    remainingSeconds = remainingSeconds,
                    hardLockMeta = activeHardLockMeta,
                ) ?: return false
                showHardLockOverlay(app, action)
                true
            }
            HardLockTargetDisposition.FORCE_HOME_AND_SHOW_OVERLAY -> {
                val action = RuntimeEnforcementPolicy.resolveOngoingHardLockAction(
                    remainingSeconds = remainingSeconds,
                    hardLockMeta = activeHardLockMeta,
                ) ?: return false
                // Accessibility events arrive many times a second while scrolling; repeating HOME for each one
                // makes the lock screen flicker. One request per interval is enough to leave the app.
                val nowMs = SystemClock.uptimeMillis()
                if (nowMs - lastHardLockHomeRequestMs >= HARD_LOCK_HOME_MIN_INTERVAL_MS) {
                    lastHardLockHomeRequestMs = nowMs
                    Log.i(HL_DEBUG_TAG, "hl_home_request target=$targetPackage uptimeMs=$nowMs")
                    requestHomeActionWithoutBlockingUi()
                }
                showHardLockOverlay(app, action)
                true
            }
        }
    }

    private var lastFacebookEventElapsedMs: Long = 0L

    @Volatile private var mainBeatMs = 0L
    @Volatile private var mainStallWatchRunning = false

    /**
     * Diagnostic only: a background thread posts a heartbeat to the main thread. When the heartbeat is more than
     * 1 s late, it logs the main thread's stack (tag FHMainStall) so the blocking call can be identified.
     */
    private fun startMainStallWatch() {
        if (mainStallWatchRunning) return
        mainStallWatchRunning = true
        val mainThread = android.os.Looper.getMainLooper().thread
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        Thread({
            var reportedForBeat = -1L
            while (mainStallWatchRunning) {
                handler.post { mainBeatMs = SystemClock.uptimeMillis() }
                val sleepStartMs = SystemClock.uptimeMillis()
                try {
                    Thread.sleep(500)
                } catch (e: InterruptedException) {
                    break
                }
                // Diagnostic only: how much later than 500 ms this watchdog thread woke up.
                // A large value means the whole process (or system) paused, not just the main thread.
                val sleepOvershoot = SystemClock.uptimeMillis() - sleepStartMs - 500
                val last = mainBeatMs
                val late = SystemClock.uptimeMillis() - last
                if (late > 1000 && last != reportedForBeat) {
                    reportedForBeat = last
                    val frames = mainThread.stackTrace.take(25).joinToString(" <- ") {
                        "${it.className}.${it.methodName}:${it.lineNumber}"
                    }
                    Log.w("FHMainStall", "late=${late}ms sleepOvershoot=${sleepOvershoot}ms stack=$frames")
                } else if (sleepOvershoot > 1000) {
                    Log.w("FHMainStall", "watchdog_overshoot=${sleepOvershoot}ms late=${late}ms")
                }
            }
        }, "FHMainStallWatch").apply { isDaemon = true }.start()
    }

    private var litePollJob: Job? = null
    private var litePollLastLabel: String? = null

    /**
     * Facebook Lite plays reels without emitting accessibility events, so re-check the open screen
     * every second while Lite is in front (stops when another app comes to front or after 10 minutes).
     */
    private fun startLitePlayingPoll(app: FocusHarborApplication, targetPackage: String) {
        if (litePollJob?.isActive == true) return
        litePollJob = serviceScope?.launch(Dispatchers.Main.immediate) {
            try {
                litePollLoop(app, targetPackage)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("FHEvent", "lite_poll_error", t)
            }
        }
    }

    private suspend fun litePollLoop(app: FocusHarborApplication, targetPackage: String) {
        run {
            val deadline = SystemClock.elapsedRealtime() + LITE_POLL_MAX_MS
            while (SystemClock.elapsedRealtime() < deadline) {
                delay(LITE_POLL_INTERVAL_MS)
                val root = runCatching { rootInActiveWindow }.getOrNull() ?: break
                if (root.packageName?.toString() != targetPackage) break
                val prefs = latestPreferences ?: break
                val env = app.protectionMonitor.environmentFlow.value
                @Suppress("DEPRECATION")
                val synthetic = AccessibilityEvent.obtain()
                synthetic.eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                synthetic.packageName = targetPackage
                try {
                    val diagSnapshot = AccessibilityNodeExtractor.extract(
                        event = synthetic,
                        root = root,
                        targetPackage = targetPackage,
                    )
                    val diagOutcome = AccessibilitySurfaceDetector.inspectWithGuard(
                        snapshot = diagSnapshot,
                        protectionEnabled = prefs.protectionEnabled,
                        env = env,
                        toggles = ReelsShortsConfigParser.parseToggles(prefs.reelsShortsToggles),
                    )
                    val diagLabel = diagOutcome::class.simpleName ?: "unknown"
                    if (diagLabel != litePollLastLabel) {
                        litePollLastLabel = diagLabel
                        Toast.makeText(this@FocusAccessibilityService, "FH Lite: $diagLabel", Toast.LENGTH_SHORT).show()
                    }
                    inspectReelsAndShortsSurface(
                        event = synthetic,
                        targetPackage = targetPackage,
                        app = app,
                        env = env,
                        prefs = prefs,
                    )
                } finally {
                    @Suppress("DEPRECATION")
                    synthetic.recycle()
                }
            }
        }
    }

    private fun inspectReelsAndShortsSurface(
        event: AccessibilityEvent,
        targetPackage: String,
        app: FocusHarborApplication,
        env: ProtectionEnvironmentStatus,
        prefs: AppPreferencesEntity,
    ) {
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate is BlockingGateDecision.NoOp) {
            // Fail-safe no-op whenever permission is revoked, service is disconnected, or Protection is off.
            if (com.focusharbor.BuildConfig.DEBUG && targetPackage == "com.facebook.lite") Log.i("FHLiteDebug", "gate_noop reason=${gate.reason}")
            if (com.focusharbor.BuildConfig.DEBUG && targetPackage == "com.facebook.katana") Log.i("FHFbDebug", "gate_noop reason=${gate.reason}")
            lastLoggedKey = null
            if (gate.reason != BlockingNoOpReason.SYSTEM_APP_EXEMPT) {
                overlayController?.clearAll()
            }
            return
        }

        if (overlayController?.isBlockingOverlayVisibleFor(targetPackage) == true) {
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val nowMs = SystemClock.elapsedRealtime()
            // Facebook content events arrive in bursts and each inspection makes several binder calls, so Facebook
            // gets a longer throttle. The trailing inspect still checks the final state after the burst.
            val contentThrottleMs = if (targetPackage == FACEBOOK_PACKAGE_NAME) {
                FACEBOOK_CONTENT_EVENT_THROTTLE_MS
            } else {
                CONTENT_EVENT_THROTTLE_MS
            }
            if (nowMs - lastContentInspectAtMs < contentThrottleMs) {
                if (targetPackage == FACEBOOK_PACKAGE_NAME) scheduleFacebookTrailingInspect(app, targetPackage)
                return
            }
            lastContentInspectAtMs = nowMs
        }

        val snapshot = runCatching {
            AccessibilityNodeExtractor.extract(
                event = event,
                root = rootInActiveWindow,
                targetPackage = targetPackage,
            )
        }.getOrNull() ?: run {
            Log.i("FHEvent", "no_snapshot pkg=$targetPackage")
            return
        }

        val toggles = ReelsShortsConfigParser.parseToggles(prefs.reelsShortsToggles)
        if (targetPackage == "com.facebook.lite") {
            val liteOutcome = AccessibilitySurfaceDetector.inspectWithGuard(
                snapshot = snapshot,
                protectionEnabled = prefs.protectionEnabled,
                env = env,
                toggles = toggles,
            )
            val videoView = snapshot.nodes.any { it.viewIdResourceName?.contains(":id/video_view") == true }
            val seekBar = snapshot.nodes.any { it.className?.contains("SeekBar") == true }
            Log.i(
                "FHLiteDebug",
                "event=${event.eventType} nodes=${snapshot.nodes.size} videoView=$videoView seekBar=$seekBar outcome=${liteOutcome::class.simpleName}",
            )
        }
        when (
            val outcome = AccessibilitySurfaceDetector.inspectWithGuard(
                snapshot = snapshot,
                protectionEnabled = prefs.protectionEnabled,
                env = env,
                toggles = toggles,
            )
        ) {
            is AccessibilityInspectionOutcome.Detected -> {
                val detected = outcome.result
                if (detected.surface == DetectedSurface.TIKTOK_FULL) {
                    // TikTok never opens while protection is on. This skips the attempt cards entirely.
                    redirectTikTokToHome(targetPackage)
                    return
                }
                val logKey = "${targetPackage}:${detected.surface.shortFormSubType}:${detected.blockEnabled}"
                if (logKey != lastLoggedKey) {
                    lastLoggedKey = logKey
                    Log.d(
                        TAG,
                        "Detected surface=${detected.surface.shortFormSubType} " +
                            "app=${detected.surface.platform.appId} " +
                            "pkg=$targetPackage " +
                            "blockEnabled=${detected.blockEnabled} " +
                            "countsTowardLock=${detected.surface.countsTowardLock} " +
                            "reason=${detected.reason}",
                    )
                    if (detected.blockEnabled) {
                        serviceScope?.launch {
                            val decision = app.attemptCounter.onSurfaceDetected(
                                packageName = targetPackage,
                                surface = detected.surface,
                                blockEnabled = true,
                                reason = detected.reason,
                                protectionEnabled = prefs.protectionEnabled,
                                bypassActive = isReelsShortsBypassActive,
                            )
                            Log.d(TAG, AttemptCounter.formatLogLine(decision))
                            if (decision is AttemptDecision.HardLockRequest) {
                                activeHardLockMeta = HardLockMeta(
                                    sourceLabel = decision.sourceLabel,
                                )
                            }
                            val currentPrefs = latestPreferences ?: prefs
                            val currentEnv = app.protectionMonitor.environmentFlow.value
                            val currentGate = AccessibilityBlockingGuard.evaluateBlockingGate(
                                protectionEnabled = currentPrefs.protectionEnabled,
                                env = currentEnv,
                                isPaused = isProtectionTemporarilyPaused,
                                packageName = targetPackage,
                                systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
                            )
                            if (currentGate !is BlockingGateDecision.Enforce) {
                                return@launch
                            }
                            val action = RuntimeEnforcementPolicy.resolveReelsAction(
                                decision = decision,
                                appLabel = resolveAppLabel(app = app, packageName = targetPackage),
                                hardLockMeta = activeHardLockMeta,
                            )
                            if (action is RuntimeEnforcementAction.ShowReelsBlockCard &&
                                action.surface != DetectedSurface.YOUTUBE_COMMENTS
                            ) {
                                // Reels/Shorts no longer show a banner on any app: a short message appears and the user is sent back.
                                withContext(Dispatchers.Main.immediate) { redirectFacebookReelToHome(targetPackage, app) }
                                return@launch
                            }
                            dispatchEnforcementAction(
                                app = app,
                                action = action,
                            )
                        }
                    }
                }
            }
            is AccessibilityInspectionOutcome.NoMatch -> {
                lastLoggedKey = null
            }
            is AccessibilityInspectionOutcome.Ignored -> {
                lastLoggedKey = null
            }
        }
    }

    private var lastTikTokRedirectMs: Long = 0L

    /** TikTok is fully blocked: the user is sent home right away with a short message. */
    private fun redirectTikTokToHome(packageName: String) {
        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastTikTokRedirectMs < FACEBOOK_REEL_REDIRECT_COOLDOWN_MS) return
        lastTikTokRedirectMs = nowMs
        Log.i(APP_BLOCK_TAG, "tiktok_full_home pkg=$packageName")
        Toast.makeText(this, R.string.enforce_tiktok_paused_body, Toast.LENGTH_SHORT).show()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private var lastFacebookReelRedirectMs: Long = 0L

    private fun redirectFacebookReelToHome(packageName: String, app: FocusHarborApplication) {
        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastFacebookReelRedirectMs < FACEBOOK_REEL_REDIRECT_COOLDOWN_MS) return
        lastFacebookReelRedirectMs = nowMs
        Toast.makeText(this, R.string.fb_reel_redirect_toast, Toast.LENGTH_SHORT).show()
        performFacebookReelExit()
        if (packageName == FACEBOOK_PACKAGE_NAME) scheduleFacebookReelVerify(app)
    }

    private fun performFacebookReelExit() {
        val homeTab = findNodeByDescriptionPrefix(rootInActiveWindow, "Home, tab")
        if (homeTab != null) {
            homeTab.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            // Home tab is not visible (for example, full-screen reel): step back inside Facebook instead of leaving to the phone home.
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    /** A tap or Back can be ignored mid-transition, so check again and retry a few times while the reel is still on screen. */
    private fun scheduleFacebookReelVerify(app: FocusHarborApplication) {
        serviceScope?.launch(Dispatchers.Main.immediate) {
            repeat(FACEBOOK_REEL_VERIFY_MAX_TRIES) {
                delay(FACEBOOK_REEL_VERIFY_DELAY_MS)
                val root = runCatching { rootInActiveWindow }.getOrNull() ?: return@launch
                if (root.packageName?.toString() != FACEBOOK_PACKAGE_NAME) return@launch
                if (!isFacebookReelStillPlaying(app, root)) return@launch
                performFacebookReelExit()
            }
        }
    }

    private fun isFacebookReelStillPlaying(app: FocusHarborApplication, root: AccessibilityNodeInfo): Boolean {
        val prefs = latestPreferences ?: return false
        val env = app.protectionMonitor.environmentFlow.value
        @Suppress("DEPRECATION")
        val synthetic = AccessibilityEvent.obtain()
        synthetic.eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        synthetic.packageName = FACEBOOK_PACKAGE_NAME
        return try {
            val snapshot = AccessibilityNodeExtractor.extract(
                event = synthetic,
                root = root,
                targetPackage = FACEBOOK_PACKAGE_NAME,
            )
            AccessibilitySurfaceDetector.inspectWithGuard(
                snapshot = snapshot,
                protectionEnabled = prefs.protectionEnabled,
                env = env,
                toggles = ReelsShortsConfigParser.parseToggles(prefs.reelsShortsToggles),
            ) is AccessibilityInspectionOutcome.Detected
        } finally {
            @Suppress("DEPRECATION")
            synthetic.recycle()
        }
    }

    private var facebookTrailingJob: Job? = null

    /** Throttled content events can drop the final screen state, so inspect once more after the throttle window. */
    private fun scheduleFacebookTrailingInspect(app: FocusHarborApplication, targetPackage: String) {
        facebookTrailingJob?.cancel()
        facebookTrailingJob = serviceScope?.launch(Dispatchers.Main.immediate) {
            delay(FACEBOOK_CONTENT_EVENT_THROTTLE_MS + FACEBOOK_TRAILING_EXTRA_MS)
            val root = runCatching { rootInActiveWindow }.getOrNull() ?: return@launch
            if (root.packageName?.toString() != targetPackage) return@launch
            val prefs = latestPreferences ?: return@launch
            val env = app.protectionMonitor.environmentFlow.value
            @Suppress("DEPRECATION")
            val synthetic = AccessibilityEvent.obtain()
            synthetic.eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            synthetic.packageName = targetPackage
            try {
                inspectReelsAndShortsSurface(
                    event = synthetic,
                    targetPackage = targetPackage,
                    app = app,
                    env = env,
                    prefs = prefs,
                )
            } finally {
                @Suppress("DEPRECATION")
                synthetic.recycle()
            }
        }
    }

    private fun findNodeByDescriptionPrefix(node: AccessibilityNodeInfo?, prefix: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.contentDescription?.toString()?.startsWith(prefix, ignoreCase = true) == true) return node
        for (index in 0 until node.childCount) {
            val found = findNodeByDescriptionPrefix(node.getChild(index), prefix)
            if (found != null) return found
        }
        return null
    }

    private fun recomputeActiveProfileUnion(app: FocusHarborApplication): Set<String> {
        val now = LocalDateTime.now()
        val active = ActiveProfilePolicy.activeSchedules(
            schedules = latestSchedules,
            dateTime = now,
            bypassedProfileIds = latestFocusProfileBypassIds,
        )
        val union = ActiveProfilePolicy.blockedPackageUnion(
            activeSchedules = active,
            whitelistedPackages = latestWhitelistedPackages,
            systemPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        _activeProfilePackages.value = union
        return union
    }

    private fun recomputeActiveProfilesAndScheduleBoundary(app: FocusHarborApplication) {
        recomputeActiveProfileUnion(app)
        profileBoundaryJob?.cancel()
        val now = LocalDateTime.now()
        val next = ActiveProfilePolicy.nextBoundary(now, latestSchedules) ?: return
        val delayMs = Duration.between(now, next).toMillis().coerceAtLeast(1L)
        profileBoundaryJob = serviceScope?.launch {
            delay(delayMs)
            recomputeActiveProfilesAndScheduleBoundary(app)
            reconcileActiveOverlays(app)
            val prefs = latestPreferences
            val target = lastForegroundPackage
            if (prefs?.protectionEnabled == true && !isProtectionTemporarilyPaused && !target.isNullOrBlank()) {
                evaluateAppBlockerOnTransition(
                    app = app,
                    targetPackage = target,
                    protectionEnabled = prefs.protectionEnabled,
                    env = app.protectionMonitor.environmentFlow.value,
                )
            }
        }
    }

    private data class EvaluatedAppBlockerState(
        val rule: TrackedAppEntity?,
        val usedMinutes: Int,
        val blockingSchedule: ScheduleEntity?,
        val now: LocalDateTime,
        val decision: AppBlockDecision,
        val systemPackages: Set<String>,
    )

    private suspend fun evaluateAppBlockerState(
        app: FocusHarborApplication,
        targetPackage: String,
        systemPackages: Set<String> = app.appBlockRulesRepository.systemPackagesSnapshot(),
    ): EvaluatedAppBlockerState {
        val isTikTok = targetPackage in AccessibilitySurfaceDetector.TIKTOK_PACKAGES
        val cachedRules = latestTrackedAppsByPackage
        val rule = when {
            isTikTok -> null
            cachedRules == null -> app.appBlockRulesRepository.getRule(targetPackage)
            else -> cachedRules[targetPackage] ?: app.appBlockRulesRepository.getRule(targetPackage)
        }
        val usedMinutes = if (rule?.blockMode == AppBlockRulesRepository.BLOCK_MODE_TIME_LIMIT) {
            app.dailyUsageMeter.usedMinutesToday(targetPackage)
        } else {
            0
        }
        val perAppDecision = if (isTikTok) {
            AppBlockDecision.None
        } else {
            AppBlockPolicy.evaluate(
                rule = rule,
                usedMinutesToday = usedMinutes,
                tempUnlocked = targetPackage in latestTemporaryUnlockPackages,
            )
        }
        val now = LocalDateTime.now()
        val blockingSchedule = ActiveProfilePolicy.findBlockingSchedule(
            packageName = targetPackage,
            schedules = latestSchedules,
            dateTime = now,
            whitelistedPackages = latestWhitelistedPackages,
            systemPackages = systemPackages,
            bypassedProfileIds = latestFocusProfileBypassIds,
        )
        val finalDecision = AppBlockPolicy.applyFocusProfileBlock(
            appBlockDecision = perAppDecision,
            focusProfileBlocksPackage = blockingSchedule != null,
        )
        return EvaluatedAppBlockerState(
            rule = rule,
            usedMinutes = usedMinutes,
            blockingSchedule = blockingSchedule,
            now = now,
            decision = finalDecision,
            systemPackages = systemPackages,
        )
    }

    private suspend fun reconcileActiveOverlays(
        app: FocusHarborApplication,
        envOverride: ProtectionEnvironmentStatus? = null,
        prefsOverride: AppPreferencesEntity? = null,
    ) {
        val controller = overlayController ?: return
        val env = envOverride ?: app.protectionMonitor.environmentFlow.value
        val prefs = prefsOverride ?: latestPreferences
        val systemPackages = app.appBlockRulesRepository.systemPackagesSnapshot()

        val warningAction = controller.currentWarningAction()
        if (warningAction != null) {
            val warningGate = AccessibilityBlockingGuard.evaluateBlockingGate(
                protectionEnabled = prefs?.protectionEnabled == true,
                env = env,
                isPaused = isProtectionTemporarilyPaused,
                packageName = warningAction.packageName,
                systemExemptPackages = systemPackages,
            )
            if (warningGate !is BlockingGateDecision.Enforce) {
                controller.dismissWarning()
                warningDeduplicator.clearPackage(warningAction.packageName)
            } else {
                val evaluated = evaluateAppBlockerState(app, warningAction.packageName, systemPackages)
                if (evaluated.decision !is AppBlockDecision.Warning) {
                    controller.dismissWarning()
                }
            }
        }

        val blockingAction = controller.currentBlockingAction() ?: return
        val targetPackage = when (blockingAction) {
            is RuntimeEnforcementAction.ShowAppBlockCard -> blockingAction.packageName
            is RuntimeEnforcementAction.ShowTimedBlockCard -> blockingAction.packageName
            is RuntimeEnforcementAction.ShowHonestyReminder -> blockingAction.packageName
            is RuntimeEnforcementAction.ShowReelsBlockCard -> blockingAction.packageName
            is RuntimeEnforcementAction.ShowHardLock -> lastForegroundPackage
            else -> null
        }
        val blockingGate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs?.protectionEnabled == true,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = systemPackages,
        )
        val appDecision = if (blockingAction is RuntimeEnforcementAction.ShowAppBlockCard &&
            blockingGate is BlockingGateDecision.Enforce
        ) {
            evaluateAppBlockerState(app, blockingAction.packageName, systemPackages).decision
        } else {
            null
        }
        val toggles = prefs?.reelsShortsToggles?.let { ReelsShortsConfigParser.parseToggles(it) }
        val nowMillis = System.currentTimeMillis()
        val timedBlockActive = when (blockingAction) {
            is RuntimeEnforcementAction.ShowTimedBlockCard -> {
                val currentPrefs = prefs
                if (currentPrefs == null) false else when (blockingAction.source) {
                    TimedBlockSource.LOCK_PHONE -> FocusToolsPolicy.lockPhoneBlocks(
                        FocusToolsPolicy.parseLockPhone(currentPrefs.lockphoneJson),
                        blockingAction.packageName,
                        nowMillis,
                        LockPhoneAllowList.exemptPackages(this, systemPackages),
                    )
                    TimedBlockSource.KEEP_ME_OUT -> FocusToolsPolicy.activeKeepMeOutEntry(
                        FocusToolsPolicy.parseKeepMeOut(currentPrefs.keepMeOutJson),
                        blockingAction.packageName,
                        nowMillis,
                    ) != null
                }
            }
            else -> null
        }
        val honestyReminderActive = when (blockingAction) {
            is RuntimeEnforcementAction.ShowHonestyReminder -> {
                val state = prefs?.let { FocusToolsPolicy.parseHonestyReminder(it.honestyReminderJson) }
                state?.on == true && FocusToolsPolicy.matchesAppIdentifier(
                    identifiers = state.apps,
                    packageName = blockingAction.packageName,
                    displayName = blockingAction.appLabel,
                )
            }
            else -> null
        }
        when (
            RuntimeEnforcementPolicy.reconcileBlockingOverlay(
                currentAction = blockingAction,
                gate = blockingGate,
                reelsShortsBypassActive = isReelsShortsBypassActive,
                reelsToggles = toggles,
                appBlockerDecision = appDecision,
                timedBlockActive = timedBlockActive,
                honestyReminderActive = honestyReminderActive,
                hardLockRemainingSeconds = app.attemptCounter.hardLockRemainingSeconds(),
            )
        ) {
            ActiveOverlayReconcileResult.KEEP -> Unit
            ActiveOverlayReconcileResult.DISMISS_BLOCK_CARD -> {
                lastLoggedKey = null
                controller.dismissBlockingOverlay()
            }
            ActiveOverlayReconcileResult.DISMISS_VISUAL_ONLY -> {
                controller.dismissBlockingOverlay()
            }
            ActiveOverlayReconcileResult.CLEAR_ALL_AND_RESET_HARD_LOCK -> {
                activeHardLockMeta = null
                lastLoggedKey = null
                controller.clearAll()
            }
        }
    }

    private fun collectLauncherClickLabels(event: AccessibilityEvent): List<String> {
        val labels = linkedSetOf<String>()
        fun addLabel(value: CharSequence?) {
            val label = value?.toString()?.trim().orEmpty()
            if (label.isNotEmpty()) labels += label
        }

        event.text.forEach(::addLabel)
        addLabel(event.contentDescription)

        var node = runCatching { event.source }.getOrNull()
        var depth = 0
        while (node != null && depth < 5) {
            val current = node ?: break
            addLabel(current.text)
            addLabel(current.contentDescription)
            val parent = runCatching { current.parent }.getOrNull()
            runCatching { current.recycle() }
            node = parent
            depth++
        }
        runCatching { node?.recycle() }
        return labels.toList()
    }

    private fun resolveFullBlockActionFromLauncherClick(
        event: AccessibilityEvent,
        clickedLabels: List<String>,
    ): RuntimeEnforcementAction.ShowAppBlockCard? {
        val sourcePackage = event.packageName?.toString() ?: return null
        if (sourcePackage !in launcherPackages && !sourcePackage.contains("launcher", ignoreCase = true)) return null
        if (clickedLabels.isEmpty()) return null

        val candidates = latestTrackedAppsByPackage?.values.orEmpty().filter { candidate ->
            candidate.blockMode == AppBlockRulesRepository.BLOCK_MODE_FULL_BLOCK &&
                candidate.category != AppBlockRulesRepository.CATEGORY_SYSTEM &&
                candidate.packageName !in latestTemporaryUnlockPackages &&
                candidate.displayName.isNotBlank()
        }
        val exactRule = candidates.firstOrNull { candidate ->
            val name = candidate.displayName.trim()
            clickedLabels.any { label -> label.equals(name, ignoreCase = true) }
        }
        val rule = exactRule ?: candidates
            .filter { candidate ->
                val name = candidate.displayName.trim()
                clickedLabels.any { label -> label.contains(name, ignoreCase = true) }
            }
            .maxByOrNull { it.displayName.trim().length }
            ?: return null

        return RuntimeEnforcementAction.ShowAppBlockCard(
            packageName = rule.packageName,
            appLabel = rule.displayName.ifBlank { rule.packageName },
            reason = AppBlockReason.FULL_BLOCK,
        )
    }

    private fun evaluateAppBlockerOnTransition(
        app: FocusHarborApplication,
        targetPackage: String,
        protectionEnabled: Boolean,
        env: ProtectionEnvironmentStatus,
    ) {
        val transitionStartedAt = SystemClock.uptimeMillis()
        Log.i(
            OVERLAY_PROBE_TAG,
            "block_eval_start pkg=$targetPackage rulesReady=${latestTrackedAppsByPackage != null} " +
                "uptimeMs=$transitionStartedAt",
        )
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate is BlockingGateDecision.NoOp) {
            overlayController?.clearAll()
            return
        }

        // Full-block rules are already in the service's tracked-app cache. Show their card directly
        // from the foreground transition instead of waiting for a Room lookup on the IO dispatcher.
        val cachedRule = latestTrackedAppsByPackage?.get(targetPackage)
        Log.i(
            OVERLAY_PROBE_TAG,
            "block_cache_lookup pkg=$targetPackage rulePresent=${cachedRule != null} " +
                "mode=${cachedRule?.blockMode} category=${cachedRule?.category} " +
                "elapsedSinceTransitionMs=${SystemClock.uptimeMillis() - transitionStartedAt}",
        )
        if (
            cachedRule != null &&
            cachedRule.category != AppBlockRulesRepository.CATEGORY_SYSTEM &&
            cachedRule.blockMode == AppBlockRulesRepository.BLOCK_MODE_FULL_BLOCK &&
            targetPackage !in latestTemporaryUnlockPackages &&
            targetPackage !in AccessibilitySurfaceDetector.TIKTOK_PACKAGES
        ) {
            val action = RuntimeEnforcementAction.ShowAppBlockCard(
                packageName = targetPackage,
                appLabel = cachedRule.displayName.takeIf { it.isNotBlank() } ?: targetPackage,
                reason = AppBlockReason.FULL_BLOCK,
            )
            Log.d(
                APP_BLOCK_TAG,
                "fast_cached_full_block pkg=$targetPackage uptimeMs=${SystemClock.uptimeMillis()}",
            )
            Log.i(
                OVERLAY_PROBE_TAG,
                "block_cache_hit pkg=$targetPackage elapsedSinceTransitionMs=${SystemClock.uptimeMillis() - transitionStartedAt}",
            )
            serviceScope?.launch(Dispatchers.Main.immediate) {
                if (lastForegroundPackage == targetPackage) {
                    dispatchEnforcementAction(app = app, action = action)
                }
            }
            return
        }

        serviceScope?.launch {
            val stateLookupStartedAt = SystemClock.uptimeMillis()
            val evaluated = evaluateAppBlockerState(
                app = app,
                targetPackage = targetPackage,
            )
            Log.i(
                OVERLAY_PROBE_TAG,
                "block_state_lookup_done pkg=$targetPackage elapsedMs=${SystemClock.uptimeMillis() - stateLookupStartedAt} " +
                    "elapsedSinceTransitionMs=${SystemClock.uptimeMillis() - transitionStartedAt}",
            )
            val rule = evaluated.rule
            val finalDecision = evaluated.decision
            if (finalDecision !is AppBlockDecision.None || (rule != null && rule.blockMode != AppBlockRulesRepository.BLOCK_MODE_NONE)) {
                Log.d(
                    APP_BLOCK_TAG,
                    "pkg=$targetPackage mode=${rule?.blockMode} usedMin=${evaluated.usedMinutes} decision=$finalDecision",
                )
            }

            if (lastForegroundPackage != targetPackage) {
                return@launch
            }
            val currentPrefs = latestPreferences
            val currentEnv = app.protectionMonitor.environmentFlow.value
            val currentGate = AccessibilityBlockingGuard.evaluateBlockingGate(
                protectionEnabled = currentPrefs?.protectionEnabled == true,
                env = currentEnv,
                isPaused = isProtectionTemporarilyPaused,
                packageName = targetPackage,
                systemExemptPackages = evaluated.systemPackages,
            )
            if (currentGate !is BlockingGateDecision.Enforce) {
                return@launch
            }

            val action = RuntimeEnforcementPolicy.resolveAppBlockerAction(
                packageName = targetPackage,
                appLabel = resolveAppLabel(app = app, packageName = targetPackage, fallback = rule?.displayName),
                decision = finalDecision,
                rule = rule,
                usedMinutesToday = evaluated.usedMinutes,
                blockingSchedule = evaluated.blockingSchedule,
                now = evaluated.now,
                is24Hour = DateFormat.is24HourFormat(this@FocusAccessibilityService),
                warningDeduplicator = warningDeduplicator,
            )
            dispatchEnforcementAction(
                app = app,
                action = action,
            )
        }
    }

    private suspend fun dispatchEnforcementAction(
        app: FocusHarborApplication,
        action: RuntimeEnforcementAction,
    ) = withContext(Dispatchers.Main.immediate) {
        if (action is RuntimeEnforcementAction.None) return@withContext

        val prefs = latestPreferences ?: return@withContext
        val env = app.protectionMonitor.environmentFlow.value
        val targetPackage = when (action) {
            is RuntimeEnforcementAction.ShowWarningBanner -> action.packageName
            is RuntimeEnforcementAction.ShowAppBlockCard -> action.packageName
            is RuntimeEnforcementAction.ShowTimedBlockCard -> action.packageName
            is RuntimeEnforcementAction.ShowHonestyReminder -> action.packageName
            is RuntimeEnforcementAction.ShowReelsBlockCard -> action.packageName
            is RuntimeEnforcementAction.ShowHardLock -> null
            RuntimeEnforcementAction.None -> null
        }
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate !is BlockingGateDecision.Enforce) {
            overlayController?.clearAll()
            return@withContext
        }

        when (action) {
            RuntimeEnforcementAction.None -> Unit
            is RuntimeEnforcementAction.ShowWarningBanner -> {
                overlayController?.showWarning(action)
            }
            is RuntimeEnforcementAction.ShowAppBlockCard,
            is RuntimeEnforcementAction.ShowTimedBlockCard,
            is RuntimeEnforcementAction.ShowHonestyReminder,
            is RuntimeEnforcementAction.ShowReelsBlockCard -> {
                overlayController?.showBlockCard(
                    action = action,
                    onGotIt = { dismissedAction ->
                        if (RuntimeEnforcementPolicy.shouldExitAppForAction(dismissedAction)) {
                            lastLoggedKey = null
                            if (targetPackage != null && lastForegroundPackage == targetPackage) {
                                lastForegroundPackage = null
                            }
                            requestHomeActionWithoutBlockingUi()
                        }
                    },
                    onBypassPin = { payload ->
                        lastLoggedKey = null
                        if (targetPackage != null && lastForegroundPackage == targetPackage) {
                            lastForegroundPackage = null
                        }
                        launchAllowanceHandoff(payload)
                    },
                    onContinue = { continuedAction ->
                        if (continuedAction is RuntimeEnforcementAction.ShowHonestyReminder) {
                            lastLoggedKey = null
                            serviceScope?.launch(Dispatchers.IO) {
                                runCatching {
                                    val current = FocusToolsPolicy.parseHonestyReminder(
                                        app.appPreferencesRepository.getSnapshot().honestyReminderJson,
                                    )
                                    app.appPreferencesRepository.updateHonestyReminderState(
                                        FocusToolsPolicy.recordHonestyPauseCompleted(current, System.currentTimeMillis()),
                                    )
                                }
                            }
                        }
                    },
                )
                if (action is RuntimeEnforcementAction.ShowTimedBlockCard) {
                    scheduleTimedBlockExpiry(app, action)
                } else {
                    timedBlockExpiryJob?.cancel()
                    timedBlockExpiryJob = null
                }
            }
            is RuntimeEnforcementAction.ShowHardLock -> {
                showHardLockOverlay(app, action)
            }
        }

        // Keep an App Block card directly over the blocked app. Sending Home at the same time
        // can make some OEMs postpone that accessibility overlay until the launcher transition
        // finishes; the card already blocks input, and Got it still sends the user Home.
        val shouldSendHomeImmediately =
            RuntimeEnforcementPolicy.shouldExitAppForAction(action) &&
                action !is RuntimeEnforcementAction.ShowAppBlockCard &&
                action !is RuntimeEnforcementAction.ShowTimedBlockCard &&
                action !is RuntimeEnforcementAction.ShowHonestyReminder
        if (shouldSendHomeImmediately) {
            requestHomeActionWithoutBlockingUi()
        }
    }

    private fun scheduleTimedBlockExpiry(
        app: FocusHarborApplication,
        action: RuntimeEnforcementAction.ShowTimedBlockCard,
    ) {
        timedBlockExpiryJob?.cancel()
        timedBlockExpiryJob = serviceScope?.launch {
            val remainingMs = (action.untilMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remainingMs > 0L) delay(remainingMs)
            // The user may have dismissed this card or another enforcement card may have replaced it.
            // Only reconcile the exact timed block that was scheduled; this drops its overlay at expiry.
            if (overlayController?.currentBlockingAction() == action) {
                reconcileActiveOverlays(app)
            }
            timedBlockExpiryJob = null
        }
    }

    private fun requestHomeActionWithoutBlockingUi() {
        serviceScope?.launch(Dispatchers.IO) {
            val threadName = Thread.currentThread().name
            val startedAt = SystemClock.uptimeMillis()
            Log.d(APP_BLOCK_TAG, "home_action_start thread=$threadName uptimeMs=$startedAt")
            val succeeded = runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }.getOrDefault(false)
            Log.d(
                APP_BLOCK_TAG,
                "home_action_return succeeded=$succeeded " +
                    "elapsedMs=${SystemClock.uptimeMillis() - startedAt} thread=$threadName",
            )
        }
    }

    private fun showHardLockOverlay(
        app: FocusHarborApplication,
        action: RuntimeEnforcementAction.ShowHardLock,
    ) {
        overlayController?.showHardLock(
            initialAction = action,
            remainingSecondsProvider = { app.attemptCounter.hardLockRemainingSeconds() },
            canContinueHardLock = {
                val p = latestPreferences
                val env = app.protectionMonitor.environmentFlow.value
                _isConnected.value &&
                    AccessibilityBlockingGuard.canEnforceBlocking(
                        protectionEnabled = p?.protectionEnabled == true,
                        env = env,
                        isPaused = isProtectionTemporarilyPaused,
                    )
            },
            onHardLockExpired = {
                activeHardLockMeta = null
                lastLoggedKey = null
                lastForegroundPackage = null
                requestHomeActionWithoutBlockingUi()
            },
        )
    }

    private fun launchAllowanceHandoff(payload: AllowanceHandoffPayload) {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = RuntimeEnforcementPolicy.ACTION_OPEN_ALLOWANCE_FROM_BLOCK
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
            putExtra(RuntimeEnforcementPolicy.EXTRA_ALLOWANCE_SOURCE_ACTION, payload.sourceAction)
            putExtra(RuntimeEnforcementPolicy.EXTRA_ALLOWANCE_SCOPE, payload.scopeDescription)
            payload.targetPackageName?.let {
                putExtra(RuntimeEnforcementPolicy.EXTRA_ALLOWANCE_TARGET_PACKAGE, it)
            }
            payload.targetId?.let {
                putExtra(RuntimeEnforcementPolicy.EXTRA_ALLOWANCE_TARGET_ID, it)
            }
        }
        runCatching { startActivity(intent) }
    }

    private fun resolveAppLabel(
        app: FocusHarborApplication,
        packageName: String,
        fallback: String? = null,
    ): String {
        val cached = app.installedAppsCatalog.snapshot.value?.allInstalledLabels?.get(packageName)
        if (!cached.isNullOrBlank()) return cached

        val resolved = runCatching {
            val info = packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L),
            )
            packageManager.getApplicationLabel(info).toString().trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return resolved ?: fallback?.takeIf { it.isNotBlank() } ?: packageName
    }

    private fun resolveHomePackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val infos = runCatching {
            packageManager.queryIntentActivities(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        }.getOrDefault(emptyList())
        return infos.mapNotNullTo(linkedSetOf()) { it.activityInfo?.packageName?.takeIf { pkg -> pkg.isNotBlank() } }
    }

    private fun inspectBrowserUrlBar(
        event: AccessibilityEvent,
        targetPackage: String,
        app: FocusHarborApplication,
        env: ProtectionEnvironmentStatus,
        prefs: AppPreferencesEntity,
    ) {
        val gate = AccessibilityBlockingGuard.evaluateBlockingGate(
            protectionEnabled = prefs.protectionEnabled,
            env = env,
            isPaused = isProtectionTemporarilyPaused,
            packageName = targetPackage,
            systemExemptPackages = app.appBlockRulesRepository.systemPackagesSnapshot(),
        )
        if (gate !is BlockingGateDecision.Enforce) {
            lastLoggedBlockedUrl = null
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastBrowserInspectAtMs < CONTENT_EVENT_THROTTLE_MS) {
                return
            }
            lastBrowserInspectAtMs = nowMs
        }

        val blockedDomains = latestBlockedDomains
        if (blockedDomains.isEmpty()) return

        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val match = extractBrowserUrlBar(root) ?: run {
            lastLoggedBlockedUrl = null
            return
        }
        val detectedUrl = match.first
        val urlNode = match.second

        if (!WebsiteBlockPolicy.isBlocked(detectedUrl, blockedDomains)) {
            lastLoggedBlockedUrl = null
            return
        }

        val rawRedirect = WebsiteBlockPolicy.resolveRedirectUrl(prefs.websiteBlockerRedirectUrl)
        val redirectUrl = if (WebsiteBlockPolicy.isBlocked(rawRedirect, blockedDomains)) {
            PrototypeDefaults.WEBSITE_BLOCKER_REDIRECT_URL
        } else {
            rawRedirect
        }
        val detectedHost = WebsiteBlockPolicy.extractHost(detectedUrl)
        val redirectHost = WebsiteBlockPolicy.extractHost(redirectUrl)
        if (detectedHost != null && detectedHost == redirectHost) return
        if (WebsiteBlockPolicy.isBlocked(redirectUrl, blockedDomains)) return

        val urlKey = detectedUrl.trim()
        if (urlKey != lastLoggedBlockedUrl) {
            lastLoggedBlockedUrl = urlKey
            Log.d(
                WEBSITE_BLOCK_TAG,
                "Blocked url=$urlKey host=$detectedHost redirect=$redirectUrl pkg=$targetPackage",
            )
        }

        if (pendingRedirectUrl == urlKey && websiteRedirectJob?.isActive == true) {
            return
        }
        pendingRedirectUrl = urlKey

        // Attempt in-place omnibox text replacement + IME submit first (never force-exit browser).
        runCatching {
            urlNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, redirectUrl)
            }
            val setOk = urlNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (setOk) {
                urlNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
        }

        websiteRedirectJob?.cancel()
        websiteRedirectJob = serviceScope?.launch {
            delay(WEBSITE_REDIRECT_FALLBACK_DELAY_MS)
            val currentRoot = runCatching { rootInActiveWindow }.getOrNull()
            val currentPkg = currentRoot?.packageName?.toString()
            if (currentPkg != null && currentPkg != targetPackage) {
                if (pendingRedirectUrl == urlKey) pendingRedirectUrl = null
                return@launch
            }
            val currentUrl = currentRoot?.let { extractBrowserUrlBar(it)?.first }
            val stillBlocked = currentUrl != null &&
                WebsiteBlockPolicy.isBlocked(currentUrl, latestBlockedDomains)
            if (stillBlocked) {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(redirectUrl)).apply {
                    setPackage(targetPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { startActivity(fallbackIntent) }
            }
            if (pendingRedirectUrl == urlKey) {
                pendingRedirectUrl = null
            }
        }
    }

    private fun extractBrowserUrlBar(root: AccessibilityNodeInfo): Pair<String, AccessibilityNodeInfo>? {
        val rootRect = Rect()
        root.getBoundsInScreen(rootRect)

        val collectedNodes = ArrayList<AccessibilityNodeInfo>(64)
        val candidates = ArrayList<BrowserUrlNodeCandidate>(64)
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)

        while (queue.isNotEmpty() && collectedNodes.size < MAX_BROWSER_NODES) {
            val (node, depth) = queue.removeFirst()
            val visible = runCatching { node.isVisibleToUser }.getOrDefault(true)
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val idx = collectedNodes.size
            collectedNodes.add(node)
            candidates.add(
                BrowserUrlNodeCandidate(
                    index = idx,
                    className = node.className?.toString(),
                    text = node.text?.toString(),
                    boundsTop = rect.top,
                    isVisibleToUser = visible,
                ),
            )
            if (depth < MAX_BROWSER_DEPTH) {
                val childCount = node.childCount
                for (i in 0 until childCount) {
                    if (collectedNodes.size + queue.size >= MAX_BROWSER_NODES) break
                    val child = node.getChild(i) ?: continue
                    queue.addLast(child to (depth + 1))
                }
            }
        }

        val matchedIndex = WebsiteBlockPolicy.findUrlBarCandidateIndex(
            candidates = candidates,
            windowTop = rootRect.top,
            windowHeight = rootRect.height(),
        ) ?: return null

        val matchedNode = collectedNodes.getOrNull(matchedIndex) ?: return null
        val matchedText = candidates.getOrNull(matchedIndex)?.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return matchedText to matchedNode
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        overlayController?.destroy()
        clearRuntimeScope()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isConnected.value = false
        overlayController?.destroy()
        clearRuntimeScope()
        super.onDestroy()
    }

    private fun clearRuntimeScope() {
        overlayController = null
        cancelReflectPause()
        runCatching { unregisterReceiver(screenStateReceiver) }
        prefsCollectorJob?.cancel()
        prefsCollectorJob = null
        environmentCollectorJob?.cancel()
        environmentCollectorJob = null
        blockedWebsitesCollectorJob?.cancel()
        blockedWebsitesCollectorJob = null
        schedulesCollectorJob?.cancel()
        schedulesCollectorJob = null
        trackedAppsCollectorJob?.cancel()
        trackedAppsCollectorJob = null
        allowanceCollectorJob?.cancel()
        allowanceCollectorJob = null
        profileBoundaryJob?.cancel()
        profileBoundaryJob = null
        websiteRedirectJob?.cancel()
        websiteRedirectJob = null
        timedBlockExpiryJob?.cancel()
        timedBlockExpiryJob = null
        mainStallWatchRunning = false
        serviceScope?.cancel()
        serviceScope = null
        warningDeduplicator.clearAll()
        activeHardLockMeta = null
        launcherPackages = emptySet()
        latestPreferences = null
        latestBlockedDomains = emptyList()
        latestSchedules = emptyList()
        latestTrackedAppsByPackage = null
        latestWhitelistedPackages = emptySet()
        latestTemporaryUnlockPackages = emptySet()
        latestFocusProfileBypassIds = emptySet()
        isReelsShortsBypassActive = false
        isProtectionTemporarilyPaused = false
        _activeProfilePackages.value = emptySet()
        browserPackages = emptySet()
        lastLoggedKey = null
        lastLoggedBlockedUrl = null
        pendingRedirectUrl = null
        mindfulScrollCounts.clear()
        mindfulScrollLastEventAtMs.clear()
        lastForegroundPackage = null
    }

    companion object {
        private const val TAG = "FocusSurfaceDetect"
        private const val APP_BLOCK_TAG = "FocusAppBlock"
        private const val OVERLAY_PROBE_TAG = "FHOverlayProbe"
        private const val WEBSITE_BLOCK_TAG = "FocusWebsiteBlock"
        private const val CONTENT_EVENT_THROTTLE_MS = 250L
        private const val FACEBOOK_CONTENT_EVENT_THROTTLE_MS = 600L
        private const val MIN_MINDFUL_SCROLL_EVENT_GAP_MS = 500L
        private const val HARD_LOCK_HOME_MIN_INTERVAL_MS = 1500L
        private const val HL_DEBUG_TAG = "FHHardLockDebug"
        private const val FACEBOOK_PACKAGE = "com.facebook.katana"
        private const val FACEBOOK_REEL_REDIRECT_COOLDOWN_MS = 1_500L
        private const val FACEBOOK_PACKAGE_NAME = "com.facebook.katana"
        private const val FACEBOOK_ATTEMPT_RESET_IDLE_MS = 30L * 60L * 1000L
        private const val FACEBOOK_TRAILING_EXTRA_MS = 50L
        private const val FACEBOOK_REEL_VERIFY_DELAY_MS = 500L
        private const val FACEBOOK_REEL_VERIFY_MAX_TRIES = 3
        private const val LITE_PACKAGE_NAME = "com.facebook.lite"
        private const val LITE_POLL_INTERVAL_MS = 1_000L
        private const val LITE_POLL_MAX_MS = 600_000L
        private const val MINDFUL_SCROLL_SOURCE = "Mindful Scroll"
        private const val WEBSITE_REDIRECT_FALLBACK_DELAY_MS = 800L
        private const val MAX_BROWSER_DEPTH = 20
        private const val MAX_BROWSER_NODES = 180

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun setConnectedForTest(connected: Boolean) {
            _isConnected.value = connected
        }
    }
}

/** Logcat tag for Reflect Pause decisions. Filter Logcat by this tag to see why a reminder did or did not show. */
private const val REFLECT_PAUSE_TAG = "ReflectPause"
