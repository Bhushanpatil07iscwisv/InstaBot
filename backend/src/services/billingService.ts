import { createHash, createHmac, randomBytes, randomUUID, timingSafeEqual } from 'crypto';
import { db, AppDb } from '../db';

export async function initBilling() {
  (await db.exec(`CREATE TABLE IF NOT EXISTS billing_orders (
    id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users(id),
    provider_id TEXT UNIQUE, amount INTEGER NOT NULL, status TEXT NOT NULL,
    created_at INTEGER NOT NULL, payment_id TEXT UNIQUE, starts_at INTEGER, expires_at INTEGER,
    ticket_hash TEXT UNIQUE, ticket_expires INTEGER
  );
  CREATE TABLE IF NOT EXISTS billing_webhooks (id TEXT PRIMARY KEY, processed_at INTEGER NOT NULL);`));
}
export function billingConfig() {
  const key = process.env.RAZORPAY_KEY_ID || '';
  const secret = process.env.RAZORPAY_KEY_SECRET || '';
  const base = (process.env.PUBLIC_BASE_URL || '').replace(/\/$/, '');
  if (!key.startsWith('rzp_test_') || !secret || !base.startsWith('https://')) {
    throw new Error('Test billing is not configured. Set test keys and an HTTPS PUBLIC_BASE_URL on the backend.');
  }
  return { key, secret, base };
}
export function signatureValid(data: string | Buffer, signature: string, secret: string): boolean {
  if (!/^[a-f0-9]{64}$/i.test(signature)) return false;
  return timingSafeEqual(createHmac('sha256', secret).update(data).digest(), Buffer.from(signature, 'hex'));
}
export function nextMonth(timestamp: number): number {
  const offset = 330 * 60_000;
  const d = new Date(timestamp + offset); const day = d.getUTCDate();
  d.setUTCDate(1); d.setUTCMonth(d.getUTCMonth() + 1);
  const last = new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 0)).getUTCDate();
  d.setUTCDate(Math.min(day, last)); return d.getTime() - offset;
}
export async function membership(userId: string) {
  const row = (await db.prepare("SELECT MAX(expires_at) AS expires FROM billing_orders WHERE user_id=? AND status='PAID'").get(userId)) as any;
  const paid = (await db.prepare("SELECT id FROM billing_orders WHERE user_id=? AND payment_id IS NOT NULL LIMIT 1").get(userId));
  let configured = false; try { billingConfig(); configured = true; } catch {}
  const active = (await db.prepare("SELECT id FROM billing_orders WHERE user_id=? AND status='PAID' AND starts_at<=? AND expires_at>? LIMIT 1").get(userId,Date.now(),Date.now()));
  return { active: !!active, expiresAt: row?.expires || null,
    nextPricePaise: paid ? 5000 : 2000, currency: 'INR', mode: 'test', renewal: 'manual', configured };
}
export async function razorpay(path: string, method = 'GET', body?: object): Promise<any> {
  const { key, secret } = billingConfig();
  const response = await fetch('https://api.razorpay.com/v1/' + path, {
    method, headers: { Authorization: 'Basic ' + Buffer.from(key + ':' + secret).toString('base64'), 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined, signal: AbortSignal.timeout(15000)
  });
  if (!response.ok) throw new Error('Payment provider request failed. Please retry or check the Razorpay test dashboard.');
  return response.json();
}
export async function createCheckout(userId: string) {
 return AppDb.transaction(async () => {

  const config = billingConfig();
  const now = Date.now();
  let order: any = (await db.prepare("SELECT * FROM billing_orders WHERE user_id=? AND status IN ('CREATING','PENDING') AND created_at>? ORDER BY created_at DESC LIMIT 1").get(userId, now - 30 * 60_000));
  if (order?.status === 'CREATING') throw new Error('A checkout is being created. Please wait and refresh.');
  if (!order) {
    const id = randomUUID(); const amount = (await membership(userId)).nextPricePaise;
    (await db.prepare("INSERT INTO billing_orders(id,user_id,amount,status,created_at) VALUES(?,?,?,'CREATING',?)").run(id,userId,amount,now));
    try {
      const remote = await razorpay('orders', 'POST', { amount, currency: 'INR', receipt: id });
      if (!/^order_[A-Za-z0-9]+$/.test(remote.id) || remote.amount !== amount || remote.currency !== 'INR') throw new Error('Unexpected provider order');
      (await db.prepare("UPDATE billing_orders SET provider_id=?,status='PENDING' WHERE id=?").run(remote.id,id));
      order = (await db.prepare('SELECT * FROM billing_orders WHERE id=?').get(id));
    } catch (e) {
      (await db.prepare("UPDATE billing_orders SET status='FAILED' WHERE id=?").run(id)); throw e;
    }
  }
  const ticket = randomBytes(32).toString('hex');
  (await db.prepare('UPDATE billing_orders SET ticket_hash=?,ticket_expires=? WHERE id=?').run(hash(ticket), now + 30 * 60_000, order.id));
  return { checkoutUrl: config.base + '/checkout#' + ticket, amountPaise: order.amount, mode: 'test' };

 });
}
function hash(value: string) { return createHash('sha256').update(value).digest('hex'); }
export async function ticketOrder(ticket: string): Promise<any> {
  if (!/^[a-f0-9]{64}$/.test(ticket)) throw new Error('Invalid checkout link');
  const order = (await db.prepare('SELECT * FROM billing_orders WHERE ticket_hash=? AND ticket_expires>?').get(hash(ticket),Date.now()));
  if (!order) throw new Error('Checkout expired. Return to the app and start again.');
  return order;
}
export async function verifyCheckout(ticket: string, paymentId: string, signature: string) {
  const order = (await ticketOrder(ticket));
  if (!/^pay_[A-Za-z0-9]+$/.test(paymentId)) throw new Error('Invalid payment');
  if (!signatureValid(order.provider_id + '|' + paymentId, signature, billingConfig().secret)) throw new Error('Invalid payment signature');
  const payment = await razorpay('payments/' + paymentId);
  return (await applyPayment(payment));
}
export async function applyPayment(payment: any) {
  return (await AppDb.transaction(async () => {
    const order: any = (await db.prepare('SELECT * FROM billing_orders WHERE provider_id=?').get(String(payment.order_id || '')));
    if (!order) throw new Error('Unknown payment order');
    if (payment.status !== 'captured' || payment.captured !== true || payment.amount !== order.amount || payment.currency !== 'INR' || Number(payment.amount_refunded || 0) !== 0) throw new Error('Payment is not captured for the expected amount');
    if (!/^pay_[A-Za-z0-9]+$/.test(payment.id)) throw new Error('Invalid payment ID');
    if (order.status === 'REFUNDED') throw new Error('Payment has been refunded');
    if (order.status === 'PAID') {
      if (order.payment_id !== payment.id) throw new Error('Payment mismatch');
      return (await membership(order.user_id));
    }
    const current = (await membership(order.user_id));
    const starts = Math.max(Date.now(), Number(current.expiresAt || 0));
    (await db.prepare("UPDATE billing_orders SET status='PAID', payment_id=?,starts_at=?,expires_at=? WHERE id=?").run(payment.id, starts, nextMonth(starts), order.id));
    return (await membership(order.user_id));
  }));
}
export async function refundPayment(paymentId: string) {
 return AppDb.transaction(async () => {

  // Revoke the affected purchased period. Other independently purchased periods remain intact.
  (await db.prepare("UPDATE billing_orders SET status='REFUNDED' WHERE payment_id=?").run(paymentId));

 });
}
