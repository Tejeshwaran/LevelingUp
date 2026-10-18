// Express middleware: lets a request through only with a valid "Authorization: Bearer <token>".
import type { RequestHandler } from 'express'
import type { Kysely } from 'kysely'
import type { Database } from '../db/schema.js'
import { readToken } from './tokens.js'

declare module 'express-serve-static-core' {
  interface Request {
    userId?: string
  }
}

export function requireAuth(db: Kysely<Database>, secret: string): RequestHandler {
  return async (req, res, next) => {
    const header = req.headers.authorization ?? ''
    const token = header.startsWith('Bearer ') ? header.slice(7) : ''
    const claims = token ? readToken(token, secret) : null
    if (!claims) {
      res.status(401).json({ error: 'not_logged_in' })
      return
    }
    const user = await db.selectFrom('users').select(['id', 'token_version']).where('id', '=', claims.sub).executeTakeFirst()
    if (!user || user.token_version !== claims.ver) {
      res.status(401).json({ error: 'not_logged_in' })
      return
    }
    req.userId = user.id
    next()
  }
}
