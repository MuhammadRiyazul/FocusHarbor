package com.focusharbor.service.media

import java.net.URI

/**
 * Rules for the exported Wave media service. Kept free of Android types so they can be unit tested.
 */
object WaveSourcePolicy {

    /** Quran recitations are only fetched from this host, or a subdomain of it. */
    private const val QURAN_HOST = "everyayah.com"

    /**
     * A controller may connect when it is this app, or a system component the platform marks as
     * trusted. Any other app is refused.
     */
    fun isAllowedController(ownPackage: String, controllerPackage: String?, isTrusted: Boolean): Boolean =
        isTrusted || controllerPackage == ownPackage

    /** A custom command is authorised only when it carries the token this process issued. */
    fun isAuthorizedCommand(expectedToken: String?, providedToken: String?): Boolean =
        !expectedToken.isNullOrEmpty() && expectedToken == providedToken

    /**
     * Returns null when [rawUri] may be played for [kind], or the reason it was refused.
     * Quran: https on the approved host only. My Audio: content:// from the document picker only.
     */
    fun sourceRejection(kind: WavePlaybackKind, rawUri: String): String? {
        val scheme = rawUri.substringBefore(':', missingDelimiterValue = "").lowercase()
        return when (kind) {
            WavePlaybackKind.QURAN -> quranRejection(rawUri, scheme)
            WavePlaybackKind.MY_AUDIO ->
                if (scheme == "content") null else "My Audio must be a document picked from the device (content://)"
            else -> "Only Quran and My Audio sources can be played from a command"
        }
    }

    private fun quranRejection(rawUri: String, scheme: String): String? {
        if (scheme != "https") return "Quran sources must use https"
        val host = runCatching { URI(rawUri).host }.getOrNull()?.lowercase()
            ?: return "Quran source URL is malformed"
        return if (host == QURAN_HOST || host.endsWith(".$QURAN_HOST")) {
            null
        } else {
            "Quran source host is not approved"
        }
    }
}
