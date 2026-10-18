// The four tools the German agent can call, and what the server does when it calls them.
import type Anthropic from '@anthropic-ai/sdk'
import type { Kysely } from 'kysely'
import { z } from 'zod'
import type { Database } from '../db/schema.js'
import { vocabToRow } from '../sync/records.js'
import { nextSeq, syncedWrite } from '../sync/seq.js'
import { tickDefaultTask } from '../todos/defaults.js'
import { addDays, RULES } from '../shared.js'

type Tool = Anthropic.Beta.Messages.BetaTool

const obj = (properties: Record<string, unknown>, required: string[]) => ({
  type: 'object' as const,
  properties,
  required,
  additionalProperties: false,
})

// Fixed order and wording: the tool list is part of the cached prompt prefix.
export const TOOLS: Tool[] = [
  {
    name: 'save_word',
    description: 'Save a new German word or phrase you just taught, so the learner reviews it later with flashcards. Nouns with article.',
    strict: true,
    input_schema: obj(
      {
        german: { type: 'string', description: 'The word or phrase, e.g. "der Feierabend"' },
        english: { type: 'string', description: 'Short English meaning' },
        example: { type: 'string', description: 'One short, natural German example sentence' },
      },
      ['german', 'english', 'example'],
    ),
  },
  {
    name: 'get_due_words',
    description: "Get the learner's words that are due for review today, so you can reuse some in the conversation.",
    strict: true,
    input_schema: obj({}, []),
  },
  {
    name: 'complete_german_task',
    description: "Tick the learner's 'German conversation' task for today. Works only after enough exchanges; otherwise says how many are missing.",
    strict: true,
    input_schema: obj({}, []),
  },
  {
    name: 'end_session',
    description: 'End the session: save a short summary of the new words and the main mistakes.',
    strict: true,
    input_schema: obj(
      {
        new_words: { type: 'array', items: { type: 'string' }, description: 'German words or phrases introduced in this session' },
        mistakes: { type: 'array', items: { type: 'string' }, description: 'Main mistakes, each in one short plain-English sentence' },
      },
      ['new_words', 'mistakes'],
    ),
  },
]

const SaveWord = z.object({ german: z.string().trim().min(1).max(200), english: z.string().trim().min(1).max(300), example: z.string().trim().max(500) })
const EndSession = z.object({ new_words: z.array(z.string().max(200)).max(30), mistakes: z.array(z.string().max(500)).max(30) })

export interface ToolContext {
  db: Kysely<Database>
  userId: string
  conversationId: string
  localDate: string
  /** Real learner messages answered so far, counting the one being answered now. */
  exchanges: number
  now: () => number
  /** Filled while tools run, read by the caller. germanTaskDone = ticked during this turn. */
  effects: { savedWords: string[]; germanTaskDone: boolean; ended: boolean; summary: { new_words: string[]; mistakes: string[] } | null }
}

export async function runTool(name: string, input: unknown, ctx: ToolContext): Promise<{ content: string; is_error?: boolean }> {
  switch (name.toLowerCase()) {
    case 'save_word': {
      const p = SaveWord.safeParse(input)
      if (!p.success) return { content: 'Need german, english and example as strings.', is_error: true }
      const existing = await ctx.db.selectFrom('vocabulary_items').select(['german'])
        .where('user_id', '=', ctx.userId).where('deleted', '=', 0).execute()
      if (existing.some((w) => w.german.toLowerCase() === p.data.german.toLowerCase())) {
        return { content: `"${p.data.german}" is already in the learner's word list. No need to save it again.` }
      }
      const now = ctx.now()
      await syncedWrite(ctx.db, async (tx) => {
        const row = vocabToRow({
          id: crypto.randomUUID(),
          german: p.data.german,
          english: p.data.english,
          example: p.data.example,
          stage: 0,
          due_date: addDays(ctx.localDate, RULES.srs_intervals_days[0]),
          last_reviewed_at: null,
          source_conversation_id: ctx.conversationId,
          created_at: now,
          updated_at: now,
          deleted: false,
        }, ctx.userId, await nextSeq(tx))
        await tx.insertInto('vocabulary_items').values(row).execute()
      })
      ctx.effects.savedWords.push(p.data.german)
      return { content: `Saved "${p.data.german}". It is due for review tomorrow.` }
    }

    case 'get_due_words': {
      const rows = await ctx.db.selectFrom('vocabulary_items').select(['german', 'english'])
        .where('user_id', '=', ctx.userId).where('deleted', '=', 0).where('due_date', '<=', ctx.localDate)
        .orderBy('due_date').limit(10).execute()
      return { content: rows.length ? JSON.stringify(rows) : 'No words are due today.' }
    }

    case 'complete_german_task':
      return { content: await completeGermanTask(ctx) }

    case 'end_session': {
      const p = EndSession.safeParse(input)
      if (!p.success) return { content: 'Need new_words and mistakes as arrays of strings.', is_error: true }
      ctx.effects.ended = true
      ctx.effects.summary = p.data
      return { content: `Session ended. ${await completeGermanTask(ctx)}` }
    }

    default:
      return { content: `Unknown tool "${name}". Use one of: ${TOOLS.map((t) => t.name).join(', ')}.`, is_error: true }
  }
}

async function completeGermanTask(ctx: ToolContext): Promise<string> {
  const missing = RULES.german_task_min_exchanges - ctx.exchanges
  if (missing > 0) return `Not yet: ${missing} more exchange(s) needed before the German task can be ticked.`
  const ticked = await syncedWrite(ctx.db, (tx) => tickDefaultTask(tx, ctx.userId, ctx.localDate, 'german', ctx.now()))
  if (ticked) ctx.effects.germanTaskDone = true
  return ticked ? 'The German task is ticked for today.' : 'The German task was already ticked today.'
}

/** Called after every answered message: ticks the task automatically once enough exchanges happened. */
export async function autoTickGerman(ctx: ToolContext): Promise<void> {
  if (!ctx.effects.germanTaskDone && ctx.exchanges >= RULES.german_task_min_exchanges) await completeGermanTask(ctx)
}
