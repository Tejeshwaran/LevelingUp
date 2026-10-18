// Tests that default to-dos get the same fixed IDs the apps will use (shared test vectors).
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { defaultTodoId, defaultTodos } from '../src/todos/defaults.js'

const vectors = JSON.parse(readFileSync(new URL('../../shared/test-vectors/default-todo-ids.json', import.meta.url), 'utf8'))

describe('default to-dos', () => {
  it.each(vectors.cases)('id for $date/$kind matches the shared vector', (c: any) => {
    expect(defaultTodoId(c.user_id, c.date, c.kind)).toBe(c.id)
  })

  it('makes water, german, vocab in order, not done', () => {
    const items = defaultTodos('u1', '2026-10-18', 1)
    expect(items.map((i) => i.kind)).toEqual(['water', 'german', 'vocab'])
    expect(items.every((i) => !i.done && !i.deleted && i.date === '2026-10-18')).toBe(true)
  })

  it('a new day gets new IDs, so yesterday\'s ticks do not carry over', () => {
    const today = defaultTodos('u1', '2026-10-18', 1).map((i) => i.id)
    const tomorrow = defaultTodos('u1', '2026-10-19', 1).map((i) => i.id)
    expect(today.some((id) => tomorrow.includes(id))).toBe(false)
  })
})
