// UUID version 5 (SHA-1, name-based). Java only ships version 3, so we build v5 here.
// Must give the same result as the server's `uuid` package (checked by shared test vectors).
package com.example.levelingup.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

object Uuid5 {
    fun from(namespace: UUID, name: String): UUID {
        val ns = ByteBuffer.allocate(16)
            .putLong(namespace.mostSignificantBits)
            .putLong(namespace.leastSignificantBits)
            .array()
        val hash = MessageDigest.getInstance("SHA-1").run {
            update(ns)
            update(name.toByteArray(Charsets.UTF_8))
            digest()
        }
        hash[6] = ((hash[6].toInt() and 0x0f) or 0x50).toByte() // version 5
        hash[8] = ((hash[8].toInt() and 0x3f) or 0x80).toByte() // RFC 4122 variant
        val buf = ByteBuffer.wrap(hash, 0, 16)
        return UUID(buf.long, buf.long)
    }
}
