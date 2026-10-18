// Default morning to-dos (from /shared/default-todos.json) and the server-side "tick the German task".
import type { Transaction } from 'kysely'
import { v5 as uuidv5 } from 'uuid'
import type { Database } from '../db/schema.js'
import type { TodoRecord } from '../sync/records.js'
import { todoToRow } from '../sync/records.js'
import { nextSeq } from '../sync/seq.js'
import { DEFAULT_TODOS } from '../shared.js'

/** Same user + day + kind always gives the same id, on every device. */
export function defaultTodoId(userId: string, date: string, kind: string): string {
  return uuidv5(`${userId}/${date}/${kind}`, DEFAULT_TODOS.id_namespace)
}

/**
 * Default items get the oldest possible time (1 ms after 1970), not "now".
 * So a device that makes today's list late can never overwrite a tick from another device.
 */
export const DEFAULT_CREATED_AT = 1

export function defaultTodos(userId: string, date: string): TodoRecord[] {
  return DEFAULT_TODOS.items.map((d) => ({
    id: defaultTodoId(userId, date, d.kind),
    date,
    kind: d.kind,
    title: d.title,
    done: false,
    done_at: null,
    sort_order: d.sort_order,
    updated_at: DEFAULT_CREATED_AT,
    deleted: false,
  }))
}

/**
 * Ticks one default task for a day (used for the German task when a session has enough exchanges).
 * Creates the day's default list first if no device has made it yet. Returns false if it was already done.
 * Must run inside syncedWrite (counter held).
 */
export async function tickDefaultTask(
  tx: Transaction<Database>,
  userId: string,
  date: string,
  kind: 'german' | 'vocab',
  now: number,
): Promise<boolean> {
  const id = defaultTodoId(userId, date, kind)
  const stored = await tx.selectFrom('todo_items').selectAll().where('id', '=', id).executeTakeFirst()
  if (stored?.done === 1 && stored.deleted === 0) return false
  if (!stored) {
    for (const t of defaultTodos(userId, date)) {
      if (t.kind === kind) continue
      const exists = await tx.selectFrom('todo_items').select('id').where('id', '=', t.id).executeTakeFirst()
      if (!exists) await tx.insertInto('todo_items').values(todoToRow(t, userId, await nextSeq(tx))).execute()
    }
  }
  const base = defaultTodos(userId, date).find((t) => t.kind === kind)!
  const row = todoToRow({ ...base, done: true, done_at: now, updated_at: now }, userId, await nextSeq(tx))
  if (stored) await tx.updateTable('todo_items').set(row).where('id', '=', id).execute()
  else await tx.insertInto('todo_items').values(row).execute()
  return true
}
