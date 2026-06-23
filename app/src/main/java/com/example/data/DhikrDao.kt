package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DhikrDao {
    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    fun getUserStatsFlow(): Flow<UserStats?>

    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    suspend fun getUserStatsDirect(): UserStats?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStats(stats: UserStats)

    @Query("SELECT * FROM custom_dhikrs ORDER BY id ASC")
    fun getAllCustomDhikrs(): Flow<List<CustomDhikr>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomDhikr(dhikr: CustomDhikr): Long

    @Delete
    suspend fun deleteCustomDhikr(dhikr: CustomDhikr)

    @Query("DELETE FROM custom_dhikrs WHERE id = :id")
    suspend fun deleteCustomDhikrById(id: Long)
}
