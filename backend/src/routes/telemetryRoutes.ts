import { asyncRoute } from '../middleware/asyncRoute';
import { z } from 'zod';
import { Router, Response } from 'express';
import { authenticateJwt, AuthenticatedRequest } from '../middleware/auth';
import { LedgerService } from '../services/ledgerService';
import { db } from '../db';

export interface SyncTelemetryBody {
  rewardDate: string;
  committedLimit: number;
  observedCount: number;
  goalType?: 'REELS_COUNT' | 'WHOLE_APP_TIME';
  overrideUsed?: boolean;
  monitoringCoveragePercent?: number;
}

const router = Router();

router.post('/sync', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest<SyncTelemetryBody>, res: Response) => {
  try {
    const validated = z.object({
      rewardDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).refine(v => !Number.isNaN(Date.parse(v)) && new Date(v).toISOString().slice(0,10) === v),
      committedLimit: z.number().int().min(0).max(1000),
      observedCount: z.number().int().min(0),
      goalType: z.enum(['REELS_COUNT', 'WHOLE_APP_TIME']).default('REELS_COUNT'),
      overrideUsed: z.boolean().default(false),
      monitoringCoveragePercent: z.number().min(0).max(100)
    }).safeParse(req.body);
    if (!validated.success) { res.status(400).json({ error: 'Invalid telemetry', details: validated.error.flatten() }); return; }
    const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
    if (validated.data.rewardDate >= today) { res.status(400).json({ error: 'Only completed days can be submitted' }); return; }
    const userId = req.user!.id;
    const {
      rewardDate,
      committedLimit,
      observedCount,
      goalType = 'REELS_COUNT',
      overrideUsed = false,
      monitoringCoveragePercent = 100.0
    } = validated.data;

    if (!rewardDate || committedLimit === undefined || observedCount === undefined) {
      res.status(400).json({ error: 'Missing required telemetry fields: rewardDate, committedLimit, observedCount' });
      return;
    }

    const result = (await LedgerService.processDailyReward({
      userId,
      rewardDate,
      committedLimit: Number(committedLimit),
      observedCount: Number(observedCount),
      goalType,
      overrideUsed: Boolean(overrideUsed),
      monitoringCoveragePercent: Number(monitoringCoveragePercent)
    }));

    res.json(result);
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    res.status(500).json({ error: message });
  }
}));

router.get('/history', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res: Response) => {
  const userId = req.user!.id;
  const history = (await db
    .prepare(`SELECT * FROM daily_telemetry WHERE user_id = ? ORDER BY reward_date DESC LIMIT 30`)
    .all(userId));
  res.json({ history });
}));

export default router;
