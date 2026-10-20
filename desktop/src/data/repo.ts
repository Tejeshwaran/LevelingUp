// Everything the screens can do with your data: the mission, scenario runs, the word deck, and the progress summary.
// Every change is saved on this PC first (marked dirty); sync sends it to the server later.
import { BUILTIN_PACK, type ContentPack, type Scenario, userTurns } from '@core/content'
import { addDays, localDate, weekStart } from '@core/dates'
import { vocabId } from '@core/ids'
import {
  AUTOMATIC, chooseProductive, defaultMission, deleteTask, missingRequired, newCustom, REQUIRED_KINDS, setDone, updateCompletion, visible,
} from '@core/mission'
import { firstDue, isDue, pickSession, review } from '@core/srs'
import type { MissionDay, ProductiveKind, Task, TaskKind, Vocab } from '@core/types'
import { type XpSummary, xpSummary } from '@core/xp'
import type { Store } from './store'

export interface MissionView {
  date: string
  day: MissionDay | null
  tasks: Task[]
  missing: TaskKind[]
  dueWords: number
  xp: XpSummary
}

export interface FinishResult {
  correct: number
  total: number
  newWords: string[]
}

export interface DayResult {
  date: string
  complete: boolean
  done: number
}

export interface ProgressView {
  xp: XpSummary
  week: DayResult[]
  exitsThisWeek: number
  scenariosDone: number
  scenariosTotal: number
  words: number
  reviewsThisWeek: number
}

export interface RepoDeps {
  store: Store
  userId: () => string | null
  now?: () => number
  today?: () => string
  newId?: () => string
  /** The scenarios in use now (built in, or a newer pack from the server). */
  content?: () => ContentPack
}

export class Repo {
  private store: Store
  private userId: () => string | null
  private now: () => number
  today: () => string
  private newId: () => string

  constructor(d: RepoDeps) {
    this.store = d.store
    this.userId = d.userId
    this.now = d.now ?? Date.now
    this.today = d.today ?? (() => localDate())
    this.newId = d.newId ?? (() => crypto.randomUUID())
    this.content = d.content ?? (() => BUILTIN_PACK)
  }

  private content: () => ContentPack

  // ---- Mission ----

  /** Makes sure the day and its 5 tasks exist, and ticks task 4 on a day with nothing to review. Safe to call often. */
  ensureMission(date: string): boolean {
    const userId = this.userId()
    if (!userId) return false
    const { day, tasks } = defaultMission(userId, date)
    this.store.tx(() => {
      if (!this.store.get('mission_days', day.id)) this.store.put('mission_days', [day], true)
      const missing = tasks.filter((t) => !this.store.get('task_completions', t.id))
      if (missing.length) this.store.put('task_completions', missing, true)
    })
    this.tickReviewIfNothingDue(date)
    return true
  }

  /** Task 4 ticks itself on a day with no words due (for example day 1). Otherwise the mission could never be complete. */
  private tickReviewIfNothingDue(date: string) {
    if (this.dueCount(date) > 0) return
    const task = this.store.byDate('task_completions', date).find((t) => t.kind === 'vocab' && !t.deleted)
    if (task && !task.done) this.change(date, () => [setDone(task, true, this.now())])
  }

  mission(date = this.today()): MissionView {
    this.ensureMission(date)
    const tasks = this.store.byDate('task_completions', date)
    return { date, day: this.dayOf(date) ?? null, tasks: visible(tasks), missing: missingRequired(tasks), dueWords: this.dueCount(date), xp: this.xp(date) }
  }

  /** Clicking only works for tasks you tick yourself. Automatic ones tick when you do the thing. */
  toggleTask(taskId: string): void {
    const task = this.store.get('task_completions', taskId)
    if (!task || task.deleted || AUTOMATIC.includes(task.kind)) return
    if (task.kind === 'productive' && !this.dayOf(task.date)?.productive_kind) return
    this.change(task.date, () => [setDone(task, !task.done, this.now())])
  }

  chooseProductive(date: string, kind: ProductiveKind): void {
    this.change(date, () => {
      const day = this.dayOf(date)
      const task = this.store.byDate('task_completions', date).find((t) => t.kind === 'productive' && !t.deleted)
      if (!day || !task) return []
      const next = chooseProductive(day, task, kind, this.now())
      if (!next) return []
      this.store.put('mission_days', [next.day], true)
      return [next.task]
    })
  }

  addCustom(date: string, title: string): void {
    this.change(date, () => {
      const t = newCustom(title, date, this.store.byDate('task_completions', date), this.now(), this.newId())
      return t ? [t] : []
    })
  }

  deleteTask(taskId: string): void {
    const task = this.store.get('task_completions', taskId)
    if (!task) return
    this.change(task.date, () => {
      const t = deleteTask(task, this.now())
      return t ? [t] : []
    })
  }

  /** Ticks an automatic task (German practice, word review) when you finished the thing. */
  completeTask(date: string, kind: TaskKind): void {
    this.ensureMission(date)
    this.change(date, () => {
      const task = this.store.byDate('task_completions', date).find((t) => t.kind === kind && !t.deleted)
      return task && !task.done ? [setDone(task, true, this.now())] : []
    })
  }

  private dayOf(date: string): MissionDay | undefined {
    return this.store.byDate('mission_days', date).find((d) => !d.deleted)
  }

  /** Saves changed tasks and keeps the day's "completed at" right. */
  private change(date: string, block: () => Task[]) {
    this.store.tx(() => {
      const changed = block()
      if (changed.length) this.store.put('task_completions', changed, true)
      const day = this.dayOf(date)
      if (!day) return
      const next = updateCompletion(day, this.store.byDate('task_completions', date), this.now())
      if (next) this.store.put('mission_days', [next], true)
    })
  }

  // ---- Unterwegs scenarios ----

  finishedScenarioIds(): string[] {
    const ids = this.store.all('scenario_progress').filter((p) => p.finished_at !== null && !p.deleted).map((p) => p.scenario_id)
    return [...new Set(ids)]
  }

  /** Starts a run. Returns its id. */
  startScenario(s: Scenario): string {
    const now = this.now()
    const id = this.newId()
    this.store.put('scenario_progress', [{
      id, scenario_id: s.id, pack_version: this.content().version, date: this.today(), started_at: now, finished_at: null,
      correct: 0, total: userTurns(s), updated_at: now, deleted: false,
    }], true)
    return id
  }

  /**
   * Finishes a run: saves the score, adds the scenario's words to your deck (due tomorrow; words you already
   * have keep their review schedule) and ticks task 3, "German practice".
   * s is the copy the run started with, so a new pack downloaded meanwhile changes nothing.
   */
  finishScenario(progressId: string, s: Scenario, correct: number): FinishResult {
    const now = this.now()
    const today = this.today()
    const userId = this.userId()
    const added: string[] = []
    this.store.tx(() => {
      const run = this.store.get('scenario_progress', progressId)
      if (run) this.store.put('scenario_progress', [{ ...run, finished_at: now, correct, updated_at: now }], true)
      if (userId) {
        const fresh: Vocab[] = []
        for (const v of s.vocabulary) {
          const id = vocabId(userId, v.de)
          const have = this.store.get('vocabulary_items', id)
          if ((have && !have.deleted) || fresh.some((w) => w.id === id)) continue
          fresh.push({
            id, german: v.de, english: v.en, example: v.example, stage: 0, due_date: firstDue(today), last_reviewed_at: null,
            source_scenario_id: s.id, created_at: now, updated_at: now, deleted: false,
          })
        }
        if (fresh.length) this.store.put('vocabulary_items', fresh, true)
        added.push(...fresh.map((w) => w.german))
      }
    })
    this.completeTask(today, 'german')
    return { correct, total: userTurns(s), newWords: added }
  }

  // ---- Word review ----

  /** Every word, soonest due first. */
  deck(): Vocab[] {
    return this.store.all('vocabulary_items').filter((w) => !w.deleted)
      .sort((a, b) => (a.due_date < b.due_date ? -1 : a.due_date > b.due_date ? 1 : a.created_at - b.created_at))
  }

  dueCount(date = this.today()): number {
    return this.store.all('vocabulary_items').filter((w) => isDue(w, date)).length
  }

  /** The words for one session (at most 10), oldest due first. */
  reviewSession(date = this.today()): Vocab[] {
    return pickSession(this.store.all('vocabulary_items'), date)
  }

  /** Saves one answer right away: the word moves to its next date, and the review log gets a line. */
  answerWord(wordId: string, knew: boolean, date = this.today()): void {
    const w = this.store.get('vocabulary_items', wordId)
    if (!w) return
    const now = this.now()
    const step = review(w.stage, knew, date)
    this.store.tx(() => {
      this.store.put('vocabulary_items', [{ ...w, stage: step.stage, due_date: step.due_date, last_reviewed_at: now, updated_at: now }], true)
      this.store.put('review_logs', [{ id: this.newId(), vocab_id: w.id, date, reviewed_at: now, correct: knew, updated_at: now, deleted: false }], true)
    })
  }

  /** Every word in the session has an answer: tick task 4. Returns how many words are still due. */
  finishReview(date = this.today()): number {
    this.completeTask(date, 'vocab')
    return this.dueCount(date)
  }

  // ---- Progress ----

  /** Level, XP and streaks, counted from all ticked tasks. Same numbers as on the phone. */
  xp(today = this.today()): XpSummary {
    return xpSummary(this.store.all('task_completions'), today)
  }

  progress(today = this.today()): ProgressView {
    const week: DayResult[] = []
    for (let i = 6; i >= 0; i--) {
      const date = addDays(today, -i)
      const tasks = this.store.byDate('task_completions', date)
      const missing = missingRequired(tasks)
      week.push({ date, complete: tasks.length > 0 && missing.length === 0, done: REQUIRED_KINDS.length - missing.length })
    }
    const monday = weekStart(today)
    const inWeek = (d: string) => d >= monday && d <= today
    return {
      xp: this.xp(today),
      week,
      exitsThisWeek: this.store.all('lock_events').filter((e) => !e.deleted && e.type === 'emergency_exit' && inWeek(e.date)).length,
      scenariosDone: this.finishedScenarioIds().length,
      scenariosTotal: this.content().scenarios.length,
      words: this.deck().length,
      reviewsThisWeek: this.store.all('review_logs').filter((r) => !r.deleted && inWeek(r.date)).length,
    }
  }
}
