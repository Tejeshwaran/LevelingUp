// XP, levels and streaks, checked against the shared test vectors (the apps check the same file).
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { dayXp, levelFor, streaks, xpSummary } from '../src/mission/xp.js'

const v = JSON.parse(readFileSync(new URL('../../shared/test-vectors/xp.json', import.meta.url), 'utf8'))
type Raw = [string, boolean, boolean, boolean?]
const tasks = (rows: Raw[], date = '2026-10-20') =>
  rows.map(([kind, required, done, deleted]) => ({ kind, required, done, deleted: deleted ?? false, date }))

describe('XP (shared vectors)', () => {
  it.each(v.day_xp)('$name', (c: any) => expect(dayXp(tasks(c.tasks))).toBe(c.xp))

  it.each(v.levels)('$total XP', (c: any) => expect(levelFor(c.total)).toEqual({ level: c.level, into: c.into, next: c.next }))

  it.each(v.streaks)('$name', (c: any) => expect(streaks(c.complete, c.today)).toEqual({ current: c.current, best: c.best }))

  it.each(v.summary)('$name', (c: any) => {
    const all = Object.entries(c.days as Record<string, Raw[]>).flatMap(([date, rows]) => tasks(rows, date))
    expect(xpSummary(all, c.today)).toEqual({
      total: c.total, todayXp: c.today_xp, level: c.level, into: c.into, next: c.next, current: c.current, best: c.best,
    })
  })
})
