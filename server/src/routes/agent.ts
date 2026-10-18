// POST /agent/start, /agent/message and /agent/end: the German conversation endpoints.
import Anthropic from '@anthropic-ai/sdk'
import { Router, type Response } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import type { ClaudeCall } from '../agent/claude.js'
import { AgentError, runTurn, type AgentConfig, type TurnKind } from '../agent/service.js'

const LocalDate = z.string().regex(/^\d{4}-\d{2}-\d{2}$/)
const StartBody = z.object({ local_date: LocalDate })
const MessageBody = z.object({ local_date: LocalDate, text: z.string().trim().min(1).max(2000) })

export function agentRoutes(db: Kysely<Database>, claude: ClaudeCall | null, cfg: AgentConfig): Router {
  const r = Router()

  const handle = async (res: Response, userId: string, kind: TurnKind, body: unknown) => {
    if (!claude) {
      res.status(503).json({ error: 'agent_off', message: 'The server has no ANTHROPIC_API_KEY set.' })
      return
    }
    const parsed = (kind === 'message' ? MessageBody : StartBody).safeParse(body)
    if (!parsed.success) {
      res.status(400).json({ error: 'invalid_input' })
      return
    }
    const p = parsed.data as { local_date: string; text?: string }
    try {
      res.json(await runTurn(db, claude, cfg, { userId, localDate: p.local_date, kind, text: p.text }))
    } catch (e) {
      if (e instanceof AgentError) {
        res.status(e.status).json({ error: e.code, message: e.message })
      } else if (e instanceof Anthropic.RateLimitError) {
        res.status(503).json({ error: 'agent_busy', message: 'Funke is busy right now. Try again in a minute.' })
      } else if (e instanceof Anthropic.APIConnectionError || (e instanceof Anthropic.APIError && (e.status ?? 0) >= 500)) {
        res.status(503).json({ error: 'agent_unavailable', message: 'Could not reach Claude. Try again in a minute.' })
      } else {
        throw e
      }
    }
  }

  r.post('/start', (req, res) => handle(res, req.userId!, 'start', req.body))
  r.post('/message', (req, res) => handle(res, req.userId!, 'message', req.body))
  r.post('/end', (req, res) => handle(res, req.userId!, 'end', req.body))
  return r
}
