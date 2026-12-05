import { asyncRoute } from '../middleware/asyncRoute';
import { Router } from 'express';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { v4 as uuidv4 } from 'uuid';
import { db } from '../db';
import { authenticateJwt, AuthenticatedRequest } from '../middleware/auth';

const router = Router();
import { JWT_SECRET } from '../config';

router.post('/register', asyncRoute(async (req, res) => {
  try {
    const email = typeof req.body.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    const password = req.body.password;
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) || typeof password !== 'string' || password.length < 8 || Buffer.byteLength(password, 'utf8') > 72) {
      return res.status(400).json({ error: 'Valid email and password (8 characters minimum, 72 UTF-8 bytes maximum) required' });
    }

    const existing = (await db.prepare(`SELECT id FROM users WHERE email = ?`).get(email));
    if (existing) {
      return res.status(400).json({ error: 'User with this email already exists' });
    }

    const salt = await bcrypt.genSalt(10);
    const passwordHash = await bcrypt.hash(password, salt);
    const userId = uuidv4();
    const userRole = 'USER';

    (await db.prepare(`
      INSERT INTO users (id, email, password_hash, role)
      VALUES (?, ?, ?, ?)
    `).run(userId, email, passwordHash, userRole));

    const token = jwt.sign({ id: userId, email, role: userRole }, JWT_SECRET, { expiresIn: '30d' });

    res.status(201).json({
      token,
      user: { id: userId, email, role: userRole }
    });
  } catch (err: any) {
    res.status(500).json({ error: err.message });
  }
}));

router.post('/login', asyncRoute(async (req, res) => {
  try {
    const email = typeof req.body.email === 'string' ? req.body.email.trim().toLowerCase() : '';
    const password = req.body.password;
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) || typeof password !== 'string' || password.length < 8 || Buffer.byteLength(password, 'utf8') > 72) {
      return res.status(400).json({ error: 'Valid email and password (8 characters minimum, 72 UTF-8 bytes maximum) required' });
    }

    const user = (await db.prepare(`SELECT * FROM users WHERE email = ?`).get(email)) as any;
    if (!user) {
      return res.status(401).json({ error: 'Invalid email or password' });
    }

    const match = await bcrypt.compare(password, user.password_hash);
    if (!match) {
      return res.status(401).json({ error: 'Invalid email or password' });
    }

    const token = jwt.sign({ id: user.id, email: user.email, role: user.role }, JWT_SECRET, { expiresIn: '30d' });

    res.json({
      token,
      user: { id: user.id, email: user.email, role: user.role }
    });
  } catch (err: any) {
    res.status(500).json({ error: err.message });
  }
}));

router.get('/me', authenticateJwt, asyncRoute(async (req: AuthenticatedRequest, res) => {
  const user = (await db.prepare(`SELECT id, email, role, created_at FROM users WHERE id = ?`).get(req.user!.id));
  res.json({ user });
}));

export default router;
