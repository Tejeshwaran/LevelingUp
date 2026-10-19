// Spaced repetition rules, checked against the shared test vectors (the apps check the same file).
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { firstDue, pickSession, review } from '../src/vocab/srs.js'

const v = JSON.parse(readFileSync(new URL('../../shared/test-vectors/srs.json', import.meta.url), 'utf8'))

describe('spaced repetition (shared vectors)', () => {
  it.each(v.new_word)('$name', (c: any) => expect(firstDue(c.today)).toBe(c.due))

  it.each(v.review)('$name', (c: any) => expect(review(c.stage, c.correct, c.today)).toEqual({ stage: c.stage_after, due_date: c.due }))

  it.each(v.session)('$name', (c: any) => {
    const words = c.words.map(([id, due_date, created_at, deleted]: [string, string, number, boolean]) => ({ id, due_date, created_at, deleted }))
    expect(pickSession(words, c.today, c.max).map((w) => w.id)).toEqual(c.picked)
  })
})
