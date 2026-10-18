// Builds the default morning to-dos for a day from /shared/default-todos.json.
// The server uses this in tests now and for the German task tool in milestone c.
import { readFileSync } from 'node:fs'
import { v5 as uuidv5 } from 'uuid'
import type { TodoRecord } from '../sync/records.js'

interface DefaultsFile {
  id_namespace: string
  items: { kind: 'water' | 'german' | 'vocab'; title: string; sort_order: number }[]
}

const defaults: DefaultsFile = JSON.parse(
  readFileSync(new URL('../../../shared/default-todos.json', import.meta.url), 'utf8'),
)

/** Same user + day + kind always gives the same id, on every device. */
export function defaultTodoId(userId: string, date: string, kind: string): string {
  return uuidv5(`${userId}/${date}/${kind}`, defaults.id_namespace)
}

/**
 * Default items get the oldest possible time (1 ms after 1970), not "now".
 * So a device that makes today's list late can never overwrite a tick from another device.
 */
export const DEFAULT_CREATED_AT = 1

export function defaultTodos(userId: string, date: string): TodoRecord[] {
  return defaults.items.map((d) => ({
    id: defaultTodoId(userId, date, d.kind),
    date,
    kind: d.kind,
    title: d.title,
    done: false,
    done_at: null,
    sort_order: d.sort_order,
    updated_at: DEFAULT_CREATED_AT,
    deleted: false,
  }))
}
