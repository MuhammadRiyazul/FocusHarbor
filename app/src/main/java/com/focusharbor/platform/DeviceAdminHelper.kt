package com.focusharbor.platform

import android.app.admin.DevicePolicyManager
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.focusharbor.service.admin.FocusDeviceAdminReceiver

/**
 * Device admin for Uninstall Protection (`04_TRD.md` §4a). The app can only ask Android to
 * activate it. Android may block the request on sideloaded builds until the user allows
 * "restricted settings" in App info, so every path keeps a fallback screen.
 */
object DeviceAdminHelper {

    fun componentName(context: Context): ComponentName =
        ComponentName(context, FocusDeviceAdminReceiver::class.java)

    fun isActive(context: Context): Boolean {
        val manager = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return manager.isAdminActive(componentName(context))
    }

    fun activationIntents(context: Context): List<Intent> = listOf(
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(com.focusharbor.R.string.device_admin_description),
            ),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun securitySettingsIntents(): List<Intent> = listOf(
        Intent(Settings.ACTION_SECURITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun appDetailsIntents(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )

    /** Starts the first intent Android can open. Exceptions are caught instead of pre-checking resolveActivity. */
    fun launchFirst(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            // Keep Settings in this app's task when launched from an Activity, so Back returns here.
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // try the next fallback
            } catch (_: SecurityException) {
                // try the next fallback
            }
        }
        return false
    }
}
