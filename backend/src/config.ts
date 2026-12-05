import 'dotenv/config';
import { randomBytes } from 'crypto';
if (process.env.NODE_ENV === 'production' && (process.env.JWT_SECRET || '').length < 32) throw new Error('Set JWT_SECRET to a random value of at least 32 characters');
export const JWT_SECRET = process.env.JWT_SECRET || randomBytes(32).toString('hex');
