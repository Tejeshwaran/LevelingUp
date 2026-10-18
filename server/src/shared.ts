// Loads the JSON files in /shared (rules, mission, content) once at start-up.
import { readFileSync } from 'node:fs'

export const sharedPath = (name: string) => new URL(`../../shared/${name}`, import.meta.url)
const read = (name: string) => readFileSync(sharedPath(name), 'utf8')

export type TaskKind = 'qr' | 'water' | 'german' | 'vocab' | 'productive' | 'custom'
export type ProductiveKind = 'job_application' | 'portfolio' | 'project' | 'freelance'

export const RULES = JSON.parse(read('rules.json')) as {
  srs_intervals_days: number[]
  review_session_max: number
  xp_per_required_task: number
  xp_mission_bonus: number
  xp_level_step: number
  emergency_exits_per_day: number
  default_wake_time: string
  default_min_unlock_time: string
}

export const MISSION = JSON.parse(read('mission.json')) as {
  id_namespace: string
  tasks: { kind: Exclude<TaskKind, 'custom'>; title: string; required: boolean; sort_order: number }[]
  productive_kinds: { kind: ProductiveKind; title: string }[]
}

const DAY_MS = 24 * 60 * 60 * 1000

/** YYYY-MM-DD plus some days. */
export function addDays(date: string, days: number): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) + days * DAY_MS).toISOString().slice(0, 10)
}
