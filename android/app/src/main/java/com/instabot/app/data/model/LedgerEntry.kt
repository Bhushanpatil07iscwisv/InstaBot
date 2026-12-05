package com.instabot.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallet_ledger")
data class LedgerEntry(
    @PrimaryKey
    val id: String,
    val rewardDate: String,
    val type: String, // DAILY_REWARD, REDEMPTION_RESERVE, REDEMPTION_PAID, REDEMPTION_REVERSED
    val coins: Int,
    val paise: Int,
    val status: String, // PENDING, AVAILABLE, RESERVED, PAID, REVERSED
    val description: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String, // SURFACE_DETECTED, TRANSITION_COUNTED, DEDUPLICATED, OVERRIDE_TRIGGERED, ACCESSIBILITY_CONNECTED
    val details: String,
    val confidence: String = "HIGH"
)
