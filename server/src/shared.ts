// Loads the JSON and text files in /shared (topics, rules, default to-dos, agent prompt) once at start-up.
import { readFileSync } from 'node:fs'

const read = (name: string) => readFileSync(new URL(`../../shared/${name}`, import.meta.url), 'utf8')

export interface Topic {
  id: string
  de: string
  en: string
  scene: string
}

export const RULES = JSON.parse(read('rules.json')) as { german_task_min_exchanges: number; srs_intervals_days: number[] }
export const TOPICS = (JSON.parse(read('topics.json')) as { topics: Topic[] }).topics
export const AGENT_PROMPT = read('agent-prompt.md')
export const DEFAULT_TODOS = JSON.parse(read('default-todos.json')) as {
  id_namespace: string
  items: { kind: 'water' | 'german' | 'vocab'; title: string; sort_order: number }[]
}

const DAY_MS = 24 * 60 * 60 * 1000

/** Whole days since 1970-01-01 for a YYYY-MM-DD date. */
export const dayNumber = (date: string) => Math.floor(Date.parse(`${date}T00:00:00Z`) / DAY_MS)

/** The topic for a local day. Same answer on every device and the server. */
export const topicFor = (date: string): Topic => TOPICS[((dayNumber(date) % TOPICS.length) + TOPICS.length) % TOPICS.length]

export const topicById = (id: string): Topic => TOPICS.find((t) => t.id === id) ?? TOPICS[0]

/** YYYY-MM-DD plus some days. */
export function addDays(date: string, days: number): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) + days * DAY_MS).toISOString().slice(0, 10)
}
