// Tests for mission rules: fixed ids and "is the mission complete?", both checked against shared test vectors.
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import {
  defaultMission, isMissionComplete, missingRequired, missionDayId, REQUIRED_KINDS, taskId, vocabId, xpEventId,
  DEFAULT_CREATED_AT,
} from '../src/mission/mission.js'
import type { TaskKind } from '../src/shared.js'

const vector = (name: string) => JSON.parse(readFileSync(new URL(`../../shared/test-vectors/${name}`, import.meta.url), 'utf8'))

describe('fixed ids (shared vectors)', () => {
  const v = vector('ids.json')
  it('mission days', () => v.mission_days.forEach((c: any) => expect(missionDayId(v.user_id, c.date)).toBe(c.id)))
  it('tasks', () => v.tasks.forEach((c: any) => expect(taskId(v.user_id, c.date, c.kind)).toBe(c.id)))
  it('xp events', () => v.xp_events.forEach((c: any) => expect(xpEventId(v.user_id, c.date, c.reason)).toBe(c.id)))
  it('vocabulary ignores case and extra spaces', () => v.vocabulary.forEach((c: any) => expect(vocabId(v.user_id, c.german)).toBe(c.id)))
})

describe('mission completion (shared vectors)', () => {
  const v = vector('mission-complete.json')
  it.each(v.cases)('$name', (c: any) => {
    const tasks = c.tasks.map(([kind, required, done, deleted]: [TaskKind, boolean, boolean, boolean?]) => ({ kind, required, done, deleted: deleted ?? false }))
    expect(isMissionComplete(tasks)).toBe(c.complete)
    expect(missingRequired(tasks)).toEqual(c.missing)
  })
})

describe('default mission', () => {
  it('has the 5 required tasks in order, none done, with the oldest timestamp', () => {
    const { day, tasks } = defaultMission('u1', '2026-10-18')
    expect(tasks.map((t) => t.kind)).toEqual(['qr', 'water', 'german', 'vocab', 'productive'])
    expect(tasks.every((t) => t.required && !t.done && t.updated_at === DEFAULT_CREATED_AT)).toBe(true)
    expect(day).toMatchObject({ date: '2026-10-18', productive_kind: null, completed_at: null })
    expect(REQUIRED_KINDS).toEqual(['qr', 'water', 'german', 'vocab', 'productive'])
  })

  it('a new day gets new ids, so yesterday’s ticks do not carry over', () => {
    const today = defaultMission('u1', '2026-10-18').tasks.map((t) => t.id)
    const tomorrow = defaultMission('u1', '2026-10-19').tasks.map((t) => t.id)
    expect(today.some((id) => tomorrow.includes(id))).toBe(false)
  })
})
