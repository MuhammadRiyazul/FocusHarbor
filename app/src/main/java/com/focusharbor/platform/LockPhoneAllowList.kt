package com.focusharbor.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Packages that stay openable while the Lock My Phone timer runs, besides the selected apps:
 * the four always-open apps (phone, messages, contacts, camera; see [InstalledAppsResolver]),
 * Android Settings, the home launcher, the default keyboard, System UI, and Focus Harbor itself.
 */
object LockPhoneAllowList {
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    /** Google app, Gemini and Assistant. They are always unlocked and are not offered in the app picker. */
    val GOOGLE_ALWAYS_OPEN_PACKAGES: Set<String> = setOf(
        "com.google.android.googlequicksearchbox",
        "com.google.android.apps.bard",
        "com.google.android.apps.googleassistant",
    )

    // Prompts and system screens needed to unlock or use the phone: fingerprint, face and PIN/password prompts,
    // credential picker, permission dialogs, installer, emergency and call screens.
    private val SYSTEM_SERVICE_PACKAGES = setOf(
        "android",
        "com.android.credentialmanager",
        "com.google.android.gms",
        "com.samsung.android.authfw",
        "com.samsung.android.biometrics.app.setting",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.intentresolver",
        "com.android.emergency",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
    )

    fun exemptPackages(context: Context, systemPackages: Set<String>): Set<String> {
        val packageManager = context.packageManager
        val launchers = runCatching {
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        }.getOrDefault(emptyList()).mapNotNull { it.activityInfo?.packageName }

        val settings = runCatching {
            packageManager.queryIntentActivities(
                Intent(Settings.ACTION_SETTINGS),
                PackageManager.ResolveInfoFlags.of(0L),
            )
        }.getOrDefault(emptyList()).mapNotNull { it.activityInfo?.packageName }

        val keyboard = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull()?.substringBefore('/')?.takeIf { it.isNotBlank() }

        return buildSet {
            addAll(systemPackages)
            addAll(SYSTEM_SERVICE_PACKAGES)
            addAll(GOOGLE_ALWAYS_OPEN_PACKAGES)
            addAll(launchers)
            addAll(settings)
            keyboard?.let(::add)
            add(SYSTEM_UI_PACKAGE)
            add(context.packageName)
        }
    }
}
