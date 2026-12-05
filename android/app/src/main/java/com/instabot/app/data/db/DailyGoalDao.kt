package com.instabot.app.data.db

import androidx.room.*
import com.instabot.app.data.model.DailyGoal
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyGoalDao {
    @Query("SELECT * FROM daily_goals WHERE rewardDate = :date LIMIT 1")
    suspend fun getGoalForDate(date: String): DailyGoal?

    @Query("SELECT * FROM daily_goals WHERE rewardDate = :date LIMIT 1")
    fun observeGoalForDate(date: String): Flow<DailyGoal?>

    @Query("SELECT * FROM daily_goals ORDER BY rewardDate DESC LIMIT 30")
    fun observeRecentGoals(): Flow<List<DailyGoal>>

    @Query("SELECT * FROM daily_goals WHERE rewardDate < :date ORDER BY rewardDate DESC LIMIT 1")
    suspend fun getPreviousGoal(date: String): DailyGoal?

    @Query("SELECT * FROM daily_goals WHERE rewardDate < :today AND status = 'ACTIVE'")
    suspend fun getUnsettledDays(today: String): List<DailyGoal>

    @Query("SELECT * FROM daily_goals ORDER BY rewardDate")
    suspend fun getAllGoals(): List<DailyGoal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(goal: DailyGoal)

    @Query("UPDATE daily_goals SET observedCount = observedCount + 1 WHERE rewardDate = :date")
    suspend fun incrementObservedCount(date: String)

    @Query("UPDATE daily_goals SET timeSpentSeconds = timeSpentSeconds + :seconds WHERE rewardDate = :date")
    suspend fun addTimeSpent(date: String, seconds: Long)

    @Query("UPDATE daily_goals SET overrideUsed = 1, overrideTimestamp = :timestamp WHERE rewardDate = :date")
    suspend fun recordOverride(date: String, timestamp: Long)

    @Query("UPDATE daily_goals SET monitoringCoveragePercent = :coverage WHERE rewardDate = :date")
    suspend fun updateCoverage(date: String, coverage: Float)
}
