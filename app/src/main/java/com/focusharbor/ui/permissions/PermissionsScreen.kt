package com.focusharbor.ui.permissions

import android.app.admin.DevicePolicyManager
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.focusharbor.R
import com.focusharbor.platform.OemBatteryGuide
import com.focusharbor.platform.ProtectionStatusChecker
import com.focusharbor.service.admin.FocusDeviceAdminReceiver
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

private const val PERMISSION_PREFS = "focus_permissions"
private const val KEY_BACKGROUND_CONFIRMED = "background_running_confirmed"

private enum class PermissionKind {
    ACCESSIBILITY,
    OVERLAY,
    USAGE,
    NOTIFICATION_LISTENER,
    DEVICE_ADMIN,
    POST_NOTIFICATIONS,
    BATTERY,
    BACKGROUND,
}

/**
 * Settings → Permissions (`02_AppFlow.md` §16a, `04_TRD.md` §4a).
 * Lists exactly the permissions and special accesses in the TRD table, each with a live
 * status and a button that opens the matching Android settings page. Background running
 * has no system API to verify, so the user confirms it. Statuses are checked again every
 * time the screen resumes, so a change made in Android settings shows up on return.
 */
@Composable
fun PermissionsScreen(
    onBack: () -> Unit,
    contentBottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val prefs = remember { context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE) }
    var backgroundConfirmed by remember { mutableStateOf(prefs.getBoolean(KEY_BACKGROUND_CONFIRMED, false)) }

    val granted = remember(resumeTick) {
        mapOf(
            PermissionKind.ACCESSIBILITY to ProtectionStatusChecker.isAccessibilityServiceEnabled(context),
            PermissionKind.OVERLAY to Settings.canDrawOverlays(context),
            PermissionKind.USAGE to ProtectionStatusChecker.isUsageAccessGranted(context),
            PermissionKind.NOTIFICATION_LISTENER to isNotificationListenerEnabled(context),
            PermissionKind.DEVICE_ADMIN to isDeviceAdminActive(context),
            PermissionKind.POST_NOTIFICATIONS to NotificationManagerCompat.from(context).areNotificationsEnabled(),
            PermissionKind.BATTERY to isIgnoringBatteryOptimizations(context),
        )
    }

    val grantedText = stringResource(R.string.perm_status_granted)
    val notGrantedText = stringResource(R.string.perm_status_not_granted)
    val openLabel = stringResource(R.string.perm_action_open)
    val confirmedText = stringResource(R.string.perm_status_confirmed)
    val unconfirmedText = stringResource(R.string.perm_status_unconfirmed)
    val markDoneLabel = stringResource(R.string.perm_action_mark_done)
    val undoLabel = stringResource(R.string.perm_action_undo)
    val coreSectionLabel = stringResource(R.string.perm_section_core)
    val featuresSectionLabel = stringResource(R.string.perm_section_features)

    fun statusFor(kind: PermissionKind): Pair<String, Boolean> {
        val ok = granted[kind] == true
        return if (ok) grantedText to true else notGrantedText to false
    }

    val permissionItems = listOf(
        PermissionItem(
            title = stringResource(R.string.setup_acc_title),
            why = stringResource(R.string.perm_why_accessibility),
            status = statusFor(PermissionKind.ACCESSIBILITY),
            actionLabel = openLabel,
            core = true,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.ACCESSIBILITY)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_overlay),
            why = stringResource(R.string.perm_why_overlay),
            status = statusFor(PermissionKind.OVERLAY),
            actionLabel = openLabel,
            core = true,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.OVERLAY)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_usage),
            why = stringResource(R.string.perm_why_usage),
            status = statusFor(PermissionKind.USAGE),
            actionLabel = openLabel,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.USAGE)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_notif_listener),
            why = stringResource(R.string.perm_why_notif_listener),
            status = statusFor(PermissionKind.NOTIFICATION_LISTENER),
            actionLabel = openLabel,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.NOTIFICATION_LISTENER)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_device_admin),
            why = stringResource(R.string.perm_why_device_admin),
            status = statusFor(PermissionKind.DEVICE_ADMIN),
            actionLabel = openLabel,
            core = true,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.DEVICE_ADMIN)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_post_notif),
            why = stringResource(R.string.perm_why_post_notif),
            status = statusFor(PermissionKind.POST_NOTIFICATIONS),
            actionLabel = openLabel,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.POST_NOTIFICATIONS)) },
        ),
        PermissionItem(
            title = stringResource(R.string.setup_oem_battery_title),
            why = stringResource(R.string.perm_why_battery),
            status = statusFor(PermissionKind.BATTERY),
            actionLabel = openLabel,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.BATTERY)) },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_background),
            why = stringResource(R.string.perm_why_background),
            status = if (backgroundConfirmed) confirmedText to true else unconfirmedText to false,
            actionLabel = openLabel,
            onAction = { launchFirst(context, intentsFor(context, PermissionKind.BACKGROUND)) },
            secondaryLabel = if (backgroundConfirmed) undoLabel else markDoneLabel,
            onSecondary = {
                backgroundConfirmed = !backgroundConfirmed
                prefs.edit().putBoolean(KEY_BACKGROUND_CONFIRMED, backgroundConfirmed).apply()
            },
        ),
        PermissionItem(
            title = stringResource(R.string.perm_title_audio_files),
            why = stringResource(R.string.perm_why_audio_files),
            status = stringResource(R.string.perm_status_not_needed) to null,
            actionLabel = null,
            onAction = null,
        ),
    )

    val checkable = permissionItems.filter { it.status.second != null }
    val grantedCount = checkable.count { it.status.second == true }
    val summaryLabel = stringResource(R.string.perm_summary, grantedCount, checkable.size)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, colors.outline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.ACTION_BACK,
                    contentDescription = stringResource(R.string.setup_back),
                    size = 18.dp,
                    tint = colors.primaryText,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.settings_row_permissions),
                style = typography.h3,
                color = colors.primaryText,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.perm_intro),
                    style = typography.xs,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            item {
                SummaryCard(label = summaryLabel, allGranted = grantedCount == checkable.size)
            }
            item { SectionLabel(coreSectionLabel) }
            items(permissionItems.filter { it.core }) { item ->
                PermissionCard(item = item)
            }
            item { SectionLabel(featuresSectionLabel) }
            items(permissionItems.filter { !it.core }) { item ->
                PermissionCard(item = item)
            }
        }
    }
}

private data class PermissionItem(
    val title: String,
    val why: String,
    val status: Pair<String, Boolean?>,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null,
    val core: Boolean = false,
)

@Composable
private fun PermissionCard(item: PermissionItem) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.title,
                    style = typography.btn,
                    color = colors.forestText,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(text = item.status.first, positive = item.status.second)
            }
            Text(
                text = item.why,
                style = typography.xs,
                color = colors.secondaryText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                val secondary = item.secondaryLabel
                val onSecondary = item.onSecondary
                if (secondary != null && onSecondary != null) {
                    ActionChip(label = secondary, onClick = onSecondary)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                val actionLabel = item.actionLabel
                val onAction = item.onAction
                if (actionLabel != null && onAction != null) {
                    ActionChip(label = actionLabel, onClick = onAction)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, allGranted: Boolean) {
    val colors = FocusHarborTheme.colors
    val tint = if (allGranted) colors.success else colors.forestText
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.elevatedSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Text(
            text = label,
            style = FocusHarborTheme.typography.btn,
            color = tint,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = FocusHarborTheme.typography.tinyLabel,
        color = FocusHarborTheme.colors.secondaryText,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun StatusPill(text: String, positive: Boolean?) {
    val colors = FocusHarborTheme.colors
    val tint = when (positive) {
        true -> colors.success
        false -> colors.error
        null -> colors.secondaryText
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = FocusHarborTheme.typography.tinyLabel,
            color = tint,
        )
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, colors.outline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FocusHarborTheme.typography.xs,
            color = colors.forestText,
        )
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

private fun isDeviceAdminActive(context: Context): Boolean {
    val manager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        ?: return false
    return manager.isAdminActive(ComponentName(context, FocusDeviceAdminReceiver::class.java))
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        ?: return false
    return manager.isIgnoringBatteryOptimizations(context.packageName)
}

/** Starts the first intent that Android can open. Exceptions are caught instead of pre-checking, because package visibility can hide settings activities from resolveActivity. */
private fun launchFirst(context: Context, intents: List<Intent>) {
    for (intent in intents) {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // try the next fallback
        } catch (_: SecurityException) {
            // try the next fallback
        }
    }
}

private fun intentsFor(context: Context, kind: PermissionKind): List<Intent> {
    val packageUri = Uri.fromParts("package", context.packageName, null)
    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    val settings = Intent(Settings.ACTION_SETTINGS)
    return when (kind) {
        PermissionKind.ACCESSIBILITY -> listOf(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            settings,
        )
        PermissionKind.OVERLAY -> listOf(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri),
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            appDetails,
        )
        PermissionKind.USAGE -> listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            appDetails,
            settings,
        )
        PermissionKind.NOTIFICATION_LISTENER -> listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            settings,
        )
        PermissionKind.DEVICE_ADMIN -> listOf(
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(
                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                    ComponentName(context, FocusDeviceAdminReceiver::class.java),
                )
                .putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    context.getString(R.string.device_admin_description),
                ),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            settings,
        )
        PermissionKind.POST_NOTIFICATIONS -> listOf(appDetails, settings)
        PermissionKind.BATTERY -> listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appDetails,
        )
        PermissionKind.BACKGROUND -> {
            val family = OemBatteryGuide.detectCurrentDevice().family
            ProtectionStatusChecker.oemBackgroundComponents(family).map {
                Intent().setComponent(ComponentName(it.packageName, it.className))
            } + appDetails
        }
    }
}
