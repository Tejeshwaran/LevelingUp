// One sync run: send changed records of every table, receive everything new page by page, merge with last-write-wins.
// The app never waits for this: it works from its own database the whole time.
import { takeIncoming } from '@core/sync-merge'
import { TABLE_NAMES, type TableName, type Tables } from '@core/types'
import { type Api, ApiError, type Changes, type SyncResponse } from './api'
import type { Store } from './store'

export type SyncResult = 'ok' | 'not_logged_in' | 'offline' | 'failed'

/** What sync needs to know about the login and where it left off. */
export interface SyncSession {
  token(): string | null
  cursor(): number
  saveSync(cursor: number, at: number): void
  /** The server said the token is no longer valid: back to the login screen. The cache stays. */
  expire(): void
}

const MAX_PAGES = 50

/** Same fields and values, whatever the key order. */
function sameJson(a: object, b: object): boolean {
  const norm = (o: object) => JSON.stringify(Object.entries(o).sort(([x], [y]) => (x < y ? -1 : 1)))
  return norm(a) === norm(b)
}

export class SyncEngine {
  private running: Promise<SyncResult> | null = null
  lastError: string | null = null

  constructor(
    private store: Store,
    private api: Api,
    private session: SyncSession,
    private now: () => number = Date.now,
  ) {}

  /** Runs one sync. If one is running already, waits for that one instead of starting a second. */
  run(): Promise<SyncResult> {
    if (!this.running) this.running = this.runOnce().finally(() => (this.running = null))
    return this.running
  }

  /** True when the run changed anything on this PC (so screens should reload). */
  changedLocal = false

  private async runOnce(): Promise<SyncResult> {
    const token = this.session.token()
    if (!token) return 'not_logged_in'
    this.changedLocal = false
    try {
      let since = this.session.cursor()
      let push: Changes = Object.fromEntries(TABLE_NAMES.map((t) => [t, this.store.dirty(t)]).filter(([, rows]) => rows.length > 0))
      for (let page = 0; page < MAX_PAGES; page++) {
        const res = await this.api.sync(token, since, push)
        push = {} // send our changes only once
        this.apply(res.changes)
        since = res.cursor
        this.session.saveSync(since, this.now())
        if (!res.has_more) break
      }
      this.lastError = null
      return 'ok'
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        this.session.expire()
        return 'not_logged_in'
      }
      this.lastError = e instanceof Error ? e.message : String(e)
      return e instanceof ApiError && e.status === 0 ? 'offline' : 'failed'
    }
  }

  private apply(changes: SyncResponse['changes']) {
    this.store.tx(() => {
      for (const table of TABLE_NAMES) {
        const incoming = changes[table] ?? []
        if (!incoming.length) continue
        const dirtyIds = new Set(this.store.dirty(table).map((r) => r.id))
        for (const rec of incoming) this.merge(table, rec, dirtyIds)
      }
    })
  }

  private merge<T extends TableName>(table: T, incoming: Tables[T] & { server_seq?: number }, dirtyIds: Set<string>) {
    const { server_seq: _seq, ...record } = incoming
    const local = this.store.get(table, record.id)
    if (!takeIncoming(local?.updated_at, record.updated_at)) return
    this.store.put(table, [record as unknown as Tables[T]], false) // matches the server now
    // Our own change coming back unchanged is not news; anything else is.
    const echo = local && local.updated_at === record.updated_at && !dirtyIds.has(record.id)
    const ownPush = local && local.updated_at === record.updated_at && dirtyIds.has(record.id) && sameJson(local, record)
    if (!echo && !ownPush) this.changedLocal = true
  }
}
