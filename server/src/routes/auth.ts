// POST /auth/register and POST /auth/login. Both return { token, user }.
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { checkPassword, hashPassword, signToken } from '../auth/tokens.js'

const Credentials = z.object({
  email: z.string().trim().toLowerCase().pipe(z.email()),
  password: z.string().min(8).max(200),
})

export const DEFAULT_SETTINGS = {
  wake_time: '05:00',
  unlock_time: '07:00',
  require_todos_done: false,
  timezone: null as string | null,
  allowed_apps: ['com.whatsapp'],
}

export function authRoutes(db: Kysely<Database>, opts: { jwtSecret: string; allowRegistration: boolean }): Router {
  const r = Router()

  r.post('/register', async (req, res) => {
    if (!opts.allowRegistration) {
      res.status(403).json({ error: 'registration_closed' })
      return
    }
    const parsed = Credentials.safeParse(req.body)
    if (!parsed.success) {
      res.status(400).json({ error: 'invalid_input', message: 'Need a valid email and a password of at least 8 characters.' })
      return
    }
    const { email, password } = parsed.data
    const exists = await db.selectFrom('users').select('id').where('email', '=', email).executeTakeFirst()
    if (exists) {
      res.status(409).json({ error: 'email_taken' })
      return
    }
    const user = {
      id: crypto.randomUUID(),
      email,
      password_hash: await hashPassword(password),
      token_version: 0,
      settings: JSON.stringify(DEFAULT_SETTINGS),
      created_at: Date.now(),
    }
    await db.insertInto('users').values(user).execute()
    res.status(201).json({
      token: signToken({ sub: user.id, ver: 0 }, opts.jwtSecret),
      user: { id: user.id, email, settings: DEFAULT_SETTINGS },
    })
  })

  r.post('/login', async (req, res) => {
    const parsed = Credentials.safeParse(req.body)
    const user = parsed.success
      ? await db.selectFrom('users').selectAll().where('email', '=', parsed.data.email).executeTakeFirst()
      : undefined
    // Same answer for "no such user" and "wrong password", so emails can't be guessed.
    if (!parsed.success || !user || !(await checkPassword(parsed.data.password, user.password_hash))) {
      res.status(401).json({ error: 'wrong_email_or_password' })
      return
    }
    res.json({
      token: signToken({ sub: user.id, ver: user.token_version }, opts.jwtSecret),
      user: { id: user.id, email: user.email, settings: JSON.parse(user.settings) },
    })
  })

  return r
}
