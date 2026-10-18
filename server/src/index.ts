// Server entry point: load settings, open the database, run migrations, publish content, start listening.
import { loadConfig } from './config.js'
import { connect } from './db/connect.js'
import { migrate } from './db/migrations.js'
import { createApp } from './app.js'
import { validateScenarioDir } from './content/scenario.js'
import { publishIfChanged } from './content/packs.js'

const config = loadConfig()
const db = connect(config)
await migrate(db)

if (config.autoPublishContent) {
  const { scenarios, errors } = validateScenarioDir()
  if (errors.length) {
    console.error(`Content NOT published: ${errors.length} problem(s). Run "npm run validate-content" to see them.`)
  } else {
    const { version, published } = await publishIfChanged(db, scenarios)
    console.log(published ? `Published content pack v${version} (${scenarios.length} scenarios)` : `Content pack v${version} is up to date`)
  }
}

createApp(db, config).listen(config.port, () => {
  const where = config.databaseUrl ? 'Postgres' : `SQLite (${config.sqliteFile})`
  console.log(`Leveling Up server on http://localhost:${config.port} using ${where}`)
})
