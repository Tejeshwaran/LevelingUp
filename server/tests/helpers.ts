// Test helpers: a fresh in-memory database and app for each test, plus record makers.
// With TEST_DATABASE_URL set (see "npm run test:pg"), every test gets an empty Postgres instead, to check
// that everything also works on the live database. Use a throwaway database: it is wiped for each test.
import { type Kysely, sql } from 'kysely'
import request from 'supertest'
import { afterEach } from 'vitest'
import { connect } from '../src/db/connect.js'
import type { Database } from '../src/db/schema.js'
import { migrate } from '../src/db/migrations.js'
import { createApp } from '../src/app.js'
import type { Config } from '../src/config.js'
import type { WireRecord } from '../src/sync/records.js'

export const testConfig: Config = {
  port: 0,
  databaseUrl: null,
  sqliteFile: ':memory:',
  jwtSecret: 'test-secret-that-is-at-least-32-characters-long',
  allowRegistration: true,
  authRateLimit: 1000,
  autoPublishContent: false,
}

const pgUrl = process.env.TEST_DATABASE_URL || null
const open: Kysely<Database>[] = []
afterEach(async () => {
  await Promise.all(open.splice(0).map((db) => db.destroy()))
})

export async function setup(overrides: Partial<Config> = {}) {
  const config = { ...testConfig, databaseUrl: pgUrl, ...overrides }
  const db = connect(config)
  open.push(db)
  if (pgUrl) await sql`drop schema public cascade; create schema public`.execute(db)
  await migrate(db)
  const app = createApp(db, config)
  return { db, app, config }
}

/** Registers a user and returns its token and id. */
export async function register(app: Parameters<typeof request>[0], email = 'me@example.com') {
  const res = await request(app).post('/auth/register').send({ email, password: 'correct horse' })
  return { token: res.body.token as string, userId: res.body.user.id as string }
}

/** A custom task (not required) with sensible defaults. */
export function task(overrides: Partial<WireRecord<'task_completions'>> = {}): WireRecord<'task_completions'> {
  return {
    id: crypto.randomUUID(),
    date: '2026-10-18',
    kind: 'custom',
    title: 'Test task',
    required: false,
    done: false,
    done_at: null,
    sort_order: 10,
    updated_at: 1_000,
    deleted: false,
    ...overrides,
  }
}
