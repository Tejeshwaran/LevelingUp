// The Unterwegs scenarios and topics that come with the app (from shared/content). Works offline from the first start.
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

/** The content pack built into the app. Newer packs from the server come with milestone h. */
export const PACK_VERSION = 0

const files = import.meta.glob<Scenario>('../../../shared/content/scenarios/*.json', { eager: true, import: 'default' })

export const SCENARIOS: Scenario[] = Object.values(files).sort((a, b) => a.id.localeCompare(b.id))
export const TOPICS: Topic[] = topicsJson.topics

export const scenarioById = (id: string) => SCENARIOS.find((s) => s.id === id)
export const topicById = (id: string) => TOPICS.find((t) => t.id === id)
export const userTurns = (s: Scenario) => s.turns.filter((t) => t.type === 'user').length
