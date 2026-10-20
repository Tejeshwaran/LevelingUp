// Talking to the Leveling Up server: log in, create an account, sync. Plain fetch, no extra library.
import type { TableName, Tables } from '@core/types'

export type Changes = { [T in TableName]?: Tables[T][] }

export interface SyncResponse {
  changes: { [T in TableName]?: (Tables[T] & { server_seq?: number })[] }
  cursor: number
  has_more: boolean
}

export interface AuthResponse {
  token: string
  user: { id: string; email: string }
}

/** A failed request. status 0 = no answer at all (offline or wrong address). */
export class ApiError extends Error {
  constructor(public status: number, public code: string | null, message: string) {
    super(message)
  }
}

export type FetchFn = (url: string, init: { method: string; headers: Record<string, string>; body?: string }) => Promise<{
  ok: boolean
  status: number
  json(): Promise<unknown>
}>

/** Same words as the phone uses. */
export function messageFor(status: number, code: string | null): string {
  switch (code) {
    case 'wrong_email_or_password': return 'Wrong email or password.'
    case 'email_taken': return 'That email already has an account. Log in instead.'
    case 'registration_closed': return 'New accounts are turned off on the server.'
    case 'invalid_input': return 'Use a real email and a password with at least 8 characters.'
  }
  if (status === 0) return "Can't reach the server. Check your internet and that the server is running."
  if (status === 429) return 'Too many tries. Wait 15 minutes.'
  return `Server error (${status}). Try again.`
}

export class Api {
  constructor(private baseUrl: () => string, private fetchFn: FetchFn = fetch as unknown as FetchFn) {}

  private async call<T>(path: string, method: string, body?: unknown, token?: string): Promise<T> {
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (token) headers.Authorization = `Bearer ${token}`
    let res: Awaited<ReturnType<FetchFn>>
    try {
      res = await this.fetchFn(this.baseUrl().replace(/\/+$/, '') + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
    } catch {
      throw new ApiError(0, null, messageFor(0, null))
    }
    const data = (await res.json().catch(() => null)) as { error?: string } | null
    if (!res.ok) {
      const code = data?.error ?? null
      throw new ApiError(res.status, code, messageFor(res.status, code))
    }
    return data as T
  }

  login(email: string, password: string) {
    return this.call<AuthResponse>('/auth/login', 'POST', { email, password })
  }

  register(email: string, password: string) {
    return this.call<AuthResponse>('/auth/register', 'POST', { email, password })
  }

  sync(token: string, since: number, changes: Changes) {
    return this.call<SyncResponse>('/sync', 'POST', { since, changes }, token)
  }

  /** The newest content pack, or "up to date" when sha matches. meta = only version and count. No login needed. */
  latestContent(have: number, sha: string, meta: boolean) {
    return this.call<ContentResponse>(`/content/latest?have=${have}&sha=${sha}${meta ? '&meta=1' : ''}`, 'GET')
  }

  /** The newest app version for this platform. 404 when none was published. No login needed. */
  appVersion(platform: 'windows' | 'android') {
    return this.call<AppVersionResponse>(`/app-version?platform=${platform}`, 'GET')
  }
}

export interface ContentResponse {
  up_to_date: boolean
  version: number
  sha256: string
  count?: number
  topics?: unknown[]
  scenarios?: unknown[]
}

export interface AppVersionResponse {
  version: string
  min_version: string
  changelog: string
  download_url: string
  released_at: number
}
