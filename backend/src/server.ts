import dotenv from 'dotenv';
dotenv.config();

import app, { initializeApp } from './app';

const PORT = Number(process.env.PORT || 4000);

initializeApp().then(() => app.listen(PORT, '0.0.0.0', () => {
  console.log(`[InstaBot Backend] Server listening on port ${PORT}`);
  console.log(`[InstaBot Backend] Health check: http://localhost:${PORT}/health`);
  console.log(`[InstaBot Backend] Cash Pilot Enabled: ${process.env.CASH_PILOT_ENABLED === 'true'}`);
})).catch(() => { console.error('Database initialization failed. Check DATABASE_URL and database availability.'); process.exit(1); });
