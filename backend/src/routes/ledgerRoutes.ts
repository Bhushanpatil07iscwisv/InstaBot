import { asyncRoute } from '../middleware/asyncRoute';
import { Router } from 'express';
import { authenticateJwt, AuthenticatedRequest } from '../middleware/auth';
import { LedgerService } from '../services/ledgerService';
import { PayoutService } from '../services/payoutService';

const router = Router();

router.get('/balance', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res) => {
  const userId = req.user!.id;
  const balance = (await LedgerService.getWalletBalance(userId));
  res.json({ balance });
}));

router.get('/history', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res) => {
  const userId = req.user!.id;
  const history = (await LedgerService.getLedgerHistory(userId));
  res.json({ history });
}));

router.post('/redeem', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res) => {
  try {
    const userId = req.user!.id;
    const { coins, payoutAddress, idempotencyKey } = req.body;

    if (!coins || !payoutAddress || !idempotencyKey) {
      return res.status(400).json({ error: 'coins, payoutAddress, and idempotencyKey are required' });
    }

    const result = (await PayoutService.requestRedemption({
      userId,
      coins: Number(coins),
      payoutAddress,
      idempotencyKey
    }));

    if (!result.success) {
      return res.status(400).json(result);
    }

    res.json(result);
  } catch (err: any) {
    res.status(500).json({ error: err.message });
  }
}));

export default router;
