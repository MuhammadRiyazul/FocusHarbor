package com.focusharbor.ui.wave

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.util.Log
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.SoundAssetEntity
import com.focusharbor.data.db.entity.SoundMixEntity
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.data.repository.WaveRepository
import com.focusharbor.service.media.WavePlaybackController
import com.focusharbor.service.media.WavePlaybackKind
import com.focusharbor.service.media.WavePlaybackState
import com.focusharbor.service.media.WaveSoundSources
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlin.random.Random

@Composable
internal fun WaveRouteScreen(
    preferences: AppPreferencesEntity,
    repository: WaveRepository?,
    playbackController: WavePlaybackController?,
    contentPadding: PaddingValues,
    onSetMasterVolume: (Int) -> Unit,
    onSetMyAudioVolume: (Int) -> Unit,
    onSetLovedIds: (List<String>) -> Unit,
    onSetQuranReciter: (String) -> Unit,
    mixerOpen: Boolean = false,
    onToggleMixer: () -> Unit = {},
    onMixerVisibilityChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val colors = FocusHarborTheme.colors
    val scope = rememberCoroutineScope()
    val savedMixFlow = remember(repository) {
        repository?.savedMixes ?: kotlinx.coroutines.flow.flowOf(emptyList<SoundMixEntity>())
    }
    val savedMixes by savedMixFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    // Keep the approved catalogue labels authoritative; a persisted display-name row must not
    // silently rename a sound while playback uses the repository recording for a different ID.
    val sounds = WaveCatalog.sounds
    val playbackStateValue = playbackController?.state?.collectAsStateWithLifecycle()?.value
    val playback = playbackStateValue ?: WavePlaybackState(
        masterVolume = preferences.waveMasterVolume,
        myAudioVolume = preferences.myAudioVolume,
    )
    var masterVolume by remember(preferences.waveMasterVolume) {
        mutableIntStateOf(preferences.waveMasterVolume.coerceIn(0, 100))
    }
    LaunchedEffect(playbackController, preferences.myAudioVolume) {
        playbackController?.setMyAudioVolume(preferences.myAudioVolume)
    }
    var lovedIds by remember { mutableStateOf(readLovedIds(preferences.waveLovedJson)) }
    LaunchedEffect(preferences.waveLovedJson) { lovedIds = readLovedIds(preferences.waveLovedJson) }

    var category by rememberSaveable { mutableStateOf(WaveCatalog.CATEGORY_ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var showQuranDialog by rememberSaveable { mutableStateOf(false) }
    var showMyAudioDialog by rememberSaveable { mutableStateOf(false) }
    var showCredits by rememberSaveable { mutableStateOf(false) }
    var showSaveMixDialog by rememberSaveable { mutableStateOf(false) }
    var showReplaceMixDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteMix by remember { mutableStateOf<SoundMixEntity?>(null) }
    var editingMixId by rememberSaveable { mutableStateOf<Long?>(null) }
    var mixName by rememberSaveable { mutableStateOf("") }
    var selectedSurah by rememberSaveable { mutableIntStateOf(1) }
    var selectedReciter by remember(preferences.quranReciter) { mutableStateOf(preferences.quranReciter) }
    var quranQuery by rememberSaveable { mutableStateOf("") }
    var myAudioPickerError by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(playback.kind, playback.sourceError, playback.sourceIsPlaying) {
        if (playback.kind == WavePlaybackKind.MY_AUDIO && playback.sourceError) {
            myAudioPickerError = true
            showMyAudioDialog = true
        } else if (playback.kind == WavePlaybackKind.MY_AUDIO && playback.sourceIsPlaying) {
            myAudioPickerError = false
        }
    }

    /**
     * Wave audio shows its player in the notification panel. Android 13+ needs the notification permission
     * for that, so ask once when the user starts something. The request is 16-bit (see WaveAudioPicker).
     */
    fun ensureWaveNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val activity = context.findWaveActivity() ?: return
        ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), WAVE_NOTIFICATION_REQUEST_CODE)
    }

    fun handlePickedAudio(uri: Uri?) {
        ensureWaveNotificationPermission()
        if (uri == null) {
            showMyAudioDialog = true
        } else {
            try {
                // OpenDocument grants read access; persist it when the provider supports it.
                // The playback intent also forwards a temporary read grant to the media service.
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.onFailure { error ->
                    Log.w("WaveRoute", "The selected provider did not allow a persistent URI grant", error)
                }
                val controller = playbackController
                if (controller == null) {
                    myAudioPickerError = true
                    showMyAudioDialog = true
                } else {
                    val displayName = queryDisplayName(context, uri)
                        ?.takeIf { it.isNotBlank() }
                        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: "Audio file"
                    val providerMimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                        ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
                    val mimeType = providerMimeType
                        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                            displayName.substringAfterLast('.', "").lowercase(),
                        )
                    scope.launch {
                        val opened = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                            }
                        }
                        if (opened.getOrNull() == true) {
                            controller.playExternal(
                                uri = uri.toString(),
                                title = displayName,
                                kind = WavePlaybackKind.MY_AUDIO,
                                masterVolume = masterVolume,
                                mimeType = mimeType,
                                sourceVolume = controller.state.value.myAudioVolume,
                            )
                            myAudioPickerError = false
                            showMyAudioDialog = false
                        } else {
                            opened.exceptionOrNull()?.let { error ->
                                Log.e("WaveRoute", "The selected audio URI could not be opened", error)
                            }
                            myAudioPickerError = true
                            showMyAudioDialog = true
                        }
                    }
                }
            } catch (error: Exception) {
                Log.e("WaveRoute", "Could not load the selected audio file", error)
                myAudioPickerError = true
                showMyAudioDialog = true
            }
        }
    }

    fun launchAudioPicker() {
        myAudioPickerError = false
        showMyAudioDialog = false
        val activity = context.findWaveActivity()
        if (activity == null) {
            myAudioPickerError = true
            showMyAudioDialog = true
            return
        }
        WaveAudioPicker.setPending { uri -> handlePickedAudio(uri) }
        try {
            activity.startActivityForResult(WaveAudioPicker.openDocumentIntent(), WaveAudioPicker.REQUEST_CODE)
        } catch (error: Exception) {
            Log.w("WaveRoute", "Document picker unavailable, trying the content picker", error)
            try {
                activity.startActivityForResult(WaveAudioPicker.getContentIntent(), WaveAudioPicker.REQUEST_CODE)
            } catch (fallbackError: Exception) {
                Log.e("WaveRoute", "Android could not launch any audio file picker", fallbackError)
                WaveAudioPicker.setPending(null)
                myAudioPickerError = true
                showMyAudioDialog = true
            }
        }
    }

    fun playSelectedQuran(surahNumber: Int, reciterId: String) {
        ensureWaveNotificationPermission()
        val safeSurah = surahNumber.coerceIn(1, WaveCatalog.surahNames.size)
        val surahName = WaveCatalog.surahNames.getOrNull(safeSurah - 1).orEmpty()
        playbackController?.playQuran(
            ayahUris = WaveCatalog.quranAyahUrls(safeSurah, reciterId),
            title = "Surah $safeSurah · $surahName",
            masterVolume = masterVolume,
            surahNumber = safeSurah,
            reciterId = reciterId,
        )
    }

    fun startAmbient(layers: Map<String, Int>, title: String) {
        ensureWaveNotificationPermission()
        val controller = playbackController ?: return
        val missingIds = layers.keys.filter { WaveSoundSources.urlFor(it) == null }
        if (missingIds.isNotEmpty()) {
            Log.e("WaveRoute", "No repository audio URL exists for $missingIds")
            controller.reportAmbientPlaybackError()
            return
        }
        val isPrototypePreset = WaveCatalog.presets.any { it.name == title }
        val isSavedMix = savedMixes.any { it.name == title }
        val resolvedTitle = if (isPrototypePreset || isSavedMix) title else WaveCatalog.titleForLayers(layers)
        scope.launch { controller.playAmbient(layers, resolvedTitle, masterVolume) }
    }

    fun titleForLayers(layers: Map<String, Int>): String = WaveCatalog.titleForLayers(layers)

    fun toggleSound(id: String) {
        val active = playback.layers.toMutableMap()
        if (active.containsKey(id)) {
            active.remove(id)
        } else {
            active[id] = 60
        }
        if (active.isEmpty()) {
            playbackController?.clearAmbient()
            editingMixId = null
        } else {
            editingMixId = null
            startAmbient(active, titleForLayers(active))
        }
    }

    fun toggleLoved(id: String) {
        val updated = if (id in lovedIds) lovedIds - id else lovedIds + id
        lovedIds = updated
        onSetLovedIds(updated.toList())
    }

    fun startRandomMix() {
        val count = Random.nextInt(2, 4)
        val layers = WaveCatalog.sounds.shuffled().take(count).associate { it.id to Random.nextInt(30, 71) }
        editingMixId = null
        startAmbient(layers, titleForLayers(layers))
    }

    fun saveMix(targetId: Long?) {
        val active = playback.layers
        if (active.isEmpty() || repository == null) return
        val name = mixName.trim().ifBlank { titleForLayers(active) }.take(48)
        scope.launch {
            val savedId = repository.saveMix(name, active, targetId)
            editingMixId = if (targetId == null) savedId else targetId
        }
    }

    val categoryCounts = remember(sounds, lovedIds) {
        WaveCatalog.categories.associate { item -> item.id to sounds.count { it.category == item.id } }
    }
    val filteredSounds = remember(sounds, category, query, lovedIds) {
        sounds.filter { sound ->
            val categoryMatches = when (category) {
                WaveCatalog.CATEGORY_ALL -> true
                WaveCatalog.CATEGORY_LOVED -> sound.id in lovedIds
                else -> sound.category == category
            }
            val queryMatches = query.trim().isBlank() ||
                sound.name.contains(query.trim(), ignoreCase = true) ||
                sound.category.contains(query.trim(), ignoreCase = true) ||
                sound.brief.orEmpty().contains(query.trim(), ignoreCase = true)
            categoryMatches && queryMatches
        }
    }

    val filteredSoundRows = remember(filteredSounds) { filteredSounds.chunked(2) }

    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val contentStartPadding = contentPadding.calculateStartPadding(layoutDirection)
    val contentEndPadding = contentPadding.calculateEndPadding(layoutDirection)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .then(if (mixerOpen) Modifier.blur(12.dp) else Modifier),
            contentPadding = PaddingValues(
                top = 10.dp,
                bottom = 18.dp + contentPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "wave-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = contentStartPadding, end = contentEndPadding),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(stringResource(R.string.screen_wave), style = FocusHarborTheme.typography.h2, color = colors.primaryText)
                    Text(stringResource(R.string.wave_screen_subtitle), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
                }
            }

            item(key = "wave-now-playing") {
                WaveNowPlayingCard(
                    state = playback,
                    sounds = sounds,
                    onPlayPause = {
                        if (playback.isPlaying) playbackController?.pause()
                        else if (playback.kind == WavePlaybackKind.NONE) startRandomMix()
                        else playbackController?.resume()
                    },
                    onClear = {
                        playbackController?.clear()
                        editingMixId = null
                    },
                    onMixer = onToggleMixer,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "wave-presets") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = contentStartPadding, end = contentEndPadding),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    WaveSectionHeader(
                        title = stringResource(R.string.wave_presets_title),
                        trailing = stringResource(R.string.wave_presets_count, WaveCatalog.presets.size + savedMixes.size),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        items(
                            items = WaveCatalog.presets,
                            key = { preset -> "wave-preset-${preset.name}" },
                        ) { preset ->
                            WavePresetCard(
                                preset = preset,
                                selected = playback.layers.isNotEmpty() &&
                                    (playback.ambientTitle == preset.name || (playback.kind == WavePlaybackKind.AMBIENT && playback.title == preset.name)),
                                onClick = {
                                    editingMixId = null
                                    startAmbient(preset.layers, preset.name)
                                },
                            )
                        }
                        items(
                            items = savedMixes,
                            key = { mix -> "wave-saved-mix-${mix.id}" },
                        ) { mix ->
                            WaveSavedMixCard(
                                mix = mix,
                                selected = playback.layers.isNotEmpty() &&
                                    (playback.ambientTitle == mix.name || (playback.kind == WavePlaybackKind.AMBIENT && playback.title == mix.name)),
                                onPlay = {
                                    val layers = repository?.decodeLayers(mix).orEmpty()
                                    if (layers.isNotEmpty()) {
                                        editingMixId = mix.id
                                        startAmbient(layers, mix.name)
                                    }
                                },
                                onEdit = {
                                    val layers = repository?.decodeLayers(mix).orEmpty()
                                    if (layers.isNotEmpty()) {
                                        editingMixId = mix.id
                                        startAmbient(layers, mix.name)
                                    }
                                },
                                onDelete = { pendingDeleteMix = mix },
                            )
                        }
                    }
                }
            }

            item(key = "wave-audio-sources") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = contentStartPadding, end = contentEndPadding),
                ) {
                    WaveAudioSourcesCard(
                        playback = playback,
                        onQuranClick = {
                            selectedSurah = playback.quranSurahNumber ?: selectedSurah
                            selectedReciter = playback.quranReciterId ?: preferences.quranReciter
                            quranQuery = ""
                            showQuranDialog = true
                        },
                        onQuranToggle = {
                            if (playback.kind == WavePlaybackKind.QURAN) {
                                playbackController?.toggleSourcePlayback()
                            } else {
                                selectedSurah = playback.quranSurahNumber ?: selectedSurah
                                selectedReciter = playback.quranReciterId ?: preferences.quranReciter
                                showQuranDialog = true
                            }
                        },
                        onMyAudioClick = {
                            myAudioPickerError = false
                            showMyAudioDialog = true
                        },
                        onMyAudioToggle = {
                            if (playback.kind == WavePlaybackKind.MY_AUDIO) playbackController?.toggleSourcePlayback()
                            else showMyAudioDialog = true
                        },
                    )
                }
            }

            item(key = "wave-library-controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = contentStartPadding, end = contentEndPadding),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    WaveSectionHeader(
                        title = stringResource(R.string.wave_library_title),
                        trailing = stringResource(R.string.wave_library_summary, sounds.size, WaveCatalog.categories.size),
                    )
                    WaveSearchField(query = query, onQueryChange = { query = it })
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        WaveFilterChip(
                            label = stringResource(R.string.wave_filter_all),
                            count = sounds.size,
                            showCount = false,
                            selected = category == WaveCatalog.CATEGORY_ALL,
                            onClick = { category = WaveCatalog.CATEGORY_ALL },
                        )
                        WaveCatalog.categories.forEach { item ->
                            WaveFilterChip(
                                label = stringResource(item.labelRes),
                                count = categoryCounts[item.id] ?: 0,
                                selected = category == item.id,
                                onClick = { category = item.id },
                                icon = item.icon,
                            )
                        }
                        WaveFilterChip(
                            label = stringResource(R.string.wave_filter_loved),
                            count = lovedIds.size,
                            selected = category == WaveCatalog.CATEGORY_LOVED,
                            onClick = { category = WaveCatalog.CATEGORY_LOVED },
                            icon = FocusHarborIcons.WAVE_CAT_LOVED,
                        )
                    }
                    if (filteredSounds.isEmpty()) {
                        Text(
                            stringResource(R.string.wave_no_sounds),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            style = FocusHarborTheme.typography.sm,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            items(
                items = filteredSoundRows,
                key = { rowSounds -> "wave-sounds-${rowSounds.first().id}" },
            ) { rowSounds ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = contentStartPadding, end = contentEndPadding)
                        .padding(top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowSounds.forEach { sound ->
                        val activeVolume = playback.layers[sound.id]
                        val categoryRes = WaveCatalog.categories.firstOrNull { it.id == sound.category }?.labelRes
                        WaveSoundTile(
                            modifier = Modifier.weight(1f),
                            sound = sound,
                            categoryLabelRes = categoryRes,
                            activeVolume = activeVolume,
                            loved = sound.id in lovedIds,
                            onClick = { toggleSound(sound.id) },
                            onToggleLoved = { toggleLoved(sound.id) },
                        )
                    }
                    if (rowSounds.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item(key = "wave-credits") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = contentStartPadding, end = contentEndPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showCredits = !showCredits },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FocusHarborIcon(FocusHarborIcons.INFO, null, size = 16.dp, tint = colors.secondaryText)
                            Text(
                                stringResource(R.string.wave_credits),
                                modifier = Modifier.weight(1f),
                                style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText,
                            )
                            FocusHarborIcon(
                                if (showCredits) "chevron-up" else "chevron-down",
                                null,
                                modifier = Modifier.size(16.dp),
                                size = 16.dp,
                                tint = colors.secondaryText,
                            )
                        }
                    }
                    if (showCredits) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                stringResource(R.string.wave_credits_copy),
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                style = FocusHarborTheme.typography.xs,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
            }
        }

        if (mixerOpen) {
            WaveFloatingMixer(
                playback = playback,
                sounds = sounds,
                masterVolume = masterVolume,
                bottomBarHeight = FocusHarborTheme.metrics.bottomNavHeight,
                bottomBarMargin = FocusHarborTheme.metrics.bottomNavBottomMargin,
                hasMiniPlayer = playback.kind != WavePlaybackKind.NONE,
                onDismiss = { onMixerVisibilityChanged(false) },
                onMasterVolumeChange = { value ->
                    masterVolume = value.toInt().coerceIn(0, 100)
                    playbackController?.setMasterVolume(masterVolume)
                },
                onMasterVolumeChangeFinished = { onSetMasterVolume(masterVolume) },
                onSourceVolumeChange = { value ->
                    playbackController?.setSourceVolume(value.toInt().coerceIn(0, 100))
                },
                onSourceVolumeChangeFinished = { value ->
                    if (playback.kind == WavePlaybackKind.MY_AUDIO) onSetMyAudioVolume(value)
                },
                onSaveMix = {
                    mixName = (playback.ambientTitle.ifBlank {
                        playback.title.takeIf { playback.kind == WavePlaybackKind.AMBIENT }.orEmpty()
                    }).ifBlank { titleForLayers(playback.layers) }
                    onMixerVisibilityChanged(false)
                    showSaveMixDialog = true
                },
                onClear = {
                    playbackController?.clear()
                    editingMixId = null
                    onMixerVisibilityChanged(false)
                },
                onApply = { layers ->
                    if (layers.isEmpty()) playbackController?.clearAmbient()
                    else playbackController?.setLayerVolumes(layers)
                },
                onRemove = { updated ->
                    if (updated.isEmpty()) playbackController?.clearAmbient()
                    else startAmbient(updated, titleForLayers(updated))
                },
                onToggleSource = { playbackController?.toggleSourcePlayback() },
                onRemoveSource = { playbackController?.clearSource() },
                onOpenQuran = {
                    selectedSurah = playback.quranSurahNumber ?: selectedSurah
                    selectedReciter = playback.quranReciterId ?: preferences.quranReciter
                    quranQuery = ""
                    onMixerVisibilityChanged(false)
                    showQuranDialog = true
                },
            )
        }
    }

    if (showQuranDialog) {
        val selectionMatchesPlayback = playback.kind == WavePlaybackKind.QURAN &&
            playback.quranSurahNumber == selectedSurah && playback.quranReciterId == selectedReciter
        WaveQuranDialog(
            selectedSurah = selectedSurah,
            selectedReciter = selectedReciter,
            query = quranQuery,
            isLoaded = selectionMatchesPlayback,
            isPlaying = selectionMatchesPlayback && playback.sourceIsPlaying,
            onQueryChange = { quranQuery = it },
            onSurahChange = { nextSurah ->
                selectedSurah = nextSurah.coerceIn(1, WaveCatalog.surahNames.size)
                if (playback.kind == WavePlaybackKind.QURAN && playback.sourceIsPlaying) {
                    playSelectedQuran(selectedSurah, selectedReciter)
                }
            },
            onReciterChange = { nextReciter ->
                selectedReciter = nextReciter
                onSetQuranReciter(nextReciter)
                if (playback.kind == WavePlaybackKind.QURAN && playback.sourceIsPlaying) {
                    playSelectedQuran(selectedSurah, nextReciter)
                }
            },
            onTogglePlayback = {
                if (selectionMatchesPlayback) playbackController?.toggleSourcePlayback()
                else playSelectedQuran(selectedSurah, selectedReciter)
            },
            onPrevious = {
                val previousSurah = if (selectedSurah <= 1) WaveCatalog.surahNames.size else selectedSurah - 1
                selectedSurah = previousSurah
                if (playback.kind == WavePlaybackKind.QURAN && playback.sourceIsPlaying) {
                    playSelectedQuran(previousSurah, selectedReciter)
                }
            },
            onNext = {
                val nextSurah = if (selectedSurah >= WaveCatalog.surahNames.size) 1 else selectedSurah + 1
                selectedSurah = nextSurah
                if (playback.kind == WavePlaybackKind.QURAN && playback.sourceIsPlaying) {
                    playSelectedQuran(nextSurah, selectedReciter)
                }
            },
            onRemove = { playbackController?.clearSource() },
            onDismiss = { showQuranDialog = false },
        )
    }

    if (showMyAudioDialog) {
        WaveMyAudioSheet(
            title = playback.title,
            loaded = playback.kind == WavePlaybackKind.MY_AUDIO && playback.mediaUri != null,
            isPlaying = playback.kind == WavePlaybackKind.MY_AUDIO && playback.sourceIsPlaying,
            showPickerError = myAudioPickerError || (playback.kind == WavePlaybackKind.MY_AUDIO && playback.sourceError),
            onDismiss = { showMyAudioDialog = false },
            onPickFile = ::launchAudioPicker,
            onTogglePlayback = { playbackController?.toggleSourcePlayback() },
            onRemove = {
                playbackController?.clearSource()
                showMyAudioDialog = false
            },
        )
    }

    if (showSaveMixDialog) {
        AlertDialog(
            onDismissRequest = { showSaveMixDialog = false },
            title = { Text(stringResource(if (editingMixId != null) R.string.wave_update_mix_title else R.string.wave_save_mix_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = mixName,
                        onValueChange = { mixName = it.take(48) },
                        label = { Text(stringResource(R.string.wave_mix_name)) },
                        singleLine = true,
                    )
                    if (editingMixId != null) {
                        TextButton(onClick = {
                            if (savedMixes.size >= 3) {
                                showSaveMixDialog = false
                                showReplaceMixDialog = true
                            } else {
                                saveMix(null)
                                showSaveMixDialog = false
                            }
                        }) { Text(stringResource(R.string.wave_save_as_new)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editingMixId == null && savedMixes.size >= 3) {
                        showSaveMixDialog = false
                        showReplaceMixDialog = true
                    } else {
                        saveMix(editingMixId)
                        showSaveMixDialog = false
                    }
                }) {
                    Text(stringResource(if (editingMixId != null) R.string.wave_update_mix else R.string.wave_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveMixDialog = false }) { Text(stringResource(R.string.wave_cancel)) }
            },
        )
    }

    if (showReplaceMixDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceMixDialog = false },
            title = { Text(stringResource(R.string.wave_mix_limit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.wave_mix_replace_hint), color = colors.secondaryText)
                    savedMixes.forEach { mix ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                saveMix(mix.id)
                                showReplaceMixDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.5f)),
                        ) {
                            Text(mix.name, modifier = Modifier.padding(12.dp), color = colors.primaryText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReplaceMixDialog = false }) { Text(stringResource(R.string.wave_cancel)) }
            },
        )
    }

    pendingDeleteMix?.let { mix ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMix = null },
            title = { Text(stringResource(R.string.wave_delete_mix_title)) },
            text = { Text(stringResource(R.string.wave_delete_mix_confirm, mix.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repository?.deleteMix(mix.id) }
                    if (editingMixId == mix.id) editingMixId = null
                    pendingDeleteMix = null
                }) { Text(stringResource(R.string.wave_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMix = null }) { Text(stringResource(R.string.wave_cancel)) }
            },
        )
    }
}

@Composable
private fun WaveNowPlayingCard(
    state: WavePlaybackState,
    sounds: List<WaveCatalog.Sound>,
    onPlayPause: () -> Unit,
    onClear: () -> Unit,
    onMixer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val hasAmbientLayers = state.layers.isNotEmpty()
    val title = state.title.ifBlank { stringResource(R.string.wave_idle_title) }
    val activeLayerDetails = state.layers.entries.joinToString(" · ") { (id, volume) ->
        val soundName = sounds.firstOrNull { it.id == id }?.name ?: id
        "$soundName $volume%"
    }
    val activeSoundCount = if (state.layers.size == 1) {
        stringResource(R.string.wave_one_sound)
    } else {
        stringResource(R.string.wave_many_sounds, state.layers.size)
    }
    val subtitle = when (state.kind) {
        WavePlaybackKind.AMBIENT -> listOf(activeSoundCount, activeLayerDetails).filter { it.isNotBlank() }.joinToString(" · ")
        WavePlaybackKind.QURAN -> listOf(
            stringResource(R.string.wave_quran_stream_label),
            activeSoundCount.takeIf { hasAmbientLayers },
        ).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
        WavePlaybackKind.MY_AUDIO -> listOf(
            stringResource(R.string.wave_my_audio_local_label),
            activeSoundCount.takeIf { hasAmbientLayers },
        ).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
        WavePlaybackKind.NONE -> stringResource(R.string.wave_idle_hint)
    }
    val kindLabel = when {
        state.kind == WavePlaybackKind.NONE -> stringResource(R.string.wave_status_idle)
        state.kind == WavePlaybackKind.QURAN -> stringResource(R.string.wave_state_quran)
        state.kind == WavePlaybackKind.MY_AUDIO -> stringResource(R.string.wave_my_audio)
        WaveCatalog.presets.any { it.name == state.title } -> stringResource(R.string.wave_state_preset)
        state.layers.size == 1 && state.title == WaveCatalog.titleForLayers(state.layers) -> stringResource(R.string.wave_state_sound)
        else -> stringResource(R.string.wave_state_mix)
    }
    val status = when {
        state.isPlaying -> stringResource(R.string.wave_status_playing)
        state.kind == WavePlaybackKind.NONE -> stringResource(R.string.wave_status_idle)
        else -> stringResource(R.string.wave_status_paused)
    }
    val heroShade = WaveArtworks.heroBottomShade(state)
    val cardShape = RoundedCornerShape(0.dp)

    Surface(
        modifier = modifier.fillMaxWidth().height(340.dp),
        shape = cardShape,
        color = colors.background,
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(WaveArtworks.forState(state)),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.26f to Color.Transparent,
                                0.38f to heroShade.copy(alpha = 0.08f),
                                0.54f to heroShade.copy(alpha = 0.26f),
                                0.76f to heroShade.copy(alpha = 0.60f),
                                1f to heroShade.copy(alpha = 0.94f),
                            ),
                        ),
                    ),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to colors.background.copy(alpha = 0.08f),
                                0.12f to Color.Transparent,
                                0.84f to Color.Transparent,
                                1f to colors.background.copy(alpha = 0.08f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 76.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        stringResource(R.string.wave_now_playing),
                        style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp),
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Text("·", color = Color.White.copy(alpha = 0.78f))
                    Text(
                        kindLabel,
                        style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp),
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                    )
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.17f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isPlaying) colors.waveAccentGreen else Color.White.copy(alpha = 0.8f)),
                            )
                            Text(status, style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            title,
                            modifier = Modifier.weight(1f),
                            style = FocusHarborTheme.typography.h2.copy(fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!state.isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.waveAccentGreen)
                                    .border(1.dp, Color.LightGray.copy(alpha = 0.78f), CircleShape)
                                    .clickable(onClick = onPlayPause),
                                contentAlignment = Alignment.Center,
                            ) {
                                FocusHarborIcon(
                                    FocusHarborIcons.WAVE_PLAY_FILLED,
                                    contentDescription = stringResource(R.string.wave_play),
                                    size = 20.dp,
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                    Text(
                        subtitle,
                        style = FocusHarborTheme.typography.xs.copy(fontSize = 13.5.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, lineHeight = 18.sp),
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (hasAmbientLayers) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.layers.forEach { (id, volume) ->
                                val soundName = sounds.firstOrNull { it.id == id }?.name ?: id
                                Surface(
                                    modifier = Modifier.clickable(onClick = onMixer),
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.17f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FocusHarborIcon(
                                            FocusHarborIcons.WAVE_SOUND_ICONS[id] ?: FocusHarborIcons.NAV_WAVE,
                                            null,
                                            size = 14.dp,
                                            tint = Color.White.copy(alpha = 0.88f),
                                        )
                                        Text(
                                            soundName,
                                            style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            maxLines = 1,
                                        )
                                        Text(
                                            "$volume%",
                                            style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White.copy(alpha = 0.9f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (state.error) stringResource(R.string.wave_playback_error) else stringResource(R.string.wave_background_controls),
                            modifier = Modifier.weight(1f),
                            style = FocusHarborTheme.typography.tinyLabel,
                            color = if (state.error) Color.White else Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.kind != WavePlaybackKind.NONE) {
                            TextButton(
                                onClick = onMixer,
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Text(stringResource(R.string.wave_mixer), style = FocusHarborTheme.typography.tinyLabel, color = Color.White)
                            }
                        }
                        TextButton(
                            onClick = onClear,
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(stringResource(R.string.wave_clear_all), style = FocusHarborTheme.typography.tinyLabel, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveSectionHeader(title: String, trailing: String) {
    val colors = FocusHarborTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
        Text(trailing, style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText)
    }
}

@Composable
private fun WavePresetCard(preset: WaveCatalog.Preset, selected: Boolean, onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier.width(132.dp).height(88.dp).clickable(onClick = onClick),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) colors.waveAccentGreen else colors.outline.copy(alpha = 0.6f),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(WaveArtworks.forPreset(preset.name)),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.78f)),
                        ),
                    ),
            )
            Row(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FocusHarborIcon(preset.icon, null, size = 14.dp, tint = Color.White)
                Text(
                    preset.name,
                    modifier = Modifier.weight(1f),
                    style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WaveSavedMixCard(
    mix: SoundMixEntity,
    selected: Boolean,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.widthIn(min = 142.dp, max = 210.dp).height(38.dp),
        shape = CircleShape,
        color = if (selected) colors.forestText else colors.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) colors.waveAccentGreen else colors.outline.copy(alpha = 0.6f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable(onClick = onPlay).padding(start = 5.dp, end = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(27.dp).clip(CircleShape).background(colors.primarySage.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
                FocusHarborIcon(FocusHarborIcons.WAVE_MY_AUDIO_BADGE, null, size = 14.dp, tint = if (selected) Color.White else colors.forestText)
            }
            Text(
                mix.name,
                modifier = Modifier.weight(1f),
                style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(27.dp)) {
                FocusHarborIcon(FocusHarborIcons.PENCIL, stringResource(R.string.wave_edit_mix), size = 13.dp, tint = if (selected) Color.White else colors.secondaryText)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(27.dp)) {
                FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.wave_delete), size = 13.dp, tint = if (selected) Color.White else colors.error)
            }
        }
    }
}

@Composable
private fun WaveAudioSourcesCard(
    playback: WavePlaybackState,
    onQuranClick: () -> Unit,
    onQuranToggle: () -> Unit,
    onMyAudioClick: () -> Unit,
    onMyAudioToggle: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val activeReciter = WaveCatalog.reciters.firstOrNull { it.id == playback.quranReciterId } ?: WaveCatalog.reciters.first()
    val quranSubtitle = if (playback.kind == WavePlaybackKind.QURAN) {
        listOf(
            playback.title,
            activeReciter.shortName,
            stringResource(R.string.wave_quran_stream_label),
            if (playback.sourceIsPlaying) stringResource(R.string.wave_status_playing) else stringResource(R.string.wave_status_paused),
        ).filter { it.isNotBlank() }.joinToString(" · ")
    } else {
        stringResource(R.string.wave_quran_source_hint)
    }
    val myAudioSubtitle = if (playback.kind == WavePlaybackKind.MY_AUDIO) {
        listOf(
            playback.title,
            if (playback.sourceIsPlaying) "" else stringResource(R.string.wave_status_paused),
        ).filter { it.isNotBlank() }.joinToString(" · ")
    } else {
        stringResource(R.string.wave_my_audio_source_hint)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
            WaveAudioSourceRow(
                icon = FocusHarborIcons.WAVE_QURAN_BADGE,
                title = stringResource(R.string.wave_quran_audio),
                subtitle = quranSubtitle,
                selected = playback.kind == WavePlaybackKind.QURAN,
                isPlaying = playback.kind == WavePlaybackKind.QURAN && playback.sourceIsPlaying,
                onClick = onQuranClick,
                onToggle = onQuranToggle,
            )
            Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp).background(colors.outline.copy(alpha = 0.45f)))
            WaveAudioSourceRow(
                icon = "folder-open",
                title = stringResource(R.string.wave_my_audio),
                subtitle = myAudioSubtitle,
                selected = playback.kind == WavePlaybackKind.MY_AUDIO,
                isPlaying = playback.kind == WavePlaybackKind.MY_AUDIO && playback.sourceIsPlaying,
                onClick = onMyAudioClick,
                onToggle = onMyAudioToggle,
            )
        }
    }
}

@Composable
private fun WaveAudioSourceRow(
    icon: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(colors.primarySage.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            FocusHarborIcon(icon, null, size = 19.dp, tint = colors.forestText)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
            Text(subtitle, style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) {
            IconButton(onClick = onToggle, modifier = Modifier.size(34.dp)) {
                FocusHarborIcon(
                    if (isPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                    contentDescription = stringResource(if (isPlaying) R.string.wave_pause else R.string.wave_play),
                    size = 19.dp,
                    tint = colors.waveAccentGreen,
                )
            }
        }
        FocusHarborIcon(FocusHarborIcons.CHEVRON_RIGHT, null, size = 18.dp, tint = colors.secondaryText)
    }
}

@Composable
private fun WaveSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholderRes: Int = R.string.wave_search_placeholder,
    autoFocus: Boolean = false,
    showClear: Boolean = true,
) {
    val colors = FocusHarborTheme.colors
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) { if (autoFocus) focusRequester.requestFocus() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scrollIntoViewScope = rememberCoroutineScope()
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            FocusHarborIcon(FocusHarborIcons.SEARCH, null, size = 17.dp, tint = colors.secondaryText)
            Box(modifier = Modifier.weight(1f)) {
                if (query.isBlank()) Text(stringResource(placeholderRes), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                scrollIntoViewScope.launch { bringIntoViewRequester.bringIntoView() }
                            }
                        },
                    singleLine = true,
                    textStyle = FocusHarborTheme.typography.sm.copy(color = colors.primaryText),
                )
            }
            if (query.isNotBlank() && showClear) {
                FocusHarborIcon(
                    FocusHarborIcons.X,
                    contentDescription = stringResource(R.string.wave_clear_search),
                    modifier = Modifier.clickable { onQueryChange("") },
                    size = 17.dp,
                    tint = colors.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun WaveFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    icon: String? = null,
    showCount: Boolean = true,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) colors.primarySage.copy(alpha = 0.2f) else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.waveAccentGreen.copy(alpha = 0.5f) else colors.outline.copy(alpha = 0.6f)),
    ) {
        Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) FocusHarborIcon(icon, null, size = 14.dp, tint = if (selected) colors.waveAccentGreen else colors.secondaryText)
            Text(label, style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium), color = if (selected) colors.primaryText else colors.secondaryText, maxLines = 1)
            if (showCount) Text(count.toString(), style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText)
        }
    }
}

@Composable
private fun WaveSoundTile(
    modifier: Modifier,
    sound: WaveCatalog.Sound,
    categoryLabelRes: Int?,
    activeVolume: Int?,
    loved: Boolean,
    onClick: () -> Unit,
    onToggleLoved: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier.heightIn(min = 96.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (activeVolume != null) colors.primarySage.copy(alpha = 0.16f) else colors.glass,
        border = BorderStroke(
            if (activeVolume != null) 1.4.dp else 1.dp,
            if (activeVolume != null) colors.waveAccentGreen.copy(alpha = 0.72f) else colors.glassBorder,
        ),
    ) {
        Box(Modifier.fillMaxWidth().padding(10.dp)) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (activeVolume != null) colors.forestText else colors.primarySage.copy(alpha = 0.18f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(
                        FocusHarborIcons.WAVE_SOUND_ICONS[sound.id] ?: FocusHarborIcons.NAV_WAVE,
                        null,
                        size = 17.dp,
                        tint = if (activeVolume != null) Color.White else colors.forestText,
                    )
                }
                Text(
                    sound.name,
                    style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = when {
                    activeVolume != null -> stringResource(R.string.wave_in_mix, activeVolume)
                    sound.brief != null -> sound.brief
                    categoryLabelRes != null -> stringResource(categoryLabelRes)
                    else -> ""
                }
                Text(
                    detail,
                    style = FocusHarborTheme.typography.tinyLabel,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleLoved, modifier = Modifier.align(Alignment.TopEnd).size(29.dp)) {
                FocusHarborIcon(
                    FocusHarborIcons.WAVE_CAT_LOVED,
                    contentDescription = stringResource(if (loved) R.string.wave_unlove else R.string.wave_love),
                    size = 15.dp,
                    tint = if (loved) colors.error else colors.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun WaveMixerSlider(
    value: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val fraction = value.coerceIn(0, 100) / 100f
    Box(modifier = modifier.height(44.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(colors.background)
                .border(1.dp, colors.outline, CircleShape),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(22.dp)
                .align(Alignment.CenterStart)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(colors.primarySage, colors.forestText))),
        )
        Slider(
            value = value.coerceIn(0, 100).toFloat(),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxSize(),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun WaveFloatingMixer(
    playback: WavePlaybackState,
    sounds: List<WaveCatalog.Sound>,
    masterVolume: Int,
    bottomBarHeight: Dp,
    bottomBarMargin: Dp,
    hasMiniPlayer: Boolean,
    onDismiss: () -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onMasterVolumeChangeFinished: () -> Unit,
    onSourceVolumeChange: (Float) -> Unit,
    onSourceVolumeChangeFinished: (Int) -> Unit,
    onSaveMix: () -> Unit,
    onClear: () -> Unit,
    onApply: (Map<String, Int>) -> Unit,
    onRemove: (Map<String, Int>) -> Unit,
    onToggleSource: () -> Unit,
    onRemoveSource: () -> Unit,
    onOpenQuran: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val hasAnyPlayback = playback.kind != WavePlaybackKind.NONE
    var editedLayers by remember(playback.layers) { mutableStateOf(playback.layers.toMap()) }
    var editedSourceVolume by remember(playback.kind, playback.sourceVolume) {
        mutableIntStateOf(playback.sourceVolume.coerceIn(0, 100))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.40f))
                .clickable(onClick = onDismiss),
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            val panelMaxHeight = this.maxHeight * 0.62f
            val panelContentMaxHeight = (panelMaxHeight - 32.dp).coerceAtLeast(140.dp)
            val panelBottomOffset = bottomBarHeight + bottomBarMargin + 8.dp +
                if (hasMiniPlayer) 58.dp else 8.dp

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = FocusHarborTheme.metrics.bottomNavHorizontalMargin)
                    .padding(bottom = panelBottomOffset)
                    .fillMaxWidth()
                    .heightIn(max = panelMaxHeight),
                shape = RoundedCornerShape(16.dp),
                color = if (colors.isDark) colors.elevatedSurface else colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 22.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = panelContentMaxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                stringResource(R.string.wave_in_this_mix),
                                style = FocusHarborTheme.typography.h3.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                            IconButton(
                                onClick = onSaveMix,
                                enabled = editedLayers.isNotEmpty(),
                                modifier = Modifier.size(32.dp),
                            ) {
                                FocusHarborIcon(
                                    "device-floppy",
                                    contentDescription = stringResource(R.string.wave_save_mix),
                                    size = 17.dp,
                                    tint = if (editedLayers.isNotEmpty()) colors.forestText else colors.disabled,
                                )
                            }
                        }
                        TextButton(onClick = onClear, enabled = hasAnyPlayback) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                FocusHarborIcon(FocusHarborIcons.TRASH, null, size = 16.dp, tint = colors.secondaryText)
                                Text(stringResource(R.string.wave_clear_all), color = colors.secondaryText)
                            }
                        }
                    }

                    if (editedLayers.isEmpty() && !hasAnyPlayback) {
                        Text(
                            stringResource(R.string.wave_mixer_empty),
                            style = FocusHarborTheme.typography.xs,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    } else {
                        if (editedLayers.isNotEmpty()) editedLayers.toList().forEach { (id, volume) ->
                            val sound = sounds.firstOrNull { it.id == id }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.background),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FocusHarborIcon(
                                        FocusHarborIcons.WAVE_SOUND_ICONS[id] ?: FocusHarborIcons.NAV_WAVE,
                                        null,
                                        size = 20.dp,
                                        tint = colors.forestText,
                                    )
                                }
                                Text(
                                    sound?.name ?: id,
                                    modifier = Modifier.width(90.dp),
                                    style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                WaveMixerSlider(
                                    value = volume,
                                    onValueChange = { editedLayers = editedLayers + (id to it.toInt().coerceIn(0, 100)) },
                                    onValueChangeFinished = { onApply(editedLayers) },
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val updated = editedLayers - id
                                            editedLayers = updated
                                            onRemove(updated)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FocusHarborIcon(
                                        FocusHarborIcons.X,
                                        contentDescription = stringResource(R.string.wave_remove_layer),
                                        size = 16.dp,
                                        tint = colors.secondaryText,
                                    )
                                }
                            }
                        }
                        if (playback.kind == WavePlaybackKind.QURAN || playback.kind == WavePlaybackKind.MY_AUDIO) {
                            val sourceIcon = if (playback.kind == WavePlaybackKind.QURAN) {
                                FocusHarborIcons.WAVE_QURAN_BADGE
                            } else {
                                FocusHarborIcons.WAVE_MY_AUDIO_BADGE
                            }
                            val sourceVolumeLabel = if (playback.kind == WavePlaybackKind.QURAN) {
                                R.string.wave_quran_volume
                            } else {
                                R.string.wave_my_audio_volume
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.background),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FocusHarborIcon(sourceIcon, null, size = 20.dp, tint = colors.forestText)
                                }
                                Text(
                                    playback.title,
                                    modifier = Modifier.weight(1f).then(
                                        if (playback.kind == WavePlaybackKind.QURAN) Modifier.clickable(onClick = onOpenQuran)
                                        else Modifier
                                    ),
                                    style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(onClick = onToggleSource, modifier = Modifier.size(32.dp)) {
                                    FocusHarborIcon(
                                        if (playback.sourceIsPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                                        contentDescription = stringResource(if (playback.sourceIsPlaying) R.string.wave_pause else R.string.wave_play),
                                        size = 17.dp,
                                        tint = colors.forestText,
                                    )
                                }
                                IconButton(onClick = onRemoveSource, modifier = Modifier.size(28.dp)) {
                                    FocusHarborIcon(
                                        FocusHarborIcons.X,
                                        contentDescription = stringResource(R.string.wave_remove_from_player),
                                        size = 16.dp,
                                        tint = colors.secondaryText,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Spacer(modifier = Modifier.width(38.dp))
                                Text(
                                    stringResource(sourceVolumeLabel),
                                    modifier = Modifier.width(90.dp),
                                    style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                WaveMixerSlider(
                                    value = editedSourceVolume,
                                    onValueChange = { value ->
                                        val safe = value.toInt().coerceIn(0, 100)
                                        editedSourceVolume = safe
                                        onSourceVolumeChange(safe.toFloat())
                                    },
                                    onValueChangeFinished = { onSourceVolumeChangeFinished(editedSourceVolume) },
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(28.dp))
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.outline.copy(alpha = 0.75f)),
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        // Keep at least 88 dp for the slider, matching the sound-row minimum.
                        val showMasterLabel = this.maxWidth >= 268.dp
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.background),
                                contentAlignment = Alignment.Center,
                            ) {
                                FocusHarborIcon(FocusHarborIcons.WAVE_VOLUME, null, size = 20.dp, tint = colors.forestText)
                            }
                            if (showMasterLabel) {
                                Text(
                                    stringResource(R.string.wave_master_short),
                                    modifier = Modifier.width(90.dp),
                                    style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            WaveMixerSlider(
                                value = masterVolume,
                                onValueChange = onMasterVolumeChange,
                                onValueChangeFinished = onMasterVolumeChangeFinished,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(28.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun WaveQuranDialog(
    selectedSurah: Int,
    selectedReciter: String,
    query: String,
    isLoaded: Boolean,
    isPlaying: Boolean,
    onQueryChange: (String) -> Unit,
    onSurahChange: (Int) -> Unit,
    onReciterChange: (String) -> Unit,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val safeSurah = selectedSurah.coerceIn(1, WaveCatalog.surahNames.size)
    val surahName = WaveCatalog.surahNames[safeSurah - 1]
    val reciter = WaveCatalog.reciters.firstOrNull { it.id == selectedReciter } ?: WaveCatalog.reciters.first()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val normalizedQuery = query.trim().lowercase().filter { it.isLetterOrDigit() }
    val matchingSurahs = remember(normalizedQuery) {
        WaveCatalog.surahNames.mapIndexedNotNull { index, name ->
            val number = index + 1
            val normalizedName = name.lowercase().filter { it.isLetterOrDigit() }
            if (
                normalizedQuery.isBlank() ||
                normalizedName.contains(normalizedQuery) ||
                number.toString() == query.trim()
            ) number to name else null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.wave_quran_audio),
                    modifier = Modifier.weight(1f),
                    style = FocusHarborTheme.typography.h3.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.wave_close), size = 18.dp, tint = colors.secondaryText)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.elevatedSurface,
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.forestText),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                safeSurah.toString(),
                                style = FocusHarborTheme.typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.background,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.wave_surah_choice, safeSurah, surahName),
                                style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val loadedState = if (isPlaying) R.string.wave_status_playing else R.string.wave_status_paused
                            Text(
                                if (isLoaded) {
                                    "${reciter.shortName} · ${stringResource(R.string.wave_quran_stream_label)} · ${stringResource(loadedState)}"
                                } else {
                                    "${reciter.shortName} · ${stringResource(R.string.wave_quran_stream_label)}"
                                },
                                style = FocusHarborTheme.typography.tinyLabel,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(42.dp)) {
                            FocusHarborIcon("skip-back", stringResource(R.string.wave_quran_previous), size = 19.dp, tint = colors.forestText)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.forestText)
                                .clickable(onClick = onTogglePlayback),
                            contentAlignment = Alignment.Center,
                        ) {
                            FocusHarborIcon(
                                if (isPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                                contentDescription = stringResource(if (isPlaying) R.string.wave_pause else R.string.wave_play),
                                size = 20.dp,
                                tint = colors.background,
                            )
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(42.dp)) {
                            FocusHarborIcon("skip-forward", stringResource(R.string.wave_quran_next), size = 19.dp, tint = colors.forestText)
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                WaveSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholderRes = R.string.wave_quran_search_placeholder,
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { searchOpen = true },
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.background,
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.8f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    matchingSurahs.forEach { (number, name) ->
                        val selected = number == safeSurah
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) colors.primarySage.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { onSurahChange(number) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                number.toString(),
                                modifier = Modifier.width(28.dp),
                                style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.secondaryText,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            )
                            Text(
                                name,
                                modifier = Modifier.weight(1f),
                                style = FocusHarborTheme.typography.xs.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selected) FocusHarborIcon("check", null, size = 16.dp, tint = colors.forestText)
                        }
                    }
                    if (matchingSurahs.isEmpty()) {
                        Text(
                            stringResource(R.string.wave_quran_no_surah_matches),
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            style = FocusHarborTheme.typography.xs,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            if (searchOpen) {
                Dialog(
                    onDismissRequest = { searchOpen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.62f)
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                                .imePadding(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    WaveSearchField(
                                        query = query,
                                        onQueryChange = onQueryChange,
                                        placeholderRes = R.string.wave_quran_search_placeholder,
                                        autoFocus = true,
                                        showClear = false,
                                    )
                                }
                                IconButton(onClick = { searchOpen = false }, modifier = Modifier.size(36.dp)) {
                                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.wave_close), size = 18.dp, tint = colors.secondaryText)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                items(matchingSurahs, key = { it.first }) { (number, name) ->
                                    val selected = number == safeSurah
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (selected) colors.primarySage.copy(alpha = 0.2f) else Color.Transparent)
                                            .clickable {
                                                onSurahChange(number)
                                                searchOpen = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            number.toString(),
                                            modifier = Modifier.width(28.dp),
                                            style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.secondaryText,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                        )
                                        Text(
                                            name,
                                            modifier = Modifier.weight(1f),
                                            style = FocusHarborTheme.typography.sm.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (selected) FocusHarborIcon("check", null, size = 16.dp, tint = colors.forestText)
                                    }
                                }
                                if (matchingSurahs.isEmpty()) {
                                    item {
                                        Text(
                                            stringResource(R.string.wave_quran_no_surah_matches),
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            style = FocusHarborTheme.typography.xs,
                                            color = colors.secondaryText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                stringResource(R.string.wave_quran_reciter),
                style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                color = colors.secondaryText,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WaveCatalog.reciters.forEach { item ->
                    WaveFilterChip(
                        label = item.name,
                        count = 0,
                        showCount = false,
                        selected = item.id == reciter.id,
                        onClick = { onReciterChange(item.id) },
                    )
                }
            }

            Text(
                stringResource(R.string.wave_quran_dialog_note),
                style = FocusHarborTheme.typography.tinyLabel,
                color = colors.secondaryText,
            )
            if (isLoaded) {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.wave_remove_from_player), color = colors.secondaryText)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun WaveMyAudioSheet(
    title: String,
    loaded: Boolean,
    isPlaying: Boolean,
    showPickerError: Boolean,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onTogglePlayback: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val loadedTitle = title.takeIf { it.isNotBlank() } ?: stringResource(R.string.wave_my_audio)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusHarborIcon(FocusHarborIcons.WAVE_MY_AUDIO_BADGE, null, size = 22.dp, tint = colors.forestText)
                Text(
                    stringResource(R.string.wave_my_audio),
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    style = FocusHarborTheme.typography.h3.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.wave_close), size = 18.dp, tint = colors.secondaryText)
                }
            }

            Text(
                if (loaded) loadedTitle else stringResource(R.string.wave_my_audio_pick_hint),
                style = FocusHarborTheme.typography.xs,
                color = colors.secondaryText,
            )

            if (showPickerError) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.error.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                ) {
                    Text(
                        stringResource(R.string.wave_my_audio_picker_error),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        style = FocusHarborTheme.typography.xs,
                        color = colors.error,
                    )
                }
            }

            if (loaded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(colors.forestText)
                            .clickable(onClick = onTogglePlayback),
                        contentAlignment = Alignment.Center,
                    ) {
                        FocusHarborIcon(
                            if (isPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                            contentDescription = stringResource(if (isPlaying) R.string.wave_pause else R.string.wave_play),
                            size = 22.dp,
                            tint = colors.background,
                        )
                    }
                }
            }

            Button(
                onClick = onPickFile,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.forestText),
            ) {
                FocusHarborIcon(FocusHarborIcons.WAVE_MY_AUDIO_BADGE, null, size = 18.dp, tint = colors.background)
                Text(
                    stringResource(R.string.wave_replace_audio),
                    modifier = Modifier.padding(start = 8.dp),
                    color = colors.background,
                )
            }

            if (loaded) {
                TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.wave_remove_from_player), color = colors.secondaryText)
                }
            }
        }
    }
}

private fun readLovedIds(json: String): Set<String> = runCatching {
    val validIds = WaveCatalog.sounds.mapTo(mutableSetOf()) { it.id }
    PrototypeDefaults.json.decodeFromString<List<String>>(json).filter { it in validIds }.toSet()
}.getOrDefault(emptySet())

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0) cursor.getString(column) else null
        } else {
            null
        }
    }
}.getOrNull()

private const val WAVE_NOTIFICATION_REQUEST_CODE = 0x2A12

private tailrec fun Context.findWaveActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findWaveActivity()
    else -> null
}
