// Update checks: is there a newer content pack or a newer app version on the server? (On start, then once a day.)
// Nothing is installed by itself: the screens show a banner, and you decide.
import { createHash } from 'node:crypto'
import { type ContentPack, isScenario, type Topic } from '@core/content'
import type { UpdateInfo } from '@core/updates'
import { updateState } from '@core/versions'
import { type Api, ApiError } from './api'

/** The same fingerprint the server makes: the scenarios as JSON, sorted by id. */
export const packSha = (scenarios: unknown[]) => createHash('sha256').update(JSON.stringify(scenarios)).digest('hex')

export class Updater {
  info: UpdateInfo = { content: null, app: null, checkedAt: null }

  constructor(
    private api: Api,
    private appVersion: string,
    private current: () => ContentPack,
    private now: () => number = Date.now,
  ) {}

  /** Asks the server. A failed part (offline) keeps what was known before. */
  async check(): Promise<UpdateInfo> {
    const pack = this.current()
    const [c, a] = await Promise.allSettled([this.api.latestContent(pack.version, pack.sha256, true), this.api.appVersion('windows')])
    let reached = false
    if (c.status === 'fulfilled') {
      reached = true
      this.info.content = c.value.up_to_date ? null : { version: c.value.version, count: c.value.count ?? 0 }
    }
    if (a.status === 'fulfilled') {
      reached = true
      const v = a.value
      const s = updateState(this.appVersion, v.version, v.min_version)
      this.info.app = s.available ? { version: v.version, changelog: v.changelog, url: v.download_url, required: s.required } : null
    } else if (a.reason instanceof ApiError && a.reason.status === 404) {
      reached = true
      this.info.app = null // nothing published yet
    }
    if (reached) this.info.checkedAt = this.now()
    return this.info
  }

  /** Downloads the newest pack and checks it. Throws with a plain message if something is wrong. */
  async downloadContent(): Promise<ContentPack> {
    const pack = this.current()
    const res = await this.api.latestContent(pack.version, pack.sha256, false)
    if (res.up_to_date) {
      this.info.content = null
      return pack
    }
    const scenarios = res.scenarios ?? []
    if (scenarios.length === 0 || !scenarios.every(isScenario)) throw new Error('The new scenarios look broken. Nothing was changed.')
    if (packSha(scenarios) !== res.sha256) throw new Error('The download was not complete. Try again.')
    this.info.content = null
    return { version: res.version, sha256: res.sha256, scenarios, topics: (res.topics ?? pack.topics) as Topic[] }
  }
}
