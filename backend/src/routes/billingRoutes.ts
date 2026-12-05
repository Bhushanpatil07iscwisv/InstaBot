import { asyncRoute } from '../middleware/asyncRoute';
import { Router, Request, Response } from 'express';
import { createHash } from 'crypto';
import { authenticateJwt, AuthenticatedRequest } from '../middleware/auth';
import { db } from '../db';
import { billingConfig, membership, createCheckout, ticketOrder, verifyCheckout, signatureValid, applyPayment, refundPayment, razorpay } from '../services/billingService';
export const billingRoutes = Router();
const fail = (res: Response, error: unknown) => res.status(400).json({ error: error instanceof Error ? error.message : 'Payment request failed' });
billingRoutes.get('/status', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest,res) => res.json((await membership(req.user!.id)))));
billingRoutes.post('/checkout', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest,res) => {
  try { res.json(await createCheckout(req.user!.id)); } catch(e) { fail(res,e); }
}));
billingRoutes.post('/session', asyncRoute(async (req,res) => {
  try { const order = (await ticketOrder(String(req.body.ticket || ''))); const config = billingConfig();
    res.json({ key: config.key, orderId: order.provider_id, amount: order.amount, currency: 'INR', paid: order.status === 'PAID' });
  } catch(e) { fail(res,e); }
}));
billingRoutes.post('/verify', asyncRoute(async (req,res) => {
  try { res.json(await verifyCheckout(String(req.body.ticket || ''),String(req.body.paymentId || ''),String(req.body.signature || ''))); }
  catch(e) { fail(res,e); }
}));
export async function razorpayWebhook(req: Request, res: Response) {
  const secret = process.env.RAZORPAY_WEBHOOK_SECRET;
  if (!secret) return res.status(503).json({ error: 'Webhook not configured' });
  if (!Buffer.isBuffer(req.body) || !signatureValid(req.body, String(req.headers['x-razorpay-signature'] || ''), secret)) return res.status(401).json({ error: 'Invalid webhook signature' });
  const id = createHash('sha256').update(req.body).digest('hex');
  if ((await db.prepare('SELECT id FROM billing_webhooks WHERE id=?').get(id))) return res.json({ received: true });
  try {
    const event = JSON.parse(req.body.toString('utf8'));
    if (event.event === 'payment.captured') {
      const candidate = event.payload?.payment?.entity;
      // Fetch current provider state to avoid granting on a stale capture after refund.
      if (!/^pay_[A-Za-z0-9]+$/.test(candidate?.id)) throw new Error('Invalid webhook payment');
      const known = (await db.prepare('SELECT id FROM billing_orders WHERE provider_id=?').get(String(candidate.order_id || '')));
      if (!known) return res.json({ received: true });
      const payment = await razorpay('payments/' + candidate.id);
      if (Number(payment.amount_refunded || 0) > 0 || payment.status === 'refunded') (await refundPayment(payment.id));
      else (await applyPayment(payment));
    } else if (event.event === 'refund.processed') {
      (await refundPayment(String(event.payload?.refund?.entity?.payment_id || '')));
    }
    (await db.prepare('INSERT INTO billing_webhooks(id,processed_at) VALUES(?,?) ON CONFLICT(id) DO NOTHING').run(id,Date.now()));
    return res.json({ received: true });
  } catch { return res.status(503).json({ error: 'Webhook processing incomplete. Retry required.' }); }
}
