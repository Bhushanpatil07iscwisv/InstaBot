import { asyncRoute } from '../middleware/asyncRoute';
import { Router } from 'express';
import { authenticateJwt, AuthenticatedRequest } from '../middleware/auth';
import { SubscriptionService } from '../services/subscriptionService';

const router = Router();

router.get('/status', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res) => {
  const userId = req.user!.id;
  const subscription = (await SubscriptionService.getActiveSubscription(userId));
  res.json({
    hasActiveSubscription: !!subscription,
    subscription,
    billingAvailable: false,
    plans: {
      introductoryPriceInr: 20,
      introductoryPeriodDays: 30,
      renewalPriceInr: 50,
      billingCycle: 'monthly'
    }
  });
}));

// Fail closed until authenticated Play verification and RTDN are connected.
router.post('/verify-play-token', authenticateJwt, (_req, res) => {
  res.status(503).json({ error: 'Google Play billing is not configured. No payment or membership has been activated.' });
});
router.post('/webhook', (_req, res) => {
  res.status(503).json({ error: 'Verified Google Play notifications are not configured.' });
});

export default router;
