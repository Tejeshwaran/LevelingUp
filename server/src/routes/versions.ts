// GET /app-version?platform=android|windows — the newest published app version for that platform.
// Public: the apps ask on launch and once a day. Nothing installs by itself; the app only shows a banner.
import { Router } from 'express'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'

export const Platform = z.enum(['android', 'windows'])

export async function latestVersion(db: Kysely<Database>, platform: z.infer<typeof Platform>) {
  return db.selectFrom('app_versions').selectAll().where('platform', '=', platform)
    .orderBy('released_at', 'desc').limit(1).executeTakeFirst()
}

export function versionRoutes(db: Kysely<Database>): Router {
  const r = Router()
  r.get('/', async (req, res) => {
    const platform = Platform.safeParse(req.query.platform)
    if (!platform.success) {
      res.status(400).json({ error: 'invalid_platform' })
      return
    }
    const v = await latestVersion(db, platform.data)
    if (!v) {
      res.status(404).json({ error: 'no_version' })
      return
    }
    res.json({
      platform: v.platform, version: v.version, min_version: v.min_version,
      changelog: v.changelog, download_url: v.download_url, released_at: v.released_at,
    })
  })
  return r
}
