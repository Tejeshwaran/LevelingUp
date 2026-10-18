// Reads settings from environment variables (.env locally, Render dashboard in production).
import 'dotenv/config'

export interface Config {
  port: number
  databaseUrl: string | null
  sqliteFile: string
  jwtSecret: string
  allowRegistration: boolean
  /** Max login/register attempts per IP per 15 minutes. */
  authRateLimit: number
  /** True when ANTHROPIC_API_KEY is set. The key itself stays in the environment. */
  agentEnabled: boolean
  claudeModel: string
  /** Max learner messages per user per 24 hours, so a bug can't burn API money. */
  agentDailyLimit: number
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const jwtSecret = env.JWT_SECRET ?? ''
  if (jwtSecret.length < 32) {
    throw new Error('JWT_SECRET is missing or shorter than 32 characters. See server/.env.example.')
  }
  return {
    port: Number(env.PORT ?? 3000),
    databaseUrl: env.DATABASE_URL ? env.DATABASE_URL : null,
    sqliteFile: env.SQLITE_FILE ?? './growup.sqlite',
    jwtSecret,
    allowRegistration: env.ALLOW_REGISTRATION === 'true',
    authRateLimit: Number(env.AUTH_RATE_LIMIT ?? 20),
    agentEnabled: Boolean(env.ANTHROPIC_API_KEY),
    claudeModel: env.CLAUDE_MODEL || 'claude-sonnet-5-5',
    agentDailyLimit: Number(env.AGENT_DAILY_LIMIT ?? 200),
  }
}
