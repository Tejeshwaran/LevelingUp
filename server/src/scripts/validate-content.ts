// Command line: checks every scenario file in /shared/content/scenarios. Exit code 1 if any problem.
//   npm run validate-content
import { validateScenarioDir, SCENARIO_DIR } from '../content/scenario.js'

const { scenarios, errors } = validateScenarioDir()
if (errors.length) {
  console.error(`${errors.length} problem(s) in ${SCENARIO_DIR}:\n`)
  for (const e of errors) console.error(`  - ${e}`)
  process.exit(1)
}
const drafts = scenarios.filter((s) => s.status === 'draft').length
console.log(`All ${scenarios.length} scenario(s) are valid. ${drafts} still marked "draft".`)
