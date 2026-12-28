package com.focusharbor.data.repository

import com.focusharbor.data.db.dao.SoundAssetDao
import com.focusharbor.data.db.dao.SoundMixDao
import com.focusharbor.data.db.entity.SoundAssetEntity
import com.focusharbor.data.db.entity.SoundMixEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** Room-backed Wave sound metadata and the user's three saved ambient mixes. */
class WaveRepository(
    private val soundAssetDao: SoundAssetDao,
    private val soundMixDao: SoundMixDao,
) {
    val soundAssets: Flow<List<SoundAssetEntity>> = soundAssetDao.observeAll()
    val savedMixes: Flow<List<SoundMixEntity>> = soundMixDao.observeAll()

    suspend fun saveMix(name: String, layers: Map<String, Int>, existingId: Long? = null): Long {
        val safeLayers = layers
            .filterKeys { id -> PrototypeDefaults.WAVE_SOUND_ASSETS.any { it.id == id } }
            .mapValues { (_, volume) -> volume.coerceIn(0, 100) }
        val row = SoundMixEntity(
            id = existingId ?: 0L,
            name = name.trim().ifBlank { "My Mix" }.take(48),
            soundLayers = PrototypeDefaults.json.encodeToString(safeLayers),
            createdAt = System.currentTimeMillis(),
        )
        return soundMixDao.upsert(row)
    }

    suspend fun deleteMix(mixId: Long) = soundMixDao.deleteById(mixId)

    fun decodeLayers(mix: SoundMixEntity): Map<String, Int> = runCatching {
        PrototypeDefaults.json.decodeFromString<Map<String, Int>>(mix.soundLayers)
            .filterKeys { id -> PrototypeDefaults.WAVE_SOUND_ASSETS.any { it.id == id } }
            .mapValues { (_, volume) -> volume.coerceIn(0, 100) }
    }.getOrDefault(emptyMap())
}
