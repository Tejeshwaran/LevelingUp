// Content packs: all scenarios as one versioned bundle. A new version is stored only when the content changed.
import { createHash } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import type { Kysely } from 'kysely'
import type { Database } from '../db/schema.js'
import { sharedPath } from '../shared.js'
import type { Scenario } from './scenario.js'

/**
 * The fingerprint of the scenarios built into the apps. The apps send it as "sha", so the server can say
 * "up to date" when its newest pack has the very same content (no banner for content you already have).
 */
export const BUILTIN_FILE = fileURLToPath(sharedPath('content/builtin-pack.json'))

export function builtinManifest(scenarios: Scenario[]): string {
  const manifest = {
    _about: 'Fingerprint of the scenarios built into the apps. Made by: cd server && npm run validate-content -- --write',
    sha256: sha256(packJson(scenarios)),
    scenarios: scenarios.length,
  }
  return JSON.stringify(manifest, null, 2) + '\n'
}

/** Sorted by id so the same content always gives the same hash. */
export function packJson(scenarios: Scenario[]): string {
  return JSON.stringify([...scenarios].sort((a, b) => a.id.localeCompare(b.id)))
}

export const sha256 = (s: string) => createHash('sha256').update(s).digest('hex')

export async function latestPack(db: Kysely<Database>) {
  return db.selectFrom('content_packs').selectAll().orderBy('version', 'desc').limit(1).executeTakeFirst()
}

/** Stores the scenarios as the next version if they differ from the latest pack. Returns the version now live. */
export async function publishIfChanged(db: Kysely<Database>, scenarios: Scenario[], now = Date.now()) {
  const json = packJson(scenarios)
  const hash = sha256(json)
  return db.transaction().execute(async (tx) => {
    const latest = await tx.selectFrom('content_packs').select(['version', 'sha256']).orderBy('version', 'desc').limit(1).executeTakeFirst()
    if (latest?.sha256 === hash) return { version: latest.version, published: false }
    const version = (latest?.version ?? 0) + 1
    await tx.insertInto('content_packs').values({ version, created_at: now, sha256: hash, scenarios: json }).execute()
    return { version, published: true }
  })
}
