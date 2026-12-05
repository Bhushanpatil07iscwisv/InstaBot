import request from 'supertest';
import app from '../src/app';
it('does not permit role escalation and rejects negative telemetry', async()=>{
 const signup=await request(app).post('/api/auth/register').send({email:'validation@example.com',password:'test-password',role:'ADMIN'});
 expect(signup.body.user.role).toBe('USER');
 const res=await request(app).post('/api/telemetry/sync').set('Authorization','Bearer '+signup.body.token).send({rewardDate:'2026-10-10',committedLimit:10,observedCount:-1,monitoringCoveragePercent:100});
 expect(res.status).toBe(400);
});
