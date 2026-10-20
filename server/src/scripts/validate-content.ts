// Command line: checks every scenario file in /shared/content/scenarios. Exit code 1 if any problem.
//   npm run validate-content             check the files
//   npm run validate-content -- --write  also rewrite shared/content/scenario.schema.json and
//                                        shared/content/builtin-pack.json (run it after changing scenarios)
import { writeFileSync } from 'node:fs'
import { validateScenarioDir, scenarioJsonSchema, SCENARIO_DIR, SCHEMA_FILE } from '../content/scenario.js'
import { BUILTIN_FILE, builtinManifest } from '../content/packs.js'

const write = process.argv.includes('--write') || process.argv.includes('--write-schema')
if (write) {
  writeFileSync(SCHEMA_FILE, scenarioJsonSchema())
  console.log(`Wrote ${SCHEMA_FILE}`)
}

const { scenarios, errors } = validateScenarioDir()
if (errors.length) {
  console.error(`${errors.length} problem(s) in ${SCENARIO_DIR}:\n`)
  for (const e of errors) console.error(`  - ${e}`)
  process.exit(1)
}
if (write) {
  writeFileSync(BUILTIN_FILE, builtinManifest(scenarios))
  console.log(`Wrote ${BUILTIN_FILE}`)
}
const drafts = scenarios.filter((s) => s.status === 'draft').length
const byLevel = (l: string) => scenarios.filter((s) => s.level === l).length
console.log(`All ${scenarios.length} scenario(s) are valid (B2: ${byLevel('B2')}, C1: ${byLevel('C1')}). ${drafts} still marked "draft".`)
