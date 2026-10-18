// Test helpers: a fresh in-memory database and app for each test, plus a to-do maker.
import request from 'supertest'
import { connect } from '../src/db/connect.js'
import { migrate } from '../src/db/migrations.js'
import { createApp } from '../src/app.js'
import type { Config } from '../src/config.js'
import type { TodoRecord } from '../src/sync/records.js'
import type { ClaudeCall } from '../src/agent/claude.js'

export const testConfig: Config = {
  port: 0,
  databaseUrl: null,
  sqliteFile: ':memory:',
  jwtSecret: 'test-secret-that-is-at-least-32-characters-long',
  allowRegistration: true,
  authRateLimit: 1000,
  agentEnabled: true,
  claudeModel: 'claude-sonnet-5-5',
  agentDailyLimit: 200,
}

export async function setup(overrides: Partial<Config> = {}, claude: ClaudeCall | null = null) {
  const config = { ...testConfig, ...overrides }
  const db = connect(config)
  await migrate(db)
  const app = createApp(db, config, claude)
  return { db, app, config }
}

/** Registers a user and returns its token and id. */
export async function register(app: Parameters<typeof request>[0], email = 'me@example.com') {
  const res = await request(app).post('/auth/register').send({ email, password: 'correct horse' })
  return { token: res.body.token as string, userId: res.body.user.id as string }
}

export function todo(overrides: Partial<TodoRecord> = {}): TodoRecord {
  return {
    id: crypto.randomUUID(),
    date: '2026-10-18',
    kind: 'custom',
    title: 'Test task',
    done: false,
    done_at: null,
    sort_order: 3,
    updated_at: 1_000,
    deleted: false,
    ...overrides,
  }
}
