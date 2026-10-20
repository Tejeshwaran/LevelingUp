// The app's own small settings file (in %APPDATA%\Leveling Up): server address, login, sync position.
// The login token is encrypted with Windows' own protection (safeStorage = DPAPI) and never stored as plain text.
import { existsSync, readFileSync, renameSync, writeFileSync } from 'node:fs'
import { app, safeStorage } from 'electron'
import server from '@shared/server.json'

/** The installed app talks to the live server; a dev run talks to the server on this PC. */
export const DEFAULT_SERVER_URL = app.isPackaged ? server.production_url : 'http://localhost:3000'

interface ConfigData {
  serverUrl: string
  userId: string | null
  email: string | null
  tokenEnc: string | null
  cursor: number
  lastSyncAt: number | null
  trayHintShown: boolean
  /** "Later" on the app update banner: hide it for this version. */
  dismissedAppVersion: string | null
}

const EMPTY: ConfigData = {
  serverUrl: DEFAULT_SERVER_URL, userId: null, email: null, tokenEnc: null, cursor: 0, lastSyncAt: null, trayHintShown: false,
  dismissedAppVersion: null,
}

export class Config {
  data: ConfigData
  /** Used when Windows can't encrypt: the token then lives only in memory, so you log in again after a restart. */
  private memoryToken: string | null = null
  private tokenCache: string | null | undefined

  constructor(private file: string) {
    let saved: Partial<ConfigData> = {}
    try {
      if (existsSync(file)) saved = JSON.parse(readFileSync(file, 'utf8'))
    } catch {
      saved = {} // a broken file: start fresh (the server still has your data)
    }
    this.data = { ...EMPTY, ...saved }
  }

  save() {
    const tmp = `${this.file}.tmp`
    writeFileSync(tmp, JSON.stringify(this.data, null, 2))
    renameSync(tmp, this.file)
  }

  token(): string | null {
    if (this.tokenCache !== undefined) return this.tokenCache
    if (this.memoryToken) return (this.tokenCache = this.memoryToken)
    if (!this.data.tokenEnc || !safeStorage.isEncryptionAvailable()) return (this.tokenCache = null)
    try {
      return (this.tokenCache = safeStorage.decryptString(Buffer.from(this.data.tokenEnc, 'base64')))
    } catch {
      return (this.tokenCache = null)
    }
  }

  saveLogin(token: string, userId: string, email: string, serverUrl: string) {
    if (safeStorage.isEncryptionAvailable()) {
      this.data.tokenEnc = safeStorage.encryptString(token).toString('base64')
      this.memoryToken = null
    } else {
      this.data.tokenEnc = null
      this.memoryToken = token
    }
    this.tokenCache = token
    Object.assign(this.data, { userId, email, serverUrl })
    this.save()
  }

  /** The server said the token is no longer valid. Your cached data and user stay. */
  expireToken() {
    this.data.tokenEnc = null
    this.memoryToken = null
    this.tokenCache = null
    this.save()
  }

  /** Log out: forget the login and the sync position. The server address stays. */
  clearLogin() {
    this.expireToken()
    Object.assign(this.data, { userId: null, email: null, cursor: 0, lastSyncAt: null })
    this.save()
  }

  saveSync(cursor: number, at: number) {
    this.data.cursor = cursor
    this.data.lastSyncAt = at
    this.save()
  }
}
