// Test helpers: a fresh in-memory database and app for each test, plus record makers.
import request from 'supertest'
import { connect } from '../src/db/connect.js'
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

export async function setup(overrides: Partial<Config> = {}) {
  const config = { ...testConfig, ...overrides }
  const db = connect(config)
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
