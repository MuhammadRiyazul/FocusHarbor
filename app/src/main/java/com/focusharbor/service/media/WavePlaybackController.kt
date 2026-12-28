package com.focusharbor.service.media

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WavePlaybackKind { NONE, AMBIENT, QURAN, MY_AUDIO }

data class WavePlaybackState(
    val layers: Map<String, Int> = emptyMap(),
    /** The visible/primary title: a Quran or My Audio title when one is loaded, otherwise the ambient mix title. */
    val title: String = "",
    /** AMBIENT when ambience is the primary item; QURAN/MY_AUDIO when an external source is loaded. */
    val kind: WavePlaybackKind = WavePlaybackKind.NONE,
    /** True while either the source or any ambient layer is playing. */
    val isPlaying: Boolean = false,
    /** Global output master; source and ambient channel levels remain independently adjustable. */
    val masterVolume: Int = 80,
    /** Keep Quran and My Audio trims separate when switching between loaded sources. */
    val quranVolume: Int = 80,
    val myAudioVolume: Int = 80,
    /** Primary media URI: source URI for Quran/My Audio, first ambient URI for an ambient-only mix. */
    val mediaUri: String? = null,
    /** Provider MIME type for My Audio; helps Media3 decode extensionless document URIs. */
    val mediaMimeType: String? = null,
    /** Quran surah queue; empty for My Audio and ambient playback. */
    val mediaUris: List<String> = emptyList(),
    /** Exact repository recording URL for every active ambient layer. */
    val layerUris: Map<String, String> = emptyMap(),
    val quranSurahNumber: Int? = null,
    val quranReciterId: String? = null,
    val error: Boolean = false,
    /** Error flags stay source-specific so an ambient stream failure is not reported as a bad local file. */
    val sourceError: Boolean = false,
    val ambientError: Boolean = false,
    /** Ambient state is independent of the optional Quran/My Audio source. */
    val ambientTitle: String = "",
    val ambientIsPlaying: Boolean = false,
    val sourceIsPlaying: Boolean = false,
) {
    /** The channel trim sent to Media3 for the currently loaded Quran/My Audio source. */
    val sourceVolume: Int
        get() = when (kind) {
            WavePlaybackKind.QURAN -> quranVolume
            WavePlaybackKind.MY_AUDIO -> myAudioVolume
            else -> 80
        }
}

/** Owns the Wave player state shared by Compose and the background MediaSessionService. */
class WavePlaybackController(context: Context) {
    private val appContext = context.applicationContext

    /**
     * Per-process secret so the exported [WaveMediaSessionService] can tell its own app's
     * control intents (ACTION_PLAY_MEDIA, ACTION_CLEAR, etc.) apart from intents that any other
     * installed app could send to the same exported component. Never persisted or exposed
     * outside this process, so another app cannot guess or read it.
     */
    val authToken: String = java.util.UUID.randomUUID().toString()

    private val mutableState = MutableStateFlow(WavePlaybackState())
    val state = mutableState.asStateFlow()

    /** Adds or replaces the ambient mix without stopping a currently loaded Quran/My Audio source. */
    suspend fun playAmbient(
        layers: Map<String, Int>,
        title: String,
        masterVolume: Int,
    ) {
        val safeLayers = layers
            .filterValues { it > 0 }
            .mapValues { (_, value) -> value.coerceIn(0, 100) }
            .toSortedMap()
        if (safeLayers.isEmpty()) {
            clearAmbient()
            return
        }

        val sourceUris = safeLayers.keys.associateWith { id -> WaveSoundSources.urlFor(id).orEmpty() }
        val missingSourceIds = sourceUris.filterValues { it.isBlank() }.keys
        if (missingSourceIds.isNotEmpty()) {
            Log.e(TAG, "No repository recording is mapped for sound IDs: $missingSourceIds")
            reportAmbientPlaybackError()
            return
        }

        val current = mutableState.value
        val volume = masterVolume.coerceIn(0, 100)
        val hasSource = current.hasExternalSource()
        val next = current.copy(
            layers = safeLayers,
            title = if (hasSource) current.title else title,
            kind = if (hasSource) current.kind else WavePlaybackKind.AMBIENT,
            isPlaying = true,
            masterVolume = volume,
            mediaUri = if (hasSource) current.mediaUri else sourceUris.values.first(),
            mediaUris = if (hasSource) current.mediaUris else emptyList(),
            layerUris = sourceUris,
            ambientTitle = title,
            ambientIsPlaying = true,
            error = false,
            ambientError = false,
        )
        mutableState.value = next
        startAmbientMedia(next)
    }

    /** Replaces the Quran/My Audio source while retaining any active ambient layers. */
    fun playExternal(
        uri: String,
        title: String,
        kind: WavePlaybackKind,
        masterVolume: Int,
        mimeType: String? = null,
        sourceVolume: Int? = null,
    ) {
        require(kind == WavePlaybackKind.QURAN || kind == WavePlaybackKind.MY_AUDIO)
        val current = mutableState.value
        val volume = masterVolume.coerceIn(0, 100)
        val selectedSourceVolume = sourceVolume?.coerceIn(0, 100) ?: when (kind) {
            WavePlaybackKind.QURAN -> current.quranVolume
            WavePlaybackKind.MY_AUDIO -> current.myAudioVolume
            else -> 80
        }
        val next = current.copy(
            title = title,
            kind = kind,
            isPlaying = true,
            masterVolume = volume,
            quranVolume = if (kind == WavePlaybackKind.QURAN) selectedSourceVolume else current.quranVolume,
            myAudioVolume = if (kind == WavePlaybackKind.MY_AUDIO) selectedSourceVolume else current.myAudioVolume,
            mediaUri = uri,
            mediaMimeType = mimeType?.trim()?.takeIf { it.startsWith("audio/", ignoreCase = true) },
            mediaUris = emptyList(),
            quranSurahNumber = null,
            quranReciterId = null,
            sourceIsPlaying = true,
            error = false,
            sourceError = false,
        )
        mutableState.value = next
        startMedia(next, repeat = kind == WavePlaybackKind.MY_AUDIO)
    }

    /** Plays every verse in the chosen surah as a sequential Media3 queue, preserving ambience. */
    fun playQuran(
        ayahUris: List<String>,
        title: String,
        masterVolume: Int,
        surahNumber: Int,
        reciterId: String,
    ) {
        val safeUris = ayahUris.map { it.trim() }.filter { it.startsWith("https://") }
        if (safeUris.isEmpty()) {
            reportSourcePlaybackError()
            return
        }
        val current = mutableState.value
        val volume = masterVolume.coerceIn(0, 100)
        val next = current.copy(
            title = title,
            kind = WavePlaybackKind.QURAN,
            isPlaying = true,
            masterVolume = volume,
            mediaUri = safeUris.first(),
            mediaMimeType = null,
            mediaUris = safeUris,
            quranSurahNumber = surahNumber.coerceIn(1, 114),
            quranReciterId = reciterId,
            sourceIsPlaying = true,
            error = false,
            sourceError = false,
        )
        mutableState.value = next
        startMedia(next, repeat = false)
    }

    /** Global pause, matching the prototype's Stop control: retain every loaded item/mix. */
    fun pause() {
        val current = mutableState.value
        if (current.kind == WavePlaybackKind.NONE) return
        mutableState.value = current.copy(
            isPlaying = false,
            sourceIsPlaying = if (current.hasExternalSource()) false else current.sourceIsPlaying,
            ambientIsPlaying = if (current.layers.isNotEmpty()) false else current.ambientIsPlaying,
            error = false,
            sourceError = false,
            ambientError = false,
        )
        startServiceSafely(serviceIntent(WaveMediaSessionService.ACTION_PAUSE))
    }

    /** Resumes all loaded Wave audio, including an ambient mix and a Quran/My Audio source together. */
    fun resume() {
        val current = mutableState.value
        if (current.kind == WavePlaybackKind.NONE) return
        val hasSource = current.hasExternalSource()
        val hasAmbient = current.layers.isNotEmpty()
        if (!hasSource && !hasAmbient) return

        val next = current.copy(
            isPlaying = hasSource || hasAmbient,
            sourceIsPlaying = hasSource,
            ambientIsPlaying = hasAmbient,
            error = false,
            sourceError = false,
            ambientError = false,
        )
        mutableState.value = next
        startServiceSafely(
            serviceIntent(WaveMediaSessionService.ACTION_RESUME).apply {
                putPlaybackPayload(next)
            },
        )
    }

    /** Pauses or resumes only Quran/My Audio, leaving the ambient mix untouched. */
    fun toggleSourcePlayback() {
        val current = mutableState.value
        if (!current.hasExternalSource()) return
        val shouldPlay = !current.sourceIsPlaying
        val next = current.copy(
            sourceIsPlaying = shouldPlay,
            isPlaying = shouldPlay || current.ambientIsPlaying,
            error = false,
            sourceError = false,
        )
        mutableState.value = next
        val action = if (shouldPlay) {
            WaveMediaSessionService.ACTION_RESUME_SOURCE
        } else {
            WaveMediaSessionService.ACTION_PAUSE_SOURCE
        }
        startServiceSafely(serviceIntent(action).apply { putPlaybackPayload(next) })
    }

    /** Pauses or resumes only the ambient layers, leaving Quran/My Audio untouched. */
    fun toggleAmbientPlayback() {
        val current = mutableState.value
        if (current.layers.isEmpty()) return
        val shouldPlay = !current.ambientIsPlaying
        val next = current.copy(
            ambientIsPlaying = shouldPlay,
            isPlaying = shouldPlay || current.sourceIsPlaying,
            error = false,
            ambientError = false,
        )
        mutableState.value = next
        val action = if (shouldPlay) {
            WaveMediaSessionService.ACTION_RESUME_AMBIENT
        } else {
            WaveMediaSessionService.ACTION_PAUSE_AMBIENT
        }
        startServiceSafely(serviceIntent(action).apply { putPlaybackPayload(next) })
    }

    fun togglePlayback() {
        if (mutableState.value.isPlaying) pause() else resume()
    }

    /** Applies the global output level after the independent source and ambient layer trims. */
    fun setMasterVolume(volume: Int) {
        val safe = volume.coerceIn(0, 100)
        val current = mutableState.value
        mutableState.value = current.copy(masterVolume = safe)
        if (current.kind != WavePlaybackKind.NONE) {
            startServiceSafely(
                serviceIntent(WaveMediaSessionService.ACTION_SET_VOLUME).apply {
                    putExtra(WaveMediaSessionService.EXTRA_VOLUME, safe)
                },
            )
        }
    }

    /** Changes only the loaded Quran/My Audio channel trim, never the ambient layer levels. */
    fun setSourceVolume(volume: Int) {
        val safe = volume.coerceIn(0, 100)
        val current = mutableState.value
        val next = when (current.kind) {
            WavePlaybackKind.QURAN -> current.copy(quranVolume = safe)
            WavePlaybackKind.MY_AUDIO -> current.copy(myAudioVolume = safe)
            else -> return
        }
        mutableState.value = next
        startServiceSafely(
            serviceIntent(WaveMediaSessionService.ACTION_SET_SOURCE_VOLUME).apply {
                putExtra(WaveMediaSessionService.EXTRA_SOURCE_VOLUME, safe)
            },
        )
    }

    /** Loads the saved My Audio trim without affecting Quran or ambient playback. */
    fun setMyAudioVolume(volume: Int) {
        val safe = volume.coerceIn(0, 100)
        val current = mutableState.value
        mutableState.value = current.copy(myAudioVolume = safe)
        if (current.kind == WavePlaybackKind.MY_AUDIO) {
            startServiceSafely(
                serviceIntent(WaveMediaSessionService.ACTION_SET_SOURCE_VOLUME).apply {
                    putExtra(WaveMediaSessionService.EXTRA_SOURCE_VOLUME, safe)
                },
            )
        }
    }

    /** Updates layer levels live without reopening the remote streams or interrupting a source. */
    fun setLayerVolumes(layers: Map<String, Int>) {
        val current = mutableState.value
        if (current.layers.isEmpty() || current.layerUris.isEmpty()) return
        val safeLayers = layers
            .filterKeys { it in current.layerUris }
            .mapValues { (_, value) -> value.coerceIn(0, 100) }
            .toSortedMap()
        if (safeLayers.isEmpty()) return

        mutableState.value = current.copy(layers = safeLayers)
        startServiceSafely(
            serviceIntent(WaveMediaSessionService.ACTION_SET_LAYER_VOLUMES).apply {
                putAmbientPayload(safeLayers, current.layerUris)
            },
        )
    }

    /** Removes only the ambient mix; a playing Quran/My Audio source continues. */
    fun clearAmbient() {
        val current = mutableState.value
        if (current.layers.isEmpty()) return
        if (current.hasExternalSource()) {
            mutableState.value = current.copy(
                layers = emptyMap(),
                layerUris = emptyMap(),
                ambientTitle = "",
                ambientIsPlaying = false,
                isPlaying = current.sourceIsPlaying,
                error = false,
                ambientError = false,
            )
        } else {
            mutableState.value = WavePlaybackState(
                masterVolume = current.masterVolume,
                quranVolume = current.quranVolume,
                myAudioVolume = current.myAudioVolume,
            )
        }
        startServiceSafely(serviceIntent(WaveMediaSessionService.ACTION_CLEAR_AMBIENT))
    }

    /** Removes only Quran/My Audio; any ambient layers continue playing. */
    fun clearSource() {
        val current = mutableState.value
        if (!current.hasExternalSource()) return
        if (current.layers.isNotEmpty()) {
            val ambientUri = current.layerUris.values.firstOrNull()
            mutableState.value = current.copy(
                title = current.ambientTitle.ifBlank { "Ambient mix" },
                kind = WavePlaybackKind.AMBIENT,
                isPlaying = current.ambientIsPlaying,
                mediaUri = ambientUri,
                mediaMimeType = null,
                mediaUris = emptyList(),
                quranSurahNumber = null,
                quranReciterId = null,
                sourceIsPlaying = false,
                error = false,
                sourceError = false,
            )
        } else {
            mutableState.value = WavePlaybackState(
                masterVolume = current.masterVolume,
                quranVolume = current.quranVolume,
                myAudioVolume = current.myAudioVolume,
            )
        }
        startServiceSafely(serviceIntent(WaveMediaSessionService.ACTION_CLEAR_SOURCE))
    }

    /** Clears both the source and all ambience. */
    fun clear() {
        val current = mutableState.value
        val hadMedia = current.kind != WavePlaybackKind.NONE || current.layers.isNotEmpty()
        mutableState.value = WavePlaybackState(
            masterVolume = current.masterVolume,
            quranVolume = current.quranVolume,
            myAudioVolume = current.myAudioVolume,
        )
        if (hadMedia) startServiceSafely(serviceIntent(WaveMediaSessionService.ACTION_CLEAR))
        releaseNotificationController()
    }

    /**
     * Media3 posts the playback notification only while a MediaController is connected to the session.
     * Wave starts playback with startService, so this app connects one itself and keeps it while Wave plays.
     * Released again by [clear].
     */
    private var notificationController: MediaController? = null
    private var connectingNotificationController = false

    private fun ensureNotificationController() {
        if (notificationController != null || connectingNotificationController) return
        connectingNotificationController = true
        try {
            val token = SessionToken(appContext, ComponentName(appContext, WaveMediaSessionService::class.java))
            val future = MediaController.Builder(appContext, token).buildAsync()
            future.addListener({
                connectingNotificationController = false
                try {
                    notificationController = future.get()
                } catch (error: Exception) {
                    Log.w(TAG, "Could not connect the Wave notification controller", error)
                }
            }, ContextCompat.getMainExecutor(appContext))
        } catch (error: Exception) {
            connectingNotificationController = false
            Log.w(TAG, "Could not create the Wave notification controller", error)
        }
    }

    private fun releaseNotificationController() {
        notificationController?.release()
        notificationController = null
    }

    internal fun reportMainPlayerState(playing: Boolean, playerKind: WavePlaybackKind) {
        val current = mutableState.value
        when (playerKind) {
            WavePlaybackKind.QURAN, WavePlaybackKind.MY_AUDIO -> {
                if (current.hasExternalSource()) {
                    mutableState.value = current.copy(
                        sourceIsPlaying = playing,
                        isPlaying = playing || current.ambientIsPlaying,
                    )
                }
            }
            WavePlaybackKind.AMBIENT -> {
                if (current.layers.isNotEmpty()) {
                    mutableState.value = current.copy(
                        ambientIsPlaying = playing,
                        isPlaying = playing || current.sourceIsPlaying,
                        error = if (playing) false else current.error,
                    )
                }
            }
            WavePlaybackKind.NONE -> Unit
        }
    }

    internal fun reportPlaybackError() {
        val current = mutableState.value
        mutableState.value = current.copy(
            isPlaying = current.sourceIsPlaying || current.ambientIsPlaying,
            error = true,
        )
    }

    internal fun reportSourcePlaybackError() {
        val current = mutableState.value
        mutableState.value = current.copy(
            sourceIsPlaying = false,
            isPlaying = current.ambientIsPlaying,
            error = true,
            sourceError = true,
        )
    }

    internal fun reportAmbientPlaybackError() {
        val current = mutableState.value
        mutableState.value = current.copy(
            ambientIsPlaying = false,
            isPlaying = current.sourceIsPlaying,
            error = true,
            ambientError = true,
        )
    }

    /** Removes one failed ambient stream while keeping healthy layers and any external source live. */
    internal fun reportAmbientLayerError(layerId: String) {
        val current = mutableState.value
        if (layerId !in current.layers) return

        val remainingLayers = current.layers - layerId
        val remainingUris = current.layerUris - layerId
        val hasSource = current.hasExternalSource()
        val hasAmbient = remainingLayers.isNotEmpty()
        if (!hasSource && !hasAmbient) {
            mutableState.value = WavePlaybackState(
                masterVolume = current.masterVolume,
                quranVolume = current.quranVolume,
                myAudioVolume = current.myAudioVolume,
                error = true,
                ambientError = true,
            )
            return
        }

        mutableState.value = current.copy(
            layers = remainingLayers,
            layerUris = remainingUris,
            ambientTitle = current.ambientTitle.takeIf { hasAmbient }.orEmpty(),
            isPlaying = current.sourceIsPlaying || (current.ambientIsPlaying && hasAmbient),
            mediaUri = current.mediaUri.takeIf { hasSource || hasAmbient },
            mediaMimeType = current.mediaMimeType.takeIf { hasSource },
            mediaUris = current.mediaUris.takeIf { hasSource }.orEmpty(),
            quranSurahNumber = current.quranSurahNumber.takeIf { hasSource },
            quranReciterId = current.quranReciterId.takeIf { hasSource },
            sourceIsPlaying = current.sourceIsPlaying && hasSource,
            ambientIsPlaying = current.ambientIsPlaying && hasAmbient,
            kind = when {
                hasSource -> current.kind
                hasAmbient -> WavePlaybackKind.AMBIENT
                else -> WavePlaybackKind.NONE
            },
            title = when {
                hasSource || hasAmbient -> current.title
                else -> ""
            },
            error = true,
            ambientError = true,
        )
    }

    internal fun reportSourceEnded() {
        val current = mutableState.value
        mutableState.value = current.copy(
            sourceIsPlaying = false,
            isPlaying = current.ambientIsPlaying,
        )
    }

    internal fun reportCleared() {
        val current = mutableState.value
        mutableState.value = WavePlaybackState(
            masterVolume = current.masterVolume,
            quranVolume = current.quranVolume,
            myAudioVolume = current.myAudioVolume,
        )
    }

    /**
     * Playback starts from the visible Wave UI. Start the MediaSessionService as a regular
     * service and let Media3 promote it when the session has a media item. Calling
     * startForegroundService() here creates a system deadline before Media3 has had a chance
     * to publish its playback notification, which was producing
     * ForegroundServiceDidNotStartInTimeException on some device/player transitions.
     */
    private fun startAmbientMedia(state: WavePlaybackState) {
        ensureNotificationController()
        val intent = serviceIntent(WaveMediaSessionService.ACTION_PLAY_AMBIENT).apply {
            putPlaybackPayload(state)
        }
        try {
            appContext.startService(intent)
        } catch (error: Exception) {
            Log.e(TAG, "Could not start Wave ambient playback service", error)
            reportAmbientPlaybackError()
        }
    }

    private fun startMedia(state: WavePlaybackState, repeat: Boolean) {
        ensureNotificationController()
        val intent = serviceIntent(WaveMediaSessionService.ACTION_PLAY_MEDIA).apply {
            putPlaybackPayload(state)
            putExtra(WaveMediaSessionService.EXTRA_REPEAT, repeat)
        }
        try {
            appContext.startService(intent)
        } catch (error: Exception) {
            Log.e(TAG, "Could not start Wave media playback service", error)
            reportSourcePlaybackError()
        }
    }

    private fun Intent.putPlaybackPayload(state: WavePlaybackState) {
        putExtra(WaveMediaSessionService.EXTRA_KIND, state.kind.name)
        putExtra(WaveMediaSessionService.EXTRA_TITLE, state.title)
        putExtra(WaveMediaSessionService.EXTRA_AMBIENT_TITLE, state.ambientTitle)
        putExtra(WaveMediaSessionService.EXTRA_VOLUME, state.masterVolume)
        putExtra(WaveMediaSessionService.EXTRA_SOURCE_VOLUME, state.sourceVolume)
        putExtra(WaveMediaSessionService.EXTRA_REPEAT, state.kind != WavePlaybackKind.QURAN)
        putExtra(WaveMediaSessionService.EXTRA_SOURCE_PLAYING, state.hasExternalSource() && state.sourceIsPlaying)
        putExtra(WaveMediaSessionService.EXTRA_AMBIENT_PLAYING, state.layers.isNotEmpty() && state.ambientIsPlaying)
        state.mediaUri?.takeIf { it.isNotBlank() }?.let { putExtra(WaveMediaSessionService.EXTRA_URI, it) }
        state.mediaMimeType?.takeIf { it.startsWith("audio/", ignoreCase = true) }?.let {
            putExtra(WaveMediaSessionService.EXTRA_MIME_TYPE, it)
        }
        if (state.mediaUris.isNotEmpty()) {
            putStringArrayListExtra(WaveMediaSessionService.EXTRA_MEDIA_URIS, ArrayList(state.mediaUris))
        }
        putAmbientPayload(state.layers, state.layerUris)
        addUriReadGrant(state.mediaUri)
    }

    private fun Intent.putAmbientPayload(layers: Map<String, Int>, sourceUris: Map<String, String>) {
        val ids = layers.keys.toList()
        putStringArrayListExtra(WaveMediaSessionService.EXTRA_LAYER_IDS, ArrayList(ids))
        putStringArrayListExtra(
            WaveMediaSessionService.EXTRA_LAYER_URIS,
            ArrayList(ids.map { sourceUris[it].orEmpty() }),
        )
        putExtra(
            WaveMediaSessionService.EXTRA_LAYER_VOLUMES,
            ids.map { layers[it] ?: 0 }.toIntArray(),
        )
    }

    /** Grants the started service access to a document-picker URI as well as the caller. */
    private fun Intent.addUriReadGrant(rawUri: String?) {
        val uri = rawUri?.let { Uri.parse(it) } ?: return
        if (uri.scheme == "content") {
            data = uri
            clipData = ClipData.newRawUri("Focus Harbor Wave audio", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun startServiceSafely(intent: Intent) {
        try {
            appContext.startService(intent)
        } catch (error: Exception) {
            Log.e(TAG, "Could not send Wave playback command", error)
            reportPlaybackError()
        }
    }

    private fun WavePlaybackState.hasExternalSource(): Boolean =
        kind == WavePlaybackKind.QURAN || kind == WavePlaybackKind.MY_AUDIO

    private fun serviceIntent(action: String): Intent =
        Intent(appContext, WaveMediaSessionService::class.java)
            .setAction(action)
            .putExtra(WaveMediaSessionService.EXTRA_AUTH_TOKEN, authToken)

    private companion object {
        const val TAG = "WavePlayback"
    }
}
