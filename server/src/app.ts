// Builds the Express app: security headers, JSON body, routes, error handler.
// Kept separate from index.ts so tests can create an app without opening a port.
import express, { type ErrorRequestHandler } from 'express'
import helmet from 'helmet'
import cors from 'cors'
import { rateLimit } from 'express-rate-limit'
import type { Kysely } from 'kysely'
import type { Database } from './db/schema.js'
import type { Config } from './config.js'
import { requireAuth } from './auth/requireAuth.js'
import { authRoutes } from './routes/auth.js'
import { syncRoutes } from './routes/sync.js'
import { agentRoutes } from './routes/agent.js'
import type { ClaudeCall } from './agent/claude.js'

/** `claude` is null when no API key is set; the agent endpoints then answer 503. */
export function createApp(db: Kysely<Database>, config: Config, claude: ClaudeCall | null = null) {
  const app = express()
  app.set('trust proxy', 1) // Render sits behind one proxy; needed for correct client IPs
  app.use(helmet())
  app.use(cors())
  app.use(express.json({ limit: '2mb' }))

  app.get('/health', (_req, res) => {
    res.json({ ok: true })
  })

  const authLimit = rateLimit({ windowMs: 15 * 60 * 1000, limit: config.authRateLimit, standardHeaders: 'draft-8', legacyHeaders: false })
  app.use('/auth', authLimit, authRoutes(db, config))
  app.use('/sync', requireAuth(db, config.jwtSecret), syncRoutes(db))
  app.use('/agent', requireAuth(db, config.jwtSecret), agentRoutes(db, claude, { model: config.claudeModel, dailyLimit: config.agentDailyLimit }))

  app.use((_req, res) => {
    res.status(404).json({ error: 'not_found' })
  })

  const onError: ErrorRequestHandler = (err, _req, res, _next) => {
    if (err?.type === 'entity.parse.failed') {
      res.status(400).json({ error: 'invalid_json' })
      return
    }
    console.error(err)
    res.status(500).json({ error: 'server_error' })
  }
  app.use(onError)

  return app
}
