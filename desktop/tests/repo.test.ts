// What the PC does with your data: the mission, scenario runs, word review and progress, on an in-memory store.
import { beforeEach, describe, expect, it } from 'vitest'
import { SCENARIOS } from '@core/content'
import { addDays } from '@core/dates'
import { vocabId } from '@core/ids'
import { Repo } from '@data/repo'
import { MemoryStore } from '@data/store'

const USER = '11111111-1111-4111-8111-111111111111'
const TODAY = '2026-10-19'

let store: MemoryStore
let clock: number
let today: string
let repo: Repo

beforeEach(() => {
  store = new MemoryStore()
  clock = 1_800_000_000_000
  today = TODAY
  let n = 0
  repo = new Repo({ store, userId: () => USER, now: () => ++clock, today: () => today, newId: () => `id-${++n}` })
})

const task = (kind: string, date = today) => repo.mission(date).tasks.find((t) => t.kind === kind)!

describe('mission', () => {
  it('makes the day and its 5 tasks, and ticks the word review on a day with nothing due', () => {
    const m = repo.mission()
    expect(m.tasks).toHaveLength(5)
    expect(m.day).not.toBeNull()
    expect(task('vocab').done).toBe(true) // no words yet
    expect(m.missing).toEqual(['qr', 'water', 'german', 'productive'])
    expect(store.dirty('task_completions').length).toBe(5)
  })

  it('does nothing when logged out', () => {
    const out = new Repo({ store, userId: () => null })
    expect(out.ensureMission(TODAY)).toBe(false)
    expect(store.all('mission_days')).toHaveLength(0)
  })

  it('ticks water by click, but not the automatic tasks', () => {
    repo.toggleTask(task('water').id)
    repo.toggleTask(task('qr').id)
    repo.toggleTask(task('german').id)
    expect(task('water').done).toBe(true)
    expect(task('qr').done).toBe(false)
    expect(task('german').done).toBe(false)
  })

  it('needs a productive kind before the productive task can be ticked', () => {
    repo.toggleTask(task('productive').id)
    expect(task('productive').done).toBe(false)
    repo.chooseProductive(today, 'portfolio')
    expect(task('productive').title).toBe('Work on my portfolio')
    repo.toggleTask(task('productive').id)
    expect(task('productive').done).toBe(true)
  })

  it('sets and clears "completed at" with the last required task', () => {
    const qr = task('qr')
    store.put('task_completions', [{ ...qr, done: true, updated_at: 5 }], false) // ticked on the phone
    repo.completeTask(today, 'german')
    repo.chooseProductive(today, 'project')
    repo.toggleTask(task('productive').id)
    expect(repo.mission().day!.completed_at).toBeNull()
    repo.toggleTask(task('water').id)
    expect(repo.mission().day!.completed_at).not.toBeNull()
    expect(repo.mission().missing).toEqual([])
    repo.toggleTask(task('water').id)
    expect(repo.mission().day!.completed_at).toBeNull()
  })

  it('adds and deletes your own tasks; fixed tasks cannot be deleted', () => {
    repo.addCustom(today, '  Call mum  ')
    repo.addCustom(today, '   ')
    const custom = task('custom')
    expect(custom.title).toBe('Call mum')
    expect(custom.required).toBe(false)
    repo.deleteTask(custom.id)
    repo.deleteTask(task('water').id)
    expect(repo.mission().tasks.map((t) => t.kind)).toEqual(['qr', 'water', 'german', 'vocab', 'productive'])
  })
})

describe('scenarios and words', () => {
  const s = SCENARIOS[0]

  it('finishing a scenario saves the score, adds its words due tomorrow, and ticks German practice', () => {
    const run = repo.startScenario(s)
    const r = repo.finishScenario(run, s.id, 3)
    expect(r.newWords).toHaveLength(s.vocabulary.length)
    expect(repo.finishedScenarioIds()).toEqual([s.id])
    expect(task('german').done).toBe(true)
    expect(repo.deck().every((w) => w.due_date === addDays(TODAY, 1) && w.stage === 0)).toBe(true)
    expect(store.get('scenario_progress', run)!.correct).toBe(3)
  })

  it('a word you already have keeps its schedule', () => {
    repo.finishScenario(repo.startScenario(s), s.id, 1)
    const id = vocabId(USER, s.vocabulary[0].de)
    store.put('vocabulary_items', [{ ...store.get('vocabulary_items', id)!, stage: 2, due_date: '2026-11-01' }], false)
    const again = repo.finishScenario(repo.startScenario(s), s.id, 2)
    expect(again.newWords).toEqual([])
    expect(store.get('vocabulary_items', id)!.stage).toBe(2)
  })

  it('a review moves each word and ticks the word review when every card has an answer', () => {
    repo.finishScenario(repo.startScenario(s), s.id, 1)
    today = addDays(TODAY, 1)
    expect(task('vocab').done).toBe(false) // words are due now, so no free tick
    const words = repo.reviewSession()
    expect(words).toHaveLength(s.vocabulary.length)
    words.forEach((w, i) => repo.answerWord(w.id, i !== 0))
    expect(repo.finishReview()).toBe(0)
    expect(task('vocab').done).toBe(true)
    expect(store.get('vocabulary_items', words[0].id)).toMatchObject({ stage: 0, due_date: addDays(today, 1) })
    expect(store.get('vocabulary_items', words[1].id)).toMatchObject({ stage: 1, due_date: addDays(today, 3) })
    expect(store.all('review_logs')).toHaveLength(words.length)
  })

  it('one session has at most 10 words; the rest stay due', () => {
    for (const sc of SCENARIOS.slice(0, 3)) repo.finishScenario(repo.startScenario(sc), sc.id, 0)
    today = addDays(TODAY, 1)
    const due = repo.dueCount()
    expect(due).toBeGreaterThan(10)
    const words = repo.reviewSession()
    expect(words).toHaveLength(10)
    words.forEach((w) => repo.answerWord(w.id, true))
    expect(repo.finishReview()).toBe(due - 10)
    expect(task('vocab').done).toBe(true)
  })
})

describe('progress', () => {
  it('shows the last 7 days and this week\'s emergency exits', () => {
    store.put('lock_events', [
      { id: 'e1', date: TODAY, type: 'emergency_exit', at: 1, detail: '', updated_at: 1, deleted: false },
      { id: 'e2', date: '2026-10-12', type: 'emergency_exit', at: 1, detail: '', updated_at: 1, deleted: false }, // last week
    ], false)
    const p = repo.progress()
    expect(p.week).toHaveLength(7)
    expect(p.week[6].date).toBe(TODAY)
    expect(p.exitsThisWeek).toBe(1)
    expect(p.scenariosTotal).toBe(30)
  })
})
