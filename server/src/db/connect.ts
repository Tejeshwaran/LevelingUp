// Opens the database: Postgres when DATABASE_URL is set (Render), otherwise a local SQLite file.
import { Kysely, PostgresDialect, SqliteDialect } from 'kysely'
import SQLite from 'better-sqlite3'
import pg from 'pg'
import type { Database } from './schema.js'

// Postgres returns BIGINT as a string by default. Our bigints are ms timestamps and
// counters, which fit safely in a JS number, so parse them as numbers.
pg.types.setTypeParser(20, (v) => Number(v))

export function connect(opts: { databaseUrl: string | null; sqliteFile: string }): Kysely<Database> {
  if (opts.databaseUrl) {
    // Hosted databases (Neon) need an encrypted connection, and we check their certificate.
    const local = /@(localhost|127\.0\.0\.1)[:/]/.test(opts.databaseUrl)
    const pool = new pg.Pool({
      connectionString: opts.databaseUrl,
      ssl: local ? false : { rejectUnauthorized: true },
    })
    return new Kysely<Database>({ dialect: new PostgresDialect({ pool }) })
  }
  const file = new SQLite(opts.sqliteFile)
  file.pragma('journal_mode = WAL')
  file.pragma('foreign_keys = ON')
  return new Kysely<Database>({ dialect: new SqliteDialect({ database: file }) })
}
