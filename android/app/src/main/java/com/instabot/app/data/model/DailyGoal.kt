package com.instabot.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_goals")
data class DailyGoal(
    @PrimaryKey
    val rewardDate: String, // YYYY-MM-DD in Asia/Kolkata
    val committedLimit: Int = 50, // 0 for zero-reel mode, or 10..100 in steps of 10
    val goalType: GoalType = GoalType.REELS_COUNT,
    val observedCount: Int = 0,
    val timeSpentSeconds: Long = 0L,
    val overrideUsed: Boolean = false,
    val overrideTimestamp: Long? = null,
    val status: DayStatus = DayStatus.ACTIVE,
    val monitoringCoveragePercent: Float = 0.0f,
    val coinsAwarded: Int = 0,
    val syncedWithServer: Boolean = false,
    val isZeroReelMode: Boolean = (committedLimit == 0)
)
