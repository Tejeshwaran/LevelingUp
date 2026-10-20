// The local cache: every synced record, plus a "dirty" mark for changes made on this PC and not yet on the server.
// The app uses SQLite (sqlite-store.ts); tests use the in-memory version below. Both behave the same.
import type { TableName, Tables } from '@core/types'

export interface Store {
  get<T extends TableName>(table: T, id: string): Tables[T] | undefined
  all<T extends TableName>(table: T): Tables[T][]
  /** Records whose "date" field is this day. */
  byDate<T extends TableName>(table: T, date: string): Tables[T][]
  dirty<T extends TableName>(table: T): Tables[T][]
  /** dirty = true: changed here, must go to the server. dirty = false: came from the server. */
  put<T extends TableName>(table: T, records: Tables[T][], dirty: boolean): void
  countDirty(): number
  tx<R>(fn: () => R): R
  clear(): void
}

type Entry = { record: unknown; dirty: boolean }

export class MemoryStore implements Store {
  private tables = new Map<TableName, Map<string, Entry>>()

  private table(t: TableName) {
    let m = this.tables.get(t)
    if (!m) this.tables.set(t, (m = new Map()))
    return m
  }

  get<T extends TableName>(table: T, id: string) {
    return this.table(table).get(id)?.record as Tables[T] | undefined
  }

  all<T extends TableName>(table: T) {
    return [...this.table(table).values()].map((e) => e.record as Tables[T])
  }

  byDate<T extends TableName>(table: T, date: string) {
    return this.all(table).filter((r) => (r as { date?: string }).date === date)
  }

  dirty<T extends TableName>(table: T) {
    return [...this.table(table).values()].filter((e) => e.dirty).map((e) => e.record as Tables[T])
  }

  put<T extends TableName>(table: T, records: Tables[T][], dirty: boolean) {
    for (const r of records) this.table(table).set(r.id, { record: structuredClone(r), dirty })
  }

  countDirty() {
    let n = 0
    for (const m of this.tables.values()) for (const e of m.values()) if (e.dirty) n++
    return n
  }

  tx<R>(fn: () => R): R {
    return fn()
  }

  clear() {
    this.tables.clear()
  }
}
