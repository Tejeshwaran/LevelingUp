// App versions: comparing x.y.z (shared vectors) and GET /app-version.
import { readFileSync } from 'node:fs'
import request from 'supertest'
import { describe, expect, it } from 'vitest'
import { compareVersions, updateState } from '../src/versions/versions.js'
import { setup } from './helpers.js'

const v = JSON.parse(readFileSync(new URL('../../shared/test-vectors/versions.json', import.meta.url), 'utf8'))

describe('versions (shared vectors)', () => {
  it.each(v.compare)('$a vs $b', (c: any) => expect(compareVersions(c.a, c.b)).toBe(c.result))
  it.each(v.update)('$name', (c: any) => expect(updateState(c.current, c.latest, c.min)).toEqual({ available: c.available, required: c.required }))
})

describe('GET /app-version', () => {
  const row = (platform: 'android' | 'windows', version: string, released_at: number) => ({
    id: `${platform}-${version}`, platform, version, min_version: '0.1.0', changelog: `About ${version}`,
    download_url: `https://example.com/${platform}-${version}`, released_at,
  })

  it('404 before anything is published; 400 for an unknown platform', async () => {
    const { app } = await setup()
    expect((await request(app).get('/app-version?platform=android')).status).toBe(404)
    expect((await request(app).get('/app-version?platform=ios')).status).toBe(400)
    expect((await request(app).get('/app-version')).status).toBe(400)
  })

  it('gives the newest release of the asked platform only', async () => {
    const { db, app } = await setup()
    await db.insertInto('app_versions').values([row('android', '0.2.0', 100), row('android', '0.3.0', 200), row('windows', '0.9.0', 300)]).execute()
    const res = await request(app).get('/app-version?platform=android')
    expect(res.status).toBe(200)
    expect(res.body).toEqual({
      platform: 'android', version: '0.3.0', min_version: '0.1.0', changelog: 'About 0.3.0',
      download_url: 'https://example.com/android-0.3.0', released_at: 200,
    })
    expect((await request(app).get('/app-version?platform=windows')).body.version).toBe('0.9.0')
  })
})
