// The speech matcher (ported from the old Unterwegs app): what counts as "you said it right".
package com.example.levelingup

import com.example.levelingup.domain.SpeechMatch
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SpeechMatchTest {
    private fun pass(sentence: String, heard: String) = SpeechMatch.match(sentence, heard).pass

    @Test
    fun exactAndCaseAndPunctuationDontMatter() {
        assertThat(pass("Ja, gern. Worum geht es denn?", "ja gern worum geht es denn")).isTrue()
        assertThat(pass("Ich stehe ab dem ersten Dezember zur Verfügung.", "Ich stehe ab dem ersten Dezember zur Verfügung")).isTrue()
    }

    @Test
    fun sharpSAndSsAreTheSame() = assertThat(pass("Das weiß ich.", "das weiss ich")).isTrue()

    @Test
    fun digitsCountAsNumberWords() {
        assertThat(pass("Ich habe zehn Minuten gewartet.", "ich habe 10 minuten gewartet")).isTrue()
        assertThat(SpeechMatch.numberWords(1998)).contains("neunzehnhundertachtundneunzig")
        assertThat(SpeechMatch.numberWords(21)).containsExactly("einundzwanzig")
    }

    @Test
    fun oneSlipInALongWordIsForgiven() =
        assertThat(pass("Ich habe drei Jahre Berufserfahrung.", "ich habe drei jahre berufserfarung")).isTrue()

    @Test
    fun anUmlautSlipIsNotForgiven() {
        val m = SpeechMatch.match("Mir ist wichtig, dass ich Prüfungen bestehe.", "mir ist wichtig dass ich prufungen bestehe")
        assertThat(m.words.first { it.text.startsWith("Prüfungen") }.ok).isFalse()
    }

    @Test
    fun shortSentencesNeedEveryWord() {
        assertThat(pass("Danke, gleichfalls!", "danke")).isFalse()
        assertThat(pass("Danke, gleichfalls!", "danke gleichfalls")).isTrue()
    }

    @Test
    fun aLongRambleDoesNotCount() =
        assertThat(pass("Ja, bitte.", "ja bitte und dann noch viele andere wörter die gar nicht passen")).isFalse()

    @Test
    fun missingTooManyWordsFails() =
        assertThat(pass("Ich möchte meinen neuen Wohnsitz heute anmelden.", "ich möchte anmelden")).isFalse()

    @Test
    fun joinedOrSplitWordsAreAccepted() {
        assertThat(pass("Wie ist Ihre Telefonnummer?", "wie ist ihre telefon nummer")).isTrue()
        assertThat(pass("Wie geht es?", "wie gehts")).isTrue()
    }

    @Test
    fun gernAndGerneAreTheSame() = assertThat(pass("Ja, gern.", "ja gerne")).isTrue()

    @Test
    fun wordMarksFollowTheShownSentence() {
        val m = SpeechMatch.match("Ich nehme eine Brezel.", "ich nehme eine")
        assertThat(m.words.map { it.text }).containsExactly("Ich", "nehme", "eine", "Brezel.").inOrder()
        assertThat(m.words.last().ok).isFalse()
    }
}
