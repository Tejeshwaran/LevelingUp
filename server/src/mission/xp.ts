// XP, levels and streaks, counted from the ticked tasks. Pure rules, no database.
// The phone and the PC use the same rules; shared/test-vectors/xp.json keeps them equal.
// XP comes from the tasks (not from separate records), so two devices with the same tasks always show the same numbers.
import { addDays, RULES } from '../shared.js'
import { missingRequired, REQUIRED_KINDS } from './mission.js'

type TaskState = { kind: string; required: boolean; done: boolean; deleted: boolean }

/** 10 XP per ticked required task, +50 when all 5 are done. Your own tasks give no XP. */
export function dayXp(tasks: TaskState[]): number {
  const missing = missingRequired(tasks as never).length
  const done = REQUIRED_KINDS.length - missing
  return done * RULES.xp_per_required_task + (missing === 0 ? RULES.xp_mission_bonus : 0)
}

/** Level 1 starts at 0 XP. Going from level L to L+1 costs 100 × L XP. */
export function levelFor(total: number): { level: number; into: number; next: number } {
  let level = 1
  let start = 0
  while (total >= start + RULES.xp_level_step * level) {
    start += RULES.xp_level_step * level
    level++
  }
  return { level, into: total - start, next: RULES.xp_level_step * level }
}

/**
 * Days in a row with a complete mission. Today counts once it is complete; until then, yesterday's streak shows.
 * Best = the longest run ever. Days after today are ignored.
 */
export function streaks(completeDates: Iterable<string>, today: string): { current: number; best: number } {
  const days = new Set([...completeDates].filter((d) => d <= today))
  let current = 0
  for (let d = days.has(today) ? today : addDays(today, -1); days.has(d); d = addDays(d, -1)) current++
  let best = 0
  let run = 0
  let prev = ''
  for (const d of [...days].sort()) {
    run = prev && addDays(prev, 1) === d ? run + 1 : 1
    best = Math.max(best, run)
    prev = d
  }
  return { current, best }
}

export interface XpSummary {
  total: number
  todayXp: number
  level: number
  into: number
  next: number
  current: number
  best: number
}

/** Everything the screens show, from all task rows (any days). */
export function xpSummary(tasks: (TaskState & { date: string })[], today: string): XpSummary {
  const byDate = new Map<string, TaskState[]>()
  for (const t of tasks) {
    if (t.date > today) continue
    const list = byDate.get(t.date) ?? []
    list.push(t)
    byDate.set(t.date, list)
  }
  let total = 0
  const complete: string[] = []
  for (const [date, list] of byDate) {
    total += dayXp(list)
    if (missingRequired(list as never).length === 0) complete.push(date)
  }
  return { total, todayXp: dayXp(byDate.get(today) ?? []), ...levelFor(total), ...streaks(complete, today) }
}
