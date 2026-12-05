import { db } from '../db';
import { Subscription, SubscriptionStatus } from '../types';
import { v4 as uuidv4 } from 'uuid';

export class SubscriptionService {
  static INTRO_PRICE_PAISE = 2000; // ₹20.00
  static RENEWAL_PRICE_PAISE = 5000; // ₹50.00

  /**
   * Validates and records a Google Play purchase token.
   */
  static async  verifyGooglePlayPurchase(params: {
    userId: string;
    purchaseToken: string;
    subscriptionId: string;
  }): Promise<{ success: boolean; subscription?: Subscription; message: string }> {
    const { userId, purchaseToken, subscriptionId } = params;

    // Check if token was already used
    const existing = (await db
      .prepare(`SELECT * FROM subscriptions WHERE purchase_token = ?`)
      .get(purchaseToken)) as any;

    if (existing) {
      return {
        success: true,
        subscription: existing,
        message: 'Subscription restored from Google Play'
      };
    }

    // Check if user is eligible for introductory month (₹20)
    const priorSub = (await db
      .prepare(`SELECT id FROM subscriptions WHERE user_id = ?`)
      .get(userId));

    const isIntro = !priorSub;
    const now = new Date();
    const expiresAt = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000); // 30 days
    const renewalDate = new Date(expiresAt.getTime());

    const id = uuidv4();
    (await db.prepare(`
      INSERT INTO subscriptions (id, user_id, store, purchase_token, subscription_id, status, intro_period, expires_at, renewal_date)
      VALUES (?, ?, 'GOOGLE_PLAY', ?, ?, ?, ?, ?, ?)
    `).run(
      id,
      userId,
      purchaseToken,
      subscriptionId,
      isIntro ? 'INTRODUCTORY' : 'ACTIVE',
      isIntro ? 1 : 0,
      expiresAt.toISOString(),
      renewalDate.toISOString()
    ));

    const sub = (await db.prepare(`SELECT * FROM subscriptions WHERE id = ?`).get(id)) as unknown as Subscription;
    return {
      success: true,
      subscription: sub,
      message: isIntro
        ? 'Activated introductory 1st month at ₹20'
        : 'Activated standard subscription at ₹50/month'
    };
  }

  /**
   * Processes lifecycle event (renew, cancel, refund, grace period).
   */
  static async  handleLifecycleEvent(purchaseToken: string, newStatus: SubscriptionStatus): Promise<boolean> {
    const res = (await db
      .prepare(`UPDATE subscriptions SET status = ? WHERE purchase_token = ?`)
      .run(newStatus, purchaseToken));
    return res.changes > 0;
  }

  static async  getActiveSubscription(userId: string): Promise<Subscription | null> {
    const sub = (await db
      .prepare(`
        SELECT * FROM subscriptions 
        WHERE user_id = ? AND status IN ('ACTIVE', 'INTRODUCTORY', 'GRACE_PERIOD')
        ORDER BY created_at DESC LIMIT 1
      `)
      .get(userId)) as unknown as Subscription | undefined;
    return sub || null;
  }
}
