// What a synced to-do looks like on the wire (JSON), and conversion to and from database rows.
import { z } from 'zod'
import type { TodoItemsTable } from '../db/schema.js'

export const TodoRecord = z.object({
  id: z.uuid(),
  date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
  kind: z.enum(['water', 'german', 'vocab', 'custom']),
  title: z.string().min(1).max(500),
  done: z.boolean(),
  done_at: z.number().int().nullable(),
  sort_order: z.number().int(),
  updated_at: z.number().int().positive(),
  deleted: z.boolean(),
})
export type TodoRecord = z.infer<typeof TodoRecord>

export function todoToRow(r: TodoRecord, userId: string, seq: number): TodoItemsTable {
  return { ...r, user_id: userId, done: r.done ? 1 : 0, deleted: r.deleted ? 1 : 0, server_seq: seq }
}

export function rowToTodo(row: TodoItemsTable): TodoRecord & { server_seq: number } {
  return {
    id: row.id,
    date: row.date,
    kind: row.kind,
    title: row.title,
    done: row.done === 1,
    done_at: row.done_at,
    sort_order: row.sort_order,
    updated_at: row.updated_at,
    deleted: row.deleted === 1,
    server_seq: row.server_seq,
  }
}
