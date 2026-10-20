// Tests for the scenario validator, content pack publishing, and GET /content/latest.
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, describe, expect, it } from 'vitest'
import request from 'supertest'
import { setup } from './helpers.js'
import { SCENARIO_DIR, SCHEMA_FILE, TOPICS, scenarioJsonSchema, validateScenarioDir, type Scenario } from '../src/content/scenario.js'
import { BUILTIN_FILE, builtinManifest, publishIfChanged } from '../src/content/packs.js'

const sample: Scenario = JSON.parse(readFileSync(join(SCENARIO_DIR, 'bewerbung-01.json'), 'utf8'))
const clone = (): Scenario => structuredClone(sample)

let dirs: string[] = []
afterEach(() => {
  dirs.forEach((d) => rmSync(d, { recursive: true, force: true }))
  dirs = []
})

/** Writes files into a fresh temp folder and validates it. */
function check(files: Record<string, unknown>) {
  const dir = mkdtempSync(join(tmpdir(), 'scenarios-'))
  dirs.push(dir)
  for (const [name, body] of Object.entries(files)) writeFileSync(join(dir, name), typeof body === 'string' ? body : JSON.stringify(body))
  return validateScenarioDir(dir)
}

describe('scenario validator', () => {
  it('accepts every scenario in /shared/content/scenarios', () => {
    const r = validateScenarioDir()
    expect(r.errors).toEqual([])
    expect(r.scenarios.length).toBeGreaterThan(0)
  })

  it('the starter set: 30 scenarios, 3 per topic, both levels, 8–12 turns', () => {
    const { scenarios } = validateScenarioDir()
    expect(scenarios).toHaveLength(30)
    for (const t of TOPICS) expect(scenarios.filter((s) => s.topic === t.id).length).toBeGreaterThanOrEqual(3)
    expect(scenarios.some((s) => s.level === 'B2')).toBe(true)
    expect(scenarios.some((s) => s.level === 'C1')).toBe(true)
    for (const s of scenarios) expect(s.turns.filter((t) => t.type === 'user').length).toBeGreaterThanOrEqual(4)
  })

  it('the editor schema file is up to date (run: npm run validate-content -- --write-schema)', () => {
    expect(readFileSync(SCHEMA_FILE, 'utf8')).toBe(scenarioJsonSchema())
  })

  it('accepts a good file', () => {
    expect(check({ 'bewerbung-01.json': sample }).errors).toEqual([])
  })

  const bad: [string, (s: Scenario) => unknown, RegExp][] = [
    ['too few turns', (s) => { s.turns = s.turns.slice(0, 7) }, /turns/],
    ['too many turns', (s) => { s.turns = [...s.turns, ...s.turns.slice(0, 3)] }, /turns/],
    ['too few words', (s) => { s.vocabulary = s.vocabulary.slice(0, 4) }, /vocabulary/],
    ['too many words', (s) => { s.vocabulary = [...s.vocabulary, ...s.vocabulary.slice(0, 3).map((v) => ({ ...v, de: v.de + ' x' }))] }, /vocabulary/],
    ['only one wrong option', (s) => { (s.turns[1] as any).wrong = ['nur eins'] }, /wrong/],
    ['three wrong options', (s) => { (s.turns[1] as any).wrong = ['a', 'b', 'c'] }, /wrong/],
    ['a wrong option equals the correct one', (s) => { (s.turns[1] as any).wrong[0] = (s.turns[1] as any).correct }, /different/],
    ['empty note', (s) => { (s.turns[1] as any).note_en = '  ' }, /note_en/],
    ['unknown topic', (s) => { s.topic = 'kino' }, /topic/],
    ['unknown level', (s) => { (s as any).level = 'A1' }, /level/],
    ['missing status', (s) => { delete (s as any).status }, /status/],
    ['unknown status', (s) => { (s as any).status = 'final' }, /status/],
    ['unknown turn type', (s) => { (s.turns[0] as any).type = 'narrator' }, /turns/],
    ['extra field', (s) => { (s as any).audio = 'x.mp3' }, /audio|Unrecognized/],
    ['bad id', (s) => { s.id = 'Bewerbung 01' }, /id/],
    ['same word twice', (s) => { s.vocabulary[1] = { ...s.vocabulary[0] } }, /twice/],
    ['no user turns', (s) => { s.turns = s.turns.map((t) => (t.type === 'user' ? { type: 'partner', de: 'Ja.', en: 'Yes.' } : t)) as Scenario['turns'] }, /user turn/],
  ]
  it.each(bad)('rejects: %s', (_name, change, expected) => {
    const s = clone()
    change(s)
    const r = check({ [`${s.id}.json`]: s })
    expect(r.errors.length).toBeGreaterThan(0)
    expect(r.errors.join('\n')).toMatch(expected)
  })

  it('rejects a file name that does not match the id', () => {
    expect(check({ 'other-name.json': sample }).errors.join()).toMatch(/file name/)
  })

  it('rejects the same id in two files', () => {
    const r = check({ 'bewerbung-01.json': sample, 'zz.json': sample })
    expect(r.errors.join()).toMatch(/also used/)
  })

  it('rejects broken JSON and an empty folder', () => {
    expect(check({ 'x.json': '{ not json' }).errors.join()).toMatch(/not valid JSON/)
    expect(check({}).errors.join()).toMatch(/no scenario files/)
  })
})

describe('content packs', () => {
  it('publishes v1, ignores unchanged content, and publishes v2 on change', async () => {
    const { db } = await setup()
    expect(await publishIfChanged(db, [sample])).toEqual({ version: 1, published: true })
    expect(await publishIfChanged(db, [sample])).toEqual({ version: 1, published: false })
    const changed = { ...clone(), title: 'Neuer Titel' }
    expect(await publishIfChanged(db, [changed])).toEqual({ version: 2, published: true })
  })

  it('the same scenarios in a different order are the same pack', async () => {
    const { db } = await setup()
    const other = { ...clone(), id: 'bewerbung-99' }
    await publishIfChanged(db, [sample, other])
    expect((await publishIfChanged(db, [other, sample])).published).toBe(false)
  })

  it('GET /content/latest: 404 before any pack, then the pack, then "up to date"', async () => {
    const { db, app } = await setup()
    expect((await request(app).get('/content/latest')).status).toBe(404)
    await publishIfChanged(db, [sample])

    const full = await request(app).get('/content/latest')
    expect(full.status).toBe(200)
    expect(full.body).toMatchObject({ up_to_date: false, version: 1 })
    expect(full.body.scenarios[0].id).toBe('bewerbung-01')
    expect(full.body.sha256).toMatch(/^[0-9a-f]{64}$/)

    const same = await request(app).get('/content/latest?have=1')
    expect(same.body).toEqual({ up_to_date: true, version: 1, sha256: full.body.sha256 })
    expect((await request(app).get('/content/latest?have=x')).status).toBe(400)
    expect((await request(app).get('/content/latest?sha=nothex')).status).toBe(400)
  })

  it('the full pack brings the topics; meta=1 brings only the version and count', async () => {
    const { db, app } = await setup()
    await publishIfChanged(db, [sample])
    const full = await request(app).get('/content/latest')
    expect(full.body.topics).toEqual(TOPICS)
    expect(full.body.count).toBe(1)
    const meta = await request(app).get('/content/latest?meta=1')
    expect(meta.body).toMatchObject({ up_to_date: false, version: 1, count: 1 })
    expect(meta.body.scenarios).toBeUndefined()
  })

  it('sha decides: same content is up to date even with an old number; other content is offered', async () => {
    const { db, app } = await setup()
    await publishIfChanged(db, [sample])
    await publishIfChanged(db, [{ ...clone(), title: 'Neu' }])
    const latest = (await request(app).get('/content/latest')).body
    expect((await request(app).get(`/content/latest?have=0&sha=${latest.sha256}`)).body.up_to_date).toBe(true)
    // An app that had pack 5 from another server, with other content, still gets this one.
    expect((await request(app).get(`/content/latest?have=5&sha=${'0'.repeat(64)}`)).body.up_to_date).toBe(false)
  })

  it('the fingerprint of the built-in scenarios is up to date (run: npm run validate-content -- --write)', () => {
    const { scenarios } = validateScenarioDir()
    expect(readFileSync(BUILTIN_FILE, 'utf8')).toBe(builtinManifest(scenarios))
  })

  it('apps that send the built-in fingerprint get "up to date" from a server that published the same scenarios', async () => {
    const { db, app } = await setup()
    const { scenarios } = validateScenarioDir()
    await publishIfChanged(db, scenarios)
    const sha = JSON.parse(readFileSync(BUILTIN_FILE, 'utf8')).sha256
    expect((await request(app).get(`/content/latest?have=0&sha=${sha}&meta=1`)).body.up_to_date).toBe(true)
  })
})
