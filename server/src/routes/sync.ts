// GET /sync?since=N (pull only) and POST /sync { since, changes } (push and pull).
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { TodoRecord } from '../sync/records.js'
import { sync } from '../sync/service.js'

const Since = z.coerce.number().int().min(0).default(0)

const SyncBody = z.object({
  since: Since,
  changes: z.object({ todo_items: z.array(TodoRecord).max(2000).default([]) }).default({ todo_items: [] }),
})

export function syncRoutes(db: Kysely<Database>): Router {
  const r = Router()

  r.get('/', async (req, res) => {
    const since = Since.safeParse(req.query.since)
    if (!since.success) {
      res.status(400).json({ error: 'invalid_since' })
      return
    }
    res.json(await sync(db, req.userId!, { since: since.data, changes: { todo_items: [] } }))
  })

  r.post('/', async (req, res) => {
    const body = SyncBody.safeParse(req.body)
    if (!body.success) {
      res.status(400).json({ error: 'invalid_input', details: z.treeifyError(body.error) })
      return
    }
    res.json(await sync(db, req.userId!, body.data))
  })

  return r
}
