package com.focusharbor.service.media

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.focusharbor.FocusHarborApplication
import com.focusharbor.MainActivity

/** Media3-backed Wave playback. MediaSessionService supplies background audio and system controls. */
@OptIn(UnstableApi::class)
class WaveMediaSessionService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null

    /** Secondary ExoPlayers contain every ambient layer not currently represented by [player]. */
    private val ambientPlayers = linkedMapOf<String, ExoPlayer>()
    private var ambientSources: Map<String, LayerSource> = emptyMap()
    private var ambientLevels: Map<String, Int> = emptyMap()
    private var mainAmbientLayerId: String? = null
    private var ambientTitle: String = ""
    private var ambientShouldPlay: Boolean = false
    private var sourceVolumePercent: Int = 80
    /** Keeps the first ambient sidecar alive until the session player takes over that layer. */
    private var pendingAmbientLeadAuxiliaryId: String? = null
    /** Identifies the MediaSession player; it is an external source when one is loaded. */
    private var activeKind: WavePlaybackKind = WavePlaybackKind.NONE
    private var masterVolumePercent: Int = 80

    private val playbackController: WavePlaybackController?
        get() = (application as? FocusHarborApplication)?.wavePlaybackController

    override fun onCreate() {
        super.onCreate()
        player = createPlayer(handleAudioFocus = true).apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (activeKind == WavePlaybackKind.AMBIENT) {
                        syncAuxiliaryPlayers(isPlaying)
                        if (isPlaying) retirePendingAmbientLeadAuxiliary()
                    }
                    playbackController?.reportMainPlayerState(isPlaying, activeKind)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && activeKind == WavePlaybackKind.QURAN) {
                        playbackController?.reportSourceEnded()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e(TAG, "Media3 failed to play the active Wave item", error)
                    if (isExternalKind(activeKind)) {
                        playbackController?.reportSourcePlaybackError()
                        clearSourceAfterError()
                    } else if (activeKind == WavePlaybackKind.AMBIENT) {
                        playbackController?.reportAmbientPlaybackError()
                        clearAmbientAfterError()
                    } else {
                        playbackController?.reportPlaybackError()
                    }
                }
            })
        }
        mediaSession = MediaSession.Builder(this, WaveSessionPlayer(player))
            .setId("focus-harbor-wave")
            .setSessionActivity(waveSessionActivity())
            .build()
    }

    /**
     * Media3 calls this for every controller that binds to the exported service. Only this app and
     * trusted system controllers receive the session. Anyone else is refused before any command runs.
     */
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        val allowed = WaveSourcePolicy.isAllowedController(
            ownPackage = packageName,
            controllerPackage = controllerInfo.packageName,
            isTrusted = controllerInfo.isTrusted,
        )
        if (!allowed) Log.w(TAG, "Refused a Wave session connection from ${controllerInfo.packageName}")
        return if (allowed) mediaSession else null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = try {
            super.onStartCommand(intent, flags, startId)
        } catch (error: Exception) {
            Log.e(TAG, "MediaSessionService rejected a Wave start command", error)
            playbackController?.reportPlaybackError()
            return START_NOT_STICKY
        }
        // The service is exported so Media3 can bind controllers, which means any installed app can
        // send an intent with our custom command actions. Only commands carrying this process's token
        // run. Media3's own internal actions are not in OWN_COMMAND_ACTIONS and pass through unchanged.
        val commandAction = intent?.action
        if (commandAction != null && commandAction in OWN_COMMAND_ACTIONS &&
            !WaveSourcePolicy.isAuthorizedCommand(
                expectedToken = playbackController?.authToken,
                providedToken = intent?.getStringExtra(EXTRA_AUTH_TOKEN),
            )
        ) {
            Log.w(TAG, "Ignoring Wave command from an unverified caller: $commandAction")
            return result
        }
        try {
            when (intent?.action) {
                ACTION_PLAY_MEDIA -> playMedia(intent)
                ACTION_PLAY_AMBIENT -> playAmbientMedia(intent)
                ACTION_PAUSE -> pauseAllPlayers()
                ACTION_RESUME -> resumeMedia(intent)
                ACTION_PAUSE_SOURCE -> pauseSource()
                ACTION_RESUME_SOURCE -> resumeSource(intent)
                ACTION_PAUSE_AMBIENT -> pauseAmbient()
                ACTION_RESUME_AMBIENT -> resumeAmbient(intent)
                ACTION_SET_VOLUME -> setMasterVolume(intent.getIntExtra(EXTRA_VOLUME, 80))
                ACTION_SET_SOURCE_VOLUME -> setSourceVolume(intent.getIntExtra(EXTRA_SOURCE_VOLUME, 80))
                ACTION_SET_LAYER_VOLUMES -> setLayerVolumes(intent)
                ACTION_CLEAR_AMBIENT -> clearAmbientMedia()
                ACTION_CLEAR_SOURCE -> clearSourceMedia()
                ACTION_CLEAR -> clearAllPlayers()
            }
        } catch (error: Exception) {
            Log.e(TAG, "Wave service command failed: ${intent?.action}", error)
            when (intent?.action) {
                ACTION_PLAY_MEDIA, ACTION_RESUME_SOURCE -> {
                    playbackController?.reportSourcePlaybackError()
                    clearSourceAfterError()
                }
                ACTION_PLAY_AMBIENT, ACTION_RESUME_AMBIENT, ACTION_SET_LAYER_VOLUMES -> {
                    playbackController?.reportAmbientPlaybackError()
                    clearAmbientAfterError()
                }
                else -> playbackController?.reportPlaybackError()
            }
        }
        return result
    }

    override fun onDestroy() {
        stopAuxiliaryPlayers()
        mediaSession?.release()
        player.release()
        super.onDestroy()
    }

    /** Only the MediaSession player owns audio focus; ambient sidecars cannot steal it from a source. */
    private fun createPlayer(handleAudioFocus: Boolean): ExoPlayer =
        ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                handleAudioFocus,
            )
            repeatMode = Player.REPEAT_MODE_ONE
        }

    /** Starts/replaces Quran or My Audio while preserving the ambient mix in secondary players. */
    private fun playMedia(intent: Intent) {
        val sourceKind = parseKind(intent.getStringExtra(EXTRA_KIND))
        require(isExternalKind(sourceKind)) { "PLAY_MEDIA requires Quran or My Audio" }

        val mediaUris = intent.getStringArrayListExtra(EXTRA_MEDIA_URIS)
            .orEmpty()
            .filter { it.isNotBlank() }
        val uri = intent.getStringExtra(EXTRA_URI)?.takeIf { it.isNotBlank() }
            ?: mediaUris.firstOrNull()
            ?: throw IllegalArgumentException("The selected Wave item has no media URI")
        (mediaUris.ifEmpty { listOf(uri) }).forEach { mediaUri ->
            WaveSourcePolicy.sourceRejection(sourceKind, mediaUri)?.let { reason ->
                throw IllegalArgumentException(reason)
            }
        }
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Wave audio" }
        val sourceMimeType = intent.getStringExtra(EXTRA_MIME_TYPE)
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        masterVolumePercent = intent.getIntExtra(EXTRA_VOLUME, masterVolumePercent).coerceIn(0, 100)
        sourceVolumePercent = intent.getIntExtra(EXTRA_SOURCE_VOLUME, sourceVolumePercent).coerceIn(0, 100)
        val repeat = intent.getBooleanExtra(EXTRA_REPEAT, sourceKind == WavePlaybackKind.MY_AUDIO)
        val sourceShouldPlay = intent.getBooleanExtra(EXTRA_SOURCE_PLAYING, true)
        val nextAmbient = readAmbientLayers(intent)
        val nextAmbientTitle = intent.getStringExtra(EXTRA_AMBIENT_TITLE).orEmpty()
        val nextAmbientShouldPlay = intent.getBooleanExtra(EXTRA_AMBIENT_PLAYING, nextAmbient.isNotEmpty())
        val previousKind = activeKind
        val ambientWasOnSessionPlayer = previousKind == WavePlaybackKind.AMBIENT

        // Keep the mix playing on independent players before replacing the session player's
        // ambient lead with the new Quran/My Audio source. This avoids a destructive hand-off.
        activeKind = sourceKind
        if (nextAmbient.isNotEmpty()) {
            if (ambientWasOnSessionPlayer || nextAmbient != ambientSources || mainAmbientLayerId != null) {
                loadAmbientAsAuxiliary(
                    layers = nextAmbient,
                    title = nextAmbientTitle,
                    shouldPlay = nextAmbientShouldPlay,
                )
            } else {
                // Replacing a Quran source/Surah must not reopen an unchanged ambient mix.
                ambientSources = nextAmbient.toMap()
                ambientLevels = nextAmbient.mapValues { it.value.volume }
                ambientTitle = nextAmbientTitle
                ambientShouldPlay = nextAmbientShouldPlay
                updateAmbientPlayerVolumes()
                ambientPlayers.values.toList().forEach { auxiliary ->
                    if (nextAmbientShouldPlay) auxiliary.play() else auxiliary.pause()
                }
            }
        } else {
            stopAuxiliaryPlayers()
            clearAmbientBookkeeping()
        }
        val items = (mediaUris.ifEmpty { listOf(uri) }).mapIndexed { index, mediaUri ->
            val itemMimeType = sourceMimeType.takeIf { sourceKind == WavePlaybackKind.MY_AUDIO && mediaUri == uri }
            mediaItem(mediaUri, title, sourceKind, index, itemMimeType)
        }
        player.stop()
        player.clearMediaItems()
        player.volume = sourceGain(sourceVolumePercent, masterVolumePercent)
        player.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaItems(items)
        player.prepare()
        if (sourceShouldPlay) player.play() else player.pause()
    }

    /** Starts ambient-only playback on the MediaSession player, or adds ambience beside a source. */
    private fun playAmbientMedia(intent: Intent) {
        val requestedKind = parseKind(intent.getStringExtra(EXTRA_KIND))
        val layers = readAmbientLayers(intent)
        require(layers.isNotEmpty()) { "An ambient mix must contain at least one valid layer" }
        val title = intent.getStringExtra(EXTRA_AMBIENT_TITLE).orEmpty()
            .ifBlank { intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Wave ambience" } }
        masterVolumePercent = intent.getIntExtra(EXTRA_VOLUME, masterVolumePercent).coerceIn(0, 100)
        sourceVolumePercent = intent.getIntExtra(EXTRA_SOURCE_VOLUME, sourceVolumePercent).coerceIn(0, 100)
        if (isExternalKind(activeKind)) {
            player.volume = sourceGain(sourceVolumePercent, masterVolumePercent)
        }
        val shouldPlay = intent.getBooleanExtra(EXTRA_AMBIENT_PLAYING, true)

        if (isExternalKind(requestedKind)) {
            // Usually the source is already active and only the ambient layer set changes. If the
            // service was recreated, restore both halves from the same intent instead.
            if (activeKind != requestedKind || player.currentMediaItem == null || player.playbackState == Player.STATE_IDLE) {
                playMedia(intent)
            } else if (layers == ambientSources && mainAmbientLayerId == null) {
                ambientSources = layers.toMap()
                ambientLevels = layers.mapValues { it.value.volume }
                ambientTitle = title
                ambientShouldPlay = shouldPlay
                updateAmbientPlayerVolumes()
                ambientPlayers.values.toList().forEach { auxiliary ->
                    if (shouldPlay) auxiliary.play() else auxiliary.pause()
                }
            } else {
                loadAmbientAsAuxiliary(layers, title, shouldPlay)
            }
            return
        }

        if (isExternalKind(activeKind)) {
            // The app state says ambience is now the only item; remove any stale source before
            // promoting the ambient lead into the MediaSession player.
            player.pause()
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
        }
        playAmbientOnMainPlayer(layers, title, shouldPlay)
    }

    /**
     * Keeps each ambient layer on its own player beside the MediaSession source. Reuse matching
     * players when editing/replacing a mix so starting or changing Quran/My Audio does not silence
     * and restart the ambient bed.
     */
    private fun loadAmbientAsAuxiliary(
        layers: Map<String, LayerSource>,
        title: String,
        shouldPlay: Boolean,
    ) {
        val previousSources = ambientSources
        val obsoletePlayers = ambientPlayers.toMap().filter { (id, _) ->
            id !in layers || previousSources[id]?.uri != layers[id]?.uri
        }
        // Remove old instances before stop/release so late Player callbacks identify them as stale.
        obsoletePlayers.keys.forEach { id -> ambientPlayers.remove(id) }
        obsoletePlayers.values.forEach { auxiliary ->
            runCatching { auxiliary.stop() }
            runCatching { auxiliary.release() }
        }

        ambientSources = layers.toMap()
        ambientLevels = layers.mapValues { it.value.volume }
        ambientTitle = title
        ambientShouldPlay = shouldPlay
        mainAmbientLayerId = null
        pendingAmbientLeadAuxiliaryId = null
        layers.entries.forEachIndexed { index, (id, source) ->
            val existing = ambientPlayers[id]
            if (existing == null) {
                val created = createAmbientPlayer(id, source, title, index)
                ambientPlayers[id] = created
                created.prepare()
                if (shouldPlay) created.play() else created.pause()
            } else {
                existing.volume = layerGain(source.volume, masterVolumePercent)
                if (shouldPlay) existing.play() else existing.pause()
            }
        }
    }

    /** Uses the session player for the first ambient layer and auxiliary players for the rest. */
    private fun playAmbientOnMainPlayer(
        layers: Map<String, LayerSource>,
        title: String,
        shouldPlay: Boolean,
    ) {
        stopAuxiliaryPlayers()
        ambientSources = layers.toMap()
        ambientLevels = layers.mapValues { it.value.volume }
        ambientTitle = title
        ambientShouldPlay = shouldPlay
        pendingAmbientLeadAuxiliaryId = null

        val first = layers.entries.firstOrNull()
        if (first == null) {
            clearAmbientBookkeeping()
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
            return
        }

        activeKind = WavePlaybackKind.AMBIENT
        mainAmbientLayerId = first.key
        player.stop()
        player.clearMediaItems()
        player.volume = layerGain(first.value.volume, masterVolumePercent)
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setMediaItem(mediaItem(first.value.uri, title, WavePlaybackKind.AMBIENT, 0))
        player.prepare()

        layers.entries.drop(1).forEachIndexed { index, entry ->
            val auxiliary = createAmbientPlayer(entry.key, entry.value, title, index + 1)
            ambientPlayers[entry.key] = auxiliary
            auxiliary.prepare()
            if (shouldPlay) auxiliary.play() else auxiliary.pause()
        }
        if (shouldPlay) {
            player.play()
            syncAuxiliaryPlayers(shouldPlay = true)
        } else {
            player.pause()
            syncAuxiliaryPlayers(shouldPlay = false)
        }
    }

    private fun createAmbientPlayer(
        layerId: String,
        source: LayerSource,
        title: String,
        index: Int,
    ): ExoPlayer {
        val auxiliary = createPlayer(handleAudioFocus = false).apply {
            volume = layerGain(source.volume, masterVolumePercent)
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(mediaItem(source.uri, title.ifBlank { layerId }, WavePlaybackKind.AMBIENT, index))
        }
        auxiliary.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Media3 failed to play repository layer $layerId", error)
                handleAuxiliaryAmbientError(layerId, auxiliary)
            }
        })
        return auxiliary
    }

    /** Drop a failed layer without stopping other ambience or the Quran/My Audio source. */
    private fun handleAuxiliaryAmbientError(layerId: String, failedPlayer: ExoPlayer) {
        if (ambientPlayers[layerId] !== failedPlayer) {
            runCatching { failedPlayer.release() }
            return
        }
        ambientPlayers.remove(layerId)
        runCatching { failedPlayer.release() }
        if (layerId !in ambientSources) return

        ambientSources = ambientSources - layerId
        ambientLevels = ambientLevels - layerId
        if (ambientSources.isEmpty()) ambientShouldPlay = false
        playbackController?.reportAmbientLayerError(layerId)

        if (ambientSources.isEmpty() && mainAmbientLayerId == null && !isExternalKind(activeKind)) {
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
            clearAmbientBookkeeping()
        }
    }

    private fun mediaItem(
        mediaUri: String,
        title: String,
        kind: WavePlaybackKind,
        index: Int,
        requestedMimeType: String? = null,
    ): MediaItem {
        val uri = Uri.parse(mediaUri)
        val contentMimeType = if (uri.scheme == "content") {
            runCatching { contentResolver.getType(uri) }.getOrNull()
        } else {
            null
        }
        val mimeType = requestedMimeType?.takeIf { it.startsWith("audio/", ignoreCase = true) }
            ?: contentMimeType?.takeIf { it.startsWith("audio/", ignoreCase = true) }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist("Focus Harbor · Wave")
            .setIsPlayable(true)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId("wave:${kind.name}:${System.currentTimeMillis()}:$index")
            .setUri(uri)
            .setMediaMetadata(metadata)
        if (mimeType != null) builder.setMimeType(mimeType)
        return builder.build()
    }

    private fun pauseAllPlayers() {
        ambientShouldPlay = false
        player.pause()
        ambientPlayers.values.toList().forEach(ExoPlayer::pause)
    }

    private fun resumeMedia(intent: Intent) {
        val kind = parseKind(intent.getStringExtra(EXTRA_KIND))
        val hasSource = isExternalKind(kind)
        val layers = readAmbientLayers(intent)
        val hasAmbient = layers.isNotEmpty()
        if (!hasSource && !hasAmbient) return

        if (player.currentMediaItem == null || player.playbackState == Player.STATE_IDLE) {
            if (hasSource) playMedia(intent) else playAmbientMedia(intent)
            return
        }
        if (hasSource && activeKind != kind) {
            playMedia(intent)
            return
        }
        if (!hasSource && activeKind != WavePlaybackKind.AMBIENT) {
            playAmbientMedia(intent)
            return
        }

        masterVolumePercent = intent.getIntExtra(EXTRA_VOLUME, masterVolumePercent).coerceIn(0, 100)
        sourceVolumePercent = intent.getIntExtra(EXTRA_SOURCE_VOLUME, sourceVolumePercent).coerceIn(0, 100)
        if (hasSource) player.volume = sourceGain(sourceVolumePercent, masterVolumePercent)
        val sourceShouldPlay = intent.getBooleanExtra(EXTRA_SOURCE_PLAYING, hasSource)
        ambientShouldPlay = intent.getBooleanExtra(EXTRA_AMBIENT_PLAYING, hasAmbient) && hasAmbient
        if (hasSource) {
            if (layers != ambientSources) {
                loadAmbientAsAuxiliary(layers, intent.getStringExtra(EXTRA_AMBIENT_TITLE).orEmpty(), ambientShouldPlay)
            }
            if (sourceShouldPlay) {
                if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
                player.play()
            } else {
                player.pause()
            }
            syncAuxiliaryPlayers(ambientShouldPlay)
        } else {
            if (layers != ambientSources) {
                playAmbientOnMainPlayer(
                    layers,
                    intent.getStringExtra(EXTRA_AMBIENT_TITLE).orEmpty()
                        .ifBlank { intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Wave ambience" } },
                    ambientShouldPlay,
                )
            } else if (ambientShouldPlay) {
                player.play()
                syncAuxiliaryPlayers(true)
            } else {
                player.pause()
                syncAuxiliaryPlayers(false)
            }
        }
    }

    private fun pauseSource() {
        if (isExternalKind(activeKind)) player.pause()
    }

    private fun resumeSource(intent: Intent) {
        if (isExternalKind(activeKind) && player.currentMediaItem != null && player.playbackState != Player.STATE_IDLE) {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        } else {
            playMedia(intent)
        }
    }

    /** Ambient was playing when a notification pause stopped it, so a notification play can restore it. */
    private var ambientWasPlayingBeforeNotificationPause = false

    /**
     * Sits in front of the main player for the MediaSession only, so notification, lock-screen and
     * headset commands act on the whole Wave mix (Quran/source plus every ambient layer).
     * In-app buttons use the service intents and are not affected.
     */
    private inner class WaveSessionPlayer(private val main: ExoPlayer) : ForwardingPlayer(main) {
        override fun play() = applyPlayWhenReady(true)

        override fun pause() = applyPlayWhenReady(false)

        override fun setPlayWhenReady(playWhenReady: Boolean) = applyPlayWhenReady(playWhenReady)

        private fun applyPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                main.play()
                if (ambientWasPlayingBeforeNotificationPause && ambientSources.isNotEmpty()) resumeAmbientLayers()
                ambientWasPlayingBeforeNotificationPause = false
            } else {
                ambientWasPlayingBeforeNotificationPause = ambientShouldPlay && ambientSources.isNotEmpty()
                pauseAllPlayers()
            }
        }
    }

    private fun resumeAmbientLayers() {
        ambientShouldPlay = true
        if (activeKind == WavePlaybackKind.AMBIENT) player.play()
        ambientPlayers.values.toList().forEach(ExoPlayer::play)
    }

    /** Tapping the notification body or app icon opens Focus Harbor on the Wave section. */
    private fun waveSessionActivity(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = WaveOpenRequest.ACTION_OPEN_WAVE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun pauseAmbient() {
        ambientShouldPlay = false
        if (activeKind == WavePlaybackKind.AMBIENT) player.pause()
        ambientPlayers.values.toList().forEach(ExoPlayer::pause)
    }

    private fun resumeAmbient(intent: Intent) {
        if (ambientSources.isEmpty()) {
            playAmbientMedia(intent)
            return
        }
        ambientShouldPlay = true
        if (activeKind == WavePlaybackKind.AMBIENT) player.play()
        ambientPlayers.values.toList().forEach(ExoPlayer::play)
    }

    private fun setMasterVolume(volume: Int) {
        masterVolumePercent = volume.coerceIn(0, 100)
        if (isExternalKind(activeKind)) {
            player.volume = sourceGain(sourceVolumePercent, masterVolumePercent)
        }
        updateAmbientPlayerVolumes()
    }

    private fun setSourceVolume(volume: Int) {
        sourceVolumePercent = volume.coerceIn(0, 100)
        if (isExternalKind(activeKind)) {
            player.volume = sourceGain(sourceVolumePercent, masterVolumePercent)
        }
    }

    private fun setLayerVolumes(intent: Intent) {
        val ids = intent.getStringArrayListExtra(EXTRA_LAYER_IDS).orEmpty()
        val levels = intent.getIntArrayExtra(EXTRA_LAYER_VOLUMES)?.toList().orEmpty()
        if (ids.size != levels.size || ids.isEmpty()) return
        ambientLevels = ids.indices.associate { ids[it] to levels[it].coerceIn(0, 100) }
        ambientSources = ambientSources.mapValues { (id, source) ->
            source.copy(volume = ambientLevels[id] ?: source.volume)
        }
        updateAmbientPlayerVolumes()
    }

    private fun updateAmbientPlayerVolumes() {
        val leadId = mainAmbientLayerId
        if (leadId != null) {
            player.volume = layerGain(ambientLevels[leadId] ?: 0, masterVolumePercent)
        }
        ambientPlayers.toMap().forEach { (id, auxiliary) ->
            auxiliary.volume = layerGain(ambientLevels[id] ?: 0, masterVolumePercent)
        }
    }

    private fun sourceGain(sourceVolume: Int, masterVolume: Int): Float =
        (sourceVolume.coerceIn(0, 100) / 100f) *
            (masterVolume.coerceIn(0, 100) / 100f)

    private fun layerGain(layerVolume: Int, masterVolume: Int): Float =
        (layerVolume.coerceIn(0, 100) / 100f) *
            (masterVolume.coerceIn(0, 100) / 100f) *
            PROTOTYPE_LAYER_GAIN

    private fun syncAuxiliaryPlayers(shouldPlay: Boolean) {
        ambientPlayers.values.toList().forEach { auxiliary ->
            if (shouldPlay) auxiliary.play() else auxiliary.pause()
        }
    }

    /** Removes the duplicated lead sidecar only after the session player is audibly playing it. */
    private fun retirePendingAmbientLeadAuxiliary() {
        val layerId = pendingAmbientLeadAuxiliaryId ?: return
        if (activeKind != WavePlaybackKind.AMBIENT || mainAmbientLayerId != layerId) {
            pendingAmbientLeadAuxiliaryId = null
            return
        }
        val auxiliary = ambientPlayers.remove(layerId)
        pendingAmbientLeadAuxiliaryId = null
        if (auxiliary != null) {
            runCatching { auxiliary.pause() }
            runCatching { auxiliary.release() }
        }
    }

    private fun clearAmbientMedia() {
        val mainWasAmbient = activeKind == WavePlaybackKind.AMBIENT
        stopAuxiliaryPlayers()
        clearAmbientBookkeeping()
        if (mainWasAmbient) {
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
        }
    }

    private fun clearSourceMedia() {
        if (!isExternalKind(activeKind)) return
        if (ambientSources.isNotEmpty()) {
            promoteAmbientToMainPlayer()
        } else {
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
        }
    }

    private fun promoteAmbientToMainPlayer() {
        val layers = ambientSources
        val title = ambientTitle
        val shouldPlay = ambientShouldPlay
        if (layers.isEmpty()) {
            clearSourceMedia()
            return
        }

        val first = layers.entries.first()
        val keepAuxiliaryIds = layers.keys - first.key
        ambientPlayers.toMap().forEach { (id, auxiliary) ->
            if (id !in keepAuxiliaryIds && id != first.key) {
                runCatching { auxiliary.stop() }
                runCatching { auxiliary.release() }
                ambientPlayers.remove(id)
            }
        }

        // Ignore the old source's stop callback while the same session player is being promoted;
        // otherwise it can briefly pause the already-playing ambient sidecars.
        pendingAmbientLeadAuxiliaryId = null
        activeKind = WavePlaybackKind.NONE
        player.stop()
        player.clearMediaItems()
        activeKind = WavePlaybackKind.AMBIENT
        mainAmbientLayerId = first.key
        player.volume = layerGain(first.value.volume, masterVolumePercent)
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setMediaItem(mediaItem(first.value.uri, title.ifBlank { "Wave ambience" }, WavePlaybackKind.AMBIENT, 0))
        player.prepare()

        layers.entries.drop(1).forEachIndexed { index, entry ->
            val auxiliary = ambientPlayers[entry.key] ?: createAmbientPlayer(entry.key, entry.value, title, index + 1).also {
                ambientPlayers[entry.key] = it
                it.prepare()
            }
            auxiliary.volume = layerGain(entry.value.volume, masterVolumePercent)
            if (shouldPlay) auxiliary.play() else auxiliary.pause()
        }

        val leadAuxiliary = ambientPlayers[first.key]
        if (shouldPlay) {
            pendingAmbientLeadAuxiliaryId = first.key.takeIf { leadAuxiliary != null }
            player.play()
            syncAuxiliaryPlayers(true)
            if (player.isPlaying) retirePendingAmbientLeadAuxiliary()
        } else {
            pendingAmbientLeadAuxiliaryId = null
            leadAuxiliary?.let { auxiliary ->
                ambientPlayers.remove(first.key)
                runCatching { auxiliary.stop() }
                runCatching { auxiliary.release() }
            }
            player.pause()
            syncAuxiliaryPlayers(false)
        }
    }

    private fun clearAllPlayers() {
        activeKind = WavePlaybackKind.NONE
        stopAuxiliaryPlayers()
        clearAmbientBookkeeping()
        player.stop()
        player.clearMediaItems()
        playbackController?.reportCleared()
    }

    private fun clearSourceAfterError() {
        // Keep the controller's external-source descriptor retryable and leave any ambience
        // players running. A subsequent source resume reloads the URI from the controller payload.
        runCatching {
            player.stop()
            player.clearMediaItems()
        }
    }

    private fun clearAmbientAfterError() {
        val sourceStillActive = isExternalKind(activeKind)
        stopAuxiliaryPlayers()
        clearAmbientBookkeeping()
        if (!sourceStillActive) {
            player.stop()
            player.clearMediaItems()
            activeKind = WavePlaybackKind.NONE
        }
    }

    private fun clearAmbientBookkeeping() {
        ambientSources = emptyMap()
        ambientLevels = emptyMap()
        ambientTitle = ""
        ambientShouldPlay = false
        mainAmbientLayerId = null
        pendingAmbientLeadAuxiliaryId = null
    }

    private fun stopAuxiliaryPlayers() {
        pendingAmbientLeadAuxiliaryId = null
        // Detach old players first so their queued callbacks cannot remove entries from a new mix.
        val playersToRelease = ambientPlayers.values.toList()
        ambientPlayers.clear()
        playersToRelease.forEach { auxiliary ->
            runCatching { auxiliary.stop() }
            runCatching { auxiliary.release() }
        }
    }

    private fun readAmbientLayers(intent: Intent): Map<String, LayerSource> {
        val ids = intent.getStringArrayListExtra(EXTRA_LAYER_IDS).orEmpty()
        val uris = intent.getStringArrayListExtra(EXTRA_LAYER_URIS).orEmpty()
        val levels = intent.getIntArrayExtra(EXTRA_LAYER_VOLUMES)?.toList().orEmpty()
        if (ids.isEmpty() && uris.isEmpty() && levels.isEmpty()) return emptyMap()
        require(ids.isNotEmpty() && ids.size == uris.size && ids.size == levels.size) {
            "Ambient layer IDs, URLs, and volumes must have matching non-zero lengths"
        }
        return linkedMapOf<String, LayerSource>().apply {
            ids.indices.forEach { index ->
                val rawUri = uris[index]
                require(rawUri.startsWith(APPROVED_SOUND_REPOSITORY)) {
                    "Ambient layer ${ids[index]} is not mapped to the approved sound repository"
                }
                val path = Uri.parse(rawUri).path.orEmpty()
                require(path.endsWith(".mp3", ignoreCase = true) || path.endsWith(".wav", ignoreCase = true)) {
                    "Unsupported repository recording URL for ${ids[index]}"
                }
                put(ids[index], LayerSource(rawUri, levels[index].coerceIn(0, 100)))
            }
        }
    }

    private fun parseKind(rawKind: String?): WavePlaybackKind = runCatching {
        WavePlaybackKind.valueOf(rawKind.orEmpty())
    }.getOrDefault(WavePlaybackKind.NONE)

    private fun isExternalKind(kind: WavePlaybackKind): Boolean =
        kind == WavePlaybackKind.QURAN || kind == WavePlaybackKind.MY_AUDIO

    private data class LayerSource(val uri: String, val volume: Int)

    companion object {
        private const val TAG = "WaveMediaSession"
        private const val PROTOTYPE_LAYER_GAIN = 0.55f * 0.9f
        private const val APPROVED_SOUND_REPOSITORY =
            "https://raw.githubusercontent.com/MuhammadRiyazul/Focus-Harbor-sound/"

        const val ACTION_PLAY_MEDIA = "com.focusharbor.wave.PLAY_MEDIA"
        const val ACTION_PLAY_AMBIENT = "com.focusharbor.wave.PLAY_AMBIENT"
        const val ACTION_PAUSE = "com.focusharbor.wave.PAUSE"
        const val ACTION_RESUME = "com.focusharbor.wave.RESUME"
        const val ACTION_PAUSE_SOURCE = "com.focusharbor.wave.PAUSE_SOURCE"
        const val ACTION_RESUME_SOURCE = "com.focusharbor.wave.RESUME_SOURCE"
        const val ACTION_PAUSE_AMBIENT = "com.focusharbor.wave.PAUSE_AMBIENT"
        const val ACTION_RESUME_AMBIENT = "com.focusharbor.wave.RESUME_AMBIENT"
        const val ACTION_SET_VOLUME = "com.focusharbor.wave.SET_VOLUME"
        const val ACTION_SET_SOURCE_VOLUME = "com.focusharbor.wave.SET_SOURCE_VOLUME"
        const val ACTION_SET_LAYER_VOLUMES = "com.focusharbor.wave.SET_LAYER_VOLUMES"
        const val ACTION_CLEAR_AMBIENT = "com.focusharbor.wave.CLEAR_AMBIENT"
        const val ACTION_CLEAR_SOURCE = "com.focusharbor.wave.CLEAR_SOURCE"
        const val ACTION_CLEAR = "com.focusharbor.wave.CLEAR"

        const val EXTRA_URI = "wave_uri"
        const val EXTRA_MIME_TYPE = "wave_mime_type"
        const val EXTRA_MEDIA_URIS = "wave_media_uris"
        const val EXTRA_LAYER_IDS = "wave_layer_ids"
        const val EXTRA_LAYER_URIS = "wave_layer_uris"
        const val EXTRA_LAYER_VOLUMES = "wave_layer_volumes"
        const val EXTRA_TITLE = "wave_title"
        const val EXTRA_AMBIENT_TITLE = "wave_ambient_title"
        const val EXTRA_KIND = "wave_kind"
        const val EXTRA_VOLUME = "wave_volume"
        const val EXTRA_SOURCE_VOLUME = "wave_source_volume"
        const val EXTRA_REPEAT = "wave_repeat"
        const val EXTRA_SOURCE_PLAYING = "wave_source_playing"
        const val EXTRA_AMBIENT_PLAYING = "wave_ambient_playing"
        const val EXTRA_AUTH_TOKEN = "wave_auth_token"

        /** The custom commands this app sends. Only these need the per-process token. */
        private val OWN_COMMAND_ACTIONS: Set<String> = setOf(
            ACTION_PLAY_MEDIA, ACTION_PLAY_AMBIENT, ACTION_PAUSE, ACTION_RESUME,
            ACTION_PAUSE_SOURCE, ACTION_RESUME_SOURCE, ACTION_PAUSE_AMBIENT, ACTION_RESUME_AMBIENT,
            ACTION_SET_VOLUME, ACTION_SET_SOURCE_VOLUME, ACTION_SET_LAYER_VOLUMES,
            ACTION_CLEAR_AMBIENT, ACTION_CLEAR_SOURCE, ACTION_CLEAR,
        )
    }
}
