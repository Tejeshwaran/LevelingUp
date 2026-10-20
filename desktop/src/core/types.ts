// The seven synced tables, in the same JSON shape the server sends and receives (see server/src/sync/records.ts).
export type TaskKind = 'qr' | 'water' | 'german' | 'vocab' | 'productive' | 'custom'
export type ProductiveKind = 'job_application' | 'portfolio' | 'project' | 'freelance'

interface Base {
  id: string
  updated_at: number
  deleted: boolean
}

export interface MissionDay extends Base {
  date: string
  productive_kind: ProductiveKind | null
  completed_at: number | null
}

export interface Task extends Base {
  date: string
  kind: TaskKind
  title: string
  required: boolean
  done: boolean
  done_at: number | null
  sort_order: number
}

export interface ScenarioProgress extends Base {
  scenario_id: string
  pack_version: number
  date: string
  started_at: number
  finished_at: number | null
  correct: number
  total: number
}

export interface Vocab extends Base {
  german: string
  english: string
  example: string
  stage: number
  due_date: string
  last_reviewed_at: number | null
  source_scenario_id: string | null
  created_at: number
}

export interface ReviewLog extends Base {
  vocab_id: string
  date: string
  reviewed_at: number
  correct: boolean
}

export interface LockEvent extends Base {
  date: string
  type: 'lock_on' | 'alarm_stopped' | 'unlocked' | 'emergency_exit'
  at: number
  detail: string
}

export interface XpEvent extends Base {
  date: string
  reason: string
  xp: number
}

export interface Tables {
  mission_days: MissionDay
  task_completions: Task
  scenario_progress: ScenarioProgress
  vocabulary_items: Vocab
  review_logs: ReviewLog
  lock_events: LockEvent
  xp_events: XpEvent
}

export type TableName = keyof Tables

export const TABLE_NAMES: TableName[] = [
  'mission_days', 'task_completions', 'scenario_progress', 'vocabulary_items', 'review_logs', 'lock_events', 'xp_events',
]
