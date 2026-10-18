// Tests for sync: last write wins, deletes, two offline devices, cursor, paging, all seven tables.
import { describe, expect, it } from 'vitest'
import request from 'supertest'
import { register, setup, task } from './helpers.js'
import { sync, PAGE_SIZE } from '../src/sync/service.js'
import { TABLE_NAMES } from '../src/sync/records.js'
import { defaultMission, vocabId, xpEventId } from '../src/mission/mission.js'

async function loggedIn() {
  const ctx = await setup()
  const user = await register(ctx.app)
  const post = (body: object) => request(ctx.app).post('/sync').set('Authorization', `Bearer ${user.token}`).send(body)
  return { ...ctx, ...user, post }
}

const tasks = (res: request.Response) => res.body.changes.task_completions as { id: string; kind: string; title: string; done: boolean }[]

describe('sync', () => {
  it('saves a new task and returns it with a cursor, and lists every table', async () => {
    const { post } = await loggedIn()
    const t = task({ title: 'Buy bread' })
    const res = await post({ since: 0, changes: { task_completions: [t] } })
    expect(res.status).toBe(200)
    expect(Object.keys(res.body.changes).sort()).toEqual([...TABLE_NAMES].sort())
    expect(tasks(res)).toHaveLength(1)
    expect(tasks(res)[0]).toMatchObject({ id: t.id, title: 'Buy bread', done: false, required: false })
    expect(res.body.cursor).toBeGreaterThan(0)
    expect(res.body.has_more).toBe(false)
  })

  it('newer edit wins, older edit loses and the device gets the winner back', async () => {
    const { post } = await loggedIn()
    const t = task({ updated_at: 1_000 })
    const first = await post({ since: 0, changes: { task_completions: [t] } })
    const cursor = first.body.cursor
    await post({ since: cursor, changes: { task_completions: [{ ...t, done: true, done_at: 2_000, updated_at: 2_000 }] } })
    const stale = await post({ since: cursor, changes: { task_completions: [{ ...t, title: 'Old title', updated_at: 1_500 }] } })
    expect(tasks(stale).find((x) => x.id === t.id)).toMatchObject({ done: true, title: 'Test task', updated_at: 2_000 })
  })

  it('equal timestamps keep the server version and send it back', async () => {
    const { post } = await loggedIn()
    const t = task({ updated_at: 5_000, title: 'A' })
    const first = await post({ since: 0, changes: { task_completions: [t] } })
    const res = await post({ since: first.body.cursor, changes: { task_completions: [{ ...t, title: 'B' }] } })
    expect(tasks(res)[0].title).toBe('A')
  })

  it('a delete syncs as deleted = true, and an older edit can not bring it back', async () => {
    const { post } = await loggedIn()
    const t = task({ updated_at: 1_000 })
    await post({ since: 0, changes: { task_completions: [t] } })
    await post({ since: 0, changes: { task_completions: [{ ...t, deleted: true, updated_at: 3_000 }] } })
    const res = await post({ since: 0, changes: { task_completions: [{ ...t, title: 'revive', updated_at: 2_000 }] } })
    expect(tasks(res).find((x) => x.id === t.id)).toMatchObject({ deleted: true, title: 'Test task' })
  })

  it('phone and PC that both made the mission offline end up with one mission', async () => {
    const { post, userId } = await loggedIn()
    const phone = defaultMission(userId, '2026-10-18')
    const pc = defaultMission(userId, '2026-10-18')
    pc.tasks[1] = { ...pc.tasks[1], done: true, done_at: 1_300, updated_at: 1_300 } // water ticked on the PC

    await post({ since: 0, changes: { mission_days: [phone.day], task_completions: phone.tasks } })
    const res = await post({ since: 0, changes: { mission_days: [pc.day], task_completions: pc.tasks } })
    expect(res.body.changes.mission_days).toHaveLength(1)
    expect(tasks(res)).toHaveLength(5)
    expect(tasks(res).find((x) => x.kind === 'water')!.done).toBe(true)
  })

  it('a device that makes the mission late can not undo a tick', async () => {
    const { post, userId } = await loggedIn()
    const pc = defaultMission(userId, '2026-10-18')
    pc.tasks[1] = { ...pc.tasks[1], done: true, done_at: 5_000, updated_at: 5_000 }
    await post({ since: 0, changes: { task_completions: pc.tasks } })
    const phoneLate = defaultMission(userId, '2026-10-18') // made hours later, still not ticked
    const res = await post({ since: 0, changes: { task_completions: phoneLate.tasks } })
    expect(tasks(res).find((x) => x.kind === 'water')!.done).toBe(true)
  })

  it('the same word added on two devices becomes one word', async () => {
    const { post, userId } = await loggedIn()
    const word = (german: string, updated_at: number) => ({
      id: vocabId(userId, german), german, english: 'end of the working day', example: 'Endlich Feierabend!',
      stage: 0, due_date: '2026-10-19', last_reviewed_at: null, source_scenario_id: 'smalltalk-01',
      created_at: updated_at, updated_at, deleted: false,
    })
    await post({ since: 0, changes: { vocabulary_items: [word('der Feierabend', 1_000)] } })
    const res = await post({ since: 0, changes: { vocabulary_items: [word('Der  Feierabend', 2_000)] } })
    expect(res.body.changes.vocabulary_items).toHaveLength(1)
  })

  it('XP for the same reason on the same day is stored once', async () => {
    const { post, userId } = await loggedIn()
    const xp = (updated_at: number) => ({ id: xpEventId(userId, '2026-10-18', 'task:water'), date: '2026-10-18', reason: 'task:water', xp: 10, updated_at, deleted: false })
    await post({ since: 0, changes: { xp_events: [xp(1_000)] } })
    const res = await post({ since: 0, changes: { xp_events: [xp(2_000)] } })
    expect(res.body.changes.xp_events).toHaveLength(1)
  })

  it('syncs the other tables: scenario progress, review logs, lock events', async () => {
    const { post } = await loggedIn()
    const res = await post({
      since: 0,
      changes: {
        scenario_progress: [{ id: crypto.randomUUID(), scenario_id: 'bewerbung-01', pack_version: 1, date: '2026-10-18', started_at: 1_000, finished_at: 2_000, correct: 4, total: 5, updated_at: 2_000, deleted: false }],
        review_logs: [{ id: crypto.randomUUID(), vocab_id: crypto.randomUUID(), date: '2026-10-18', reviewed_at: 3_000, correct: true, updated_at: 3_000, deleted: false }],
        lock_events: [{ id: crypto.randomUUID(), date: '2026-10-18', type: 'emergency_exit', at: 4_000, detail: 'Ich halte mich an meine Ziele.', updated_at: 4_000, deleted: false }],
      },
    })
    expect(res.body.changes.scenario_progress[0]).toMatchObject({ scenario_id: 'bewerbung-01', correct: 4 })
    expect(res.body.changes.review_logs[0].correct).toBe(true)
    expect(res.body.changes.lock_events[0]).toMatchObject({ type: 'emergency_exit' })
  })

  it('a device only receives changes after its cursor', async () => {
    const { post } = await loggedIn()
    const a = await post({ since: 0, changes: { task_completions: [task({ title: 'one' })] } })
    const b = await post({ since: a.body.cursor, changes: { task_completions: [task({ title: 'two' })] } })
    expect(tasks(b).map((x) => x.title)).toEqual(['two'])
    const nothing = await post({ since: b.body.cursor })
    expect(tasks(nothing)).toEqual([])
    expect(nothing.body.cursor).toBe(b.body.cursor)
  })

  it('pages large pulls across tables without skipping anything', async () => {
    const { db, userId } = await loggedIn()
    const many = Array.from({ length: PAGE_SIZE + 20 }, (_, i) => task({ title: `t${i}` }))
    const xp = Array.from({ length: 30 }, (_, i) => ({ id: crypto.randomUUID(), date: '2026-10-18', reason: `r${i}`, xp: 1, updated_at: 1, deleted: false }))
    await sync(db, userId, { since: 0, changes: { task_completions: many.slice(0, 300), xp_events: xp } })
    await sync(db, userId, { since: 0, changes: { task_completions: many.slice(300) } })

    const seen = new Set<string>()
    let since = 0
    for (let round = 0; round < 5; round++) {
      const page = await sync(db, userId, { since, changes: {} })
      for (const t of TABLE_NAMES) page.changes[t].forEach((x) => seen.add(x.id))
      since = page.cursor
      if (!page.has_more) break
    }
    expect(seen.size).toBe(many.length + xp.length)
  })

  it("never shows or overwrites another user's records", async () => {
    const { app, post } = await loggedIn()
    const other = await register(app, 'other@example.com')
    const theirs = task({ title: 'private' })
    await request(app).post('/sync').set('Authorization', `Bearer ${other.token}`).send({ since: 0, changes: { task_completions: [theirs] } })
    const mine = await post({ since: 0, changes: { task_completions: [{ ...theirs, title: 'hijack', updated_at: 9_999 }] } })
    expect(tasks(mine)).toEqual([])
    const check = await request(app).get('/sync?since=0').set('Authorization', `Bearer ${other.token}`)
    expect(check.body.changes.task_completions[0].title).toBe('private')
  })

  it('pulls a far-future timestamp back to server time', async () => {
    const { db, userId } = await loggedIn()
    const now = 10_000_000
    const res = await sync(db, userId, { since: 0, changes: { task_completions: [task({ updated_at: now * 10 })] } }, now)
    expect(res.changes.task_completions[0].updated_at).toBe(now)
  })

  it('rejects broken input and unknown tables', async () => {
    const { post } = await loggedIn()
    expect((await post({ since: 0, changes: { task_completions: [{ id: 'nope' }] } })).status).toBe(400)
    expect((await post({ since: -1 })).status).toBe(400)
    expect((await post({ since: 0, changes: { todo_items: [] } })).status).toBe(400)
    expect((await post({ since: 0, changes: { lock_events: [{ id: crypto.randomUUID(), date: '2026-10-18', type: 'hack', at: 1, detail: '', updated_at: 1, deleted: false }] } })).status).toBe(400)
  })
})
