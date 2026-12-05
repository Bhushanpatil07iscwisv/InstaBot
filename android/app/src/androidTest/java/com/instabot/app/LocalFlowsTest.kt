package com.instabot.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.instabot.app.data.db.InstaBotDatabase
import com.instabot.app.data.model.*
import com.instabot.app.data.repository.ReelsTrackerRepository
import com.instabot.app.domain.TimezoneManager
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LocalFlowsTest {
    @Test fun goalCountExportAndDelete() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, InstaBotDatabase::class.java).build()
        val repo = ReelsTrackerRepository(context, db)
        repo.reconcileActiveDay()
        repo.saveGoal(100, GoalType.REELS_COUNT)
        assertEquals(100, repo.reconcileActiveDay().committedLimit)
        repo.recordReelTransition("test-reel", "TEST")
        assertEquals(1, repo.reconcileActiveDay().observedCount)
        repo.saveGoal(50, GoalType.REELS_COUNT)
        assertTrue(repo.reconcileActiveDay().overrideUsed)
        val json = org.json.JSONObject(repo.exportTelemetry())
        assertEquals(1, json.getJSONArray("days").getJSONObject(0).getInt("observedReels"))
        repo.clearLocalData()
        assertTrue(db.dailyGoalDao().getAllGoals().isEmpty())
        db.close()
    }

    @Test fun completedDayCreditsOnlyOnceAndUnmonitoredDayDoesNotEarn() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, InstaBotDatabase::class.java).build()
        val repo = ReelsTrackerRepository(context, db)
        repo.reconcileActiveDay()
        val yesterday = LocalDate.parse(TimezoneManager.getCurrentRewardDate()).minusDays(1).toString()
        db.dailyGoalDao().insertOrUpdate(DailyGoal(rewardDate = yesterday,
            committedLimit = 100, observedCount = 40, monitoringCoveragePercent = 90f))
        repo.reconcileActiveDay()
        repo.reconcileActiveDay()
        assertEquals(8000, repo.observeWalletBalance().first())
        val prior = LocalDate.parse(yesterday).minusDays(1).toString()
        db.dailyGoalDao().insertOrUpdate(DailyGoal(rewardDate = prior,
            committedLimit = 100, observedCount = 0, monitoringCoveragePercent = 0f))
        repo.reconcileActiveDay()
        assertEquals(8000, repo.observeWalletBalance().first())
        assertEquals(DayStatus.UNVERIFIED, db.dailyGoalDao().getGoalForDate(prior)?.status)
        db.close()
    }
}
