// Pure last-write-wins rules for sync. No database here, so it is easy to test.

/** A device clock may be wrong. Times further than this into the future are pulled back to "now". */
export const MAX_FUTURE_MS = 5 * 60 * 1000

/**
 * Should the incoming record replace the stored one?
 * - Nothing stored yet → yes.
 * - Incoming is newer → yes.
 * - Same time or older → no. The server keeps what it has and sends it back,
 *   so the device ends up with the same version.
 */
export function incomingWins(stored: { updated_at: number } | undefined, incoming: { updated_at: number }): boolean {
  if (!stored) return true
  return incoming.updated_at > stored.updated_at
}

/** Pull a too-far-future timestamp back to the server's time, so one bad clock can't freeze a record. */
export function clampTime(updatedAt: number, now: number): number {
  return updatedAt > now + MAX_FUTURE_MS ? now : updatedAt
}
