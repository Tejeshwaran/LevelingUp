// Scenario player rules with no UI code: option order, walking through the turns, score, the next suggestion.
// Same behaviour as the phone's PlayerRules (the option order may differ between phone and PC; that is fine).
import type { Scenario, Turn } from './content'
import { epochDay } from './dates'

/** How a user turn was answered. Only the first answer counts for the score. */
export interface Answer {
  chosen: string
  correct: boolean
}

/** A small seeded random generator (mulberry32), so the shuffle is the same every time. */
function seeded(text: string): () => number {
  let h = 2166136261
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 16777619)
  let a = h >>> 0
  return () => {
    a = (a + 0x6d2b79f5) >>> 0
    let t = a
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

/** The three options of a user turn, shuffled the same way every time for this scenario and turn. */
export function options(scenarioId: string, index: number, turn: Turn): string[] {
  const all = [...(turn.correct ? [turn.correct] : []), ...(turn.wrong ?? [])]
  const rnd = seeded(`${scenarioId}#${index}`)
  for (let i = all.length - 1; i > 0; i--) {
    const j = Math.floor(rnd() * (i + 1))
    ;[all[i], all[j]] = [all[j], all[i]]
  }
  return all
}

export const isCorrect = (turn: Turn, chosen: string) => turn.correct?.trim() === chosen.trim()

/** From `from`, skips over partner lines and returns the index of the next user turn (or the end). */
export function nextUserTurn(s: Scenario, from: number): number {
  let i = from
  while (i < s.turns.length && s.turns[i].type !== 'user') i++
  return i
}

/** Partner lines that become visible when moving from `from` to the next user turn. */
export function partnerLinesBetween(s: Scenario, from: number): number[] {
  const out: number[] = []
  for (let i = from; i < nextUserTurn(s, from); i++) out.push(i)
  return out
}

export const score = (answers: Record<number, Answer>) => Object.values(answers).filter((a) => a.correct).length

export const finished = (s: Scenario, index: number) => index >= s.turns.length

/**
 * Which scenario to suggest: one you haven't finished, at the chosen level (null = any).
 * The topic rotates with the date, so you don't get the same kind of scene every day.
 * When everything is done, it starts over.
 */
export function suggest(all: Scenario[], finishedIds: Set<string>, level: string | null, date: string): Scenario | null {
  const pool = all.filter((s) => level === null || s.level === level)
  if (pool.length === 0) return null
  const unfinished = pool.filter((s) => !finishedIds.has(s.id))
  const fresh = unfinished.length > 0 ? unfinished : pool
  const topics = [...new Set(fresh.map((s) => s.topic))].sort()
  const n = topics.length
  const topic = topics[((epochDay(date) % n) + n) % n]
  return fresh.filter((s) => s.topic === topic).sort((a, b) => (a.id < b.id ? -1 : 1))[0] ?? null
}
