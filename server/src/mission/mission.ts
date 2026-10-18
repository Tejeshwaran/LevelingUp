// Morning mission rules with no database code: fixed ids, the default list, and "is the mission complete?".
// The Android and Windows apps implement the same rules; shared test vectors keep them equal.
import { v5 as uuidv5 } from 'uuid'
import { MISSION, type TaskKind } from '../shared.js'
import type { WireRecord } from '../sync/records.js'

const ns = MISSION.id_namespace

/** Same user + day always gives the same ids on every device, so offline copies merge. */
export const missionDayId = (userId: string, date: string) => uuidv5(`${userId}/${date}/day`, ns)
export const taskId = (userId: string, date: string, kind: TaskKind) => uuidv5(`${userId}/${date}/${kind}`, ns)
export const xpEventId = (userId: string, date: string, reason: string) => uuidv5(`${userId}/${date}/xp:${reason}`, ns)
export const vocabId = (userId: string, german: string) => uuidv5(`${userId}/word:${normalizeGerman(german)}`, ns)

/** "  Der   Feierabend " and "der Feierabend" are the same word. */
export function normalizeGerman(s: string): string {
  return s.normalize('NFC').trim().replace(/\s+/g, ' ').toLowerCase()
}

/**
 * New default records get the oldest possible time (1 ms after 1970), not "now".
 * So a device that makes the day's list late can never overwrite a tick from another device.
 */
export const DEFAULT_CREATED_AT = 1

export const REQUIRED_KINDS = MISSION.tasks.filter((t) => t.required).map((t) => t.kind)

export function defaultMission(userId: string, date: string) {
  const day: WireRecord<'mission_days'> = {
    id: missionDayId(userId, date), date, productive_kind: null, completed_at: null,
    updated_at: DEFAULT_CREATED_AT, deleted: false,
  }
  const tasks: WireRecord<'task_completions'>[] = MISSION.tasks.map((t) => ({
    id: taskId(userId, date, t.kind), date, kind: t.kind, title: t.title, required: t.required,
    done: false, done_at: null, sort_order: t.sort_order, updated_at: DEFAULT_CREATED_AT, deleted: false,
  }))
  return { day, tasks }
}

type TaskState = Pick<WireRecord<'task_completions'>, 'kind' | 'required' | 'done' | 'deleted'>

/** Required kinds that are not ticked yet. Custom tasks never count. */
export function missingRequired(tasks: TaskState[]): TaskKind[] {
  return REQUIRED_KINDS.filter((k) => !tasks.some((t) => t.kind === k && t.required && t.done && !t.deleted))
}

/** The mission is complete when every required task (1–5) is ticked. */
export const isMissionComplete = (tasks: TaskState[]) => missingRequired(tasks).length === 0
