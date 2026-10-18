// Applies a device's changes and returns everything the device has not seen yet, for all synced tables.
// All of it runs in one transaction that holds the sync counter, so two syncs never interleave.
import type { Kysely, Transaction } from 'kysely'
import type { Database } from '../db/schema.js'
import { clampTime, incomingWins } from './merge.js'
import { fromRow, TABLE_NAMES, toRow, type TableName, type WireRecord } from './records.js'
import { currentSeq, lockCounter, nextSeq } from './seq.js'

export const PAGE_SIZE = 500

export interface SyncInput {
  since: number
  changes: { [T in TableName]?: WireRecord<T>[] }
}

export interface SyncOutput {
  changes: { [T in TableName]: (WireRecord<T> & { server_seq: number })[] }
  /** Send this back as "since" next time. */
  cursor: number
  /** True when there are more changes: call sync again straight away. */
  has_more: boolean
}

type AnyRow = { id: string; user_id: string; updated_at: number; server_seq: number }

/** Push one table with last-write-wins. Returns stored rows that beat the device's copy. */
async function push(tx: Transaction<Database>, table: TableName, records: { id: string; updated_at: number }[], userId: string, now: number) {
  const t = tx as unknown as Transaction<Record<string, AnyRow>>
  const losers: AnyRow[] = []
  for (const raw of records) {
    const incoming = { ...raw, updated_at: clampTime(raw.updated_at, now) }
    const stored = await t.selectFrom(table).selectAll().where('id', '=', incoming.id).executeTakeFirst()
    if (stored && stored.user_id !== userId) continue // someone else's id: ignore
    if (incomingWins(stored, incoming)) {
      const row = toRow(table, incoming as never, userId, await nextSeq(tx))
      if (stored) await t.updateTable(table).set(row as never).where('id', '=', incoming.id).execute()
      else await t.insertInto(table).values(row as never).execute()
    } else if (stored) {
      losers.push(stored) // device lost: give it the winning version
    }
  }
  return losers
}

export async function sync(db: Kysely<Database>, userId: string, input: SyncInput, now = Date.now()): Promise<SyncOutput> {
  return db.transaction().execute(async (tx) => {
    await lockCounter(tx)
    const t = tx as unknown as Transaction<Record<string, AnyRow>>

    const out = Object.fromEntries(TABLE_NAMES.map((n) => [n, new Map<string, unknown>()])) as Record<TableName, Map<string, unknown>>
    for (const table of TABLE_NAMES) {
      const losers = await push(tx, table, input.changes[table] ?? [], userId, now)
      for (const row of losers) out[table].set(row.id, fromRow(table, row as never))
    }

    // Pull each table after the cursor, then cut the combined list at PAGE_SIZE by seq.
    const pulled: { table: TableName; row: AnyRow }[] = []
    for (const table of TABLE_NAMES) {
      const rows = await t.selectFrom(table).selectAll()
        .where('user_id', '=', userId).where('server_seq', '>', input.since)
        .orderBy('server_seq').limit(PAGE_SIZE + 1).execute()
      for (const row of rows) pulled.push({ table, row })
    }
    pulled.sort((a, b) => a.row.server_seq - b.row.server_seq)
    const hasMore = pulled.length > PAGE_SIZE
    const page = pulled.slice(0, PAGE_SIZE)
    for (const { table, row } of page) out[table].set(row.id, fromRow(table, row as never))

    const cursor = hasMore ? page[page.length - 1].row.server_seq : Math.max(input.since, await currentSeq(tx))
    const changes = Object.fromEntries(TABLE_NAMES.map((n) => [n, [...out[n].values()]])) as SyncOutput['changes']
    return { changes, cursor, has_more: hasMore }
  })
}
