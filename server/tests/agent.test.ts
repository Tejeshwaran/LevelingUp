// Tests for the German agent with a scripted fake Claude: tools, corrections, the 8-exchange rule, ending, limits.
import { describe, expect, it } from 'vitest'
import request from 'supertest'
import type Anthropic from '@anthropic-ai/sdk'
import { register, setup } from './helpers.js'
import type { ClaudeCall, CreateParams } from '../src/agent/claude.js'
import { topicFor } from '../src/shared.js'
import { defaultTodoId } from '../src/todos/defaults.js'

type Block = Record<string, unknown>
const DATE = '2026-10-18'

function msg(content: Block[], stop_reason = 'end_turn') {
  return {
    id: 'msg_' + Math.random(), type: 'message', role: 'assistant', model: 'claude-sonnet-5-5',
    content, stop_reason, stop_sequence: null, usage: { input_tokens: 1, output_tokens: 1 },
  } as unknown as Anthropic.Beta.Messages.BetaMessage
}
const text = (t: string) => msg([{ type: 'text', text: t }])
const toolUse = (name: string, input: object, id = 'tu_' + Math.random()) => msg([{ type: 'tool_use', id, name, input }], 'tool_use')

/** A fake Claude that answers from a script (or a function) and records every request. */
function fakeClaude(script: ((p: CreateParams) => Anthropic.Beta.Messages.BetaMessage)[] | ((p: CreateParams) => Anthropic.Beta.Messages.BetaMessage)) {
  const calls: CreateParams[] = []
  const fn: ClaudeCall = async (p) => {
    calls.push(structuredClone(p))
    const next = typeof script === 'function' ? script : script.shift()
    if (!next) throw new Error('fake Claude ran out of answers')
    return next(p)
  }
  return { fn, calls }
}

async function ready(script: Parameters<typeof fakeClaude>[0], overrides = {}) {
  const fake = fakeClaude(script)
  const ctx = await setup(overrides, fake.fn)
  const user = await register(ctx.app)
  const post = (path: string, body: object) => request(ctx.app).post(path).set('Authorization', `Bearer ${user.token}`).send(body)
  return { ...ctx, ...user, ...fake, post }
}

describe('agent', () => {
  it('start: greets, sends the cached prompt with tools and low effort, no learner message stored', async () => {
    const { post, calls } = await ready([() => text('Guten Morgen! Wie war dein Wochenende?')])
    const res = await post('/agent/start', { local_date: DATE })
    expect(res.status).toBe(200)
    expect(res.body.messages).toHaveLength(1)
    expect(res.body.messages[0]).toMatchObject({ role: 'assistant', text: 'Guten Morgen! Wie war dein Wochenende?', corrections: [] })
    expect(res.body.conversation).toMatchObject({ topic_id: topicFor(DATE).id, exchange_count: 0, ended: false })
    expect(res.body.conversation.api_history).toBeUndefined()

    const p = calls[0]
    expect(p.model).toBe('claude-sonnet-5-5')
    expect(p.cache_control).toEqual({ type: 'ephemeral' })
    expect(p.output_config).toEqual({ effort: 'low' })
    expect(p.fallbacks).toBe('default')
    expect(p.tools?.map((t) => (t as { name: string }).name)).toEqual(['save_word', 'get_due_words', 'complete_german_task', 'end_session'])
    expect(JSON.stringify(p.system)).toContain('Funke')
    expect(p.tool_choice).toBeUndefined() // forced tool use is not allowed on this model
  })

  it('message: splits reply and corrections, counts one exchange', async () => {
    const { post } = await ready([
      () => text('Hallo!'),
      () => text('Schön! Was hast du gemacht?\n###\n- "Ich habe gegeht" → "Ich bin gegangen": "gehen" uses "sein" in the perfect tense.'),
    ])
    await post('/agent/start', { local_date: DATE })
    const res = await post('/agent/message', { local_date: DATE, text: 'Ich habe gegeht ins Kino.' })
    expect(res.body.messages.map((m: { role: string }) => m.role)).toEqual(['user', 'assistant'])
    expect(res.body.messages[1].text).toBe('Schön! Was hast du gemacht?')
    expect(res.body.messages[1].corrections).toEqual([
      { wrong: 'Ich habe gegeht', right: 'Ich bin gegangen', why: '"gehen" uses "sein" in the perfect tense.' },
    ])
    expect(res.body.conversation.exchange_count).toBe(1)
  })

  it('runs the tool loop: save_word stores a word due tomorrow and is returned with the reply', async () => {
    const { post, calls, db } = await ready([
      () => toolUse('save_word', { german: 'der Feierabend', english: 'end of the working day', example: 'Endlich Feierabend!' }, 'tu_1'),
      () => text('Und was machst du nach **Feierabend**?'),
    ])
    const res = await post('/agent/message', { local_date: DATE, text: 'Ich arbeite heute lange.' })
    expect(res.body.messages[1].new_words).toEqual(['der Feierabend'])
    const word = await db.selectFrom('vocabulary_items').selectAll().executeTakeFirstOrThrow()
    expect(word).toMatchObject({ german: 'der Feierabend', stage: 0, due_date: '2026-10-19' })

    const second = calls[1].messages
    const last = second[second.length - 1]
    expect(last.role).toBe('user')
    expect(JSON.stringify(last.content)).toContain('"tool_use_id":"tu_1"')
  })

  it('does not save the same word twice', async () => {
    const { post, db } = await ready([
      () => toolUse('save_word', { german: 'die Miete', english: 'rent', example: 'Die Miete ist hoch.' }),
      () => text('Ok.'),
      () => toolUse('save_word', { german: 'Die Miete', english: 'rent', example: 'Die Miete steigt.' }),
      () => text('Ok.'),
    ])
    await post('/agent/message', { local_date: DATE, text: 'eins' })
    await post('/agent/message', { local_date: DATE, text: 'zwei' })
    expect(await db.selectFrom('vocabulary_items').selectAll().execute()).toHaveLength(1)
  })

  it('keeps the Claude history append-only between turns', async () => {
    const { post, calls } = await ready([() => text('A'), () => text('B'), () => text('C')])
    await post('/agent/start', { local_date: DATE })
    await post('/agent/message', { local_date: DATE, text: 'eins' })
    await post('/agent/message', { local_date: DATE, text: 'zwei' })
    expect(calls[2].messages.slice(0, calls[1].messages.length)).toEqual(calls[1].messages)
    expect(calls[1].messages.slice(0, calls[0].messages.length)).toEqual(calls[0].messages)
  })

  it('complete_german_task says "not yet" before 8 exchanges', async () => {
    const { post, calls, db, userId } = await ready([() => toolUse('complete_german_task', {}), () => text('Weiter!')])
    await post('/agent/message', { local_date: DATE, text: 'Tschüss!' })
    const last = calls[1].messages[calls[1].messages.length - 1]
    expect(JSON.stringify(last.content)).toContain('Not yet: 7 more')
    const german = await db.selectFrom('todo_items').selectAll().where('id', '=', defaultTodoId(userId, DATE, 'german')).executeTakeFirst()
    expect(german).toBeUndefined()
  })

  it('ticks the German task automatically on the 8th exchange, visible through sync', async () => {
    const { post, app, token } = await ready(() => text('Gut!'))
    for (let i = 1; i <= 7; i++) {
      const r = await post('/agent/message', { local_date: DATE, text: `Satz ${i}` })
      expect(r.body.german_task_done).toBe(false)
    }
    const eighth = await post('/agent/message', { local_date: DATE, text: 'Satz 8' })
    expect(eighth.body.german_task_done).toBe(true)
    expect(eighth.body.conversation.exchange_count).toBe(8)

    const s = await request(app).get('/sync?since=0').set('Authorization', `Bearer ${token}`)
    const german = s.body.changes.todo_items.find((t: { kind: string }) => t.kind === 'german')
    expect(german.done).toBe(true)
    expect(s.body.changes.todo_items).toHaveLength(3) // the rest of the default list was created too
    expect(s.body.changes.messages).toHaveLength(16)
    expect(s.body.changes.conversations[0].api_history).toBeUndefined()
  })

  it('end: saves the summary, closes the session, and the next start opens a new one', async () => {
    const { post } = await ready([
      () => text('Hallo!'),
      () => toolUse('end_session', { new_words: ['die Miete'], mistakes: ['Use "sein" with "gehen".'] }),
      () => text('Tschüss, bis morgen!'),
      () => text('Neuer Tag, neues Glück!'),
    ])
    const first = await post('/agent/start', { local_date: DATE })
    const end = await post('/agent/end', { local_date: DATE })
    expect(end.body.conversation).toMatchObject({ ended: true, summary: { new_words: ['die Miete'], mistakes: ['Use "sein" with "gehen".'] } })
    const again = await post('/agent/start', { local_date: DATE })
    expect(again.body.conversation.id).not.toBe(first.body.conversation.id)
  })

  it('ending with no open session is a 400', async () => {
    const { post } = await ready([])
    expect((await post('/agent/end', { local_date: DATE })).status).toBe(400)
  })

  it('a refusal stores nothing and returns a friendly notice', async () => {
    const { post, db } = await ready([() => msg([], 'refusal')])
    const res = await post('/agent/message', { local_date: DATE, text: 'something' })
    expect(res.status).toBe(200)
    expect(res.body.messages).toEqual([])
    expect(res.body.notice).toContain("can't answer")
    expect(await db.selectFrom('messages').selectAll().execute()).toHaveLength(0)
  })

  it('stops at the daily message limit', async () => {
    const { post } = await ready(() => text('Ja.'), { agentDailyLimit: 2 })
    expect((await post('/agent/message', { local_date: DATE, text: 'eins' })).status).toBe(200)
    expect((await post('/agent/message', { local_date: DATE, text: 'zwei' })).status).toBe(200)
    expect((await post('/agent/message', { local_date: DATE, text: 'drei' })).status).toBe(429)
  })

  it('answers 503 when the server has no API key', async () => {
    const ctx = await setup({}, null)
    const user = await register(ctx.app)
    const res = await request(ctx.app).post('/agent/start').set('Authorization', `Bearer ${user.token}`).send({ local_date: DATE })
    expect(res.status).toBe(503)
  })

  it('rejects empty text and bad dates', async () => {
    const { post } = await ready([])
    expect((await post('/agent/message', { local_date: DATE, text: '   ' })).status).toBe(400)
    expect((await post('/agent/start', { local_date: '18.10.2026' })).status).toBe(400)
  })
})
