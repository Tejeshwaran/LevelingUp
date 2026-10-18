// Database migrations. Each step creates or changes tables. They run in order on startup.
// Add new steps at the end; never edit a step that already ran in production.
import { Kysely, Migrator, sql, type CreateTableBuilder, type Migration, type MigrationProvider } from 'kysely'

/** Adds the columns every synced table has, then an index for "changes after seq N". */
function synced(t: CreateTableBuilder<string, never>) {
  return t
    .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
    .addColumn('user_id', 'varchar(36)', (c) => c.notNull().references('users.id').onDelete('cascade'))
    .addColumn('updated_at', 'bigint', (c) => c.notNull())
    .addColumn('deleted', 'integer', (c) => c.notNull().defaultTo(0))
    .addColumn('server_seq', 'bigint', (c) => c.notNull())
}

const SYNCED_TABLES = ['mission_days', 'task_completions', 'scenario_progress', 'vocabulary_items', 'review_logs', 'lock_events', 'xp_events']

const migrations: Record<string, Migration> = {
  'lu_001_schema': {
    async up(db: Kysely<any>) {
      await db.schema
        .createTable('users')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('email', 'varchar(320)', (c) => c.notNull().unique())
        .addColumn('password_hash', 'varchar(100)', (c) => c.notNull())
        .addColumn('token_version', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('settings', 'text', (c) => c.notNull().defaultTo('{}'))
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .execute()

      await synced(db.schema.createTable('mission_days'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('productive_kind', 'varchar(32)')
        .addColumn('completed_at', 'bigint')
        .execute()

      await synced(db.schema.createTable('task_completions'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('kind', 'varchar(16)', (c) => c.notNull())
        .addColumn('title', 'text', (c) => c.notNull())
        .addColumn('required', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('done', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('done_at', 'bigint')
        .addColumn('sort_order', 'integer', (c) => c.notNull().defaultTo(0))
        .execute()

      await synced(db.schema.createTable('scenario_progress'))
        .addColumn('scenario_id', 'varchar(64)', (c) => c.notNull())
        .addColumn('pack_version', 'integer', (c) => c.notNull())
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('started_at', 'bigint', (c) => c.notNull())
        .addColumn('finished_at', 'bigint')
        .addColumn('correct', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('total', 'integer', (c) => c.notNull().defaultTo(0))
        .execute()

      await synced(db.schema.createTable('vocabulary_items'))
        .addColumn('german', 'text', (c) => c.notNull())
        .addColumn('english', 'text', (c) => c.notNull())
        .addColumn('example', 'text', (c) => c.notNull().defaultTo(''))
        .addColumn('stage', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('due_date', 'varchar(10)', (c) => c.notNull())
        .addColumn('last_reviewed_at', 'bigint')
        .addColumn('source_scenario_id', 'varchar(64)')
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .execute()

      await synced(db.schema.createTable('review_logs'))
        .addColumn('vocab_id', 'varchar(36)', (c) => c.notNull())
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('reviewed_at', 'bigint', (c) => c.notNull())
        .addColumn('correct', 'integer', (c) => c.notNull())
        .execute()

      await synced(db.schema.createTable('lock_events'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('type', 'varchar(24)', (c) => c.notNull())
        .addColumn('at', 'bigint', (c) => c.notNull())
        .addColumn('detail', 'text', (c) => c.notNull().defaultTo(''))
        .execute()

      await synced(db.schema.createTable('xp_events'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('reason', 'varchar(48)', (c) => c.notNull())
        .addColumn('xp', 'integer', (c) => c.notNull())
        .execute()

      for (const t of SYNCED_TABLES) {
        await db.schema.createIndex(`${t}_user_seq`).on(t).columns(['user_id', 'server_seq']).execute()
      }

      await db.schema
        .createTable('app_versions')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('platform', 'varchar(16)', (c) => c.notNull())
        .addColumn('version', 'varchar(32)', (c) => c.notNull())
        .addColumn('min_version', 'varchar(32)', (c) => c.notNull())
        .addColumn('changelog', 'text', (c) => c.notNull().defaultTo(''))
        .addColumn('download_url', 'text', (c) => c.notNull())
        .addColumn('released_at', 'bigint', (c) => c.notNull())
        .execute()

      await db.schema
        .createTable('content_packs')
        .addColumn('version', 'integer', (c) => c.primaryKey())
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .addColumn('sha256', 'varchar(64)', (c) => c.notNull())
        .addColumn('scenarios', 'text', (c) => c.notNull())
        .execute()

      await db.schema
        .createTable('sync_state')
        .addColumn('id', 'integer', (c) => c.primaryKey())
        .addColumn('seq', 'bigint', (c) => c.notNull())
        .execute()
      await sql`insert into sync_state (id, seq) values (1, 0)`.execute(db)
    },
  },
}

const provider: MigrationProvider = { getMigrations: async () => migrations }

export async function migrate(db: Kysely<any>): Promise<void> {
  const { error, results } = await new Migrator({ db, provider }).migrateToLatest()
  for (const r of results ?? []) {
    if (r.status === 'Error') console.error(`Migration failed: ${r.migrationName}`)
  }
  if (error) {
    const msg = String((error as Error).message ?? error)
    if (msg.includes('corrupted migrations')) {
      throw new Error('This database was made by the old GrowUp server. Delete the .sqlite file (or empty the database) and start again.')
    }
    throw error
  }
}
