import { asyncRoute } from '../middleware/asyncRoute';
import { Router } from 'express';
import { authenticateJwt, requireAdmin, AuthenticatedRequest } from '../middleware/auth';
import { db } from '../db';
import { PayoutService } from '../services/payoutService';
import { v4 as uuidv4 } from 'uuid';

const router = Router();

// Protect all admin routes
router.use(authenticateJwt, requireAdmin);
router.get('/billing', asyncRoute(async (_req,res) => {
  const orders = (await db.prepare('SELECT id,user_id,provider_id,amount,status,payment_id,created_at,starts_at,expires_at FROM billing_orders ORDER BY created_at DESC LIMIT 100').all());
  res.json({ mode: 'test', realRevenuePaise: 0, renewal: 'manual', orders });
}));


/**
 * High-level financial and operational metrics.
 */
router.get('/metrics', asyncRoute(async (req, res) => {
  // 1. Subscription stats
  const subStats = (await db
    .prepare(`
      SELECT 
        COUNT(CASE WHEN status = 'ACTIVE' OR status = 'INTRODUCTORY' THEN 1 END) as active_subscribers,
        COUNT(CASE WHEN status = 'INTRODUCTORY' THEN 1 END) as introductory_cohort_count,
        COUNT(CASE WHEN status = 'CANCELLED' THEN 1 END) as cancelled_count,
        COUNT(CASE WHEN status = 'REFUNDED' THEN 1 END) as refunded_count
      FROM subscriptions
    `)
    .get()) as any;

  // 2. Gross billings (Intro @ ₹20, Renewal @ ₹50)
  const introSubs = subStats?.introductory_cohort_count || 0;
  const activeSubs = subStats?.active_subscribers || 0;
  const grossBillingsInr = (introSubs * 20) + ((activeSubs - introSubs) * 50);

  // 3. Outstanding reward liabilities
  const liabilitiesRow = (await db
    .prepare(`
      SELECT 
        COALESCE(SUM(CASE WHEN status = 'AVAILABLE' THEN coins ELSE 0 END), 0) as outstanding_coins,
        COALESCE(SUM(CASE WHEN status = 'RESERVED' THEN coins ELSE 0 END), 0) as reserved_coins
      FROM coin_ledger
    `)
    .get()) as any;

  const outstandingCoins = Number(liabilitiesRow?.outstanding_coins || 0);
  const outstandingLiabilityInr = (outstandingCoins * 0.01).toFixed(2);

  // 4. Monitoring compatibility & failures
  const telemetryStats = (await db
    .prepare(`
      SELECT 
        COUNT(*) as total_days_tracked,
        COUNT(CASE WHEN status = 'ACCEPTED' THEN 1 END) as accepted_days,
        COUNT(CASE WHEN status = 'UNVERIFIED' THEN 1 END) as unverified_days,
        COUNT(CASE WHEN override_used = 1 THEN 1 END) as override_days
      FROM daily_telemetry
    `)
    .get()) as any;

  res.json({
    subscriptions: {
      activeSubscribers: activeSubs,
      introductoryCohort: introSubs,
      cancelledCount: subStats?.cancelled_count || 0,
      refundedCount: subStats?.refunded_count || 0,
      grossBillingsInr
    },
    rewards: {
      outstandingCoins,
      outstandingLiabilityInr,
      conversionRate: '1,000 coins = ₹10.00 (1 coin = 1 paise)'
    },
    monitoring: {
      totalDaysTracked: telemetryStats?.total_days_tracked || 0,
      verifiedDays: telemetryStats?.accepted_days || 0,
      unverifiedDays: telemetryStats?.unverified_days || 0,
      overrideDays: telemetryStats?.override_days || 0,
      verificationRatePercent: telemetryStats?.total_days_tracked
        ? Math.round((telemetryStats.accepted_days / telemetryStats.total_days_tracked) * 100)
        : 100
    }
  });
}));

/**
 * Full append-only ledger audit trail.
 */
router.get('/ledger', asyncRoute(async (req, res) => {
  const entries = (await db.prepare(`SELECT * FROM coin_ledger ORDER BY created_at DESC LIMIT 100`).all());
  res.json({ entries });
}));

/**
 * Payout requests queue & reconciliation.
 */
router.get('/payouts', asyncRoute(async (req, res) => {
  const payouts = (await db.prepare(`SELECT * FROM payout_requests ORDER BY created_at DESC LIMIT 50`).all());
  res.json({ payouts });
}));

router.post('/payouts/:id/reconcile', asyncRoute(async (req, res) => {
  try {
    const { id } = req.params;
    const { action, failureReason } = req.body; // 'APPROVE' or 'REJECT'

    const status = action === 'APPROVE' ? 'COMPLETED' : 'FAILED';
    const result = (await PayoutService.processProviderCallback(id, status, failureReason));
    res.json(result);
  } catch (err: any) {
    res.status(500).json({ error: err.message });
  }
}));

/**
 * Sponsor Campaigns (Universities & Employers).
 * Note: Individual user usage is strictly hidden from employers/colleges to preserve privacy.
 */
router.get('/sponsors', asyncRoute(async (req, res) => {
  const sponsors = (await db.prepare(`SELECT * FROM sponsor_campaigns ORDER BY created_at DESC`).all());
  res.json({ sponsors });
}));

router.post('/sponsors', asyncRoute(async (req, res) => {
  try {
    const { sponsorName, sponsorType, budgetPaise, startDate, endDate } = req.body;
    const id = uuidv4();
    (await db.prepare(`
      INSERT INTO sponsor_campaigns (id, sponsor_name, sponsor_type, budget_paise, start_date, end_date)
      VALUES (?, ?, ?, ?, ?, ?)
    `).run(id, sponsorName, sponsorType, budgetPaise, startDate, endDate));

    res.status(201).json({ id, message: 'Sponsor campaign registered with privacy safeguards' });
  } catch (err: any) {
    res.status(500).json({ error: err.message });
  }
}));

export default router;
