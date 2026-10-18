// GET /sync?since=N (pull only) and POST /sync { since, changes } (push and pull).
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { RECORDS, TABLE_NAMES } from '../sync/records.js'
import { sync, type SyncInput } from '../sync/service.js'

const Since = z.coerce.number().int().min(0).default(0)

const Changes = z.object(
  Object.fromEntries(TABLE_NAMES.map((n) => [n, z.array(RECORDS[n]).max(2000).optional()])) as {
    [K in keyof typeof RECORDS]: z.ZodOptional<z.ZodArray<(typeof RECORDS)[K]>>
  },
).strict()

const SyncBody = z.object({ since: Since, changes: Changes.default({}) })

export function syncRoutes(db: Kysely<Database>): Router {
  const r = Router()

  r.get('/', async (req, res) => {
    const since = Since.safeParse(req.query.since)
    if (!since.success) {
      res.status(400).json({ error: 'invalid_since' })
      return
    }
    res.json(await sync(db, req.userId!, { since: since.data, changes: {} }))
  })

  r.post('/', async (req, res) => {
    const body = SyncBody.safeParse(req.body)
    if (!body.success) {
      res.status(400).json({ error: 'invalid_input', details: z.treeifyError(body.error) })
      return
    }
    res.json(await sync(db, req.userId!, body.data as SyncInput))
  })

  return r
}
