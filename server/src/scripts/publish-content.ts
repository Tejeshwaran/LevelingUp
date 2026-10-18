// Command line: validates the scenarios and stores them as a new content pack if they changed.
//   npm run publish-content       (uses DATABASE_URL / SQLITE_FILE from .env)
import { loadConfig } from '../config.js'
import { connect } from '../db/connect.js'
import { migrate } from '../db/migrations.js'
import { validateScenarioDir } from '../content/scenario.js'
import { publishIfChanged } from '../content/packs.js'

const { scenarios, errors } = validateScenarioDir()
if (errors.length) {
  console.error(`Not published. Fix these first:\n`)
  for (const e of errors) console.error(`  - ${e}`)
  process.exit(1)
}
const db = connect(loadConfig())
await migrate(db)
const { version, published } = await publishIfChanged(db, scenarios)
console.log(published ? `Published content pack v${version} with ${scenarios.length} scenario(s).` : `Nothing changed. Pack v${version} is still the latest.`)
await db.destroy()
