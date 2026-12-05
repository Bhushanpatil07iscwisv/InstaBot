import express from 'express';
import { asyncRoute } from './middleware/asyncRoute';
import path from 'path';
import { initBilling } from './services/billingService';
import { billingRoutes, razorpayWebhook } from './routes/billingRoutes';
import cors from 'cors';
import { db, initDatabase, isPostgres } from './db';
import authRoutes from './routes/authRoutes';
import telemetryRoutes from './routes/telemetryRoutes';
import ledgerRoutes from './routes/ledgerRoutes';
import subscriptionRoutes from './routes/subscriptionRoutes';
import adminRoutes from './routes/adminRoutes';

let initialization: Promise<void> | undefined;
export function initializeApp() {
  return initialization ||= (async () => { await initDatabase(); await initBilling(); })()
    .catch(error => { initialization = undefined; throw error; });
}

export const app = express();

app.disable('x-powered-by');
app.use((_req, res, next) => { initializeApp().then(() => next()).catch(() => res.status(503).json({ error: 'Database unavailable' })); });
const origins = (process.env.CORS_ORIGINS || '').split(',').map(s => s.trim()).filter(Boolean);
app.use(cors({ origin(origin, cb) { cb(null, !origin || origins.includes(origin) || (process.env.NODE_ENV !== 'production' && /^http:\/\/localhost:\d+$/.test(origin))); } }));
app.post('/api/billing/webhook', express.raw({ type: 'application/json', limit: '256kb' }), asyncRoute(razorpayWebhook));
app.use(express.json({ limit: '64kb' }));
app.get('/checkout', (_req, res) => {
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.sendFile(path.join(__dirname, '../public/checkout.html'));
});
app.get('/checkout.js', (_req, res) => res.sendFile(path.join(__dirname, '../public/checkout.js')));
app.use('/api/billing', billingRoutes);

// Health Check
app.get('/health', async (req, res, next) => {
  try { await db.prepare('SELECT 1').get(); } catch (e) { next(e); return; }
  res.json({
    status: 'ok',
    service: 'Insta Bot Digital Wellbeing API',
    version: '1.3.1',
    database: isPostgres ? 'postgresql' : 'sqlite',
    timestamp: new Date().toISOString()
  });
});

// Application Routes
app.use('/api/auth', authRoutes);
app.use('/api/telemetry', telemetryRoutes);
app.use('/api/wallet', ledgerRoutes);
app.use('/api/subscription', subscriptionRoutes);
app.use('/api/admin', adminRoutes);

app.use((_error: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  res.status(503).json({ error: 'Service temporarily unavailable. Please retry.' });
});
export default app;
