import request from 'supertest';
import app from '../src/app';
import { db } from '../src/db';

describe('API Integration Tests', () => {
  let userToken: string;
  let adminToken: string;
  const uniquePrefix = Date.now();

  it('Health Check endpoint should return 200 OK', async () => {
    const res = await request(app).get('/health');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
    expect(res.body.service).toContain('Insta Bot');
  });

  it('should register a normal user', async () => {
    const res = await request(app)
      .post('/api/auth/register')
      .send({
        email: `user_${uniquePrefix}@instabot.app`,
        password: 'password123',
        role: 'USER'
      });

    expect(res.status).toBe(201);
    expect(res.body.token).toBeDefined();
    expect(res.body.user.role).toBe('USER');
    userToken = res.body.token;
  });

  it('should register an admin user', async () => {
    const res = await request(app)
      .post('/api/auth/register')
      .send({
        email: `admin_${uniquePrefix}@instabot.app`,
        password: 'adminPassword123',
        role: 'ADMIN'
      });

    expect(res.status).toBe(201);
    expect(res.body.user.role).toBe('USER');
    (await db.prepare("UPDATE users SET role = 'ADMIN' WHERE id = ?").run(res.body.user.id));
    const login = await request(app).post('/api/auth/login').send({ email: `admin_${uniquePrefix}@instabot.app`, password: 'adminPassword123' });
    adminToken = login.body.token;
  });

  it('should sync daily telemetry and award coins', async () => {
    const res = await request(app)
      .post('/api/telemetry/sync')
      .set('Authorization', `Bearer ${userToken}`)
      .send({
        rewardDate: '2026-10-10',
        committedLimit: 50,
        observedCount: 42,
        goalType: 'REELS_COUNT',
        overrideUsed: false,
        monitoringCoveragePercent: 92.5
      });

    expect(res.status).toBe(200);
    expect(res.body.awarded).toBe(true);
    expect(res.body.coins).toBe(8000);
  });

  it('should retrieve wallet balance for user', async () => {
    const res = await request(app)
      .get('/api/wallet/balance')
      .set('Authorization', `Bearer ${userToken}`);

    expect(res.status).toBe(200);
    expect(res.body.balance.availableCoins).toBe(8000);
  });

  it('should allow admin to view metrics overview', async () => {
    const res = await request(app)
      .get('/api/admin/metrics')
      .set('Authorization', `Bearer ${adminToken}`);

    expect(res.status).toBe(200);
    expect(res.body.subscriptions).toBeDefined();
    expect(res.body.rewards).toBeDefined();
    expect(res.body.monitoring).toBeDefined();
  });

  it('should block non-admin users from admin metrics', async () => {
    const res = await request(app)
      .get('/api/admin/metrics')
      .set('Authorization', `Bearer ${userToken}`);

    expect(res.status).toBe(403);
  });
  it('publishes revised prices and refuses unverified purchase activation', async () => {
    const status = await request(app).get('/api/subscription/status')
      .set('Authorization', `Bearer ${userToken}`);
    expect(status.body.plans.introductoryPriceInr).toBe(20);
    expect(status.body.plans.renewalPriceInr).toBe(50);
    expect(status.body.billingAvailable).toBe(false);
    const verify = await request(app).post('/api/subscription/verify-play-token')
      .set('Authorization', `Bearer ${userToken}`)
      .send({ purchaseToken: 'not-a-real-purchase', subscriptionId: 'monthly' });
    expect(verify.status).toBe(503);
  });

});
