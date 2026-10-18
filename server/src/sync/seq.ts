// The global sync counter. Every write to a synced table gets the next number, so devices
// can ask "what changed after number N?". Writers must run inside a transaction.
import { sql, type Kysely, type Transaction } from 'kysely'
import type { Database } from '../db/schema.js'

/** Take the counter's row lock (a no-op write). Without it, a pull could see seq 6
 * while seq 5 is still uncommitted, and then skip seq 5 forever. */
export async function lockCounter(tx: Transaction<Database>): Promise<void> {
  await tx.updateTable('sync_state').set({ seq: sql`seq` }).where('id', '=', 1).execute()
}

export async function nextSeq(tx: Transaction<Database>): Promise<number> {
  const row = await tx
    .updateTable('sync_state')
    .set({ seq: sql`seq + 1` })
    .where('id', '=', 1)
    .returning('seq')
    .executeTakeFirstOrThrow()
  return row.seq
}

export async function currentSeq(tx: Transaction<Database>): Promise<number> {
  return (await tx.selectFrom('sync_state').select('seq').where('id', '=', 1).executeTakeFirstOrThrow()).seq
}

/** Run a server-side write (agent tools, ticking a task) with the counter held. */
export function syncedWrite<T>(db: Kysely<Database>, fn: (tx: Transaction<Database>) => Promise<T>): Promise<T> {
  return db.transaction().execute(async (tx) => {
    await lockCounter(tx)
    return fn(tx)
  })
}
