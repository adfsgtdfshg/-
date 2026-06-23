package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.Calendar

class DhikrRepository(private val dao: DhikrDao) {

    val userStatsFlow: Flow<UserStats?> = dao.getUserStatsFlow()
        .flowOn(Dispatchers.IO)

    val customDhikrsFlow: Flow<List<CustomDhikr>> = dao.getAllCustomDhikrs()
        .flowOn(Dispatchers.IO)

    private suspend fun ensureStatsInitialized(): UserStats = withContext(Dispatchers.IO) {
        val existing = dao.getUserStatsDirect()
        if (existing != null) {
            existing
        } else {
            val fresh = UserStats()
            dao.insertOrUpdateStats(fresh)
            fresh
        }
    }

    suspend fun getStatsDirect(): UserStats = withContext(Dispatchers.IO) {
        ensureStatsInitialized()
    }

    suspend fun incrementMorningProgress() = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        val currentDhikr = DhikrData.MORNING_DHIKRS[stats.morningDhikrIndex % DhikrData.MORNING_DHIKRS.size]
        val nextCount = stats.morningDhikrCompletedCount + 1

        if (nextCount >= currentDhikr.c) {
            // Reached requirement! Advance to next dhikr
            val nextIndex = stats.morningDhikrIndex + 1
            dao.insertOrUpdateStats(
                stats.copy(
                    morningDhikrIndex = nextIndex,
                    morningDhikrCompletedCount = 0
                )
            )
        } else {
            dao.insertOrUpdateStats(
                stats.copy(
                    morningDhikrCompletedCount = nextCount
                )
            )
        }
        updateStreak()
    }

    suspend fun incrementEveningProgress() = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        val currentDhikr = DhikrData.EVENING_DHIKRS[stats.eveningDhikrIndex % DhikrData.EVENING_DHIKRS.size]
        val nextCount = stats.eveningDhikrCompletedCount + 1

        if (nextCount >= currentDhikr.c) {
            val nextIndex = stats.eveningDhikrIndex + 1
            dao.insertOrUpdateStats(
                stats.copy(
                    eveningDhikrIndex = nextIndex,
                    eveningDhikrCompletedCount = 0
                )
            )
        } else {
            dao.insertOrUpdateStats(
                stats.copy(
                    eveningDhikrCompletedCount = nextCount
                )
            )
        }
        updateStreak()
    }

    suspend fun resetMorningIndex() = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        dao.insertOrUpdateStats(
            stats.copy(
                morningDhikrIndex = 0,
                morningDhikrCompletedCount = 0
            )
        )
    }

    suspend fun resetEveningIndex() = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        dao.insertOrUpdateStats(
            stats.copy(
                eveningDhikrIndex = 0,
                eveningDhikrCompletedCount = 0
            )
        )
    }

    suspend fun setMorningIndex(index: Int) = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        dao.insertOrUpdateStats(
            stats.copy(
                morningDhikrIndex = index.coerceIn(0, DhikrData.MORNING_DHIKRS.size),
                morningDhikrCompletedCount = 0
            )
        )
    }

    suspend fun setEveningIndex(index: Int) = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        dao.insertOrUpdateStats(
            stats.copy(
                eveningDhikrIndex = index.coerceIn(0, DhikrData.EVENING_DHIKRS.size),
                eveningDhikrCompletedCount = 0
            )
        )
    }

    suspend fun incrementTasbih(roundCompleted: Boolean) = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        val nextTotal = stats.totalTasbihCount + 1
        val nextSessions = if (roundCompleted) stats.completedTasbihSessions + 1 else stats.completedTasbihSessions

        dao.insertOrUpdateStats(
            stats.copy(
                totalTasbihCount = nextTotal,
                completedTasbihSessions = nextSessions
            )
        )
        updateStreak()
    }

    suspend fun resetTasbihSession() = withContext(Dispatchers.IO) {
        val stats = ensureStatsInitialized()
        dao.insertOrUpdateStats(
            stats.copy(
                totalTasbihCount = 0,
                completedTasbihSessions = 0
            )
        )
    }

    suspend fun seedDefaultCustomDhikrs() = withContext(Dispatchers.IO) {
        val existing = dao.getAllCustomDhikrs().firstOrNull() ?: emptyList()
        if (existing.isEmpty()) {
            val defaults = listOf(
                CustomDhikr(text = "سبحان الله", target = 33, isSystem = true),
                CustomDhikr(text = "الحمد لله", target = 33, isSystem = true),
                CustomDhikr(text = "الله أكبر", target = 33, isSystem = true),
                CustomDhikr(text = "لا إله إلا الله", target = 100, isSystem = true),
                CustomDhikr(text = "أستغفر الله", target = 100, isSystem = true),
                CustomDhikr(text = "لا حول ولا قوة إلا بالله", target = 33, isSystem = true),
                CustomDhikr(text = "صلى الله على النبي ﷺ", target = 10, isSystem = true),
                CustomDhikr(text = "سبحان الله وبحمده", target = 100, isSystem = true),
                CustomDhikr(text = "سبحان الله العظيم", target = 33, isSystem = true)
            )
            defaults.forEach { dao.insertCustomDhikr(it) }
        }
    }

    suspend fun addCustomDhikr(text: String, target: Int): Long = withContext(Dispatchers.IO) {
        dao.insertCustomDhikr(CustomDhikr(text = text, target = target, isSystem = false))
    }

    suspend fun deleteCustomDhikr(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteCustomDhikrById(id)
    }

    private suspend fun updateStreak() = withContext(Dispatchers.IO) {
        val stats = dao.getUserStatsDirect() ?: return@withContext
        val now = System.currentTimeMillis()
        val lastActive = stats.lastActiveTimestamp

        val currentCal = Calendar.getInstance().apply { timeInMillis = now }
        val lastCal = Calendar.getInstance().apply { timeInMillis = lastActive }

        // Strip time part to compare day differences accurately
        currentCal.set(Calendar.HOUR_OF_DAY, 0)
        currentCal.set(Calendar.MINUTE, 0)
        currentCal.set(Calendar.SECOND, 0)
        currentCal.set(Calendar.MILLISECOND, 0)

        lastCal.set(Calendar.HOUR_OF_DAY, 0)
        lastCal.set(Calendar.MINUTE, 0)
        lastCal.set(Calendar.SECOND, 0)
        lastCal.set(Calendar.MILLISECOND, 0)

        val diffDays = ((currentCal.timeInMillis - lastCal.timeInMillis) / (24 * 60 * 60 * 1000)).toInt()

        val nextStreak = when {
            diffDays == 0 -> stats.activeStreak // Same day, keep active streak
            diffDays == 1 -> stats.activeStreak + 1 // Consective day, increment active streak
            else -> 1 // Gap noticed, reset to 1
        }

        dao.insertOrUpdateStats(
            stats.copy(
                activeStreak = nextStreak,
                lastActiveTimestamp = now
            )
        )
    }
}
