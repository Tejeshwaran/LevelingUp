// What the screens can ask the app for. The preload script offers this as window.lu; the main process answers.
import type { FinishResult, MissionView, ProgressView } from '../data/repo'
import type { ProductiveKind, Vocab } from '../core/types'

export type { FinishResult, MissionView, ProgressView }

export interface SessionInfo {
  userId: string
  email: string
  serverUrl: string
}

export interface SyncStatus {
  state: 'idle' | 'syncing' | 'ok' | 'offline' | 'failed' | 'not_logged_in'
  lastSyncAt: number | null
  /** Changes made on this PC that are not on the server yet. */
  unsynced: number
  error: string | null
}

export interface AppInfo {
  version: string
  openAtLogin: boolean
  /** "Start with Windows" only works in the installed app. */
  canOpenAtLogin: boolean
}

export type LoginResult = { ok: true } | { ok: false; error: string }

export interface LuApi {
  session(): Promise<SessionInfo | null>
  lastServerUrl(): Promise<string>
  login(serverUrl: string, email: string, password: string, create: boolean): Promise<LoginResult>
  logout(): Promise<void>
  today(): Promise<string>

  mission(): Promise<MissionView>
  toggleTask(id: string): Promise<void>
  chooseProductive(date: string, kind: ProductiveKind): Promise<void>
  addTask(date: string, title: string): Promise<void>
  deleteTask(id: string): Promise<void>

  finishedScenarios(): Promise<string[]>
  startScenario(scenarioId: string): Promise<string>
  finishScenario(runId: string, scenarioId: string, correct: number): Promise<FinishResult>

  deck(): Promise<Vocab[]>
  reviewSession(date: string): Promise<Vocab[]>
  answerWord(wordId: string, knew: boolean, date: string): Promise<void>
  finishReview(date: string): Promise<number>

  progress(): Promise<ProgressView>

  syncNow(): Promise<SyncStatus>
  syncStatus(): Promise<SyncStatus>
  appInfo(): Promise<AppInfo>
  setOpenAtLogin(on: boolean): Promise<void>

  /** Called when data changed (here or from a sync). Returns a function that stops listening. */
  onChanged(cb: () => void): () => void
  onSync(cb: (s: SyncStatus) => void): () => void
}

/** Names the main process answers. Events (onChanged, onSync) are not calls. */
export const CALLS = [
  'session', 'lastServerUrl', 'login', 'logout', 'today',
  'mission', 'toggleTask', 'chooseProductive', 'addTask', 'deleteTask',
  'finishedScenarios', 'startScenario', 'finishScenario',
  'deck', 'reviewSession', 'answerWord', 'finishReview',
  'progress', 'syncNow', 'syncStatus', 'appInfo', 'setOpenAtLogin',
] as const satisfies readonly Exclude<keyof LuApi, 'onChanged' | 'onSync'>[]

export type CallName = (typeof CALLS)[number]
