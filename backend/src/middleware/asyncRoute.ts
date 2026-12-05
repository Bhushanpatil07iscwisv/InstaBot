import { Request, Response, NextFunction, RequestHandler } from 'express';
export function asyncRoute(handler: (req: any, res: Response, next: NextFunction) => Promise<any>): RequestHandler {
  return (req: Request, res, next) => { Promise.resolve(handler(req, res, next)).catch(next); };
}
