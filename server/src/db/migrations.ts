// Database migrations. Each step creates or changes tables. They run in order on startup.
// Add new steps at the end; never edit a step that already ran in production.
import { Kysely, Migrator, sql, type Migration, type MigrationProvider } from 'kysely'

const migrations: Record<string, Migration> = {
  '001_users_todos': {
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

      await db.schema
        .createTable('todo_items')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('user_id', 'varchar(36)', (c) => c.notNull().references('users.id').onDelete('cascade'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('kind', 'varchar(16)', (c) => c.notNull())
        .addColumn('title', 'text', (c) => c.notNull())
        .addColumn('done', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('done_at', 'bigint')
        .addColumn('sort_order', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('updated_at', 'bigint', (c) => c.notNull())
        .addColumn('deleted', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('server_seq', 'bigint', (c) => c.notNull())
        .execute()
      await db.schema.createIndex('todo_items_user_seq').on('todo_items').columns(['user_id', 'server_seq']).execute()

      await db.schema
        .createTable('sync_state')
        .addColumn('id', 'integer', (c) => c.primaryKey())
        .addColumn('seq', 'bigint', (c) => c.notNull())
        .execute()
      await sql`insert into sync_state (id, seq) values (1, 0)`.execute(db)
    },
  },

  '002_vocab_conversations_messages': {
    async up(db: Kysely<any>) {
      await db.schema
        .createTable('vocabulary_items')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('user_id', 'varchar(36)', (c) => c.notNull().references('users.id').onDelete('cascade'))
        .addColumn('german', 'text', (c) => c.notNull())
        .addColumn('english', 'text', (c) => c.notNull())
        .addColumn('example', 'text', (c) => c.notNull().defaultTo(''))
        .addColumn('stage', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('due_date', 'varchar(10)', (c) => c.notNull())
        .addColumn('last_reviewed_at', 'bigint')
        .addColumn('source_conversation_id', 'varchar(36)')
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .addColumn('updated_at', 'bigint', (c) => c.notNull())
        .addColumn('deleted', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('server_seq', 'bigint', (c) => c.notNull())
        .execute()
      await db.schema.createIndex('vocab_user_seq').on('vocabulary_items').columns(['user_id', 'server_seq']).execute()

      await db.schema
        .createTable('conversations')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('user_id', 'varchar(36)', (c) => c.notNull().references('users.id').onDelete('cascade'))
        .addColumn('date', 'varchar(10)', (c) => c.notNull())
        .addColumn('topic_id', 'varchar(32)', (c) => c.notNull())
        .addColumn('exchange_count', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('ended', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('summary', 'text')
        .addColumn('api_history', 'text', (c) => c.notNull().defaultTo('[]'))
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .addColumn('updated_at', 'bigint', (c) => c.notNull())
        .addColumn('deleted', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('server_seq', 'bigint', (c) => c.notNull())
        .execute()
      await db.schema.createIndex('conv_user_seq').on('conversations').columns(['user_id', 'server_seq']).execute()

      await db.schema
        .createTable('messages')
        .addColumn('id', 'varchar(36)', (c) => c.primaryKey())
        .addColumn('user_id', 'varchar(36)', (c) => c.notNull().references('users.id').onDelete('cascade'))
        .addColumn('conversation_id', 'varchar(36)', (c) => c.notNull().references('conversations.id').onDelete('cascade'))
        .addColumn('role', 'varchar(16)', (c) => c.notNull())
        .addColumn('text', 'text', (c) => c.notNull())
        .addColumn('corrections', 'text', (c) => c.notNull().defaultTo('[]'))
        .addColumn('new_words', 'text', (c) => c.notNull().defaultTo('[]'))
        .addColumn('created_at', 'bigint', (c) => c.notNull())
        .addColumn('updated_at', 'bigint', (c) => c.notNull())
        .addColumn('deleted', 'integer', (c) => c.notNull().defaultTo(0))
        .addColumn('server_seq', 'bigint', (c) => c.notNull())
        .execute()
      await db.schema.createIndex('msg_user_seq').on('messages').columns(['user_id', 'server_seq']).execute()
      await db.schema.createIndex('msg_user_created').on('messages').columns(['user_id', 'created_at']).execute()
    },
  },
}

const provider: MigrationProvider = { getMigrations: async () => migrations }

export async function migrate(db: Kysely<any>): Promise<void> {
  const { error, results } = await new Migrator({ db, provider }).migrateToLatest()
  for (const r of results ?? []) {
    if (r.status === 'Error') console.error(`Migration failed: ${r.migrationName}`)
  }
  if (error) throw error
}
