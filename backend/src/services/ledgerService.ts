import { db, AppDb } from '../db';
import { CoinLedgerEntry } from '../types';
import { v4 as uuidv4 } from 'uuid';

export class LedgerService {
  /** Daily tier from actual observed reels; 100 coins = INR 1. */
  static calculateEligibleCoins(reels: number): number {
    if (!Number.isSafeInteger(reels) || reels < 0 || reels > 500) return 0;
    if (reels < 50) return 8000;
    if (reels < 100) return 5500;
    const tier = Math.ceil(reels / 50) * 50;
    return (60 - tier / 10) * 100;
  }

  /**
   * Evaluates telemetry and awards daily coins in an atomic transaction.
   * Never trusts client-supplied balance or coins.
   */
  static async  processDailyReward(telemetry: {
    userId: string;
    rewardDate: string;
    committedLimit: number;
    observedCount: number;
    goalType: 'REELS_COUNT' | 'WHOLE_APP_TIME';
    overrideUsed: boolean;
    monitoringCoveragePercent: number;
  }): Promise<{ awarded: boolean; coins: number; reason: string }> {
 return AppDb.transaction(async () => {

    const { userId, rewardDate, committedLimit, observedCount, goalType, overrideUsed, monitoringCoveragePercent } = telemetry;

    if (!Number.isSafeInteger(observedCount) || observedCount < 0 || !Number.isSafeInteger(committedLimit) || committedLimit < 0 || !Number.isFinite(monitoringCoveragePercent) || monitoringCoveragePercent < 0 || monitoringCoveragePercent > 100) {
      return { awarded: false, coins: 0, reason: "Invalid daily telemetry" };
    }

    // Check if day was already awarded
    const existing = (await db
      .prepare(`SELECT id FROM coin_ledger WHERE user_id = ? AND reward_date = ? AND entry_type = 'DAILY_REWARD'`)
      .get(userId, rewardDate));

    if (existing) {
      return { awarded: false, coins: 0, reason: `Reward for ${rewardDate} has already been claimed` };
    }

    // Validation 1: Goal type
    if (goalType !== 'REELS_COUNT') {
      return { awarded: false, coins: 0, reason: 'Time-mode sessions do not qualify for reel-based cash rewards' };
    }

    // Validation 2: Override used
    if (overrideUsed) {
      return { awarded: false, coins: 0, reason: 'Limit override was used on this day' };
    }

    // Validation 3: Monitoring coverage
    if (monitoringCoveragePercent < 80.0) {
      return { awarded: false, coins: 0, reason: `Insufficient monitoring coverage (${monitoringCoveragePercent}%)` };
    }

    // Validation 4: Observed count within committed limit
    if (observedCount > committedLimit) {
      return { awarded: false, coins: 0, reason: `Observed count (${observedCount}) exceeded limit (${committedLimit})` };
    }

    const coins = this.calculateEligibleCoins(observedCount);
    if (coins === 0) return { awarded: false, coins: 0, reason: "No reward tier above 500 reels" };
    const paise = coins; // 1 coin = 1 paise

    const idempotencyKey = `daily_reward_${userId}_${rewardDate}`;
    const ledgerId = uuidv4();

    try {
      (await AppDb.transaction(async () => {
        // 1. Record / update daily telemetry status
        (await db.prepare(`
          INSERT INTO daily_telemetry (id, user_id, reward_date, committed_limit, observed_count, goal_type, override_used, monitoring_coverage_percent, status, synced_at)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACCEPTED', CURRENT_TIMESTAMP)
          ON CONFLICT(user_id, reward_date) DO UPDATE SET
            observed_count = excluded.observed_count,
            override_used = excluded.override_used,
            monitoring_coverage_percent = excluded.monitoring_coverage_percent,
            status = 'ACCEPTED'
        `).run(uuidv4(), userId, rewardDate, committedLimit, observedCount, goalType, overrideUsed ? 1 : 0, monitoringCoveragePercent));

        // 2. Append ledger entry
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'DAILY_REWARD', ?, ?, 'AVAILABLE', ?, ?)
        `).run(ledgerId, userId, rewardDate, coins, paise, idempotencyKey, `Completed day with ${observedCount}/${committedLimit} reels`));
      }));

      return { awarded: true, coins, reason: `Successfully awarded ${coins} coins for ${rewardDate}` };
    } catch (err: any) {
      if (err.code === '23505' || (err.message && err.message.includes('UNIQUE constraint failed'))) {
        return { awarded: false, coins: 0, reason: 'Duplicate reward claim prevented by database index' };
      }
      throw err;
    }
  
 });
}

  /**
   * Retrieves accurate balances strictly computed from the ledger.
   */
  static async  getWalletBalance(userId: string): Promise<{ availableCoins: number; reservedCoins: number; totalEarnedCoins: number; balancePaise: number }> {
    const row = (await db
      .prepare(`
        SELECT 
          COALESCE(SUM(CASE WHEN status = 'AVAILABLE' THEN coins ELSE 0 END), 0) as available_coins,
          COALESCE(SUM(CASE WHEN status = 'RESERVED' THEN coins ELSE 0 END), 0) as reserved_coins,
          COALESCE(SUM(CASE WHEN entry_type = 'DAILY_REWARD' THEN coins ELSE 0 END), 0) as total_earned_coins
        FROM coin_ledger
        WHERE user_id = ?
      `)
      .get(userId)) as any;

    const availableCoins = row ? Number(row.available_coins) : 0;
    const reservedCoins = row ? Number(row.reserved_coins) : 0;
    const totalEarnedCoins = row ? Number(row.total_earned_coins) : 0;

    return {
      availableCoins,
      reservedCoins,
      totalEarnedCoins,
      balancePaise: availableCoins
    };
  }

  static async  getLedgerHistory(userId: string): Promise<CoinLedgerEntry[]> {
    return (await db
      .prepare(`SELECT * FROM coin_ledger WHERE user_id = ? ORDER BY created_at DESC`)
      .all(userId)) as unknown as CoinLedgerEntry[];
  }
}
