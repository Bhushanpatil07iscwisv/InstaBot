import { DatabaseSync } from 'node:sqlite';
import { Pool, PoolClient, types } from 'pg';
import { AsyncLocalStorage } from 'node:async_hooks';
import path from 'path';
import fs from 'fs';
import 'dotenv/config';

const url = process.env.DATABASE_URL || 'sqlite:./instabot.db';
export const isPostgres = /^postgres(ql)?:/.test(url);
if (!isPostgres && !url.startsWith('sqlite:')) throw new Error('Use a PostgreSQL or sqlite: DATABASE_URL');
if (process.env.NODE_ENV === 'production' && !isPostgres) throw new Error('Hosted deployments require PostgreSQL DATABASE_URL; local SQLite is development only');
// These tables only store safe JS integer amounts/timestamps. Reject unexpected overflow.
types.setTypeParser(20, value => {
  const n = Number(value); if (!Number.isSafeInteger(n)) throw new Error('Database integer out of safe range'); return n;
});
const pool = isPostgres ? new Pool({ connectionString: url, max: 5, idleTimeoutMillis: 10000, connectionTimeoutMillis: 15000 }) : null;
pool?.on('error', () => console.error('Idle database connection failed; next request will reconnect'));
let local: DatabaseSync | undefined;
if (!pool) {
  const file = url.slice(7); fs.mkdirSync(path.dirname(file), { recursive: true });
  local = new DatabaseSync(file); local.exec('PRAGMA foreign_keys = ON;');
}
const scope = new AsyncLocalStorage<PoolClient | true>();
let queue: Promise<unknown> = Promise.resolve();
async function exclusive<T>(fn: () => Promise<T>): Promise<T> {
  const previous = queue; let release!: () => void;
  queue = new Promise<void>(r => release = r);
  await previous;
  try { return await fn(); } finally { release(); }
}
// Convert only placeholders outside SQL string literals; callers never concatenate user input.
function pgSql(sql: string) {
  let i = 0;
  sql = sql.replace(/'(?:(?:'')|[^'])*'|\?/g, token => token === '?' ? '$' + (++i) : token);
  return sql.replace(/\bDATETIME\b/g, 'TIMESTAMPTZ').replace(/\bINTEGER\b/g, 'BIGINT');
}
async function query(sql: string, args: any[] = [], kind: 'all' | 'run' | 'exec' = 'all'): Promise<any> {
  const perform = async () => {
    if (pool) {
      const current = scope.getStore();
      const result = await (current && current !== true ? current : pool).query(pgSql(sql), args);
      return kind === 'run' ? { changes: result.rowCount || 0 } : result.rows;
    }
    if (kind === 'exec') { local!.exec(sql); return []; }
    const statement = local!.prepare(sql);
    return kind === 'run' ? statement.run(...args) : statement.all(...args);
  };
  return !pool && !scope.getStore() ? exclusive(perform) : perform();
}
export const db = {
  exec: (sql: string) => query(sql, [], 'exec'),
  prepare: (sql: string) => ({
    get: async (...args: any[]): Promise<any> => (await query(sql, args))[0],
    all: async (...args: any[]): Promise<any[]> => query(sql, args),
    run: async (...args: any[]): Promise<{ changes: number | bigint }> => query(sql, args, 'run')
  }),
  close: async () => { if (pool) await pool.end(); else local?.close(); }
};
export class AppDb {
  static async transaction<T>(callback: () => Promise<T>): Promise<T> {
    if (scope.getStore()) return callback();
    if (pool) {
      const client = await pool.connect();
      try {
        await client.query('BEGIN');
        // Serialize this small test app's financial mutations across requests/instances.
        await client.query('SELECT pg_advisory_xact_lock(74829011)');
        const value = await scope.run(client, callback);
        await client.query('COMMIT'); return value;
      } catch (e) { await client.query('ROLLBACK'); throw e; }
      finally { client.release(); }
    }
    return exclusive(async () => {
      local!.exec('BEGIN');
      try { const value = await scope.run(true, callback); local!.exec('COMMIT'); return value; }
      catch (e) { local!.exec('ROLLBACK'); throw e; }
    });
  }
}

export async function initDatabase() {
  await db.exec(`
    CREATE TABLE IF NOT EXISTS users (
      id TEXT PRIMARY KEY,
      email TEXT UNIQUE NOT NULL,
      password_hash TEXT NOT NULL,
      role TEXT NOT NULL DEFAULT 'USER',
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );

    CREATE TABLE IF NOT EXISTS daily_telemetry (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id),
      reward_date TEXT NOT NULL,
      committed_limit INTEGER NOT NULL,
      observed_count INTEGER NOT NULL,
      goal_type TEXT NOT NULL DEFAULT 'REELS_COUNT',
      override_used INTEGER NOT NULL DEFAULT 0,
      monitoring_coverage_percent REAL NOT NULL DEFAULT 100.0,
      status TEXT NOT NULL DEFAULT 'PENDING',
      rejection_reason TEXT,
      synced_at DATETIME DEFAULT CURRENT_TIMESTAMP,
      UNIQUE(user_id, reward_date)
    );

    CREATE TABLE IF NOT EXISTS coin_ledger (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id),
      reward_date TEXT NOT NULL,
      entry_type TEXT NOT NULL,
      coins INTEGER NOT NULL,
      paise INTEGER NOT NULL,
      status TEXT NOT NULL DEFAULT 'AVAILABLE',
      idempotency_key TEXT UNIQUE NOT NULL,
      notes TEXT,
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );

    CREATE UNIQUE INDEX IF NOT EXISTS idx_user_daily_reward 
    ON coin_ledger(user_id, reward_date) 
    WHERE entry_type = 'DAILY_REWARD';

    CREATE TABLE IF NOT EXISTS subscriptions (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id),
      store TEXT NOT NULL DEFAULT 'GOOGLE_PLAY',
      purchase_token TEXT UNIQUE NOT NULL,
      subscription_id TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'ACTIVE',
      intro_period INTEGER NOT NULL DEFAULT 1,
      start_date DATETIME DEFAULT CURRENT_TIMESTAMP,
      expires_at DATETIME NOT NULL,
      renewal_date DATETIME NOT NULL,
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );

    CREATE TABLE IF NOT EXISTS payout_requests (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id),
      coins INTEGER NOT NULL,
      paise INTEGER NOT NULL,
      status TEXT NOT NULL DEFAULT 'PENDING',
      payment_method TEXT NOT NULL DEFAULT 'UPI_SANDBOX',
      payout_address TEXT NOT NULL,
      idempotency_key TEXT UNIQUE NOT NULL,
      provider_reference TEXT,
      failure_reason TEXT,
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );

    CREATE TABLE IF NOT EXISTS sponsor_campaigns (
      id TEXT PRIMARY KEY,
      sponsor_name TEXT NOT NULL,
      sponsor_type TEXT NOT NULL,
      budget_paise INTEGER NOT NULL,
      allocated_paise INTEGER NOT NULL DEFAULT 0,
      start_date TEXT NOT NULL,
      end_date TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'ACTIVE',
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );

    CREATE TABLE IF NOT EXISTS diagnostic_reports (
      id TEXT PRIMARY KEY,
      user_id TEXT,
      device_model TEXT,
      android_version TEXT,
      instagram_version TEXT,
      failure_type TEXT NOT NULL,
      details TEXT,
      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
    );
  `);
}
