package com.instabot.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reel_view_events")
data class ReelViewEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val rewardDate: String,
    val surface: InstagramSurface = InstagramSurface.REELS_VIEWER,
    val signature: String, // Fingerprint to detect transitions and deduplicate loops
    val dwellDurationMs: Long = 0L,
    val confidence: String = "HIGH", // HIGH, MEDIUM, LOW
    val wasCounted: Boolean = true
)
