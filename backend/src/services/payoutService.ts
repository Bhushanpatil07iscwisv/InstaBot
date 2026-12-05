import { db, AppDb } from '../db';
import { LedgerService } from './ledgerService';
import { v4 as uuidv4 } from 'uuid';

export class PayoutService {
  static MINIMUM_REDEMPTION_COINS = 1000;

  /**
   * Initiates an atomic redemption request with double-entry coin reservation.
   */
  static async  requestRedemption(params: {
    userId: string;
    coins: number;
    payoutAddress: string;
    idempotencyKey: string;
  }): Promise<{ success: boolean; payoutId?: string; message: string }> {
 return AppDb.transaction(async () => {

    const { userId, coins, payoutAddress, idempotencyKey } = params;

    if (!Number.isSafeInteger(coins) || coins <= 0 || !payoutAddress?.trim() || !idempotencyKey?.trim()) return { success: false, message: 'Invalid redemption request' };

    // Minimum redemption check
    if (coins < this.MINIMUM_REDEMPTION_COINS) {
      return {
        success: false,
        message: `Minimum redemption threshold is ${this.MINIMUM_REDEMPTION_COINS} coins (₹10.00)`
      };
    }

    // Check for existing request with this idempotency key
    const existing = (await db
      .prepare(`SELECT id, status, user_id, coins, payout_address FROM payout_requests WHERE idempotency_key = ?`)
      .get(idempotencyKey)) as any;

    if (existing) {
      if (existing.user_id !== userId || existing.coins !== coins || existing.payout_address !== payoutAddress) return { success: false, message: "Idempotency key conflict" };
      return {
        success: true,
        payoutId: existing.id,
        message: `Existing payout request with status: ${existing.status}`
      };
    }

    // Balance check
    const balance = (await LedgerService.getWalletBalance(userId));
    if (balance.availableCoins < coins) {
      return {
        success: false,
        message: `Insufficient available coins. Available: ${balance.availableCoins}, requested: ${coins}`
      };
    }

    const payoutId = uuidv4();
    const paise = coins; // 1 coin = 1 paise
    const rewardDate = new Date().toISOString().split('T')[0];

    try {
      (await AppDb.transaction(async () => {
        // 1. Insert payout request
        (await db.prepare(`
          INSERT INTO payout_requests (id, user_id, coins, paise, status, payment_method, payout_address, idempotency_key)
          VALUES (?, ?, ?, ?, 'RESERVED', 'UPI_SANDBOX', ?, ?)
        `).run(payoutId, userId, coins, paise, payoutAddress, idempotencyKey));

        // 2. Debit available coins
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'REDEMPTION_RESERVE', ?, ?, 'AVAILABLE', ?, ?)
        `).run(
          uuidv4(),
          userId,
          rewardDate,
          -coins,
          -paise,
          `debit_${idempotencyKey}`,
          `Debited from available balance for payout ${payoutId}`
        ));

        // 3. Credit reserved hold
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'REDEMPTION_RESERVE', ?, ?, 'RESERVED', ?, ?)
        `).run(
          uuidv4(),
          userId,
          rewardDate,
          coins,
          paise,
          `hold_${idempotencyKey}`,
          `Held in reserve for payout ${payoutId}`
        ));
      }));

      return {
        success: true,
        payoutId,
        message: `Redemption initiated in sandbox. ${coins} coins reserved.`
      };
    } catch (err: any) {
      return {
        success: false,
        message: `Database error during reservation: ${err.message}`
      };
    }
  
 });
}

  /**
   * Completes or fails a sandbox payout (simulating webhook / reconciliation callback).
   */
  static async  processProviderCallback(payoutId: string, status: 'COMPLETED' | 'FAILED', failureReason?: string) {
 return AppDb.transaction(async () => {

    const payout = (await db.prepare(`SELECT * FROM payout_requests WHERE id = ?`).get(payoutId)) as any;
    if (!payout) throw new Error('Payout request not found');

    if (payout.status !== 'RESERVED' && payout.status !== 'PROCESSING') {
      return { message: `Payout already finalized with status: ${payout.status}` };
    }

    const rewardDate = new Date().toISOString().split('T')[0];

    (await AppDb.transaction(async () => {
      if (status === 'COMPLETED') {
        (await db.prepare(`UPDATE payout_requests SET status = 'COMPLETED', provider_reference = ? WHERE id = ?`).run(
          `UPI_REF_${Date.now()}`,
          payoutId
        ));

        // Release hold from RESERVED
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'REDEMPTION_PAID', ?, ?, 'RESERVED', ?, ?)
        `).run(
          uuidv4(),
          payout.user_id,
          rewardDate,
          -payout.coins,
          -payout.paise,
          `release_hold_${payout.idempotency_key}`,
          `Released hold on completed payout ${payoutId}`
        ));

        // Record as PAID
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'REDEMPTION_PAID', ?, ?, 'PAID', ?, ?)
        `).run(
          uuidv4(),
          payout.user_id,
          rewardDate,
          payout.coins,
          payout.paise,
          `final_paid_${payout.idempotency_key}`,
          `Paid ${payout.coins} coins via UPI sandbox ${payoutId}`
        ));
      } else {
        // Payout failed: Release hold and restore available coins
        (await db.prepare(`UPDATE payout_requests SET status = 'FAILED', failure_reason = ? WHERE id = ?`).run(
          failureReason || 'Provider rejected sandbox transfer',
          payoutId
        ));

        // Release hold from RESERVED
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'COMPENSATING_ADJUSTMENT', ?, ?, 'RESERVED', ?, ?)
        `).run(
          uuidv4(),
          payout.user_id,
          rewardDate,
          -payout.coins,
          -payout.paise,
          `unhold_${payout.idempotency_key}`,
          `Released hold on failed payout ${payoutId}`
        ));

        // Restore to AVAILABLE
        (await db.prepare(`
          INSERT INTO coin_ledger (id, user_id, reward_date, entry_type, coins, paise, status, idempotency_key, notes)
          VALUES (?, ?, ?, 'COMPENSATING_ADJUSTMENT', ?, ?, 'AVAILABLE', ?, ?)
        `).run(
          uuidv4(),
          payout.user_id,
          rewardDate,
          payout.coins,
          payout.paise,
          `restore_${payout.idempotency_key}`,
          `Restored ${payout.coins} coins due to failed payout ${payoutId}`
        ));
      }
    }));

    return { success: true, status };
  
 });
}
}
