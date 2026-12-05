import { Request, Response, NextFunction } from 'express';
import * as core from 'express-serve-static-core';
import jwt from 'jsonwebtoken';

import { JWT_SECRET } from '../config';

export interface AuthenticatedUser {
  id: string;
  email: string;
  role: string;
}

export interface AuthenticatedRequest<
  ReqBody = Request['body'],
  P = core.ParamsDictionary,
  ResBody = unknown,
  ReqQuery = core.Query
> extends Request<P, ResBody, ReqBody, ReqQuery> {
  user?: AuthenticatedUser;
}

export function authenticateJwt(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Missing or malformed Authorization header' });
  }

  const token = authHeader.split(' ')[1];
  try {
    const decoded = jwt.verify(token, JWT_SECRET);
    if (typeof decoded === 'object' && decoded !== null && 'id' in decoded && 'email' in decoded) {
      const payload = decoded as { id: string; email: string; role?: string };
      req.user = {
        id: payload.id,
        email: payload.email,
        role: payload.role || 'USER'
      };
      next();
    } else {
      return res.status(401).json({ error: 'Invalid token payload' });
    }
  } catch (err) {
    return res.status(401).json({ error: 'Invalid or expired token' });
  }
}

export function requireAdmin(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  if (!req.user || req.user.role !== 'ADMIN') {
    return res.status(403).json({ error: 'Access forbidden: Admin privilege required' });
  }
  next();
}
