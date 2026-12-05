package com.instabot.app.data.repository

import androidx.room.withTransaction
import android.content.Context
import com.instabot.app.data.db.InstaBotDatabase
import com.instabot.app.data.model.*
import com.instabot.app.domain.RewardCalculator
import com.instabot.app.domain.TimezoneManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReelsTrackerRepository(private val context: Context, private val db: InstaBotDatabase = InstaBotDatabase.getInstance(context)) {
    private val goalDao = db.dailyGoalDao()
    private val eventDao = db.reelEventDao()
    private val ledgerDao = db.ledgerDao()
    private val diagnosticDao = db.diagnosticDao()
    val trackerConnected = MutableStateFlow(false)
    val overlayRunning = MutableStateFlow(false)
    private val scope = CoroutineScope(Dispatchers.IO)

    // Current tracking state
    private val _isInstagramInForeground = MutableStateFlow(false)
    val isInstagramInForeground: StateFlow<Boolean> = _isInstagramInForeground.asStateFlow()

    private val _currentSurface = MutableStateFlow(InstagramSurface.UNKNOWN)
    val currentSurface: StateFlow<InstagramSurface> = _currentSurface.asStateFlow()

    private val _isLimitInterventionRequired = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val isLimitInterventionRequired: SharedFlow<Int> = _isLimitInterventionRequired.asSharedFlow()

    /**
     * Reconciles current day record in Room based on declared IANA timezone.
     */
    suspend fun reconcileActiveDay(): DailyGoal = withContext(Dispatchers.IO) {
        val todayDate = TimezoneManager.getCurrentRewardDate()
        db.withTransaction {
            goalDao.getUnsettledDays(todayDate).forEach { day ->
                val result = RewardCalculator.evaluateDayReward(day.committedLimit, day.observedCount,
                    day.overrideUsed, day.monitoringCoveragePercent, day.goalType)
                val status = when {
                    result.isEligible -> DayStatus.COMPLETED_SUCCESS
                    day.overrideUsed -> DayStatus.OVERRIDDEN
                    day.observedCount > day.committedLimit -> DayStatus.LIMIT_EXCEEDED
                    else -> DayStatus.UNVERIFIED
                }
                if (result.isEligible) ledgerDao.insertEntry(LedgerEntry(
                    id = "local_daily_${day.rewardDate}", rewardDate = day.rewardDate,
                    type = "LOCAL_DEMO_REWARD", coins = result.coinsAwarded, paise = result.coinsAwarded,
                    status = "AVAILABLE", description = "Local demo reward; not redeemable cash"))
                goalDao.insertOrUpdate(day.copy(status = status, coinsAwarded = result.coinsAwarded))
            }
        var goal = goalDao.getGoalForDate(todayDate)
        if (goal == null) {
            val previous = goalDao.getPreviousGoal(todayDate)
            // Check yesterday's committed limit to carry forward as committed target
            goal = DailyGoal(
                rewardDate = todayDate,
                committedLimit = previous?.committedLimit ?: 50,
                goalType = previous?.goalType ?: GoalType.REELS_COUNT,
                observedCount = 0,
                status = DayStatus.ACTIVE,
                monitoringCoveragePercent = 0f
            )
            goalDao.insertOrUpdate(goal)
            diagnosticDao.logDiagnostic(
                DiagnosticLog(
                    eventType = "DAY_INITIALIZED",
                    details = "Initialized day $todayDate with limit ${goal.committedLimit}"
                )
            )
        }
        goal
        }
    }

    fun observeTodayGoal(): Flow<DailyGoal?> {
        return flow {
            while (true) {
                emit(reconcileActiveDay())
                kotlinx.coroutines.delay(1000)
            }
        }.distinctUntilChanged()

    }

    fun observeRecentGoals(): Flow<List<DailyGoal>> {
        return goalDao.observeRecentGoals()
    }

    fun observeWalletBalance(): Flow<Int> {
        return ledgerDao.observeAvailableCoins()
    }

    fun observeLedgerEntries(): Flow<List<LedgerEntry>> {
        return ledgerDao.observeAllEntries()
    }

    fun observeDiagnostics(): Flow<List<DiagnosticLog>> {
        return diagnosticDao.observeDiagnostics()
    }

    fun setForegroundStatus(inForeground: Boolean) {
        _isInstagramInForeground.value = inForeground
    }

    fun setSurface(surface: InstagramSurface) {
        _currentSurface.value = surface
    }

    /**
     * Records an observed reel transition.
     */
    suspend fun recordReelTransition(signature: String, confidence: String) = withContext(Dispatchers.IO) {
        val today = reconcileActiveDay()
        val todayDate = today.rewardDate

        db.withTransaction {
        // Save event
        eventDao.insertEvent(
            ReelViewEvent(
                rewardDate = todayDate,
                signature = signature,
                confidence = confidence,
                wasCounted = true
            )
        )

        // Increment count
        goalDao.incrementObservedCount(todayDate)
        }
        val updatedCount = goalDao.getGoalForDate(todayDate)?.observedCount ?: today.observedCount
        diagnosticDao.logDiagnostic(
            DiagnosticLog(
                eventType = "TRANSITION_COUNTED",
                details = "Counted reel $updatedCount / ${today.committedLimit}. Sig: $signature",
                confidence = confidence
            )
        )

        // Check if cap reached and intervention needed
        if (updatedCount >= today.committedLimit && !today.overrideUsed) {
            _isLimitInterventionRequired.emit(today.committedLimit)
        }
    }

    /**
     * Applies user-chosen limit override for today with honest penalty (forfeits coins).
     */
    suspend fun applyOverride() = withContext(Dispatchers.IO) {
        val today = reconcileActiveDay()
        goalDao.recordOverride(today.rewardDate, System.currentTimeMillis())
        diagnosticDao.logDiagnostic(
            DiagnosticLog(
                eventType = "OVERRIDE_TRIGGERED",
                details = "User confirmed friction override for day ${today.rewardDate}. Reward eligibility forfeited."
            )
        )
    }

    /**
     * Updates committed goal for tomorrow (current day's committed goal remains unchanged!).
     */
    suspend fun setGoalForNextDay(newLimit: Int, goalType: GoalType = GoalType.REELS_COUNT) = withContext(Dispatchers.IO) {
        val nextDate = TimezoneManager.getNextRewardDate()
        val nextGoal = DailyGoal(
            rewardDate = nextDate,
            committedLimit = newLimit,
            goalType = goalType,
            status = DayStatus.ACTIVE,
                monitoringCoveragePercent = 0f
        )
        goalDao.insertOrUpdate(nextGoal)
        diagnosticDao.logDiagnostic(
            DiagnosticLog(
                eventType = "NEXT_DAY_GOAL_COMMITTED",
                details = "Committed limit $newLimit for next day $nextDate"
            )
        )
    }

    /**
     * Update active goal limit (only allowed during initial setup / unmonitored setup).
     */
    suspend fun setInitialGoal(limit: Int, goalType: GoalType) = withContext(Dispatchers.IO) {
        val today = reconcileActiveDay()
        if (today.observedCount == 0) {
            goalDao.insertOrUpdate(today.copy(committedLimit = limit, goalType = goalType))
        }
    }

    /**
     * Logs general diagnostic event.
     */
    suspend fun logDiagnostic(eventType: String, details: String, confidence: String = "HIGH") = withContext(Dispatchers.IO) {
        diagnosticDao.logDiagnostic(
            DiagnosticLog(eventType = eventType, details = details, confidence = confidence)
        )
    }

    suspend fun saveGoal(limit: Int, type: GoalType): String = withContext(Dispatchers.IO) {
        require(type == GoalType.REELS_COUNT) { "Time tracking mode is not implemented yet" }
        require(limit in 0..500)
        val today = reconcileActiveDay()
        db.withTransaction {
            val current = goalDao.getGoalForDate(today.rewardDate) ?: today
            // Apply immediately. Changing an already used goal forfeits today's reward.
            goalDao.insertOrUpdate(current.copy(committedLimit = limit, goalType = type,
                isZeroReelMode = limit == 0,
                overrideUsed = current.overrideUsed || (current.observedCount > 0 && current.committedLimit != limit)))
        }
        if (today.observedCount > 0 && today.committedLimit != limit)
            "Goal updated today. Today's reward is forfeited because tracking has started."
        else "Goal saved for today: $limit reels"
    }

    suspend fun recordMonitoring(seconds: Long) = withContext(Dispatchers.IO) {
        val today = reconcileActiveDay()
        db.withTransaction {
            val fresh = goalDao.getGoalForDate(today.rewardDate) ?: today
            goalDao.updateCoverage(today.rewardDate,
                (fresh.monitoringCoveragePercent + seconds.coerceIn(0, 10) * 100f / 86400f).coerceAtMost(100f))
        }
    }

    suspend fun exportTelemetry(): String = withContext(Dispatchers.IO) {
        val rows = org.json.JSONArray()
        goalDao.getAllGoals().forEach { day -> rows.put(org.json.JSONObject()
            .put("date", day.rewardDate).put("limit", day.committedLimit)
            .put("observedReels", day.observedCount).put("coveragePercent", day.monitoringCoveragePercent)
            .put("status", day.status.name).put("localDemoCoins", day.coinsAwarded)) }
        org.json.JSONObject().put("formatVersion", 1).put("days", rows).toString(2)
    }

    suspend fun clearLocalData() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        _currentSurface.value = InstagramSurface.UNKNOWN
        _isInstagramInForeground.value = false
    }

    companion object {
        @Volatile
        private var INSTANCE: ReelsTrackerRepository? = null

        fun getInstance(context: Context): ReelsTrackerRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = ReelsTrackerRepository(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
