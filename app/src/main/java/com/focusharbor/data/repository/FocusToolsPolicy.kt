package com.focusharbor.data.repository

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Small, deterministic rules shared by the Focus Hub screens and the Accessibility service.
 * All persisted deadlines are wall-clock epoch milliseconds; the short hard-lock countdown itself
 * is still monotonic and remains owned by AttemptCounter.
 */
object FocusToolsPolicy {
    const val KEEP_ME_OUT_MINUTES = 10
    const val DEFAULT_LOCK_PHONE_MINUTES = 30
    const val MAX_LOCK_PHONE_APPS = 3
    const val DEFAULT_LOCK_PHONE_MASCOT = "pine"
    val LOCK_PHONE_MASCOT_IDS: Set<String> = setOf(
        "pine", "maple", "cherry", "juniper", "leaning", "ginkgo", "rockgarden", "grove", "slim", "snow",
    )

    const val HONESTY_FREQUENCY_ALWAYS = "always"
    const val HONESTY_FREQUENCY_HOURLY = "hourly"
    const val HONESTY_FREQUENCY_DAILY = "daily"
    const val HONESTY_FREQUENCY_STUDY = "study"
    const val HONESTY_AFTER_QUESTION = "question"
    const val HONESTY_AFTER_AUTO = "auto"
    val HONESTY_PAUSE_LADDER: List<Int> = listOf(3, 5, 10, 20, 30)

    private const val HOUR_MS = 60L * 60L * 1_000L
    private const val DAY_MS = 24L * HOUR_MS

    private val packageAliases: Map<String, Set<String>> = mapOf(
        "instagram" to setOf("com.instagram.android"),
        "facebook" to setOf("com.facebook.katana", "com.facebook.orca"),
        "fblite" to setOf("com.facebook.lite"),
        "youtube" to setOf("com.google.android.youtube"),
        "tiktok" to setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go"),
        "x" to setOf("com.twitter.android", "com.x.android"),
        "reddit" to setOf("com.reddit.frontpage"),
        "linkedin" to setOf("com.linkedin.android"),
        "snapchat" to setOf("com.snapchat.android"),
        "whatsapp" to setOf("com.whatsapp", "com.whatsapp.w4b"),
        "browser" to setOf("com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.brave.browser", "com.microsoft.emmx", "com.opera.browser"),
        "calculator" to setOf("com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.miui.calculator", "com.oneplus.calculator"),
        "notion" to setOf("notion.id"),
        "gmail" to setOf("com.google.android.gm"),
        "ludo" to setOf("com.ludo.king", "com.gametion.ludokinggame"),
    )

    fun parseKeepMeOut(raw: String?): List<KeepMeOutEntry> = runCatching {
        PrototypeDefaults.json.decodeFromString<List<KeepMeOutEntry>>(raw.orEmpty())
            .filter { it.appPackage.isNotBlank() && it.until > it.startedAt }
            .distinctBy { it.id }
            .takeLast(250)
    }.getOrDefault(emptyList())

    fun parseLockPhone(raw: String?): LockPhoneState = runCatching {
        normaliseLockPhone(PrototypeDefaults.json.decodeFromString<LockPhoneState>(raw.orEmpty()))
    }.getOrDefault(PrototypeDefaults.defaultLockPhoneState())

    fun parseHonestyReminder(raw: String?): HonestyReminderState = runCatching {
        normaliseHonestyReminder(PrototypeDefaults.json.decodeFromString<HonestyReminderState>(raw.orEmpty()))
    }.getOrDefault(PrototypeDefaults.defaultHonestyReminderState())

    fun encodeKeepMeOut(entries: List<KeepMeOutEntry>): String =
        PrototypeDefaults.json.encodeToString(entries)

    fun encodeLockPhone(state: LockPhoneState): String =
        PrototypeDefaults.json.encodeToString(normaliseLockPhone(state))

    fun encodeHonestyReminder(state: HonestyReminderState): String =
        PrototypeDefaults.json.encodeToString(normaliseHonestyReminder(state))

    const val REFLECT_PAUSE_STYLE_CARD = "card"
    const val REFLECT_PAUSE_STYLE_BANNER = "banner"
    val REFLECT_PAUSE_MINUTE_CHOICES: List<Int> = listOf(5, 10, 15, 30)
    const val REFLECT_PAUSE_MINUTE_MIN = 1
    const val REFLECT_PAUSE_MINUTE_MAX = 180
    /** Sentinel chip in the minutes row that opens the custom-minutes dialog. Never stored. */
    const val REFLECT_PAUSE_CUSTOM_MINUTES_CHOICE = -1
    const val REFLECT_PAUSE_MESSAGE_MAX_LENGTH = 80
    const val REFLECT_PAUSE_MAX_MESSAGES = 30

    /** True when Reflect Pause is on and the app is one of the picked apps. */
    fun reflectPauseAppPicked(state: ReflectPauseState, packageName: String, displayName: String): Boolean =
        state.on && matchesAppIdentifier(state.apps, packageName, displayName)

    /**
     * Picks one of the messages that are on, at random. Avoids repeating [previous] when another
     * message is available. Returns null when no message is on.
     */
    fun pickReflectPauseMessage(
        state: ReflectPauseState,
        previous: String?,
        random: java.util.Random = java.util.Random(),
    ): String? {
        val on = state.messages.filter { it.on }.map { it.text }
        if (on.isEmpty()) return null
        val pool = if (on.size > 1 && previous != null) on.filter { it != previous }.ifEmpty { on } else on
        return pool[random.nextInt(pool.size)]
    }

    fun parseReflectPause(raw: String?): ReflectPauseState = runCatching {
        normaliseReflectPause(PrototypeDefaults.json.decodeFromString<ReflectPauseState>(raw.orEmpty()))
    }.getOrDefault(ReflectPauseState())

    fun encodeReflectPause(state: ReflectPauseState): String =
        PrototypeDefaults.json.encodeToString(normaliseReflectPause(state))

    fun normaliseReflectPause(state: ReflectPauseState): ReflectPauseState {
        val apps = state.apps.map(String::trim).filter(String::isNotBlank).distinct().take(100)
        val style = state.style.trim().lowercase(Locale.ROOT).takeIf {
            it == REFLECT_PAUSE_STYLE_CARD || it == REFLECT_PAUSE_STYLE_BANNER
        } ?: REFLECT_PAUSE_STYLE_CARD
        val minutes = state.minutes.takeIf { it in REFLECT_PAUSE_MINUTE_MIN..REFLECT_PAUSE_MINUTE_MAX } ?: 10
        val seen = HashSet<String>()
        val cleaned = state.messages.mapNotNull { message ->
            val text = message.text.trim().take(REFLECT_PAUSE_MESSAGE_MAX_LENGTH)
            if (text.isEmpty() || !seen.add(text)) null else message.copy(text = text)
        }.take(REFLECT_PAUSE_MAX_MESSAGES)
        val messages = when {
            cleaned.isEmpty() -> PrototypeDefaults.reflectPauseMessages()
            cleaned.none { it.on } -> cleaned.mapIndexed { index, message -> if (index == 0) message.copy(on = true) else message }
            else -> cleaned
        }
        return ReflectPauseState(
            on = state.on && apps.isNotEmpty(),
            apps = apps,
            style = style,
            minutes = minutes,
            messages = messages,
        )
    }

    fun normaliseKeepMeOut(entries: List<KeepMeOutEntry>): List<KeepMeOutEntry> = entries
        .filter { it.id.isNotBlank() && it.appPackage.isNotBlank() && it.until > it.startedAt }
        .distinctBy { it.id }
        .takeLast(250)

    fun normaliseLockPhone(state: LockPhoneState): LockPhoneState {
        val apps = state.apps.asSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
            .take(MAX_LOCK_PHONE_APPS)
            .toList()
        val until = state.until?.takeIf { it > 0L }
        val startedAt = state.startedAt?.takeIf { it > 0L }
        val active = state.on && until != null && startedAt != null && until > startedAt && apps.isNotEmpty()
        return LockPhoneState(
            on = active,
            until = if (active) until else null,
            apps = apps,
            startedAt = if (active) startedAt else null,
            mascot = state.mascot.takeIf { it in LOCK_PHONE_MASCOT_IDS } ?: DEFAULT_LOCK_PHONE_MASCOT,
        )
    }

    fun normaliseHonestyReminder(state: HonestyReminderState): HonestyReminderState {
        val frequency = state.frequency.trim().lowercase(Locale.ROOT).takeIf {
            it in setOf(HONESTY_FREQUENCY_ALWAYS, HONESTY_FREQUENCY_HOURLY, HONESTY_FREQUENCY_DAILY, HONESTY_FREQUENCY_STUDY)
        } ?: HONESTY_FREQUENCY_ALWAYS
        val cleanLastShown = state.lastShown.entries
            .filter { it.key.isNotBlank() && it.value > 0L }
            .sortedByDescending { it.value }
            .take(100)
            .associate { it.key to it.value }
        val cleanOpens = state.opens.entries
            .filter { it.key.isNotBlank() }
            .take(100)
            .associate { it.key to it.value.coerceAtLeast(0) }
        return state.copy(
            on = state.on && state.apps.any { it.isNotBlank() },
            frequency = frequency,
            apps = state.apps.asSequence().map(String::trim).filter(String::isNotBlank).distinct().take(100).toList(),
            count = state.count.coerceAtLeast(0),
            lastShown = cleanLastShown,
            seconds = HONESTY_PAUSE_LADDER.firstOrNull { it >= state.seconds } ?: 30,
            after = if (state.after == HONESTY_AFTER_AUTO) HONESTY_AFTER_AUTO else HONESTY_AFTER_QUESTION,
            text = state.text.trim().take(240),
            opens = cleanOpens,
            pauses = state.pauses.coerceAtLeast(0),
            pausedMs = state.pausedMs.coerceAtLeast(0L),
            dayOpens = state.dayOpens.entries
                .filter { it.key.isNotBlank() }
                .take(100)
                .associate { it.key to it.value.coerceAtLeast(0) },
            overlayTheme = state.overlayTheme.takeIf { it == "purple" || it == "green" } ?: "green",
            dayPausedMs = state.dayPausedMs.coerceAtLeast(0L),
            dayCompleted = state.dayCompleted.coerceAtLeast(0),
        )
    }

    fun activeKeepMeOutEntry(
        entries: List<KeepMeOutEntry>,
        packageName: String,
        nowMillis: Long,
    ): KeepMeOutEntry? = entries
        .asSequence()
        .filter { it.appPackage == packageName && it.startedAt <= nowMillis && nowMillis < it.until }
        .maxByOrNull { it.until }

    fun addKeepMeOutEntry(
        entries: List<KeepMeOutEntry>,
        packageName: String,
        nowMillis: Long,
        durationMinutes: Int = KEEP_ME_OUT_MINUTES,
    ): List<KeepMeOutEntry> {
        val safePackage = packageName.trim()
        if (safePackage.isBlank()) return normaliseKeepMeOut(entries)
        val startedAt = nowMillis.coerceAtLeast(1L)
        val fresh = KeepMeOutEntry(
            id = "$safePackage-${UUID.randomUUID()}",
            appPackage = safePackage,
            startedAt = startedAt,
            until = startedAt + durationMinutes.coerceIn(1, 240) * 60_000L,
        )
        return normaliseKeepMeOut(entries.filterNot { it.appPackage == safePackage } + fresh)
    }

    fun isLockPhoneActive(state: LockPhoneState, nowMillis: Long): Boolean =
        state.on &&
            state.startedAt?.let { nowMillis >= it } == true &&
            state.until?.let { nowMillis < it } == true &&
            state.apps.isNotEmpty()

    /**
     * Stay-on model: while the lock is active, every app is blocked except the selected apps and
     * [exemptPackages] (phone, messages, contacts, camera, settings, launcher, system UI, keyboard).
     */
    fun lockPhoneBlocks(
        state: LockPhoneState,
        packageName: String,
        nowMillis: Long,
        exemptPackages: Set<String>,
    ): Boolean =
        isLockPhoneActive(state, nowMillis) &&
            packageName.isNotBlank() &&
            packageName !in state.apps &&
            packageName !in exemptPackages

    fun honestyReminderShouldShow(
        state: HonestyReminderState,
        packageName: String,
        displayName: String,
        nowMillis: Long,
        studyActive: Boolean = false,
    ): Boolean {
        if (!state.on || !matchesAppIdentifier(state.apps, packageName, displayName)) return false
        if (state.frequency == HONESTY_FREQUENCY_STUDY) return studyActive
        val lastShown = state.lastShown[packageName]
            ?: appIdForPackage(packageName, displayName)?.let(state.lastShown::get)
            ?: return true
        return when (state.frequency) {
            HONESTY_FREQUENCY_HOURLY -> nowMillis - lastShown >= HOUR_MS
            HONESTY_FREQUENCY_DAILY -> nowMillis - lastShown >= DAY_MS
            else -> true
        }
    }

    /** Counts one pause the user waited out and continued from, for today. */
    fun recordHonestyPauseCompleted(state: HonestyReminderState, nowMillis: Long): HonestyReminderState {
        val date = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val sameDay = state.day == date
        return normaliseHonestyReminder(
            state.copy(
                day = date,
                dayCompleted = (if (sameDay) state.dayCompleted else 0) + 1,
            ),
        )
    }

    /**
     * Counts one real open of a tracked app for today. Called once per foreground entry, before the
     * reminder decision, so it counts every open even when the reminder frequency skips the overlay.
     */
    fun recordHonestyAppOpen(
        state: HonestyReminderState,
        packageName: String,
        displayName: String,
        nowMillis: Long,
    ): HonestyReminderState {
        if (!state.on || !matchesAppIdentifier(state.apps, packageName, displayName)) return state
        val date = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val sameDay = state.day == date
        val baseOpens = if (sameDay) state.dayOpens else emptyMap()
        return normaliseHonestyReminder(
            state.copy(
                day = date,
                count = if (sameDay) state.count else 0,
                dayOpens = baseOpens + (packageName to ((baseOpens[packageName] ?: 0) + 1)),
                dayPausedMs = if (sameDay) state.dayPausedMs else 0L,
                dayCompleted = if (sameDay) state.dayCompleted else 0,
            ),
        )
    }

    fun recordHonestyReminderShown(
        state: HonestyReminderState,
        packageName: String,
        nowMillis: Long,
        pauseSeconds: Int = state.seconds,
    ): HonestyReminderState {
        val date = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        val dayCount = if (state.day == date) state.count else 0
        val opens = (state.opens + (packageName to ((state.opens[packageName] ?: 0) + 1)))
            .entries
            .sortedByDescending { it.value }
            .take(100)
            .associate { it.key to it.value }
        return normaliseHonestyReminder(
            state.copy(
                day = date,
                count = dayCount + 1,
                lastShown = state.lastShown + (packageName to nowMillis),
                opens = opens,
                pauses = state.pauses.coerceAtLeast(0) + 1,
                pausedMs = state.pausedMs.coerceAtLeast(0L) + pauseSeconds.coerceIn(1, 30) * 1_000L,
                dayOpens = if (state.day == date) state.dayOpens else emptyMap(),
                dayCompleted = if (state.day == date) state.dayCompleted else 0,
                dayPausedMs = (if (state.day == date) state.dayPausedMs else 0L) +
                    pauseSeconds.coerceIn(1, 30) * 1_000L,
            ),
        )
    }

    fun matchesAppIdentifier(
        identifiers: Collection<String>,
        packageName: String,
        displayName: String = "",
    ): Boolean {
        val selected = identifiers.mapTo(hashSetOf()) { it.trim().lowercase(Locale.ROOT) }
        val pkg = packageName.trim().lowercase(Locale.ROOT)
        if (pkg.isBlank()) return false
        if (pkg in selected) return true
        val appId = appIdForPackage(packageName, displayName) ?: return false
        return appId in selected
    }

    fun appIdForPackage(packageName: String, displayName: String = ""): String? {
        val pkg = packageName.trim().lowercase(Locale.ROOT)
        packageAliases.entries.firstOrNull { (_, aliases) -> pkg in aliases }?.let { return it.key }
        val normalizedName = displayName.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        return when (normalizedName) {
            "instagram" -> "instagram"
            "facebook" -> "facebook"
            "facebook lite" -> "fblite"
            "youtube", "youtube music" -> "youtube"
            "tiktok", "tik tok" -> "tiktok"
            "x", "twitter" -> "x"
            "reddit" -> "reddit"
            "linkedin" -> "linkedin"
            "snapchat" -> "snapchat"
            "whatsapp" -> "whatsapp"
            "chrome", "browser" -> "browser"
            "calculator" -> "calculator"
            "notion" -> "notion"
            "gmail" -> "gmail"
            "ludo king" -> "ludo"
            else -> null
        }
    }

    /** Identifier used by app pickers while retaining the legacy social-app IDs in JSON defaults. */
    fun appSelectionKey(packageName: String, displayName: String): String =
        appIdForPackage(packageName, displayName) ?: packageName
}
