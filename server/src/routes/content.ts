// GET /content/latest?have=N&sha=H — the newest content pack, or "up to date" if the app already has it.
//   sha  = the fingerprint of the app's current pack. Same as the newest → up to date (whatever the numbers say).
//   meta = 1 → only the version and the count (for the "New scenarios available" banner); no scenarios.
// Public: the scenarios are not secret, and apps may fetch them before logging in.
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { latestPack } from '../content/packs.js'
import { TOPICS } from '../content/scenario.js'

const Query = z.object({
  have: z.coerce.number().int().min(0).default(0),
  sha: z.string().regex(/^[0-9a-f]{64}$/).optional(),
  meta: z.enum(['0', '1']).optional(),
})

export function contentRoutes(db: Kysely<Database>): Router {
  const r = Router()
  r.get('/latest', async (req, res) => {
    const q = Query.safeParse(req.query)
    if (!q.success) {
      res.status(400).json({ error: 'invalid_query' })
      return
    }
    const pack = await latestPack(db)
    if (!pack) {
      res.status(404).json({ error: 'no_content' })
      return
    }
    const upToDate = q.data.sha ? q.data.sha === pack.sha256 : q.data.have >= pack.version
    if (upToDate) {
      res.json({ up_to_date: true, version: pack.version, sha256: pack.sha256 })
      return
    }
    const scenarios = JSON.parse(pack.scenarios) as unknown[]
    const head = { up_to_date: false, version: pack.version, created_at: pack.created_at, sha256: pack.sha256, count: scenarios.length }
    res.json(q.data.meta === '1' ? head : { ...head, topics: TOPICS, scenarios })
  })
  return r
}
