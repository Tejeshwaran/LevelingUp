// Fixed ids (UUID v5) so phone and PC create the same record offline. Same names as the server (server/src/mission/mission.ts).
package com.example.levelingup.domain

import java.text.Normalizer
import java.util.Locale
import java.util.UUID

class Ids(namespace: String) {
    private val ns = UUID.fromString(namespace)
    private fun v5(name: String) = Uuid5.from(ns, name).toString()

    fun missionDay(userId: String, date: String) = v5("$userId/$date/day")
    fun task(userId: String, date: String, kind: String) = v5("$userId/$date/$kind")
    fun xpEvent(userId: String, date: String, reason: String) = v5("$userId/$date/xp:$reason")
    fun vocab(userId: String, german: String) = v5("$userId/word:${normalizeGerman(german)}")

    companion object {
        /** "  Der   Feierabend " and "der Feierabend" are the same word. */
        fun normalizeGerman(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFC).trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
    }
}
