// The PC's rules, checked against the shared test vectors (the server and the phone check the same files).
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { SCENARIOS, TOPICS } from '@core/content'
import { missionDayId, taskId, vocabId, xpEventId } from '@core/ids'
import { DEFAULT_CREATED_AT, defaultMission, isMissionComplete, missingRequired } from '@core/mission'
import { finished, isCorrect, nextUserTurn, options, score, suggest, type Answer } from '@core/player'
import { firstDue, pickSession, review } from '@core/srs'
import type { TaskKind } from '@core/types'
import { addDays, weekStart } from '@core/dates'
import { dayXp, levelFor, streaks, xpSummary } from '@core/xp'

const vector = (name: string) => JSON.parse(readFileSync(new URL(`../../shared/test-vectors/${name}`, import.meta.url), 'utf8'))
/** One list of named cases from a vector file. */
type Case = { name: string } & Record<string, any>
const cases = (v: any, key: string) => v[key] as Case[]

describe('fixed ids (shared vectors)', () => {
  const v = vector('ids.json')
  it('mission days', () => v.mission_days.forEach((c: any) => expect(missionDayId(v.user_id, c.date)).toBe(c.id)))
  it('tasks', () => v.tasks.forEach((c: any) => expect(taskId(v.user_id, c.date, c.kind)).toBe(c.id)))
  it('xp events', () => v.xp_events.forEach((c: any) => expect(xpEventId(v.user_id, c.date, c.reason)).toBe(c.id)))
  it('words ignore case and extra spaces', () => v.vocabulary.forEach((c: any) => expect(vocabId(v.user_id, c.german)).toBe(c.id)))
})

describe('mission completion (shared vectors)', () => {
  const v = vector('mission-complete.json')
  it.each(cases(v, 'cases'))('$name', (c) => {
    const tasks = c.tasks.map(([kind, required, done, deleted]: [TaskKind, boolean, boolean, boolean?]) => ({ kind, required, done, deleted: deleted ?? false }))
    expect(isMissionComplete(tasks)).toBe(c.complete)
    expect(missingRequired(tasks)).toEqual(c.missing)
  })

  it('the default mission has the 5 required tasks with the oldest time', () => {
    const { day, tasks } = defaultMission('u1', '2026-10-19')
    expect(tasks.map((t) => t.kind)).toEqual(['qr', 'water', 'german', 'vocab', 'productive'])
    expect([day, ...tasks].every((r) => r.updated_at === DEFAULT_CREATED_AT)).toBe(true)
  })
})

describe('spaced repetition (shared vectors)', () => {
  const v = vector('srs.json')
  it.each(cases(v, 'new_word'))('$name', (c) => expect(firstDue(c.today)).toBe(c.due))
  it.each(cases(v, 'review'))('$name', (c) => expect(review(c.stage, c.correct, c.today)).toEqual({ stage: c.stage_after, due_date: c.due }))
  it.each(cases(v, 'session'))('$name', (c) => {
    const words = c.words.map(([id, due_date, created_at, deleted]: [string, string, number, boolean]) => ({ id, due_date, created_at, deleted }))
    expect(pickSession(words, c.today, c.max).map((w) => w.id)).toEqual(c.picked)
  })
})

describe('XP, levels and streaks (shared vectors)', () => {
  const v = vector('xp.json')
  type Raw = [TaskKind, boolean, boolean, boolean?]
  const tasks = (rows: Raw[], date = '2026-10-20') => rows.map(([kind, required, done, deleted]) => ({ kind, required, done, deleted: deleted ?? false, date }))
  it.each(cases(v, 'day_xp'))('$name', (c) => expect(dayXp(tasks(c.tasks))).toBe(c.xp))
  it.each(cases(v, 'levels').map((c): Case => ({ ...c, name: `${c.total} XP` })))('$name', (c) => expect(levelFor(c.total)).toEqual({ level: c.level, into: c.into, next: c.next }))
  it.each(cases(v, 'streaks'))('$name', (c) => expect(streaks(c.complete, c.today)).toEqual({ current: c.current, best: c.best }))
  it.each(cases(v, 'summary'))('$name', (c) => {
    const all = Object.entries(c.days as Record<string, Raw[]>).flatMap(([date, rows]) => tasks(rows, date))
    expect(xpSummary(all, c.today)).toEqual({ total: c.total, todayXp: c.today_xp, level: c.level, into: c.into, next: c.next, current: c.current, best: c.best })
  })
})

describe('scenario player', () => {
  it('loads all 30 scenarios and the 10 topics', () => {
    expect(SCENARIOS).toHaveLength(30)
    expect(TOPICS).toHaveLength(10)
    for (const s of SCENARIOS) {
      for (const t of s.turns.filter((t) => t.type === 'user')) {
        expect(t.correct).toBeTruthy()
        expect(t.wrong).toHaveLength(2)
      }
    }
  })

  it('shuffles the three answers the same way every time, with the right one in different places', () => {
    const s = SCENARIOS[0]
    const i = nextUserTurn(s, 0)
    const opts = options(s.id, i, s.turns[i])
    expect([...opts].sort()).toEqual([s.turns[i].correct!, ...s.turns[i].wrong!].sort())
    expect(options(s.id, i, s.turns[i])).toEqual(opts)
    const positions = new Set(SCENARIOS.flatMap((sc) => sc.turns.flatMap((t, idx) => (t.type === 'user' ? [options(sc.id, idx, t).indexOf(t.correct!)] : []))))
    expect([...positions].sort()).toEqual([0, 1, 2])
  })

  it('walks through every scenario and scores all-correct answers fully', () => {
    for (const s of SCENARIOS) {
      const answers: Record<number, Answer> = {}
      let i = nextUserTurn(s, 0)
      while (!finished(s, i)) {
        answers[i] = { chosen: s.turns[i].correct!, correct: isCorrect(s.turns[i], s.turns[i].correct!) }
        i = nextUserTurn(s, i + 1)
      }
      expect(score(answers)).toBe(s.turns.filter((t) => t.type === 'user').length)
    }
  })

  it('suggests an unfinished scenario at the level, with a new topic each day', () => {
    expect(suggest(SCENARIOS, new Set(), 'C1', '2026-10-20')!.level).toBe('C1')
    const topics = new Set(Array.from({ length: 10 }, (_, d) => suggest(SCENARIOS, new Set(), null, addDays('2026-10-20', d))!.topic))
    expect(topics.size).toBe(10)
    expect(suggest(SCENARIOS, new Set(SCENARIOS.map((s) => s.id)), null, '2026-10-20')).not.toBeNull()
  })
})

describe('dates', () => {
  it('finds the Monday of a week', () => {
    expect(weekStart('2026-10-19')).toBe('2026-10-19') // a Monday
    expect(weekStart('2026-10-25')).toBe('2026-10-19') // Sunday
    expect(weekStart('2026-10-27')).toBe('2026-10-26')
  })
})
