// Server entry point: load settings, open the database, run migrations, start listening.
import { loadConfig } from './config.js'
import { connect } from './db/connect.js'
import { migrate } from './db/migrations.js'
import { createApp } from './app.js'
import { realClaude } from './agent/claude.js'

const config = loadConfig()
const db = connect(config)
await migrate(db)

createApp(db, config, config.agentEnabled ? realClaude() : null).listen(config.port, () => {
  const where = config.databaseUrl ? 'Postgres' : `SQLite (${config.sqliteFile})`
  console.log(`GrowUp server on http://localhost:${config.port} using ${where}`)
  console.log(config.agentEnabled ? `German agent on (${config.claudeModel})` : 'German agent OFF: set ANTHROPIC_API_KEY in server/.env')
})
