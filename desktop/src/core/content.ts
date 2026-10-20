// The Unterwegs scenarios and topics. The app comes with a pack built in (from shared/content), so it works offline
// from the first start. A newer pack from the server replaces it after you click "Download" on the banner.
import builtinJson from '@shared/content/builtin-pack.json'
import topicsJson from '@shared/content/topics.json'

export interface VocabItem {
  de: string
  en: string
  example: string
}

export interface Turn {
  type: 'partner' | 'user'
  /** Partner turns */
  de?: string
  en?: string
  /** User turns */
  correct?: string
  wrong?: string[]
  note_en?: string
}

export interface Scenario {
  id: string
  status: 'draft' | 'reviewed'
  topic: string
  title: string
  level: 'B2' | 'C1'
  goal_en: string
  partner: { name: string; role: string }
  vocabulary: VocabItem[]
  turns: Turn[]
}

export interface Topic {
  id: string
  de: string
  en: string
}

/** A whole set of scenarios. version 0 = the one built into the app. sha256 = its fingerprint (same as the server's). */
export interface ContentPack {
  version: number
  sha256: string
  scenarios: Scenario[]
  topics: Topic[]
}

const files = import.meta.glob<Scenario>('../../../shared/content/scenarios/*.json', { eager: true, import: 'default' })

export const SCENARIOS: Scenario[] = Object.values(files).sort((a, b) => a.id.localeCompare(b.id))
export const TOPICS: Topic[] = topicsJson.topics

export const BUILTIN_PACK: ContentPack = { version: 0, sha256: builtinJson.sha256, scenarios: SCENARIOS, topics: TOPICS }

export const scenarioById = (id: string, list: Scenario[] = SCENARIOS) => list.find((s) => s.id === id)
export const userTurns = (s: Scenario) => s.turns.filter((t) => t.type === 'user').length

const str = (x: unknown) => typeof x === 'string' && x.length > 0

/** A light shape check for scenarios that come from the server (the server checked them fully when publishing). */
export function isScenario(x: unknown): x is Scenario {
  const s = x as Scenario
  return !!s && str(s.id) && str(s.title) && str(s.topic) && (s.level === 'B2' || s.level === 'C1') &&
    Array.isArray(s.vocabulary) && Array.isArray(s.turns) && s.turns.length > 0 &&
    s.turns.every((t) => (t.type === 'partner' && str(t.de)) || (t.type === 'user' && str(t.correct) && Array.isArray(t.wrong) && t.wrong.length === 2))
}

/** Topics for every scenario: the pack's topics, plus a plain entry for any topic it doesn't name. */
export function topicsFor(pack: ContentPack): Topic[] {
  const known = new Set(pack.topics.map((t) => t.id))
  const extra = [...new Set(pack.scenarios.map((s) => s.topic))].filter((id) => !known.has(id)).map((id) => ({ id, de: id, en: '' }))
  return [...pack.topics, ...extra]
}
