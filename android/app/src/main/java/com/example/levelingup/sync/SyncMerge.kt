// Last-write-wins rule on the phone side, kept separate so it is easy to test.
package com.example.levelingup.sync

object SyncMerge {
    /**
     * Should a record from the server replace the local copy?
     * - No local copy → yes.
     * - Server copy is as new or newer → yes. "As new" matters: on a tie the server keeps
     *   its version and sends it back, so the phone must take it to end up the same.
     * - Local copy is newer (changed while the sync was running) → no, keep it for the next push.
     */
    fun takeIncoming(localUpdatedAt: Long?, incomingUpdatedAt: Long): Boolean =
        localUpdatedAt == null || incomingUpdatedAt >= localUpdatedAt
}
