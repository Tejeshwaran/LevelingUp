// The local cache in a SQLite file (Electron's built-in node:sqlite, so no extra native module).
// One table holds all records as JSON, with the columns the app looks things up by.
import { DatabaseSync } from 'node:sqlite'
import type { TableName, Tables } from '@core/types'
import type { Store } from './store'

type Row = { data: string }

export class SqliteStore implements Store {
  private db: DatabaseSync

  constructor(file: string) {
    this.db = new DatabaseSync(file)
    this.db.exec(`
      PRAGMA journal_mode = WAL;
      CREATE TABLE IF NOT EXISTS records (
        tbl TEXT NOT NULL,
        id TEXT NOT NULL,
        date TEXT,
        updated_at INTEGER NOT NULL,
        dirty INTEGER NOT NULL DEFAULT 0,
        data TEXT NOT NULL,
        PRIMARY KEY (tbl, id)
      );
      CREATE INDEX IF NOT EXISTS records_date ON records (tbl, date);
      CREATE INDEX IF NOT EXISTS records_dirty ON records (dirty);
    `)
  }

  private rows<T extends TableName>(sql: string, ...args: (string | number)[]): Tables[T][] {
    return (this.db.prepare(sql).all(...args) as Row[]).map((r) => JSON.parse(r.data) as Tables[T])
  }

  get<T extends TableName>(table: T, id: string) {
    return this.rows<T>('SELECT data FROM records WHERE tbl = ? AND id = ?', table, id)[0]
  }

  all<T extends TableName>(table: T) {
    return this.rows<T>('SELECT data FROM records WHERE tbl = ?', table)
  }

  byDate<T extends TableName>(table: T, date: string) {
    return this.rows<T>('SELECT data FROM records WHERE tbl = ? AND date = ?', table, date)
  }

  dirty<T extends TableName>(table: T) {
    return this.rows<T>('SELECT data FROM records WHERE tbl = ? AND dirty = 1', table)
  }

  put<T extends TableName>(table: T, records: Tables[T][], dirty: boolean) {
    const stmt = this.db.prepare(
      `INSERT INTO records (tbl, id, date, updated_at, dirty, data) VALUES (?, ?, ?, ?, ?, ?)
       ON CONFLICT (tbl, id) DO UPDATE SET date = excluded.date, updated_at = excluded.updated_at, dirty = excluded.dirty, data = excluded.data`,
    )
    this.tx(() => {
      for (const r of records) {
        const date = (r as { date?: string }).date ?? null
        stmt.run(table, r.id, date, r.updated_at, dirty ? 1 : 0, JSON.stringify(r))
      }
    })
  }

  countDirty() {
    return (this.db.prepare('SELECT COUNT(*) AS n FROM records WHERE dirty = 1').get() as { n: number }).n
  }

  private depth = 0

  /** Runs fn in one transaction. Nested calls join the outer one. */
  tx<R>(fn: () => R): R {
    if (this.depth > 0) return fn()
    this.depth++
    this.db.exec('BEGIN')
    try {
      const out = fn()
      this.db.exec('COMMIT')
      return out
    } catch (e) {
      this.db.exec('ROLLBACK')
      throw e
    } finally {
      this.depth--
    }
  }

  clear() {
    this.db.exec('DELETE FROM records')
  }

  close() {
    this.db.close()
  }
}
