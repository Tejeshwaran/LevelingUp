// Command line: tells the apps that a new version exists. They then show a banner with a Download button.
//   npm run publish-version -- --platform android --version 0.2.0 --url https://example.com/app.apk --changelog "What changed"
//   Optional: --min 0.2.0   (older apps then say the update is needed)
import { randomUUID } from 'node:crypto'
import { loadConfig } from '../config.js'
import { connect } from '../db/connect.js'
import { migrate } from '../db/migrations.js'
import { Platform } from '../routes/versions.js'
import { compareVersions, VERSION_PATTERN } from '../versions/versions.js'

function arg(name: string): string | undefined {
  const i = process.argv.indexOf(`--${name}`)
  return i >= 0 ? process.argv[i + 1] : undefined
}

function fail(msg: string): never {
  console.error(`Not published: ${msg}`)
  console.error('Example: npm run publish-version -- --platform android --version 0.2.0 --url https://example.com/app.apk --changelog "What changed"')
  process.exit(1)
}

const platform = Platform.safeParse(arg('platform'))
if (!platform.success) fail('--platform must be android or windows.')
const version = arg('version') ?? ''
if (!VERSION_PATTERN.test(version)) fail('--version must look like 1.2.3.')
const min = arg('min') ?? '0.0.0'
if (!VERSION_PATTERN.test(min)) fail('--min must look like 1.2.3.')
if (compareVersions(min, version) > 0) fail('--min can not be newer than --version.')
const url = arg('url') ?? ''
if (!/^https:\/\/\S+$/.test(url)) fail('--url must be a full https:// link to the download.')
const changelog = (arg('changelog') ?? '').trim()
if (changelog.length > 2000) fail('--changelog is too long (2000 characters at most).')

const db = connect(loadConfig())
await migrate(db)
await db.insertInto('app_versions').values({
  id: randomUUID(), platform: platform.data, version, min_version: min, changelog, download_url: url, released_at: Date.now(),
}).execute()
console.log(`Published ${platform.data} ${version}. The apps show the banner on their next check (on start, then once a day).`)
await db.destroy()
