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

export interface VocabularyItemsTable {
  id: string
  user_id: string
  german: string
  english: string
  example: string
  /** 0..3 = index into the review intervals [1, 3, 7, 14] days. */
  stage: number
  /** Local day the word is next due, YYYY-MM-DD. */
  due_date: string
  last_reviewed_at: number | null
  source_conversation_id: string | null
  created_at: number
  updated_at: number
  deleted: number
  server_seq: number
}

export interface ConversationsTable {
  id: string
  user_id: string
  /** Local day the session started, YYYY-MM-DD. */
  date: string
  topic_id: string
  /** Real learner messages answered so far. The German task ticks at 8. */
  exchange_count: number
  ended: number
  /** JSON: { new_words: string[], mistakes: string[] } once the session ends. */
  summary: string | null
  /** Server only, never synced: the exact Claude message history (append-only). */
  api_history: string
  created_at: number
  updated_at: number
  deleted: number
  server_seq: number
}

export interface MessagesTable {
  id: string
  user_id: string
  conversation_id: string
  role: 'user' | 'assistant'
  text: string
  /** JSON array of { wrong, right, why } (assistant messages only). */
  corrections: string
  /** JSON array of German words saved during this reply. */
  new_words: string
  created_at: number
  updated_at: number
  deleted: number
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
  vocabulary_items: VocabularyItemsTable
  conversations: ConversationsTable
  messages: MessagesTable
  sync_state: SyncStateTable
}
