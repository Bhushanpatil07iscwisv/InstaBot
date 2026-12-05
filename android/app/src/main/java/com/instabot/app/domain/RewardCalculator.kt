package com.instabot.app.domain

import com.instabot.app.data.model.GoalType

object RewardCalculator {

    const val MINIMUM_REDEMPTION_COINS = 1000
    const val COIN_TO_PAISE_RATIO = 1 // 1 coin = 1 paise = 0.01 INR
    const val SECONDS_SAVED_PER_REEL_BASELINE = 30L // 30 seconds average per reel

    /** Daily tier, in coins. Ranges round up to the next 50-reel tier. */
    fun calculateEligibleCoins(reels: Int): Int {
        if (reels < 0 || reels > 500) return 0
        if (reels < 50) return 8000
        if (reels < 100) return 5500
        val tier = (reels + 49) / 50 * 50
        return (60 - tier / 10) * 100
    }

    /**
     * Determines whether a day qualifies for a coin reward and returns the coins earned (or 0).
     */
    fun evaluateDayReward(
        committedLimit: Int,
        observedCount: Int,
        overrideUsed: Boolean,
        monitoringCoveragePercent: Float,
        goalType: GoalType = GoalType.REELS_COUNT
    ): RewardEvaluationResult {
        if (observedCount < 0 || committedLimit < 0 || !monitoringCoveragePercent.isFinite() || monitoringCoveragePercent > 100) {
            return RewardEvaluationResult(0, false, "Invalid daily telemetry")
        }
        // Time limit mode is an explicit fallback and never awards reel-based cash rewards
        if (goalType != GoalType.REELS_COUNT) {
            return RewardEvaluationResult(
                coinsAwarded = 0,
                isEligible = false,
                reason = "Time-limit mode does not qualify for reel-based cash rewards"
            )
        }

        // Overrides forfeit rewards for the day
        if (overrideUsed) {
            return RewardEvaluationResult(
                coinsAwarded = 0,
                isEligible = false,
                reason = "Limit override was used today"
            )
        }

        // Monitoring coverage must be sufficient (>= 80%)
        if (monitoringCoveragePercent < 80.0f) {
            return RewardEvaluationResult(
                coinsAwarded = 0,
                isEligible = false,
                reason = "Insufficient monitoring coverage (${monitoringCoveragePercent.toInt()}%)"
            )
        }

        // Usage must remain within committed limit
        if (observedCount > committedLimit) {
            return RewardEvaluationResult(
                coinsAwarded = 0,
                isEligible = false,
                reason = "Observed reel views ($observedCount) exceeded committed limit ($committedLimit)"
            )
        }

        val coins = calculateEligibleCoins(observedCount)
        if (coins == 0) return RewardEvaluationResult(0, false, "No reward tier above 500 reels")
        return RewardEvaluationResult(
            coinsAwarded = coins,
            isEligible = true,
            reason = "Successfully stayed within limit ($observedCount / $committedLimit reels)"
        )
    }

    /**
     * Calculates estimated minutes saved based on an honest disclosed baseline of 30s per reel.
     */
    fun calculateEstimatedMinutesSaved(committedLimit: Int, observedCount: Int): Int {
        val reelsSaved = (committedLimit - observedCount).coerceAtLeast(0)
        return ((reelsSaved * SECONDS_SAVED_PER_REEL_BASELINE) / 60).toInt()
    }

    /**
     * Converts coins to Indian Rupees string formatted with 2 decimal places.
     */
    fun formatRupees(coins: Int): String {
        val rupees = coins * 0.01
        return String.format("%.2f", rupees)
    }
}

data class RewardEvaluationResult(
    val coinsAwarded: Int,
    val isEligible: Boolean,
    val reason: String
)
