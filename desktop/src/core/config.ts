// The shared JSON files (/shared), bundled into the app at build time. Same files the server and the phone use.
import missionJson from '@shared/mission.json'
import rulesJson from '@shared/rules.json'
import type { ProductiveKind, TaskKind } from './types'

export const RULES = rulesJson as {
  srs_intervals_days: number[]
  review_session_max: number
  xp_per_required_task: number
  xp_mission_bonus: number
  xp_level_step: number
  emergency_exits_per_day: number
  default_wake_time: string
  default_min_unlock_time: string
}

export const MISSION = missionJson as {
  id_namespace: string
  tasks: { kind: Exclude<TaskKind, 'custom'>; title: string; required: boolean; sort_order: number }[]
  productive_kinds: { kind: ProductiveKind; title: string }[]
}
