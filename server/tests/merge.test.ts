// Tests for the pure last-write-wins rules.
import { describe, expect, it } from 'vitest'
import { clampTime, incomingWins, MAX_FUTURE_MS } from '../src/sync/merge.js'

describe('incomingWins', () => {
  it('accepts a record the server has never seen', () => {
    expect(incomingWins(undefined, { updated_at: 1 })).toBe(true)
  })
  it('accepts a newer record', () => {
    expect(incomingWins({ updated_at: 1 }, { updated_at: 2 })).toBe(true)
  })
  it('rejects an older record', () => {
    expect(incomingWins({ updated_at: 2 }, { updated_at: 1 })).toBe(false)
  })
  it('keeps the stored record when times are equal', () => {
    expect(incomingWins({ updated_at: 5 }, { updated_at: 5 })).toBe(false)
  })
})

describe('clampTime', () => {
  const now = 1_000_000_000
  it('leaves normal times alone', () => {
    expect(clampTime(now - 10, now)).toBe(now - 10)
    expect(clampTime(now + MAX_FUTURE_MS, now)).toBe(now + MAX_FUTURE_MS)
  })
  it('pulls far-future times back to now', () => {
    expect(clampTime(now + MAX_FUTURE_MS + 1, now)).toBe(now)
  })
})
