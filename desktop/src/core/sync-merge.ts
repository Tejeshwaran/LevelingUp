// Last-write-wins rule on the PC side (same as the phone's SyncMerge).

/**
 * Should a record from the server replace the local copy?
 * - No local copy → yes.
 * - Server copy is as new or newer → yes. On a tie the server keeps its version and sends it back.
 * - Local copy is newer (changed while the sync was running) → no, keep it for the next push.
 */
export const takeIncoming = (localUpdatedAt: number | undefined, incomingUpdatedAt: number) =>
  localUpdatedAt === undefined || incomingUpdatedAt >= localUpdatedAt
