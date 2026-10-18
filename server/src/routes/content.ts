// GET /content/latest?have=N — the newest content pack, or "up to date" if the app already has it.
// Public: the scenarios are not secret, and apps may fetch them before logging in.
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { latestPack } from '../content/packs.js'

const Have = z.coerce.number().int().min(0).default(0)

export function contentRoutes(db: Kysely<Database>): Router {
  const r = Router()
  r.get('/latest', async (req, res) => {
    const have = Have.safeParse(req.query.have)
    if (!have.success) {
      res.status(400).json({ error: 'invalid_have' })
      return
    }
    const pack = await latestPack(db)
    if (!pack) {
      res.status(404).json({ error: 'no_content' })
      return
    }
    if (have.data >= pack.version) {
      res.json({ up_to_date: true, version: pack.version })
      return
    }
    res.json({
      up_to_date: false,
      version: pack.version,
      created_at: pack.created_at,
      sha256: pack.sha256,
      scenarios: JSON.parse(pack.scenarios),
    })
  })
  return r
}
