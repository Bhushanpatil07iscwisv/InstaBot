package com.instabot.app

import com.instabot.app.data.model.GoalType
import com.instabot.app.domain.RewardCalculator
import org.junit.Assert.*
import org.junit.Test

class RewardCalculatorTest {

    @Test
    fun testEveryRewardTierFormula() {
        val tiers = listOf(0 to 8000, 49 to 8000, 50 to 5500, 99 to 5500,
            100 to 5000, 101 to 4500, 150 to 4500, 200 to 4000,
            250 to 3500, 300 to 3000, 350 to 2500, 400 to 2000,
            450 to 1500, 451 to 1000, 500 to 1000, 501 to 0, -1 to 0)
        tiers.forEach { (reels, coins) ->
            assertEquals("Reels: $reels", coins, RewardCalculator.calculateEligibleCoins(reels))
        }
    }

    @Test
    fun testWatchingZeroReelsQualifies() {
        // Watching zero reels qualifies when monitoring requirements are satisfied
        val result = RewardCalculator.evaluateDayReward(
            committedLimit = 50,
            observedCount = 0,
            overrideUsed = false,
            monitoringCoveragePercent = 100.0f
        )
        assertTrue(result.isEligible)
        assertEquals(8000, result.coinsAwarded)
    }

    @Test
    fun testZeroReelGoalSuccessAndFailure() {
        // Zero reel goal with 0 observed reels gives 8000 coins
        val success = RewardCalculator.evaluateDayReward(
            committedLimit = 0,
            observedCount = 0,
            overrideUsed = false,
            monitoringCoveragePercent = 95.0f
        )
        assertTrue(success.isEligible)
        assertEquals(8000, success.coinsAwarded)

        // Zero reel goal with 1 observed reel fails
        val fail = RewardCalculator.evaluateDayReward(
            committedLimit = 0,
            observedCount = 1,
            overrideUsed = false,
            monitoringCoveragePercent = 95.0f
        )
        assertFalse(fail.isEligible)
        assertEquals(0, fail.coinsAwarded)
    }

    @Test
    fun testUsageAtLimitAndAboveLimit() {
        // Exactly at limit: eligible
        val atLimit = RewardCalculator.evaluateDayReward(
            committedLimit = 30,
            observedCount = 30,
            overrideUsed = false,
            monitoringCoveragePercent = 90.0f
        )
        assertTrue(atLimit.isEligible)
        assertEquals(8000, atLimit.coinsAwarded)

        // Above limit: ineligible
        val aboveLimit = RewardCalculator.evaluateDayReward(
            committedLimit = 30,
            observedCount = 31,
            overrideUsed = false,
            monitoringCoveragePercent = 90.0f
        )
        assertFalse(aboveLimit.isEligible)
        assertEquals(0, aboveLimit.coinsAwarded)
    }

    @Test
    fun testOverrideForfeitsReward() {
        val overrideResult = RewardCalculator.evaluateDayReward(
            committedLimit = 50,
            observedCount = 20,
            overrideUsed = true, // Override used
            monitoringCoveragePercent = 100.0f
        )
        assertFalse(overrideResult.isEligible)
        assertEquals(0, overrideResult.coinsAwarded)
    }

    @Test
    fun testInsufficientMonitoringCoverage() {
        val lowCoverage = RewardCalculator.evaluateDayReward(
            committedLimit = 50,
            observedCount = 20,
            overrideUsed = false,
            monitoringCoveragePercent = 75.0f // Below 80% threshold
        )
        assertFalse(lowCoverage.isEligible)
        assertEquals(0, lowCoverage.coinsAwarded)
    }

    @Test
    fun testWholeAppTimeModeDoesNotAwardReelCoins() {
        val timeMode = RewardCalculator.evaluateDayReward(
            committedLimit = 50,
            observedCount = 20,
            overrideUsed = false,
            monitoringCoveragePercent = 100.0f,
            goalType = GoalType.WHOLE_APP_TIME
        )
        assertFalse(timeMode.isEligible)
        assertEquals(0, timeMode.coinsAwarded)
    }

    @Test
    fun testCoinToRupeeConversionAndPaise() {
        // 1,000 coins = ₹10 (1 coin = 1 paise)
        assertEquals("10.00", RewardCalculator.formatRupees(1000))
        assertEquals("0.10", RewardCalculator.formatRupees(10))
        assertEquals("3.00", RewardCalculator.formatRupees(300))
    }

    @Test
    fun testEstimatedMinutesSavedBaseline() {
        // Baseline 30s per reel: 10 reels saved = 300s = 5 mins
        assertEquals(5, RewardCalculator.calculateEstimatedMinutesSaved(50, 40))
        // Observed > limit -> 0 saved
        assertEquals(0, RewardCalculator.calculateEstimatedMinutesSaved(50, 60))
    }
}
