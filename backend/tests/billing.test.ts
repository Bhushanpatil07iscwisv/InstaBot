import request from 'supertest';
import { createHmac, randomUUID } from 'crypto';
import app, { initializeApp } from '../src/app';
import { db } from '../src/db';
import { applyPayment, billingConfig, membership, nextMonth, refundPayment, signatureValid } from '../src/services/billingService';

beforeAll(async () => {
 await initializeApp();
 process.env.RAZORPAY_KEY_ID='rzp_test_testkey'; process.env.RAZORPAY_KEY_SECRET='testsecret';
 process.env.RAZORPAY_WEBHOOK_SECRET='webhooksecret'; process.env.PUBLIC_BASE_URL='https://api.example.com';
});
afterEach(() => jest.restoreAllMocks());
async function user() { const id=randomUUID(); (await db.prepare("INSERT INTO users(id,email,password_hash) VALUES(?,?,?)").run(id,id+'@example.com','hash'));return id; }
async function order(uid:string, amount=2000) { const id='order_'+randomUUID().replace(/-/g,''); (await db.prepare("INSERT INTO billing_orders(id,user_id,provider_id,amount,status,created_at) VALUES(?,?,?,?,'PENDING',?)").run(randomUUID(),uid,id,amount,Date.now()));return id; }
function payment(oid:string, amount=2000) { return { id:'pay_'+randomUUID().replace(/-/g,''),order_id:oid,amount,currency:'INR',status:'captured',captured:true,amount_refunded:0 }; }
it('refuses live credentials',()=>{ const old=process.env.RAZORPAY_KEY_ID;process.env.RAZORPAY_KEY_ID='rzp_live_test';expect(()=>billingConfig()).toThrow();process.env.RAZORPAY_KEY_ID=old; });
it('handles calendar month ends',()=>{expect(new Date(nextMonth(Date.UTC(2026,0,31))).toISOString()).toBe('2026-02-28T00:00:00.000Z');});
it('checks HMAC safely',()=>{expect(signatureValid('body','x','secret')).toBe(false);expect(signatureValid('body',createHmac('sha256','secret').update('body').digest('hex'),'secret')).toBe(true);});
it.each([
 {amount:1}, {currency:'USD'}, {status:'authorized',captured:false}, {amount_refunded:1}
])('rejects unfulfilled or mismatched payment %j',async change=>{const u=(await user()),o=(await order(u));await expect(async ()=>(await applyPayment({...payment(o),...change}))).rejects.toThrow();expect((await membership(u)).active).toBe(false);});
it('credits once, raises next price and revokes refunded membership',async ()=>{
 const u=(await user()),o=(await order(u)),p=payment(o);expect((await membership(u)).nextPricePaise).toBe(2000);
 const first=(await applyPayment(p));const repeat=(await applyPayment(p));
 expect(first.active).toBe(true);expect(repeat.expiresAt).toBe(first.expiresAt);expect(first.nextPricePaise).toBe(5000);
 (await refundPayment(p.id));expect((await membership(u)).active).toBe(false);await expect(async ()=>(await applyPayment(p))).rejects.toThrow('refunded');
});
it('extends from expiry for an early manual renewal',async ()=>{
 const u=(await user());const first=(await applyPayment(payment((await order(u)))));const second=(await applyPayment(payment((await order(u,5000)),5000)));
 expect(second.expiresAt).toBe(nextMonth(Number(first.expiresAt)));
});
it('does not activate a future-only period after the current one is refunded',async ()=>{
 const u=(await user()),p=payment((await order(u)));(await applyPayment(p));(await applyPayment(payment((await order(u,5000)),5000)));(await refundPayment(p.id));expect((await membership(u)).active).toBe(false);
});
it('requires login and ignores a client supplied price',async()=>{
 expect((await request(app).post('/api/billing/checkout')).status).toBe(401);
 const signup=await request(app).post('/api/auth/register').send({email:randomUUID()+'@example.com',password:'password-123'});
 const remote='order_testcreation';const mock=jest.spyOn(global,'fetch').mockResolvedValue({ok:true,json:async()=>({id:remote,amount:2000,currency:'INR'})} as Response);
 const result=await request(app).post('/api/billing/checkout').set('Authorization','Bearer '+signup.body.token).send({amount:1,userId:'other'});
 expect(result.status).toBe(200);expect(JSON.parse(String(mock.mock.calls[0][1]?.body)).amount).toBe(2000);
 const ticket=new URL(result.body.checkoutUrl).hash.slice(1);
 const session=await request(app).post('/api/billing/session').send({ticket});expect(session.body.amount).toBe(2000);
 const invalid=await request(app).post('/api/billing/verify').send({ticket,paymentId:'pay_x',signature:'0'.repeat(64)});expect(invalid.status).toBe(400);
 expect(mock).toHaveBeenCalledTimes(1);
});
it('rejects unsigned webhooks and accepts a captured signed event idempotently',async()=>{
 const u=(await user()),p=payment((await order(u))),body=JSON.stringify({event:'payment.captured',payload:{payment:{entity:p}}});
 const sig=createHmac('sha256','webhooksecret').update(body).digest('hex');
 expect((await request(app).post('/api/billing/webhook').set('Content-Type','application/json').send(body)).status).toBe(401);
 const mock=jest.spyOn(global,'fetch').mockResolvedValue({ok:true,json:async()=>p} as Response);
 for(let i=0;i<2;i++)expect((await request(app).post('/api/billing/webhook').set('Content-Type','application/json').set('x-razorpay-signature',sig).send(body)).status).toBe(200);
 expect((await membership(u)).active).toBe(true);expect(mock).toHaveBeenCalledTimes(1);
});
it('concurrent callbacks credit one calendar month only', async () => {
 const u=await user(),p=payment(await order(u));
 const results=await Promise.all(Array.from({length:6},()=>applyPayment(p)));
 expect(new Set(results.map(r=>r.expiresAt)).size).toBe(1);
 expect((await db.prepare("SELECT COUNT(*) AS n FROM billing_orders WHERE user_id=? AND status='PAID'").get(u)).n).toBe(1);
});
it('parallel renewals preserve both purchased months', async () => {
 const u=await user();const first=await applyPayment(payment(await order(u)));
 const p1=payment(await order(u,5000),5000),p2=payment(await order(u,5000),5000);
 await Promise.all([applyPayment(p1),applyPayment(p2)]);
 expect((await membership(u)).expiresAt).toBe(nextMonth(nextMonth(Number(first.expiresAt))));
});
