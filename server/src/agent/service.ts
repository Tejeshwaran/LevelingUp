// Runs one turn of the German conversation: builds the request, loops over tool calls,
// then saves the visible messages and the exact Claude history in one go.
import type Anthropic from '@anthropic-ai/sdk'
import type { Kysely } from 'kysely'
import type { Database } from '../db/schema.js'
import { rowToConversation, rowToMessage } from '../sync/records.js'
import { nextSeq, syncedWrite } from '../sync/seq.js'
import { AGENT_PROMPT, topicById, topicFor } from '../shared.js'
import type { ClaudeCall } from './claude.js'
import { parseReply } from './reply.js'
import { autoTickGerman, runTool, TOOLS, type ToolContext } from './tools.js'

type MessageParam = Anthropic.Beta.Messages.BetaMessageParam
type ToolResult = Anthropic.Beta.Messages.BetaToolResultBlockParam

export type TurnKind = 'start' | 'message' | 'end'

export interface TurnInput {
  userId: string
  localDate: string
  kind: TurnKind
  /** The learner's German text (kind = message). */
  text?: string
}

export interface AgentConfig {
  model: string
  dailyLimit: number
}

export class AgentError extends Error {
  constructor(public status: number, public code: string, message: string) {
    super(message)
  }
}

const MAX_TOOL_ROUNDS = 6

const sessionNote = (topicId: string) => {
  const t = topicById(topicId)
  return `Today's topic: ${t.de} (${t.en}). Scene: ${t.scene}`
}

// One turn per user at a time, so two quick taps can't both append to the same history.
const busy = new Set<string>()

export async function runTurn(db: Kysely<Database>, claude: ClaudeCall, cfg: AgentConfig, input: TurnInput, now = () => Date.now()) {
  if (busy.has(input.userId)) throw new AgentError(409, 'busy', 'Still answering your last message.')
  busy.add(input.userId)
  try {
    return await turn(db, claude, cfg, input, now)
  } finally {
    busy.delete(input.userId)
  }
}

async function turn(db: Kysely<Database>, claude: ClaudeCall, cfg: AgentConfig, input: TurnInput, now: () => number) {
  const since = now() - 24 * 60 * 60 * 1000
  const used = await db.selectFrom('messages').select((eb) => eb.fn.countAll<number>().as('n'))
    .where('user_id', '=', input.userId).where('role', '=', 'user').where('created_at', '>', since).executeTakeFirstOrThrow()
  if (Number(used.n) >= cfg.dailyLimit) throw new AgentError(429, 'daily_limit', 'Daily message limit reached. Try again tomorrow.')

  // Today's open conversation, or a new one.
  let conv = await db.selectFrom('conversations').selectAll()
    .where('user_id', '=', input.userId).where('date', '=', input.localDate).where('ended', '=', 0).where('deleted', '=', 0)
    .orderBy('created_at', 'desc').executeTakeFirst()
  if (!conv && input.kind === 'end') throw new AgentError(400, 'no_session', 'There is no open session to end.')
  const isNew = !conv
  const convId = conv?.id ?? crypto.randomUUID()
  const topicId = conv?.topic_id ?? topicFor(input.localDate).id
  const history: MessageParam[] = conv ? JSON.parse(conv.api_history) : []
  const stored = conv?.exchange_count ?? 0

  const real = input.kind === 'message'
  const userContent =
    input.kind === 'start' ? `[App note: the learner opened today's session. Greet them and start the scene.]`
    : input.kind === 'end' ? `[App note: the learner pressed End. Say goodbye and end the session.]`
    : input.text!.trim()
  history.push({ role: 'user', content: userContent })

  const ctx: ToolContext = {
    db, userId: input.userId, conversationId: convId, localDate: input.localDate,
    exchanges: stored + (real ? 1 : 0), now,
    effects: { savedWords: [], germanTaskDone: false, ended: false, summary: null },
  }

  // Tool loop. The history only ever grows (never edited), which keeps the cache and thinking blocks valid.
  const texts: string[] = []
  let refused = false
  for (let round = 0; round < MAX_TOOL_ROUNDS; round++) {
    const res = await claude({
      model: cfg.model,
      max_tokens: 4000,
      betas: ['server-side-fallback-2026-07-01'],
      fallbacks: 'default',
      output_config: { effort: 'low' },
      cache_control: { type: 'ephemeral' },
      system: [
        { type: 'text', text: AGENT_PROMPT },
        { type: 'text', text: sessionNote(topicId) },
      ],
      tools: TOOLS,
      messages: history,
    })
    if (res.stop_reason === 'refusal') {
      refused = true
      history.pop() // the refused message never becomes part of the conversation
      break
    }
    history.push({ role: 'assistant', content: res.content as MessageParam['content'] })
    for (const b of res.content) if (b.type === 'text' && b.text.trim()) texts.push(b.text)

    const calls = res.content.filter((b): b is Anthropic.Beta.Messages.BetaToolUseBlock => b.type === 'tool_use')
    if (res.stop_reason === 'pause_turn') continue
    if (res.stop_reason !== 'tool_use' || calls.length === 0) break
    const results: ToolResult[] = []
    for (const c of calls) {
      const r = await runTool(c.name, c.input, ctx)
      results.push({ type: 'tool_result', tool_use_id: c.id, content: r.content, ...(r.is_error ? { is_error: true } : {}) })
    }
    history.push({ role: 'user', content: results }) // all results of one round in one message
  }

  if (refused) {
    return {
      conversation: conv ? rowToConversation(conv) : null,
      messages: [],
      notice: "Funke can't answer that one. Try saying it another way.",
      german_task_done: false,
    }
  }
  // If the last round ended on tool results, the history ends with a user message; that's fine for the next turn.

  if (real) await autoTickGerman(ctx)
  const { reply, corrections } = parseReply(texts.join('\n\n'))
  const t = now()

  const saved = await syncedWrite(db, async (tx) => {
    const convRow = {
      id: convId,
      user_id: input.userId,
      date: conv?.date ?? input.localDate,
      topic_id: topicId,
      exchange_count: ctx.exchanges,
      ended: ctx.effects.ended || input.kind === 'end' ? 1 : 0,
      summary: ctx.effects.summary ? JSON.stringify(ctx.effects.summary) : conv?.summary ?? null,
      api_history: JSON.stringify(history),
      created_at: conv?.created_at ?? t,
      updated_at: t,
      deleted: 0,
      server_seq: await nextSeq(tx),
    }
    if (isNew) await tx.insertInto('conversations').values(convRow).execute()
    else await tx.updateTable('conversations').set(convRow).where('id', '=', convId).execute()

    const msgs = []
    if (real) {
      msgs.push({
        id: crypto.randomUUID(), user_id: input.userId, conversation_id: convId, role: 'user' as const,
        text: input.text!.trim(), corrections: '[]', new_words: '[]',
        created_at: t, updated_at: t, deleted: 0, server_seq: await nextSeq(tx),
      })
    }
    if (reply) {
      msgs.push({
        id: crypto.randomUUID(), user_id: input.userId, conversation_id: convId, role: 'assistant' as const,
        text: reply, corrections: JSON.stringify(corrections), new_words: JSON.stringify(ctx.effects.savedWords),
        created_at: t + 1, updated_at: t + 1, deleted: 0, server_seq: await nextSeq(tx),
      })
    }
    for (const m of msgs) await tx.insertInto('messages').values(m).execute()
    return { convRow, msgs }
  })

  return {
    conversation: rowToConversation(saved.convRow),
    messages: saved.msgs.map(rowToMessage),
    notice: null as string | null,
    german_task_done: ctx.effects.germanTaskDone,
  }
}
