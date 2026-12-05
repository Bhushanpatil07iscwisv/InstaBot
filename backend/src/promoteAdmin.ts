import 'dotenv/config';
import { db, initDatabase } from './db';
async function main() {
  try {
    await initDatabase();
    const email = process.argv[2]?.trim().toLowerCase();
    if (!email) throw new Error('Usage: npm run admin:promote -- email@example.com (register first)');
    const result = await db.prepare("UPDATE users SET role='ADMIN' WHERE email=?").run(email);
    if (!result.changes) throw new Error('Account not found. Register first.');
    console.log('Administrator assigned. Sign in again.');
  } finally { await db.close(); }
}
main().catch(() => { console.error('Admin promotion failed. Check email and database configuration.'); process.exitCode = 1; });
