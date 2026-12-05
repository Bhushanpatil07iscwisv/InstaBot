import { db, initDatabase } from '../src/db';
import { LedgerService } from '../src/services/ledgerService';
import { PayoutService } from '../src/services/payoutService';
import { v4 as uuidv4 } from 'uuid';

describe('LedgerService & PayoutService', () => {
  let testUserId: string;

  beforeAll(async () => {
    (await initDatabase());
    testUserId = uuidv4();
    (await db.prepare(`
      INSERT INTO users (id, email, password_hash, role)
      VALUES (?, ?, 'hash123', 'USER')
    `).run(testUserId, `test_${Date.now()}@instabot.app`));
  });

  describe('Reward Tier Formula (Server Calculation)', () => {
    it.each([
      [0,8000], [49,8000], [50,5500], [99,5500], [100,5000],
      [101,4500], [150,4500], [200,4000], [250,3500], [300,3000],
      [350,2500], [400,2000], [450,1500], [451,1000], [500,1000],
      [501,0], [-1,0], [1.5,0], [NaN,0]
    ])('reels %s gives %s coins', (reels, coins) => {
      expect(LedgerService.calculateEligibleCoins(reels)).toBe(coins);
    });
  });

  describe('processDailyReward validation', () => {
    it('should award coins when conditions are met and observed count <= limit', async () => {
      const res = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-01',
        committedLimit: 40,
        observedCount: 25,
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 95.0
      }));

      expect(res.awarded).toBe(true);
      expect(res.coins).toBe(8000);
    });

    it('should prevent duplicate daily claims for the same user and reward date', async () => {
      const duplicateRes = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-01',
        committedLimit: 40,
        observedCount: 25,
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 95.0
      }));

      expect(duplicateRes.awarded).toBe(false);
      expect(duplicateRes.reason).toContain('already been claimed');
    });

    it('should reject claim if override was used', async () => {
      const res = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-02',
        committedLimit: 50,
        observedCount: 30,
        goalType: 'REELS_COUNT',
        overrideUsed: true, // Override used!
        monitoringCoveragePercent: 100.0
      }));

      expect(res.awarded).toBe(false);
      expect(res.coins).toBe(0);
      expect(res.reason).toContain('override');
    });

    it('should reject claim if monitoring coverage is below 80%', async () => {
      const res = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-03',
        committedLimit: 50,
        observedCount: 20,
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 72.0 // Under 80%
      }));

      expect(res.awarded).toBe(false);
      expect(res.reason).toContain('coverage');
    });

    it('should reject claim if observed count exceeded committed limit', async () => {
      const res = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-04',
        committedLimit: 30,
        observedCount: 35, // Exceeded
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 100.0
      }));

      expect(res.awarded).toBe(false);
      expect(res.reason).toContain('exceeded');
    });

    it('should award 8000 coins for zero-reel mode when 0 reels watched', async () => {
      const res = (await LedgerService.processDailyReward({
        userId: testUserId,
        rewardDate: '2026-10-05',
        committedLimit: 0,
        observedCount: 0,
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 100.0
      }));

      expect(res.awarded).toBe(true);
      expect(res.coins).toBe(8000);
    });
  });

  describe('Wallet & Payout Operations', () => {
    it('should correctly sum available coins from ledger', async () => {
      const balance = (await LedgerService.getWalletBalance(testUserId));
      // Two eligible days below 50 reels.
      expect(balance.availableCoins).toBe(16000);
      expect(balance.balancePaise).toBe(16000);
    });

    it('should reject redemptions below the 1,000 coin threshold', async () => {
      const res = (await PayoutService.requestRedemption({
        userId: testUserId,
        coins: 100, // Below 1,000
        payoutAddress: 'test@upi',
        idempotencyKey: 'idem_test_1'
      }));

      expect(res.success).toBe(false);
      expect(res.message).toContain('1000');
    });

    it('should enforce atomic reservation and failure restoration', async () => {
      // Credit 1000 coins for testing payout flow
      (await db.prepare(`
        INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
        VALUES (?, ?, '2026-10-06', 'COMPENSATING_ADJUSTMENT', 1000, 1000, 'AVAILABLE', ?, 'Test bonus for payout test')
      `).run(uuidv4(), testUserId, `bonus_${Date.now()}`));

      const before = (await LedgerService.getWalletBalance(testUserId));
      expect(before.availableCoins).toBeGreaterThanOrEqual(1000);

      const idempotencyKey = `payout_idem_${Date.now()}`;
      const req = (await PayoutService.requestRedemption({
        userId: testUserId,
        coins: 1000,
        payoutAddress: 'user@okhdfcbank',
        idempotencyKey
      }));

      expect(req.success).toBe(true);
      expect(req.payoutId).toBeDefined();

      const during = (await LedgerService.getWalletBalance(testUserId));
      expect(during.availableCoins).toBe(before.availableCoins - 1000);

      // Simulate provider failure callback
      (await PayoutService.processProviderCallback(req.payoutId!, 'FAILED', 'Bank server busy'));

      const restored = (await LedgerService.getWalletBalance(testUserId));
      expect(restored.availableCoins).toBe(before.availableCoins); // Coins restored!
    });
  });
});
