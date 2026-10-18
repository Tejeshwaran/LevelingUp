// Applies a device's changes and returns everything the device has not seen yet.
// All of it runs in one transaction that holds the sync counter, so two syncs never interleave.
import { sql, type Kysely, type Transaction } from 'kysely'
import type { Database } from '../db/schema.js'
import { clampTime, incomingWins } from './merge.js'
import { rowToTodo, todoToRow, type TodoRecord } from './records.js'

export const PAGE_SIZE = 500

export interface SyncInput {
  since: number
  changes: { todo_items: TodoRecord[] }
}

export interface SyncOutput {
  changes: { todo_items: ReturnType<typeof rowToTodo>[] }
  /** Send this back as "since" next time. */
  cursor: number
  /** True when there are more changes: call sync again straight away. */
  has_more: boolean
}

async function nextSeq(tx: Transaction<Database>): Promise<number> {
  const row = await tx
    .updateTable('sync_state')
    .set({ seq: sql`seq + 1` })
    .where('id', '=', 1)
    .returning('seq')
    .executeTakeFirstOrThrow()
  return row.seq
}

export async function sync(db: Kysely<Database>, userId: string, input: SyncInput, now = Date.now()): Promise<SyncOutput> {
  return db.transaction().execute(async (tx) => {
    // Take the counter lock first (a no-op write). Without it, a pull could see seq 6
    // while seq 5 is still uncommitted, and then skip seq 5 forever.
    await tx.updateTable('sync_state').set({ seq: sql`seq` }).where('id', '=', 1).execute()

    const sendBack = new Map<string, ReturnType<typeof rowToTodo>>()

    for (const raw of input.changes.todo_items) {
      const incoming = { ...raw, updated_at: clampTime(raw.updated_at, now) }
      const stored = await tx.selectFrom('todo_items').selectAll().where('id', '=', incoming.id).executeTakeFirst()
      if (stored && stored.user_id !== userId) continue // someone else's id: ignore
      if (incomingWins(stored, incoming)) {
        const row = todoToRow(incoming, userId, await nextSeq(tx))
        if (stored) await tx.updateTable('todo_items').set(row).where('id', '=', row.id).execute()
        else await tx.insertInto('todo_items').values(row).execute()
      } else if (stored) {
        sendBack.set(stored.id, rowToTodo(stored)) // device lost: give it the winning version
      }
    }

    const pulled = await tx
      .selectFrom('todo_items')
      .selectAll()
      .where('user_id', '=', userId)
      .where('server_seq', '>', input.since)
      .orderBy('server_seq')
      .limit(PAGE_SIZE + 1)
      .execute()
    const hasMore = pulled.length > PAGE_SIZE
    const page = pulled.slice(0, PAGE_SIZE)
    for (const row of page) sendBack.set(row.id, rowToTodo(row))

    const counter = await tx.selectFrom('sync_state').select('seq').where('id', '=', 1).executeTakeFirstOrThrow()
    const cursor = hasMore ? page[page.length - 1].server_seq : Math.max(input.since, counter.seq)

    return { changes: { todo_items: [...sendBack.values()] }, cursor, has_more: hasMore }
  })
}
