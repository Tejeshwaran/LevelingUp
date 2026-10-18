// TypeScript shapes of the database tables, used by Kysely for type-safe queries.
// Times are milliseconds since 1970. Booleans are stored as 0/1 so SQLite and Postgres match.
// Days are local dates as text, YYYY-MM-DD.

export interface UsersTable {
  id: string
  email: string
  password_hash: string
  /** Bump this to log out every device of this user. */
  token_version: number
  /** JSON text: wake_time, min_unlock_time, qr_value, alarm days, … (owned by the apps). */
  settings: string
  created_at: number
}

/** Columns every synced table has. */
interface Synced {
  id: string
  user_id: string
  /** Set by the device that made the change. Used for last-write-wins. */
  updated_at: number
  deleted: number
  /** Set by the server on every write. Devices pull "everything after seq N". */
  server_seq: number
}

export interface MissionDaysTable extends Synced {
  date: string
  productive_kind: string | null
  completed_at: number | null
}

export interface TaskCompletionsTable extends Synced {
  date: string
  kind: 'qr' | 'water' | 'german' | 'vocab' | 'productive' | 'custom'
  title: string
  required: number
  done: number
  done_at: number | null
  sort_order: number
}

export interface ScenarioProgressTable extends Synced {
  scenario_id: string
  pack_version: number
  date: string
  started_at: number
  finished_at: number | null
  correct: number
  total: number
}

export interface VocabularyItemsTable extends Synced {
  german: string
  english: string
  example: string
  /** Index into the review intervals [1, 3, 7, 14] days. */
  stage: number
  due_date: string
  last_reviewed_at: number | null
  source_scenario_id: string | null
  created_at: number
}

export interface ReviewLogsTable extends Synced {
  vocab_id: string
  date: string
  reviewed_at: number
  correct: number
}

export interface LockEventsTable extends Synced {
  date: string
  type: 'lock_on' | 'alarm_stopped' | 'unlocked' | 'emergency_exit'
  at: number
  /** Extra info, e.g. the unlock reason or the typed sentence. */
  detail: string
}

export interface XpEventsTable extends Synced {
  date: string
  /** "task:<kind>" or "mission_bonus". */
  reason: string
  xp: number
}

export interface AppVersionsTable {
  id: string
  platform: 'android' | 'windows'
  version: string
  min_version: string
  changelog: string
  download_url: string
  released_at: number
}

export interface ContentPacksTable {
  version: number
  created_at: number
  /** Hash of the scenarios JSON, so an unchanged pack is not published twice. */
  sha256: string
  /** JSON array of scenarios. */
  scenarios: string
}

/** One row (id = 1) holding the global sync counter. */
export interface SyncStateTable {
  id: number
  seq: number
}

export interface Database {
  users: UsersTable
  mission_days: MissionDaysTable
  task_completions: TaskCompletionsTable
  scenario_progress: ScenarioProgressTable
  vocabulary_items: VocabularyItemsTable
  review_logs: ReviewLogsTable
  lock_events: LockEventsTable
  xp_events: XpEventsTable
  app_versions: AppVersionsTable
  content_packs: ContentPacksTable
  sync_state: SyncStateTable
}
