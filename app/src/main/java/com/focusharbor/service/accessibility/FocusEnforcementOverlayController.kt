package com.focusharbor.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.focusharbor.R
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns WindowManager enforcement overlays rendered from [FocusAccessibilityService]:
 * - Non-blocking floating pre-limit warning banner (auto-dismissed after 4s or on tap).
 * - Full-screen Block Card overlay (App Blocker / Focus Profile / Reels & Shorts / YouTube Comments)
 *   with a one-second reading window, then dismissal only by user action or policy reconciliation.
 * - Non-dismissible 10-second Hard Lock countdown overlay backed by [AttemptCounter.hardLockRemainingSeconds].
 * - Restores an active blocking window if the system detaches it while its blocking state remains active.
 *
 * Uses [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY] when overlay permission is granted and
 * falls back to [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] on the accessibility token.
 */
class FocusEnforcementOverlayController(
    private val service: AccessibilityService,
    private val mainScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val windowManager: WindowManager? = runCatching {
        service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }.getOrNull()

    private var themeModeState by mutableStateOf(PrototypeDefaults.THEME)
    private var languageState by mutableStateOf(PrototypeDefaults.LANGUAGE)
    private var warningState by mutableStateOf<RuntimeEnforcementAction.ShowWarningBanner?>(null)
    private var blockingState by mutableStateOf<RuntimeEnforcementAction?>(null)
    // Honesty usage numbers live in their own state. Filling them in recomposes the card without
    // changing blockingState, so the countdown and the Continue lock keep running.
    private var honestyUsageState by mutableStateOf<HonestyUsageNumbers?>(null)
    // The countdown lives in its own state. Writing it no longer rewrites blockingState, so a tick recomposes
    // only the countdown text instead of the whole Hard Lock screen.
    private var hardLockCountdownSeconds by mutableIntStateOf(0)

    private var warningContainer: FrameLayout? = null
    private var warningLifecycleOwner: OverlayLifecycleOwner? = null
    private var warningDismissJob: Job? = null

    private var reflectNotice by mutableStateOf<ReflectPauseNotice?>(null)
    private var reflectContainer: FrameLayout? = null
    private var reflectLifecycleOwner: OverlayLifecycleOwner? = null
    private var reflectStopHandler: (() -> Unit)? = null

    private var blockingContainer: FrameLayout? = null
    private var blockingWindowShown: Boolean = false
    private var blockingLifecycleOwner: OverlayLifecycleOwner? = null
    private var hardLockTickJob: Job? = null
    private var blockCardActionEnableJob: Job? = null
    private var blockingWindowWatchdogJob: Job? = null
    private var blockCardActionsEnabled by mutableStateOf(false)

    private var currentGotItHandler: ((RuntimeEnforcementAction) -> Unit)? = null
    private var currentBypassHandler: ((AllowanceHandoffPayload) -> Unit)? = null
    private var currentContinueHandler: ((RuntimeEnforcementAction) -> Unit)? = null

    @Volatile
    private var isDestroyed: Boolean = false

    fun updateThemeAndLanguage(themeMode: String, language: String) {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            if (isDestroyed) return@launch
            themeModeState = themeMode
            languageState = language
        }
    }

    fun currentWarningAction(): RuntimeEnforcementAction.ShowWarningBanner? = warningState

    fun currentBlockingAction(): RuntimeEnforcementAction? = blockingState

    /** Usage numbers for the Honesty card. Null while still loading. Changing them does not change the card's action. */
    fun setHonestyUsage(usage: HonestyUsageNumbers?) {
        honestyUsageState = usage
    }

    fun isFullScreenOverlayVisible(): Boolean = blockingState != null

    fun isHardLockOverlayVisible(): Boolean = blockingState is RuntimeEnforcementAction.ShowHardLock

    fun isBlockingOverlayVisibleFor(packageName: String): Boolean = when (val current = blockingState) {
        is RuntimeEnforcementAction.ShowAppBlockCard -> current.packageName == packageName
        is RuntimeEnforcementAction.ShowTimedBlockCard -> current.packageName == packageName
        is RuntimeEnforcementAction.ShowHonestyReminder -> current.packageName == packageName
        is RuntimeEnforcementAction.ShowReelsBlockCard -> current.packageName == packageName
        is RuntimeEnforcementAction.ShowHardLock -> true
        else -> false
    }

    /**
     * Attaches the blocking window while it is still hidden, so its first Compose composition happens when the
     * service connects rather than when a Hard Lock starts.
     */
    fun prewarm() {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            if (isDestroyed) return@launch
            if (blockingState == null) ensureBlockingWindowAttached()
        }
    }

    fun showWarning(action: RuntimeEnforcementAction.ShowWarningBanner) {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            if (isDestroyed || blockingState != null) return@launch
            warningDismissJob?.cancel()
            warningState = action
            if (!ensureWarningWindowAttached()) {
                dismissWarningInternal()
                return@launch
            }
            warningDismissJob = mainScope.launch {
                delay(WARNING_AUTO_DISMISS_MS)
                dismissWarningInternal()
            }
        }
    }

    /**
     * Shows a Reflect Pause reminder in its own non-blocking window. Skipped when a blocking
     * overlay is already on screen. Dismissed by Continue, the banner close mark, or [dismissReflectPause].
     */
    fun showReflectPause(notice: ReflectPauseNotice, onStop: () -> Unit) {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            if (isDestroyed || blockingState != null) return@launch
            reflectStopHandler = onStop
            reflectNotice = notice
            if (!ensureReflectWindowAttached(notice.bottomCard)) {
                Log.w("ReflectPause", "window_attach_failed pkg=${notice.packageName}")
                dismissReflectInternal()
            }
        }
    }

    fun dismissReflectPause() {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            dismissReflectInternal()
        }
    }

    fun showBlockCard(
        action: RuntimeEnforcementAction,
        onGotIt: (RuntimeEnforcementAction) -> Unit,
        onBypassPin: (AllowanceHandoffPayload) -> Unit,
        onContinue: ((RuntimeEnforcementAction) -> Unit)? = null,
    ) {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            if (isDestroyed || isHardLockOverlayVisible()) return@launch
            dismissWarningInternal()
            hardLockTickJob?.cancel()
            hardLockTickJob = null
            currentGotItHandler = onGotIt
            currentBypassHandler = onBypassPin
            currentContinueHandler = onContinue
            // Go back uses the normal short reading window. The honesty countdown gates only Continue, inside the overlay.
            val requiredVisibleMs = RuntimeEnforcementPolicy.BLOCK_CARD_MIN_VISIBLE_MS
            val isNewBlockCard = blockingState != action
            val shouldStartActionEnableTimer =
                isNewBlockCard || (!blockCardActionsEnabled && blockCardActionEnableJob?.isActive != true)
            if (isNewBlockCard) honestyUsageState = null
            blockingState = action
            if (shouldStartActionEnableTimer) {
                blockCardActionEnableJob?.cancel()
                blockCardActionsEnabled = false
            }
            if (!ensureBlockingWindowAttached()) {
                Log.w(TAG, "block_card_attach_failed")
                dismissBlockingInternal()
            } else {
                Log.d(TAG, "block_card_attached uptimeMs=${SystemClock.uptimeMillis()}")
                if (shouldStartActionEnableTimer) {
                    // Start the one-second reading window only after the blocking window is attached.
                    val shownAtUptimeMs = SystemClock.uptimeMillis()
                    Log.d(TAG, "block_card_action_timer_started uptimeMs=$shownAtUptimeMs")
                    blockCardActionEnableJob = mainScope.launch {
                        while (isActive && !isDestroyed && blockingState == action) {
                            val visibleForMs =
                                (SystemClock.uptimeMillis() - shownAtUptimeMs).coerceAtLeast(0L)
                            if (visibleForMs >= requiredVisibleMs) {
                                blockCardActionsEnabled = true
                                Log.d(
                                    TAG,
                                    "block_card_actions_enabled visibleForMs=$visibleForMs " +
                                        "uptimeMs=${SystemClock.uptimeMillis()}",
                                )
                                break
                            }
                            delay((requiredVisibleMs - visibleForMs).coerceAtLeast(1L))
                        }
                        blockCardActionEnableJob = null
                    }
                }
                startBlockingWindowWatchdog()
            }
        }
    }

    fun showHardLock(
        initialAction: RuntimeEnforcementAction.ShowHardLock,
        remainingSecondsProvider: () -> Int,
        canContinueHardLock: () -> Boolean,
        onHardLockExpired: () -> Unit,
    ) {
        if (isDestroyed || !mainScope.isActive) return
        // The same lock is already on screen and its countdown is running. Accessibility events arrive in bursts,
        // so skip the repeat instead of queuing a coroutine and re-checking the window for each one.
        val sameLockShowing = hardLockTickJob?.isActive == true &&
            (blockingState as? RuntimeEnforcementAction.ShowHardLock)?.sourceLabel == initialAction.sourceLabel &&
            blockingWindowShown &&
            blockingContainer?.isAttachedToWindow == true
        if (sameLockShowing) return
        Log.i(HL_DEBUG_TAG, "hl_show_call remaining=${remainingSecondsProvider()} uptimeMs=${SystemClock.uptimeMillis()}")
        mainScope.launch {
            if (isDestroyed) return@launch
            if (!canContinueHardLock() || remainingSecondsProvider() <= 0) {
                dismissBlockingInternal()
                onHardLockExpired()
                return@launch
            }
            dismissWarningInternal()
            currentGotItHandler = null
            currentBypassHandler = null
            currentContinueHandler = null
            blockCardActionEnableJob?.cancel()
            blockCardActionEnableJob = null
            blockCardActionsEnabled = false
            // Only write the state when the lock card changes. Repeated accessibility events would otherwise
            // rewrite it on every scroll; the tick job below keeps remainingSeconds current on its own.
            val currentLock = blockingState as? RuntimeEnforcementAction.ShowHardLock
            if (currentLock == null || currentLock.sourceLabel != initialAction.sourceLabel) {
                blockingState = initialAction
                hardLockCountdownSeconds = initialAction.remainingSeconds
            }
            if (!ensureBlockingWindowAttached()) {
                dismissBlockingInternal()
                return@launch
            }
            startBlockingWindowWatchdog()

            if (hardLockTickJob?.isActive == true) {
                return@launch
            }
            hardLockTickJob = mainScope.launch {
                while (isActive && !isDestroyed) {
                    if (!canContinueHardLock()) {
                        dismissBlockingInternal()
                        break
                    }
                    val remaining = remainingSecondsProvider()
                    if (remaining <= 0) {
                        dismissBlockingInternal()
                        onHardLockExpired()
                        runCatching {
                            Toast.makeText(
                                service,
                                service.getString(R.string.enforce_hardlock_finished_toast),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        break
                    }
                    if (hardLockCountdownSeconds != remaining) {
                        hardLockCountdownSeconds = remaining
                    }
                    delay(HARD_LOCK_POLL_INTERVAL_MS)
                }
                hardLockTickJob = null
            }
        }
    }

    fun dismissWarning() {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            dismissWarningInternal()
        }
    }

    fun dismissBlockingOverlay() {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            dismissBlockingInternal()
        }
    }

    fun clearAll() {
        if (isDestroyed || !mainScope.isActive) return
        mainScope.launch {
            dismissWarningInternal()
            dismissReflectInternal()
            dismissBlockingInternal()
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        val isOnMainThread = runCatching {
            val mainLooper = Looper.getMainLooper()
            mainLooper != null && Looper.myLooper() == mainLooper
        }.getOrDefault(false)
        if (isOnMainThread) {
            dismissWarningInternal()
            dismissReflectInternal()
            dismissBlockingInternal(removeWindow = true)
            mainScope.cancel()
        } else if (mainScope.isActive) {
            mainScope.launch {
                dismissWarningInternal()
                dismissReflectInternal()
                dismissBlockingInternal(removeWindow = true)
            }.invokeOnCompletion {
                mainScope.cancel()
            }
        } else {
            mainScope.cancel()
        }
    }

    private fun dismissWarningInternal() {
        warningDismissJob?.cancel()
        warningDismissJob = null
        warningState = null
        warningContainer?.let { container ->
            runCatching { windowManager?.removeViewImmediate(container) }
        }
        warningLifecycleOwner?.destroy()
        warningLifecycleOwner = null
        warningContainer = null
    }

    private fun dismissBlockingInternal(removeWindow: Boolean = false) {
        hardLockTickJob?.cancel()
        hardLockTickJob = null
        blockCardActionEnableJob?.cancel()
        blockCardActionEnableJob = null
        blockingWindowWatchdogJob?.cancel()
        blockingWindowWatchdogJob = null
        blockCardActionsEnabled = false
        currentGotItHandler = null
        currentBypassHandler = null
        currentContinueHandler = null
        blockingState = null
        honestyUsageState = null
        // Keep the lock window attached (hidden) so the next lock does not have to create it again.
        if (removeWindow) removeBlockingWindow() else hideBlockingWindow()
    }

    private fun removeBlockingWindow() {
        blockingContainer?.let { container ->
            runCatching { windowManager?.removeViewImmediate(container) }
        }
        blockingLifecycleOwner?.destroy()
        blockingLifecycleOwner = null
        blockingContainer = null
        blockingWindowShown = false
    }

    private fun hideBlockingWindow() {
        val container = blockingContainer ?: return
        if (!container.isAttachedToWindow) {
            removeBlockingWindow()
            return
        }
        applyBlockingWindowVisibility(container, shown = false)
    }

    /** Switches the kept window between "full lock" and "hidden, click-through" without re-creating it. */
    private fun applyBlockingWindowVisibility(container: FrameLayout, shown: Boolean) {
        if (blockingWindowShown == shown) return
        val wm = windowManager ?: return
        val params = container.layoutParams as? WindowManager.LayoutParams ?: return
        params.flags = if (shown) BLOCKING_SHOWN_FLAGS else BLOCKING_HIDDEN_FLAGS
        params.alpha = if (shown) 1f else 0f
        params.systemUiVisibility = if (shown) BLOCKING_SYSTEM_UI else 0
        container.systemUiVisibility = params.systemUiVisibility
        runCatching { wm.updateViewLayout(container, params) }
        if (shown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                container.windowInsetsController?.let { controller ->
                    controller.systemBarsBehavior =
                        android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsets.Type.statusBars())
                }
            }
        }
        blockingWindowShown = shown
    }

    private fun dismissReflectInternal() {
        reflectNotice = null
        reflectStopHandler = null
        reflectContainer?.let { container ->
            runCatching { windowManager?.removeViewImmediate(container) }
        }
        reflectLifecycleOwner?.destroy()
        reflectLifecycleOwner = null
        reflectContainer = null
    }

    private fun ensureReflectWindowAttached(bottomCard: Boolean): Boolean {
        val wm = windowManager ?: return false
        val existing = reflectContainer
        if (existing != null) {
            // Rebuild so the window gravity matches the current style (card at bottom, banner at top).
            runCatching { wm.removeViewImmediate(existing) }
            reflectLifecycleOwner?.destroy()
            reflectLifecycleOwner = null
            reflectContainer = null
        }

        val owner = OverlayLifecycleOwner().apply { createAndResume() }
        val composeView = ComposeView(service).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val activeNotice = reflectNotice
                if (activeNotice != null) {
                    FocusHarborTheme(
                        themeMode = themeModeState,
                        language = languageState,
                    ) {
                        ReflectPauseOverlayScreen(
                            notice = activeNotice,
                            onStop = {
                                val stop = reflectStopHandler
                                dismissReflectInternal()
                                stop?.invoke()
                            },
                            onContinue = { dismissReflectInternal() },
                        )
                    }
                }
            }
        }
        val container = FrameLayout(service).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(composeView)
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val gravity = if (bottomCard) Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL else Gravity.TOP or Gravity.CENTER_HORIZONTAL
        return if (addOverlayViewWithFallback(wm, container, WindowManager.LayoutParams.WRAP_CONTENT, flags, gravity)) {
            reflectContainer = container
            reflectLifecycleOwner = owner
            true
        } else {
            owner.destroy()
            false
        }
    }

    private fun ensureWarningWindowAttached(): Boolean {
        val wm = windowManager ?: return false
        val existing = warningContainer
        if (existing != null) {
            if (existing.isAttachedToWindow) return true
            runCatching { wm.removeViewImmediate(existing) }
            warningLifecycleOwner?.destroy()
            warningLifecycleOwner = null
            warningContainer = null
        }

        val owner = OverlayLifecycleOwner().apply { createAndResume() }
        val composeView = ComposeView(service).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val activeWarning = warningState
                if (activeWarning != null) {
                    FocusHarborTheme(
                        themeMode = themeModeState,
                        language = languageState,
                    ) {
                        EnforcementWarningBannerOverlay(
                            action = activeWarning,
                            onDismiss = { dismissWarningInternal() },
                        )
                    }
                }
            }
        }
        val container = FrameLayout(service).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(composeView)
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        return if (addOverlayViewWithFallback(wm, container, WindowManager.LayoutParams.WRAP_CONTENT, flags, Gravity.TOP or Gravity.CENTER_HORIZONTAL)) {
            warningContainer = container
            warningLifecycleOwner = owner
            true
        } else {
            owner.destroy()
            false
        }
    }

    private fun startBlockingWindowWatchdog() {
        if (blockingWindowWatchdogJob?.isActive == true) return
        blockingWindowWatchdogJob = mainScope.launch {
            while (isActive && !isDestroyed && blockingState != null) {
                delay(BLOCKING_WINDOW_RECOVERY_INTERVAL_MS)
                if (!isDestroyed && blockingState != null && blockingContainer?.isAttachedToWindow != true) {
                    ensureBlockingWindowAttached()
                }
            }
        }
    }

    private fun ensureBlockingWindowAttached(): Boolean {
        val wm = windowManager ?: return false
        val existing = blockingContainer
        if (existing != null) {
            if (existing.isAttachedToWindow) {
                applyBlockingWindowVisibility(existing, shown = blockingState != null)
                return true
            }
            Log.w(HL_DEBUG_TAG, "hl_window_recreated uptimeMs=${SystemClock.uptimeMillis()}")
            runCatching { wm.removeViewImmediate(existing) }
            blockingLifecycleOwner?.destroy()
            blockingLifecycleOwner = null
            blockingContainer = null
        }

        val owner = OverlayLifecycleOwner().apply { createAndResume() }
        val composeView = ComposeView(service).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val currentAction = blockingState
                val cardAction = currentAction ?: HARD_LOCK_WARMUP_ACTION
                // Always composed, even while hidden, so the Hard Lock screen is already laid out when a lock starts.
                // Pre-composing it avoids a multi-second first-frame stall at lock start.
                run {
                    FocusHarborTheme(
                        themeMode = themeModeState,
                        language = languageState,
                    ) {
                        when (currentAction) {
                            null, is RuntimeEnforcementAction.ShowHardLock ->
                                EnforcementHardLockOverlay(
                                    action = (currentAction as? RuntimeEnforcementAction.ShowHardLock)
                                        ?: HARD_LOCK_WARMUP_ACTION,
                                    remainingSeconds = { hardLockCountdownSeconds },
                                )
                            is RuntimeEnforcementAction.ShowAppBlockCard,
                            is RuntimeEnforcementAction.ShowTimedBlockCard,
                            is RuntimeEnforcementAction.ShowHonestyReminder,
                            is RuntimeEnforcementAction.ShowReelsBlockCard ->
                                EnforcementBlockCardOverlay(
                                    action = cardAction,
                                    actionsEnabled = blockCardActionsEnabled,
                                    honestyUsage = honestyUsageState,
                                    onGotIt = {
                                        if (blockCardActionsEnabled) {
                                            val handler = currentGotItHandler
                                            dismissBlockingInternal()
                                            handler?.invoke(cardAction)
                                        }
                                    },
                                    onUnlockOrBypassPin = { payload ->
                                        if (blockCardActionsEnabled) {
                                            val handler = currentBypassHandler
                                            dismissBlockingInternal()
                                            handler?.invoke(payload)
                                        }
                                    },
                                    onContinueHonesty = {
                                        if (blockCardActionsEnabled && currentAction is RuntimeEnforcementAction.ShowHonestyReminder) {
                                            val handler = currentContinueHandler
                                            dismissBlockingInternal()
                                            handler?.invoke(cardAction)
                                        }
                                    },
                                )
                            else -> Unit
                        }
                    }
                }
            }
        }
        val container = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    val active = blockingState
                    if (active is RuntimeEnforcementAction.ShowHardLock) {
                        return true
                    }
                    if (active != null) {
                        if (event.action == KeyEvent.ACTION_UP && blockCardActionsEnabled) {
                            val handler = currentGotItHandler
                            dismissBlockingInternal()
                            handler?.invoke(active)
                        }
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            isFocusableInTouchMode = true
            systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addView(composeView)
            requestFocus()
        }

        val flags = WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        // Created hidden when no lock is active (prewarm at service connect). Creating it visible made the
        // warm-up screen cover Settings as soon as accessibility was turned on.
        val startHidden = blockingState == null
        return if (addOverlayViewWithFallback(
                wm = wm,
                view = container,
                height = WindowManager.LayoutParams.MATCH_PARENT,
                flags = flags,
                gravity = Gravity.CENTER,
                preferAccessibilityOverlay = true,
                startHidden = startHidden,
            )
        ) {
            blockingContainer = container
            blockingLifecycleOwner = owner
            blockingWindowShown = !startHidden
            true
        } else {
            owner.destroy()
            false
        }
    }

    private fun addOverlayViewWithFallback(
        wm: WindowManager,
        view: FrameLayout,
        height: Int,
        flags: Int,
        gravity: Int,
        preferAccessibilityOverlay: Boolean = false,
        startHidden: Boolean = false,
    ): Boolean {
        val canDrawApplicationOverlay = Settings.canDrawOverlays(service)
        val preferredType = if (preferAccessibilityOverlay || !canDrawApplicationOverlay) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            preferredType,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            if (preferAccessibilityOverlay) {
                // Extend the accessibility overlay through system-bar and display-cutout insets;
                // the block surface itself already applies safe padding to its controls.
                setFitInsetsTypes(0)
                setFitInsetsSides(0)
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            if (startHidden) {
                // Touch-through, unfocusable, transparent until a lock is shown.
                this.flags = BLOCKING_HIDDEN_FLAGS
                alpha = 0f
                systemUiVisibility = 0
            }
        }
        fun add(type: Int): Boolean {
            params.type = type
            val addResult = runCatching { wm.addView(view, params) }
            if (addResult.isFailure) {
                Log.i(
                    PROBE_TAG,
                    "window_add_failed type=${overlayTypeName(type)} " +
                        "error=${addResult.exceptionOrNull()?.javaClass?.simpleName ?: "unknown"}",
                )
                return false
            }
            Log.i(
                PROBE_TAG,
                "window_add_ok type=${overlayTypeName(type)} attached=${view.isAttachedToWindow} " +
                    "fitTypes=${params.fitInsetsTypes} fitSides=${params.fitInsetsSides} " +
                    "cutoutMode=${params.layoutInDisplayCutoutMode}",
            )
            if (preferAccessibilityOverlay && !startHidden) {
                val systemUiFlags = View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                params.systemUiVisibility = systemUiFlags
                runCatching { wm.updateViewLayout(view, params) }
                view.systemUiVisibility = systemUiFlags
                val hideStatusBar = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            view.windowInsetsController?.let { controller ->
                                controller.systemBarsBehavior =
                                    android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                controller.hide(WindowInsets.Type.statusBars())
                            }
                        }
                    }
                }
                val statusBarVisibleBeforeRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.rootWindowInsets?.isVisible(WindowInsets.Type.statusBars())
                } else {
                    null
                }
                val insetsControllerAvailable = view.windowInsetsController != null
                hideStatusBar()
                Log.i(
                    PROBE_TAG,
                    "statusbar_hide_request type=${overlayTypeName(type)} " +
                        "controllerAvailable=$insetsControllerAvailable visibleBefore=$statusBarVisibleBeforeRequest " +
                        "uptimeMs=${SystemClock.uptimeMillis()}",
                )
                Log.d(
                    TAG,
                    "block_overlay_window_added accessibilityType=${type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY} " +
                        "insetsControllerAvailable=$insetsControllerAvailable flags=$systemUiFlags",
                )
                view.post {
                    val postStartedAt = SystemClock.uptimeMillis()
                    view.systemUiVisibility = systemUiFlags
                    // Do not repeat the hide binder call here: it stalled this OEM's UI loop in
                    // earlier tests. This post only reapplies layout flags and refreshes insets.
                    view.requestApplyInsets()
                    val statusBarVisibleAfterPost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        view.rootWindowInsets?.isVisible(WindowInsets.Type.statusBars())
                    } else {
                        null
                    }
                    Log.i(
                        PROBE_TAG,
                        "overlay_post type=${overlayTypeName(type)} attached=${view.isAttachedToWindow} " +
                            "statusBarVisible=$statusBarVisibleAfterPost elapsedMs=${SystemClock.uptimeMillis() - postStartedAt}",
                    )
                }
            }
            return true
        }

        if (add(preferredType)) return true
        if (preferredType != WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) {
            if (add(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)) return true
        }
        if (preferAccessibilityOverlay && canDrawApplicationOverlay) {
            return add(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        }
        return false
    }

    private fun overlayTypeName(type: Int): String = when (type) {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY -> "accessibility"
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY -> "application"
        else -> type.toString()
    }

    private class OverlayLifecycleOwner :
        androidx.lifecycle.LifecycleOwner,
        ViewModelStoreOwner,
        SavedStateRegistryOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun createAndResume() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            runCatching {
                if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                }
                if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                }
                if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                }
            }
            viewModelStore.clear()
        }
    }

    companion object {
        private const val TAG = "FocusAppBlock"
        private const val HL_DEBUG_TAG = "FHHardLockDebug"
        private const val BLOCKING_SHOWN_FLAGS = WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        private const val BLOCKING_HIDDEN_FLAGS = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        private const val BLOCKING_SYSTEM_UI = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        private const val PROBE_TAG = "FHOverlayProbe"
        private const val WARNING_AUTO_DISMISS_MS = 4_000L
        private const val HARD_LOCK_POLL_INTERVAL_MS = 250L
        private const val BLOCKING_WINDOW_RECOVERY_INTERVAL_MS = 250L
    }
}

/** Placeholder used only to pre-compose the Hard Lock screen while the overlay window is hidden. */
private val HARD_LOCK_WARMUP_ACTION = RuntimeEnforcementAction.ShowHardLock(
    remainingSeconds = 0,
    untilElapsedRealtimeMs = 0L,
    sourceLabel = "warmup",
)

/** Today's usage for the Honesty card. A null usage value in the controller means the numbers are still loading. */
data class HonestyUsageNumbers(
    val packageName: String,
    val usageAccessGranted: Boolean,
    val appTodaySeconds: Long?,
    val totalTodaySeconds: Long?,
)
