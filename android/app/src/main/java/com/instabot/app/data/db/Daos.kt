package com.instabot.app.data.db

import androidx.room.*
import com.instabot.app.data.model.DiagnosticLog
import com.instabot.app.data.model.LedgerEntry
import com.instabot.app.data.model.ReelViewEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface ReelEventDao {
    @Insert
    suspend fun insertEvent(event: ReelViewEvent): Long

    @Query("SELECT * FROM reel_view_events WHERE rewardDate = :date ORDER BY timestamp DESC")
    fun observeEventsForDate(date: String): Flow<List<ReelViewEvent>>

    @Query("SELECT COUNT(*) FROM reel_view_events WHERE rewardDate = :date AND wasCounted = 1")
    suspend fun countEventsForDate(date: String): Int

    @Query("SELECT * FROM reel_view_events ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestEvent(): ReelViewEvent?
}

@Dao
interface LedgerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: LedgerEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<LedgerEntry>)

    @Query("SELECT * FROM wallet_ledger ORDER BY createdAt DESC")
    fun observeAllEntries(): Flow<List<LedgerEntry>>

    @Query("SELECT COALESCE(SUM(coins), 0) FROM wallet_ledger WHERE status = 'AVAILABLE'")
    fun observeAvailableCoins(): Flow<Int>
}

@Dao
interface DiagnosticDao {
    @Insert
    suspend fun logDiagnostic(log: DiagnosticLog)

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeDiagnostics(): Flow<List<DiagnosticLog>>

    @Query("DELETE FROM diagnostic_logs WHERE timestamp < :cutoff")
    suspend fun pruneOldLogs(cutoff: Long)
}
