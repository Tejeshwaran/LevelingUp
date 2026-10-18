// TypeScript shapes of the database tables, used by Kysely for type-safe queries.
// Times are milliseconds since 1970. Booleans are stored as 0/1 so SQLite and Postgres match.

export interface UsersTable {
  id: string
  email: string
  password_hash: string
  /** Bump this to log out every device of this user. */
  token_version: number
  /** JSON text: wake_time, unlock_time, require_todos_done, timezone, allowed_apps. */
  settings: string
  created_at: number
}

export interface TodoItemsTable {
  id: string
  user_id: string
  /** Local day, YYYY-MM-DD. */
  date: string
  kind: 'water' | 'german' | 'vocab' | 'custom'
  title: string
  done: number
  done_at: number | null
  sort_order: number
  /** Set by the device that made the change. Used for last-write-wins. */
  updated_at: number
  deleted: number
  /** Set by the server on every write. Clients pull "everything after seq N". */
  server_seq: number
}

/** One row (id = 1) holding the global sync counter. */
export interface SyncStateTable {
  id: number
  seq: number
}

export interface Database {
  users: UsersTable
  todo_items: TodoItemsTable
  sync_state: SyncStateTable
}
