// The one place that talks to the Claude API. Tests replace it with a fake.
import Anthropic from '@anthropic-ai/sdk'

export type CreateParams = Anthropic.Beta.Messages.MessageCreateParamsNonStreaming
export type ClaudeCall = (params: CreateParams) => Promise<Anthropic.Beta.Messages.BetaMessage>

/** Real client. Reads ANTHROPIC_API_KEY from the environment; the key never leaves the server. */
export function realClaude(): ClaudeCall {
  const client = new Anthropic({ timeout: 60_000, maxRetries: 2 })
  return (params) => client.beta.messages.create(params)
}
