package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_stats")
data class UserStats(
    @PrimaryKey val id: Int = 1,
    val totalTasbihCount: Int = 0,
    val completedTasbihSessions: Int = 0,
    val morningDhikrIndex: Int = 0,
    val morningDhikrCompletedCount: Int = 0, // How many repetitions completed for the active level
    val eveningDhikrIndex: Int = 0,
    val eveningDhikrCompletedCount: Int = 0,
    val activeStreak: Int = 1,
    val lastActiveTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_dhikrs")
data class CustomDhikr(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val target: Int = 33,
    val isSystem: Boolean = false
)
