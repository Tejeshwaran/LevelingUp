// Spaced repetition for the word deck: when a word is due next, and which words go into one review session.
// Pure rules, no database. The Android and Windows apps use the same rules; shared/test-vectors/srs.json keeps them equal.
import { addDays, RULES } from '../shared.js'

const INTERVALS = RULES.srs_intervals_days
const LAST = INTERVALS.length - 1

/** A new word is first due after the first interval (tomorrow). */
export const firstDue = (today: string) => addDays(today, INTERVALS[0])

/** Knew it: one step up (the last step stays). Missed it: back to the first step. The date counts from the review day. */
export function review(stage: number, correct: boolean, today: string): { stage: number; due_date: string } {
  const current = Math.min(Math.max(stage, 0), LAST)
  const next = correct ? Math.min(current + 1, LAST) : 0
  return { stage: next, due_date: addDays(today, INTERVALS[next]) }
}

type DeckWord = { id: string; due_date: string; created_at: number; deleted: boolean }

const cmp = (a: string, b: string) => (a < b ? -1 : a > b ? 1 : 0)

/** One session: words due today or earlier, oldest due first, at most `max`. The rest stay due. */
export function pickSession<T extends DeckWord>(words: T[], today: string, max = RULES.review_session_max): T[] {
  return words
    .filter((w) => !w.deleted && w.due_date <= today)
    .sort((a, b) => cmp(a.due_date, b.due_date) || a.created_at - b.created_at || cmp(a.id, b.id))
    .slice(0, max)
}
