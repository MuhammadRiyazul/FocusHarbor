package com.focusharbor.data.repository

import com.focusharbor.data.db.dao.NotificationSilenceRuleDao
import com.focusharbor.data.db.entity.NotificationSilenceRuleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Per-app silence list. An app is silenced only during a Focus session (see NotificationSilencePolicy).
 * On first use the list is seeded with the default social apps, so a fresh install matches the preview.
 */
class NotificationSilenceRepository(private val dao: NotificationSilenceRuleDao) {

    fun observeSilencedPackages(): Flow<Set<String>> =
        dao.observeAll().map { rows -> rows.filter { it.isSilenced }.map { it.packageName }.toSet() }

    suspend fun ensureSeeded() {
        if (dao.count() == 0) {
            dao.upsertAll(
                DEFAULT_SILENCED_PACKAGES.map { NotificationSilenceRuleEntity(packageName = it, isSilenced = true) },
            )
        }
    }

    suspend fun isSilenced(packageName: String): Boolean {
        ensureSeeded()
        return dao.get(packageName)?.isSilenced == true
    }

    suspend fun setSilenced(packageName: String, silenced: Boolean) {
        ensureSeeded()
        dao.upsert(NotificationSilenceRuleEntity(packageName = packageName, isSilenced = silenced))
    }

    companion object {
        val DEFAULT_SILENCED_PACKAGES: List<String> = listOf("com.reddit.frontpage", "com.twitter.android", "com.x.android")
    }
}
