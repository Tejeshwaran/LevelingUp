// Morning mission rules with no database code. Same rules as the server and the phone; shared test vectors keep them equal.
import { MISSION } from './config'
import { missionDayId, taskId } from './ids'
import type { MissionDay, ProductiveKind, Task, TaskKind } from './types'

/**
 * New default records get the oldest possible time (1 ms after 1970), not "now".
 * So a device that makes the day's list late can never overwrite a tick from another device.
 */
export const DEFAULT_CREATED_AT = 1
export const MAX_TITLE = 500

export const REQUIRED_KINDS = MISSION.tasks.filter((t) => t.required).map((t) => t.kind)
export const PRODUCTIVE_KINDS = MISSION.productive_kinds

/** Ticked by an app when you do the thing (scan, finished scenario, finished review), not by clicking. */
export const AUTOMATIC: TaskKind[] = ['qr', 'german', 'vocab']

export function defaultMission(userId: string, date: string): { day: MissionDay; tasks: Task[] } {
  const day: MissionDay = {
    id: missionDayId(userId, date), date, productive_kind: null, completed_at: null, updated_at: DEFAULT_CREATED_AT, deleted: false,
  }
  const tasks: Task[] = MISSION.tasks.map((t) => ({
    id: taskId(userId, date, t.kind), date, kind: t.kind, title: t.title, required: t.required,
    done: false, done_at: null, sort_order: t.sort_order, updated_at: DEFAULT_CREATED_AT, deleted: false,
  }))
  return { day, tasks }
}

type TaskState = Pick<Task, 'kind' | 'required' | 'done' | 'deleted'>

/** Required kinds that are not ticked yet. Custom tasks never count. */
export function missingRequired(tasks: TaskState[]): TaskKind[] {
  return REQUIRED_KINDS.filter((k) => !tasks.some((t) => t.kind === k && t.required && t.done && !t.deleted))
}

export const isMissionComplete = (tasks: TaskState[]) => missingRequired(tasks).length === 0

export function setDone(task: Task, done: boolean, now: number): Task {
  return task.done === done ? task : { ...task, done, done_at: done ? now : null, updated_at: now }
}

/** Picking a productive kind renames the task; switching kinds unticks it. Null when nothing changes. */
export function chooseProductive(day: MissionDay, task: Task, kind: ProductiveKind, now: number): { day: MissionDay; task: Task } | null {
  const pick = PRODUCTIVE_KINDS.find((k) => k.kind === kind)
  if (!pick || day.productive_kind === kind) return null
  return {
    day: { ...day, productive_kind: kind, updated_at: now },
    task: { ...task, title: pick.title, done: false, done_at: null, updated_at: now },
  }
}

/** A task of your own, after everything else. Never required. Null if the title is blank. */
export function newCustom(title: string, date: string, existing: Task[], now: number, id: string): Task | null {
  const clean = title.trim().slice(0, MAX_TITLE)
  if (!clean) return null
  const sort = Math.max(-1, ...existing.map((t) => t.sort_order)) + 1
  return { id, date, kind: 'custom', title: clean, required: false, done: false, done_at: null, sort_order: sort, updated_at: now, deleted: false }
}

/** Only your own tasks can be deleted. */
export function deleteTask(task: Task, now: number): Task | null {
  return task.kind === 'custom' ? { ...task, deleted: true, updated_at: now } : null
}

export function visible(tasks: Task[]): Task[] {
  return tasks.filter((t) => !t.deleted).sort((a, b) => a.sort_order - b.sort_order || a.title.localeCompare(b.title))
}

/** Keeps day.completed_at in step with the tasks. Null when nothing changes. */
export function updateCompletion(day: MissionDay, tasks: Task[], now: number): MissionDay | null {
  const complete = isMissionComplete(tasks)
  if (complete && day.completed_at === null) return { ...day, completed_at: now, updated_at: now }
  if (!complete && day.completed_at !== null) return { ...day, completed_at: null, updated_at: now }
  return null
}
