// What each synced record looks like on the wire (JSON), and conversion to and from database rows.
// One registry entry per table; the sync engine loops over them.
import { z } from 'zod'
import type { Database } from '../db/schema.js'

const Day = z.string().regex(/^\d{4}-\d{2}-\d{2}$/)
const Ms = z.number().int()
const base = {
  id: z.uuid(),
  updated_at: Ms.positive(),
  deleted: z.boolean(),
}

export const RECORDS = {
  mission_days: z.object({
    ...base,
    date: Day,
    productive_kind: z.enum(['job_application', 'portfolio', 'project', 'freelance']).nullable(),
    completed_at: Ms.nullable(),
  }),
  task_completions: z.object({
    ...base,
    date: Day,
    kind: z.enum(['qr', 'water', 'german', 'vocab', 'productive', 'custom']),
    title: z.string().min(1).max(500),
    required: z.boolean(),
    done: z.boolean(),
    done_at: Ms.nullable(),
    sort_order: z.number().int(),
  }),
  scenario_progress: z.object({
    ...base,
    scenario_id: z.string().min(1).max(64),
    pack_version: z.number().int().min(0),
    date: Day,
    started_at: Ms,
    finished_at: Ms.nullable(),
    correct: z.number().int().min(0),
    total: z.number().int().min(0),
  }),
  vocabulary_items: z.object({
    ...base,
    german: z.string().min(1).max(200),
    english: z.string().min(1).max(300),
    example: z.string().max(500),
    stage: z.number().int().min(0).max(10),
    due_date: Day,
    last_reviewed_at: Ms.nullable(),
    source_scenario_id: z.string().max(64).nullable(),
    created_at: Ms,
  }),
  review_logs: z.object({
    ...base,
    vocab_id: z.uuid(),
    date: Day,
    reviewed_at: Ms,
    correct: z.boolean(),
  }),
  lock_events: z.object({
    ...base,
    date: Day,
    type: z.enum(['lock_on', 'alarm_stopped', 'unlocked', 'emergency_exit']),
    at: Ms,
    detail: z.string().max(1000),
  }),
  xp_events: z.object({
    ...base,
    date: Day,
    reason: z.string().min(1).max(48),
    xp: z.number().int().min(-1000).max(1000),
  }),
} as const

export type TableName = keyof typeof RECORDS
export const TABLE_NAMES = Object.keys(RECORDS) as TableName[]
export type WireRecord<T extends TableName> = z.infer<(typeof RECORDS)[T]>
export type Row<T extends TableName> = Database[T]

/** Fields stored as 0/1 in the database but sent as true/false. */
const BOOLS: Record<TableName, string[]> = {
  mission_days: ['deleted'],
  task_completions: ['required', 'done', 'deleted'],
  scenario_progress: ['deleted'],
  vocabulary_items: ['deleted'],
  review_logs: ['correct', 'deleted'],
  lock_events: ['deleted'],
  xp_events: ['deleted'],
}

export function toRow<T extends TableName>(table: T, r: WireRecord<T>, userId: string, seq: number): Row<T> {
  const row: Record<string, unknown> = { ...r, user_id: userId, server_seq: seq }
  for (const f of BOOLS[table]) row[f] = row[f] ? 1 : 0
  return row as unknown as Row<T>
}

/** The wire shape plus server_seq. The user id is never sent back. */
export function fromRow<T extends TableName>(table: T, row: Row<T>): WireRecord<T> & { server_seq: number } {
  const { user_id: _u, ...rest } = row as unknown as Record<string, unknown>
  for (const f of BOOLS[table]) rest[f] = rest[f] === 1
  return rest as WireRecord<T> & { server_seq: number }
}
