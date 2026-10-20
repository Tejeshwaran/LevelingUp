// Update checks, pack download and the saved pack, plus the shared version rules.
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILTIN_PACK, type ContentPack, SCENARIOS } from '@core/content'
import { compareVersions, updateState } from '@core/versions'
import { Api, type FetchFn } from '@data/api'
import { ContentStore } from '@data/content-store'
import { packSha, Updater } from '@data/updates'

const vectors = JSON.parse(readFileSync(new URL('../../shared/test-vectors/versions.json', import.meta.url), 'utf8'))

describe('versions (shared vectors)', () => {
  it.each(vectors.compare as { a: string; b: string; result: number }[])('$a vs $b', (c) => expect(compareVersions(c.a, c.b)).toBe(c.result))
  it.each(vectors.update as { name: string; current: string; latest: string; min: string; available: boolean; required: boolean }[])('$name', (c) =>
    expect(updateState(c.current, c.latest, c.min)).toEqual({ available: c.available, required: c.required }))
})

describe('built-in pack', () => {
  it('has a fingerprint and the 30 scenarios', () => {
    expect(packSha(SCENARIOS.map((s) => s))).toHaveLength(64)
    expect(BUILTIN_PACK.sha256).toMatch(/^[0-9a-f]{64}$/)
    expect(BUILTIN_PACK.scenarios).toHaveLength(30)
  })
})

/** A fake server answering by URL. */
function server(routes: Record<string, { status?: number; body?: unknown } | 'offline'>) {
  const asked: string[] = []
  const fetchFn: FetchFn = async (url) => {
    asked.push(url)
    const key = Object.keys(routes).find((k) => url.includes(k))
    const r = key ? routes[key] : { status: 404, body: { error: 'nope' } }
    if (r === 'offline') throw new Error('offline')
    return { ok: (r.status ?? 200) < 400, status: r.status ?? 200, json: async () => r.body }
  }
  return { asked, api: new Api(() => 'http://test', fetchFn) }
}

const newer = SCENARIOS.slice(0, 2).map((s) => ({ ...s, title: `${s.title} (neu)` }))
const newerSha = packSha(newer)

describe('Updater', () => {
  it('offers a newer pack and a newer app version', async () => {
    const srv = server({
      '/content/latest': { body: { up_to_date: false, version: 3, sha256: newerSha, count: 2 } },
      '/app-version': { body: { version: '0.2.0', min_version: '0.1.0', changelog: 'Neu', download_url: 'https://x.test/a.exe', released_at: 1 } },
    })
    const u = new Updater(srv.api, '0.1.0', () => BUILTIN_PACK, () => 42)
    const info = await u.check()
    expect(info).toEqual({
      content: { version: 3, count: 2 },
      app: { version: '0.2.0', changelog: 'Neu', url: 'https://x.test/a.exe', required: false },
      checkedAt: 42,
    })
    expect(srv.asked[0]).toContain(`sha=${BUILTIN_PACK.sha256}`)
    expect(srv.asked[0]).toContain('meta=1')
  })

  it('nothing new: no banners; no version published yet is fine', async () => {
    const srv = server({ '/content/latest': { body: { up_to_date: true, version: 2, sha256: BUILTIN_PACK.sha256 } } })
    const info = await new Updater(srv.api, '0.1.0', () => BUILTIN_PACK).check()
    expect(info.content).toBeNull()
    expect(info.app).toBeNull()
  })

  it('offline keeps what was known before', async () => {
    let online = true
    const fetchFn: FetchFn = async (url) => {
      if (!online) throw new Error('offline')
      return { ok: true, status: 200, json: async () => (url.includes('content') ? { up_to_date: false, version: 3, sha256: newerSha, count: 2 } : { version: '0.1.0', min_version: '0.1.0', changelog: '', download_url: 'https://x', released_at: 1 }) }
    }
    const u = new Updater(new Api(() => 'http://test', fetchFn), '0.1.0', () => BUILTIN_PACK, () => 1)
    await u.check()
    online = false
    const info = await u.check()
    expect(info.content).toEqual({ version: 3, count: 2 })
    expect(info.checkedAt).toBe(1)
  })

  it('downloads a pack and checks its fingerprint', async () => {
    const ok = server({ '/content/latest': { body: { up_to_date: false, version: 3, sha256: newerSha, scenarios: newer, topics: BUILTIN_PACK.topics } } })
    const pack = await new Updater(ok.api, '0.1.0', () => BUILTIN_PACK).downloadContent()
    expect(pack.version).toBe(3)
    expect(pack.scenarios.map((s) => s.title)).toEqual(newer.map((s) => s.title))

    const cut = server({ '/content/latest': { body: { up_to_date: false, version: 3, sha256: newerSha, scenarios: newer.slice(0, 1) } } })
    await expect(new Updater(cut.api, '0.1.0', () => BUILTIN_PACK).downloadContent()).rejects.toThrow(/not complete/)

    const broken = server({ '/content/latest': { body: { up_to_date: false, version: 3, sha256: packSha([{ id: 'x' }]), scenarios: [{ id: 'x' }] } } })
    await expect(new Updater(broken.api, '0.1.0', () => BUILTIN_PACK).downloadContent()).rejects.toThrow(/look broken/)
  })
})

describe('ContentStore', () => {
  let dir = ''
  afterEach(() => rmSync(dir, { recursive: true, force: true }))
  const pack: ContentPack = { version: 3, sha256: newerSha, scenarios: newer, topics: BUILTIN_PACK.topics }

  it('uses the built-in pack, then a saved pack after restart', () => {
    dir = mkdtempSync(join(tmpdir(), 'lu-content-'))
    const file = join(dir, 'pack.json')
    expect(new ContentStore(file).current.version).toBe(0)
    new ContentStore(file).save(pack)
    expect(new ContentStore(file).current).toEqual(pack)
  })

  it('drops a saved pack when the app came with other built-in scenarios, or when the file is broken', () => {
    dir = mkdtempSync(join(tmpdir(), 'lu-content-'))
    const file = join(dir, 'pack.json')
    new ContentStore(file).save(pack)
    const updatedApp = { ...BUILTIN_PACK, sha256: 'f'.repeat(64) }
    expect(new ContentStore(file, updatedApp).current).toBe(updatedApp)
    writeFileSync(file, '{ not json')
    expect(new ContentStore(file).current).toBe(BUILTIN_PACK)
  })
})
