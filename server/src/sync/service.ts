// Applies a device's changes and returns everything the device has not seen yet, for all synced tables.
// All of it runs in one transaction that holds the sync counter, so two syncs never interleave.
import type { Kysely, Transaction } from 'kysely'
import type { Database } from '../db/schema.js'
import { clampTime, incomingWins } from './merge.js'
import {
  rowToConversation, rowToMessage, rowToTodo, rowToVocab, todoToRow, vocabToRow,
  type TodoRecord, type VocabRecord,
} from './records.js'
import { currentSeq, lockCounter, nextSeq } from './seq.js'

export const PAGE_SIZE = 500

export interface SyncInput {
  since: number
  changes: { todo_items?: TodoRecord[]; vocabulary_items?: VocabRecord[] }
}

type Out = {
  todo_items: ReturnType<typeof rowToTodo>[]
  vocabulary_items: ReturnType<typeof rowToVocab>[]
  conversations: ReturnType<typeof rowToConversation>[]
  messages: ReturnType<typeof rowToMessage>[]
}

export interface SyncOutput {
  changes: Out
  /** Send this back as "since" next time. */
  cursor: number
  /** True when there are more changes: call sync again straight away. */
  has_more: boolean
}

/** Push one device table with last-write-wins. Returns stored rows that beat the device's copy. */
async function push<R extends { id: string; updated_at: number }, Row extends { user_id: string; updated_at: number }>(
  tx: Transaction<Database>,
  table: 'todo_items' | 'vocabulary_items',
  records: R[],
  userId: string,
  now: number,
  toRow: (r: R, userId: string, seq: number) => Row,
): Promise<Row[]> {
  const losers: Row[] = []
  for (const raw of records) {
    const incoming = { ...raw, updated_at: clampTime(raw.updated_at, now) }
    const stored = (await tx.selectFrom(table).selectAll().where('id', '=', incoming.id).executeTakeFirst()) as Row | undefined
    if (stored && stored.user_id !== userId) continue // someone else's id: ignore
    if (incomingWins(stored, incoming)) {
      const row = toRow(incoming, userId, await nextSeq(tx))
      if (stored) await tx.updateTable(table).set(row as never).where('id', '=', incoming.id).execute()
      else await tx.insertInto(table).values(row as never).execute()
    } else if (stored) {
      losers.push(stored) // device lost: give it the winning version
    }
  }
  return losers
}

export async function sync(db: Kysely<Database>, userId: string, input: SyncInput, now = Date.now()): Promise<SyncOutput> {
  return db.transaction().execute(async (tx) => {
    await lockCounter(tx)

    const lostTodos = await push(tx, 'todo_items', input.changes.todo_items ?? [], userId, now, todoToRow)
    const lostVocab = await push(tx, 'vocabulary_items', input.changes.vocabulary_items ?? [], userId, now, vocabToRow)

    // Pull each table after the cursor, then cut the combined list at PAGE_SIZE by seq.
    const pull = <T extends 'todo_items' | 'vocabulary_items' | 'conversations' | 'messages'>(table: T) =>
      tx.selectFrom(table as 'todo_items').selectAll()
        .where('user_id', '=', userId).where('server_seq', '>', input.since)
        .orderBy('server_seq').limit(PAGE_SIZE + 1).execute()
    const [todos, vocab, convs, msgs] = await Promise.all([
      pull('todo_items'), pull('vocabulary_items'), pull('conversations'), pull('messages'),
    ])
    const tagged = [
      ...todos.map((r) => ({ t: 'todo_items' as const, r })),
      ...vocab.map((r) => ({ t: 'vocabulary_items' as const, r })),
      ...convs.map((r) => ({ t: 'conversations' as const, r })),
      ...msgs.map((r) => ({ t: 'messages' as const, r })),
    ].sort((a, b) => a.r.server_seq - b.r.server_seq)
    const hasMore = tagged.length > PAGE_SIZE
    const page = tagged.slice(0, PAGE_SIZE)

    const out = {
      todo_items: new Map<string, ReturnType<typeof rowToTodo>>(),
      vocabulary_items: new Map<string, ReturnType<typeof rowToVocab>>(),
      conversations: new Map<string, ReturnType<typeof rowToConversation>>(),
      messages: new Map<string, ReturnType<typeof rowToMessage>>(),
    }
    for (const row of lostTodos) out.todo_items.set(row.id, rowToTodo(row))
    for (const row of lostVocab) out.vocabulary_items.set(row.id, rowToVocab(row))
    for (const { t, r } of page) {
      if (t === 'todo_items') out.todo_items.set(r.id, rowToTodo(r))
      else if (t === 'vocabulary_items') out.vocabulary_items.set(r.id, rowToVocab(r as never))
      else if (t === 'conversations') out.conversations.set(r.id, rowToConversation(r as never))
      else out.messages.set(r.id, rowToMessage(r as never))
    }

    const cursor = hasMore ? page[page.length - 1].r.server_seq : Math.max(input.since, await currentSeq(tx))
    return {
      changes: {
        todo_items: [...out.todo_items.values()],
        vocabulary_items: [...out.vocabulary_items.values()],
        conversations: [...out.conversations.values()],
        messages: [...out.messages.values()],
      },
      cursor,
      has_more: hasMore,
    }
  })
}
