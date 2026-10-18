// Tests for splitting the agent's text into reply + corrections, and for the daily topic rotation.
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { parseReply } from '../src/agent/reply.js'
import { addDays, topicFor, TOPICS } from '../src/shared.js'

describe('parseReply', () => {
  it('returns the whole text when there are no corrections', () => {
    expect(parseReply(' Guten Morgen! ')).toEqual({ reply: 'Guten Morgen!', corrections: [] })
  })

  it('parses arrow lines, both → and ->', () => {
    const r = parseReply('Super.\n###\n- "weil ich habe Zeit" → "weil ich Zeit habe": verb goes last after "weil".\n- "machen ein Foto" -> "ein Foto machen": word order.')
    expect(r.reply).toBe('Super.')
    expect(r.corrections).toEqual([
      { wrong: 'weil ich habe Zeit', right: 'weil ich Zeit habe', why: 'verb goes last after "weil".' },
      { wrong: 'machen ein Foto', right: 'ein Foto machen', why: 'word order.' },
    ])
  })

  it('keeps "Perfect!" as a note', () => {
    expect(parseReply('Genau!\n###\n- Perfect!').corrections).toEqual([{ wrong: '', right: '', why: 'Perfect!' }])
  })
})

describe('topics', () => {
  it('is the same for the same day and changes the next day', () => {
    expect(topicFor('2026-10-18').id).toBe(topicFor('2026-10-18').id)
    expect(topicFor('2026-10-19').id).not.toBe(topicFor('2026-10-18').id)
  })

  it('goes through every topic before repeating', () => {
    const ids = new Set(Array.from({ length: TOPICS.length }, (_, i) => topicFor(addDays('2026-10-18', i)).id))
    expect(ids.size).toBe(TOPICS.length)
  })
})

describe('topic vectors (shared with the apps)', () => {
  const vectors = JSON.parse(readFileSync(new URL('../../shared/test-vectors/topics.json', import.meta.url), 'utf8'))
  it.each(vectors.cases)('$date → $topic_id', (c: any) => {
    expect(topicFor(c.date).id).toBe(c.topic_id)
  })
})
