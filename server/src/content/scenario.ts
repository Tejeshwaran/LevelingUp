// The scenario format (one JSON file per scenario in /shared/content/scenarios) and the validator.
import { readdirSync, readFileSync } from 'node:fs'
import { basename, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { z } from 'zod'
import { sharedPath } from '../shared.js'

export const TOPICS = (JSON.parse(readFileSync(sharedPath('content/topics.json'), 'utf8')) as {
  topics: { id: string; de: string; en: string }[]
}).topics

const text = (max: number) => z.string().trim().min(1).max(max)

const PartnerTurn = z.object({ type: z.literal('partner'), de: text(400), en: text(400) }).strict()
const UserTurn = z.object({
  type: z.literal('user'),
  correct: text(400),
  wrong: z.tuple([text(400), text(400)]),
  note_en: text(400),
}).strict()

export const Scenario = z.object({
  id: z.string().regex(/^[a-z0-9]+(-[a-z0-9]+)*$/, 'lower-case letters, digits and dashes only').max(64),
  status: z.enum(['draft', 'reviewed']),
  topic: z.enum(TOPICS.map((t) => t.id) as [string, ...string[]]),
  title: text(120),
  level: z.enum(['B2', 'C1']),
  goal_en: text(300),
  partner: z.object({ name: text(60), role: text(80) }).strict(),
  vocabulary: z.array(z.object({ de: text(120), en: text(200), example: text(300) }).strict()).min(5).max(8),
  turns: z.array(z.discriminatedUnion('type', [PartnerTurn, UserTurn])).min(8).max(12),
}).strict()

export type Scenario = z.infer<typeof Scenario>

const norm = (s: string) => s.normalize('NFC').trim().replace(/\s+/g, ' ').toLowerCase()

/** Checks a parsed scenario beyond the schema. Returns problems in plain English. */
export function extraChecks(s: Scenario): string[] {
  const problems: string[] = []
  s.turns.forEach((t, i) => {
    if (t.type !== 'user') return
    const opts = [t.correct, ...t.wrong].map(norm)
    if (new Set(opts).size !== 3) problems.push(`turns[${i}]: the 3 options must all be different`)
  })
  if (!s.turns.some((t) => t.type === 'user')) problems.push('turns: needs at least one user turn')
  if (!s.turns.some((t) => t.type === 'partner')) problems.push('turns: needs at least one partner turn')
  const words = s.vocabulary.map((v) => norm(v.de))
  if (new Set(words).size !== words.length) problems.push('vocabulary: the same word appears twice')
  return problems
}

export interface ValidationResult {
  scenarios: Scenario[]
  /** "file: problem" lines. Empty means everything is valid. */
  errors: string[]
}

export const SCENARIO_DIR = fileURLToPath(sharedPath('content/scenarios'))
export const SCHEMA_FILE = fileURLToPath(sharedPath('content/scenario.schema.json'))

/** JSON Schema of a scenario file, for editors (VS Code checks the files while you type). */
export function scenarioJsonSchema(): string {
  const schema = z.toJSONSchema(Scenario, { target: 'draft-7' }) as Record<string, unknown>
  schema.title = 'Leveling Up scenario'
  schema.description = 'One Unterwegs dialogue. Checked by: cd server && npm run validate-content'
  return JSON.stringify(schema, null, 2) + '\n'
}

/** Validates every *.json file in a folder: schema, extra checks, file name = id, unique ids. */
export function validateScenarioDir(dir = SCENARIO_DIR): ValidationResult {
  const files = readdirSync(dir).filter((f) => f.endsWith('.json')).sort()
  const scenarios: Scenario[] = []
  const errors: string[] = []
  const seen = new Map<string, string>()
  for (const f of files) {
    let raw: unknown
    try {
      raw = JSON.parse(readFileSync(join(dir, f), 'utf8'))
    } catch (e) {
      errors.push(`${f}: not valid JSON (${(e as Error).message})`)
      continue
    }
    const parsed = Scenario.safeParse(raw)
    if (!parsed.success) {
      for (const issue of parsed.error.issues) errors.push(`${f}: ${issue.path.join('.') || '(root)'}: ${issue.message}`)
      continue
    }
    const s = parsed.data
    for (const p of extraChecks(s)) errors.push(`${f}: ${p}`)
    if (basename(f, '.json') !== s.id) errors.push(`${f}: file name must be "${s.id}.json"`)
    if (seen.has(s.id)) errors.push(`${f}: id "${s.id}" is also used in ${seen.get(s.id)}`)
    seen.set(s.id, f)
    scenarios.push(s)
  }
  if (files.length === 0) errors.push(`${dir}: no scenario files found`)
  return { scenarios, errors }
}
