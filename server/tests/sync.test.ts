// Tests for to-do sync: last write wins, deletes, two offline devices, cursor and paging.
import { describe, expect, it } from 'vitest'
import request from 'supertest'
import { register, setup, todo } from './helpers.js'
import { sync, PAGE_SIZE } from '../src/sync/service.js'
import { defaultTodos } from '../src/todos/defaults.js'

async function loggedIn() {
  const ctx = await setup()
  const user = await register(ctx.app)
  const post = (body: object) => request(ctx.app).post('/sync').set('Authorization', `Bearer ${user.token}`).send(body)
  return { ...ctx, ...user, post }
}

describe('sync', () => {
  it('saves a new to-do and returns it with a cursor', async () => {
    const { post } = await loggedIn()
    const t = todo({ title: 'Buy bread' })
    const res = await post({ since: 0, changes: { todo_items: [t] } })
    expect(res.status).toBe(200)
    expect(res.body.changes.todo_items).toHaveLength(1)
    expect(res.body.changes.todo_items[0]).toMatchObject({ id: t.id, title: 'Buy bread', done: false })
    expect(res.body.cursor).toBeGreaterThan(0)
    expect(res.body.has_more).toBe(false)
  })

  it('newer edit wins, older edit loses and the device gets the winner back', async () => {
    const { post } = await loggedIn()
    const t = todo({ updated_at: 1_000 })
    const first = await post({ since: 0, changes: { todo_items: [t] } })
    const cursor = first.body.cursor

    await post({ since: cursor, changes: { todo_items: [{ ...t, done: true, done_at: 2_000, updated_at: 2_000 }] } })

    const stale = await post({ since: cursor, changes: { todo_items: [{ ...t, title: 'Old title', updated_at: 1_500 }] } })
    const back = stale.body.changes.todo_items.find((x: { id: string }) => x.id === t.id)
    expect(back).toMatchObject({ done: true, title: 'Test task', updated_at: 2_000 })
  })

  it('equal timestamps keep the server version and send it back', async () => {
    const { post } = await loggedIn()
    const t = todo({ updated_at: 5_000, title: 'A' })
    const first = await post({ since: 0, changes: { todo_items: [t] } })
    const res = await post({ since: first.body.cursor, changes: { todo_items: [{ ...t, title: 'B' }] } })
    expect(res.body.changes.todo_items[0].title).toBe('A')
  })

  it('a delete syncs as deleted = true, and an older edit can not bring it back', async () => {
    const { post } = await loggedIn()
    const t = todo({ updated_at: 1_000 })
    await post({ since: 0, changes: { todo_items: [t] } })
    await post({ since: 0, changes: { todo_items: [{ ...t, deleted: true, updated_at: 3_000 }] } })
    const res = await post({ since: 0, changes: { todo_items: [{ ...t, title: 'revive', updated_at: 2_000 }] } })
    const row = res.body.changes.todo_items.find((x: { id: string }) => x.id === t.id)
    expect(row).toMatchObject({ deleted: true, title: 'Test task' })
  })

  it('two offline devices that both made the default list end up with one list', async () => {
    const { post, userId } = await loggedIn()
    const phone = defaultTodos(userId, '2026-10-18')
    const laptop = defaultTodos(userId, '2026-10-18')
    laptop[0] = { ...laptop[0], done: true, done_at: 1_300, updated_at: 1_300 } // water ticked on laptop

    await post({ since: 0, changes: { todo_items: phone } })
    const res = await post({ since: 0, changes: { todo_items: laptop } })
    const items = res.body.changes.todo_items
    expect(items).toHaveLength(3)
    expect(items.find((x: { kind: string }) => x.kind === 'water').done).toBe(true)
  })

  it('a device that makes the default list late can not undo a tick', async () => {
    const { post, userId } = await loggedIn()
    const laptop = defaultTodos(userId, '2026-10-18')
    laptop[0] = { ...laptop[0], done: true, done_at: 5_000, updated_at: 5_000 }
    await post({ since: 0, changes: { todo_items: laptop } })

    const phoneLate = defaultTodos(userId, '2026-10-18') // made hours later, still not ticked
    const res = await post({ since: 0, changes: { todo_items: phoneLate } })
    expect(res.body.changes.todo_items.find((x: { kind: string }) => x.kind === 'water').done).toBe(true)
  })

  it('a device only receives changes after its cursor', async () => {
    const { post } = await loggedIn()
    const a = await post({ since: 0, changes: { todo_items: [todo({ title: 'one' })] } })
    const b = await post({ since: a.body.cursor, changes: { todo_items: [todo({ title: 'two' })] } })
    expect(b.body.changes.todo_items.map((x: { title: string }) => x.title)).toEqual(['two'])

    const nothing = await post({ since: b.body.cursor })
    expect(nothing.body.changes.todo_items).toEqual([])
    expect(nothing.body.cursor).toBe(b.body.cursor)
  })

  it('pages large pulls without skipping anything', async () => {
    const { db, userId } = await loggedIn()
    const many = Array.from({ length: PAGE_SIZE + 20 }, (_, i) => todo({ title: `t${i}` }))
    await sync(db, userId, { since: 0, changes: { todo_items: many } })

    const seen = new Set<string>()
    let since = 0
    for (let round = 0; round < 5; round++) {
      const page = await sync(db, userId, { since, changes: { todo_items: [] } })
      page.changes.todo_items.forEach((x) => seen.add(x.id))
      since = page.cursor
      if (!page.has_more) break
    }
    expect(seen.size).toBe(many.length)
  })

  it('never shows or overwrites another user\'s to-dos', async () => {
    const { app, post } = await loggedIn()
    const other = await register(app, 'other@example.com')
    const theirs = todo({ title: 'private' })
    await request(app).post('/sync').set('Authorization', `Bearer ${other.token}`).send({ since: 0, changes: { todo_items: [theirs] } })

    const mine = await post({ since: 0, changes: { todo_items: [{ ...theirs, title: 'hijack', updated_at: 9_999 }] } })
    expect(mine.body.changes.todo_items).toEqual([])

    const check = await request(app).get('/sync?since=0').set('Authorization', `Bearer ${other.token}`)
    expect(check.body.changes.todo_items[0].title).toBe('private')
  })

  it('pulls a far-future timestamp back to server time', async () => {
    const { db, userId } = await loggedIn()
    const now = 10_000_000
    const res = await sync(db, userId, { since: 0, changes: { todo_items: [todo({ updated_at: now * 10 })] } }, now)
    expect(res.changes.todo_items[0].updated_at).toBe(now)
  })

  it('syncs vocabulary with last write wins too', async () => {
    const { post } = await loggedIn()
    const w = {
      id: crypto.randomUUID(), german: 'die Miete', english: 'rent', example: 'Die Miete ist hoch.',
      stage: 0, due_date: '2026-10-19', last_reviewed_at: null, source_conversation_id: null,
      created_at: 1_000, updated_at: 1_000, deleted: false,
    }
    await post({ since: 0, changes: { vocabulary_items: [w] } })
    await post({ since: 0, changes: { vocabulary_items: [{ ...w, stage: 1, due_date: '2026-10-22', updated_at: 3_000 }] } })
    const stale = await post({ since: 0, changes: { vocabulary_items: [{ ...w, stage: 0, updated_at: 2_000 }] } })
    expect(stale.body.changes.vocabulary_items[0]).toMatchObject({ stage: 1, due_date: '2026-10-22' })
  })

  it('rejects broken input', async () => {
    const { post } = await loggedIn()
    expect((await post({ since: 0, changes: { todo_items: [{ id: 'nope' }] } })).status).toBe(400)
    expect((await post({ since: -1 })).status).toBe(400)
  })
})
