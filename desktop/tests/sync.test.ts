// Sync on the PC: push changes once, pull page by page, last write wins, and what happens offline or logged out.
import { describe, expect, it } from 'vitest'
import type { Task } from '@core/types'
import { Api, type FetchFn } from '@data/api'
import { MemoryStore } from '@data/store'
import { type SyncSession, SyncEngine } from '@data/sync'

const task = (id: string, updated_at: number, done = false): Task => ({
  id, date: '2026-10-19', kind: 'water', title: 'Drink a glass of water', required: true, done, done_at: null, sort_order: 1, updated_at, deleted: false,
})

function session(token: string | null = 'tok') {
  const s = { tok: token, cursor: 0, expired: false }
  const api: SyncSession = {
    token: () => s.tok,
    cursor: () => s.cursor,
    saveSync: (c) => { s.cursor = c },
    expire: () => { s.expired = true; s.tok = null },
  }
  return { s, api }
}

/** A fake server: answers each request with the next prepared reply and remembers what it got. */
function server(replies: { status?: number; body?: unknown; throws?: boolean }[]) {
  const got: any[] = []
  const fetchFn: FetchFn = async (_url, init) => {
    got.push(JSON.parse(init.body ?? '{}'))
    const r = replies.shift()!
    if (r.throws) throw new Error('offline')
    return { ok: (r.status ?? 200) < 400, status: r.status ?? 200, json: async () => r.body }
  }
  return { got, api: new Api(() => 'http://test', fetchFn) }
}

const reply = (changes: object, cursor: number, has_more = false) => ({ body: { changes, cursor, has_more } })

describe('sync engine', () => {
  it('sends local changes once, takes the echo back as clean, and saves the cursor', async () => {
    const store = new MemoryStore()
    store.put('task_completions', [task('a', 10, true)], true)
    const srv = server([reply({ task_completions: [{ ...task('a', 10, true), server_seq: 7 }] }, 7)])
    const { s, api } = session()
    expect(await new SyncEngine(store, srv.api, api).run()).toBe('ok')
    expect(srv.got[0].changes.task_completions).toHaveLength(1)
    expect(srv.got[0].since).toBe(0)
    expect(store.countDirty()).toBe(0)
    expect(s.cursor).toBe(7)
    expect(store.get('task_completions', 'a')).not.toHaveProperty('server_seq')
  })

  it('a newer server copy wins; a local copy changed during the sync is kept for next time', async () => {
    const store = new MemoryStore()
    store.put('task_completions', [task('old', 5), task('busy', 50, true)], false)
    store.put('task_completions', [task('busy', 50, true)], true)
    const srv = server([reply({ task_completions: [task('old', 9, true), task('busy', 20)] }, 3)])
    const engine = new SyncEngine(store, srv.api, session().api)
    await engine.run()
    expect(store.get('task_completions', 'old')!.done).toBe(true)
    expect(store.get('task_completions', 'busy')!.updated_at).toBe(50)
    expect(store.dirty('task_completions').map((t) => t.id)).toEqual(['busy'])
    expect(engine.changedLocal).toBe(true)
  })

  it('pulls page after page until the server says there is no more', async () => {
    const store = new MemoryStore()
    store.put('task_completions', [task('mine', 3)], true)
    const srv = server([
      reply({ task_completions: [task('p1', 1)] }, 100, true),
      reply({ task_completions: [task('p2', 1)] }, 200),
    ])
    const { s, api } = session()
    await new SyncEngine(store, srv.api, api).run()
    expect(srv.got).toHaveLength(2)
    expect(srv.got[1]).toEqual({ since: 100, changes: {} })
    expect(s.cursor).toBe(200)
    expect(store.all('task_completions')).toHaveLength(3)
  })

  it('offline: nothing is lost, the changes stay for later', async () => {
    const store = new MemoryStore()
    store.put('task_completions', [task('a', 10)], true)
    const engine = new SyncEngine(store, server([{ throws: true }]).api, session().api)
    expect(await engine.run()).toBe('offline')
    expect(store.countDirty()).toBe(1)
    expect(engine.lastError).toMatch(/Can't reach the server/)
  })

  it('an expired login goes back to the login screen and keeps the cache', async () => {
    const store = new MemoryStore()
    store.put('task_completions', [task('a', 10)], true)
    const { s, api } = session()
    expect(await new SyncEngine(store, server([{ status: 401, body: { error: 'invalid_token' } }]).api, api).run()).toBe('not_logged_in')
    expect(s.expired).toBe(true)
    expect(store.countDirty()).toBe(1)
  })

  it('does nothing without a login', async () => {
    const srv = server([])
    expect(await new SyncEngine(new MemoryStore(), srv.api, session(null).api).run()).toBe('not_logged_in')
    expect(srv.got).toHaveLength(0)
  })

  it('two calls at once run one sync', async () => {
    const srv = server([reply({}, 1)])
    const engine = new SyncEngine(new MemoryStore(), srv.api, session().api)
    const [a, b] = await Promise.all([engine.run(), engine.run()])
    expect([a, b]).toEqual(['ok', 'ok'])
    expect(srv.got).toHaveLength(1)
  })
})
