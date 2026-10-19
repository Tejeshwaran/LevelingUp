// Emergency exit limits and sentence checks, and which apps the lock allows, ignores or blocks.
package com.example.levelingup

import com.example.levelingup.domain.AllowList
import com.example.levelingup.domain.AppAccess
import com.example.levelingup.domain.EmergencyExit
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.LocalDate

class EmergencyAndAllowListTest {
    private val sentences = Json.parseToJsonElement(sharedFile("content/emergency-sentences.json"))
        .jsonObject.getValue("sentences").jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun oneExitPerDay() {
        assertThat(EmergencyExit.exitsLeft(usedToday = 0, perDay = 1)).isEqualTo(1)
        assertThat(EmergencyExit.exitsLeft(usedToday = 1, perDay = 1)).isEqualTo(0)
        assertThat(EmergencyExit.exitsLeft(usedToday = 3, perDay = 1)).isEqualTo(0) // never negative
        assertThat(EmergencyExit.exitsLeft(usedToday = 1, perDay = 2)).isEqualTo(1)
    }

    @Test
    fun sentenceMustBeTypedExactly() {
        val s = "Ich bin mir bewusst, dass ich heute meine Serie unterbreche."
        assertThat(EmergencyExit.matches(s, s)).isTrue()
        assertThat(EmergencyExit.matches("  $s ", s)).isTrue() // spaces at the ends don't count
        assertThat(EmergencyExit.matches(s.lowercase(), s)).isFalse() // capital letters count
        assertThat(EmergencyExit.matches(s.dropLast(1), s)).isFalse() // punctuation counts
        assertThat(EmergencyExit.matches("Ich bin mir bewusst", s)).isFalse()
        assertThat(EmergencyExit.matches(s.replace("ü", "u"), "Für $s")).isFalse()
    }

    @Test
    fun pastingIsSpotted() {
        assertThat(EmergencyExit.looksPasted("Ich", "Ich b")).isFalse()
        assertThat(EmergencyExit.looksPasted("Ich", "Ich bin mir bewusst")).isTrue()
        assertThat(EmergencyExit.looksPasted("", "Ich bin")).isTrue()
    }

    @Test
    fun sentenceOfTheDayIsStableAndChanges() {
        assertThat(sentences.size).isAtLeast(7)
        val today = LocalDate.parse("2026-10-19")
        assertThat(EmergencyExit.sentenceFor(today, sentences)).isEqualTo(EmergencyExit.sentenceFor(today, sentences))
        assertThat(EmergencyExit.sentenceFor(today.plusDays(1), sentences)).isNotEqualTo(EmergencyExit.sentenceFor(today, sentences))
        assertThat(sentences.all { it.length >= 40 }).isTrue() // the exit should take a little effort
    }

    private val list = AllowList(
        allowed = setOf("com.example.levelingup", "com.whatsapp", "com.google.android.dialer", "com.google.android.deskclock", "com.android.camera2"),
        neutral = setOf("com.android.systemui", "com.google.android.inputmethod.latin", "com.google.android.permissioncontroller"),
    )

    @Test
    fun allowedApps() = listOf("com.example.levelingup", "com.whatsapp", "com.google.android.dialer", "com.google.android.deskclock", "com.android.camera2")
        .forEach { assertThat(list.classify(it)).isEqualTo(AppAccess.ALLOWED) }

    @Test
    fun systemPartsAreIgnored() = listOf("com.android.systemui", "com.google.android.inputmethod.latin", "com.google.android.permissioncontroller")
        .forEach { assertThat(list.classify(it)).isEqualTo(AppAccess.NEUTRAL) }

    @Test
    fun settingsHomeScreenAndEverythingElseAreBlocked() = listOf(
        "com.android.settings", "com.google.android.apps.nexuslauncher", "com.android.vending",
        "com.google.android.packageinstaller", "com.instagram.android", "com.google.android.youtube",
    ).forEach { assertThat(list.classify(it)).isEqualTo(AppAccess.BLOCKED) }
}
