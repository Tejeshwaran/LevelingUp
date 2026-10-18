// Checks chat messages keep their corrections and saved words through the local database format.
package com.tejesh.growup

import com.google.common.truth.Truth.assertThat
import com.tejesh.growup.data.remote.CorrectionDto
import com.tejesh.growup.data.remote.MessageDto
import com.tejesh.growup.data.remote.corrections
import com.tejesh.growup.data.remote.newWords
import com.tejesh.growup.data.remote.toEntity
import org.junit.Test

class ChatMappingTest {
    @Test
    fun messageKeepsCorrectionsAndWords() {
        val dto = MessageDto(
            id = "m1", conversation_id = "c1", role = "assistant", text = "Hallo **Feierabend**",
            corrections = listOf(CorrectionDto("ich habe gegeht", "ich bin gegangen", "gehen uses sein")),
            new_words = listOf("der Feierabend"), created_at = 1, updated_at = 1, deleted = false,
        )
        val e = dto.toEntity()
        assertThat(e.corrections().single().right).isEqualTo("ich bin gegangen")
        assertThat(e.newWords()).containsExactly("der Feierabend")
    }

    @Test
    fun brokenJsonGivesEmptyLists() {
        val e = MessageDto("m", "c", "assistant", "x", created_at = 1, updated_at = 1, deleted = false).toEntity()
            .copy(correctionsJson = "not json", newWordsJson = "{")
        assertThat(e.corrections()).isEmpty()
        assertThat(e.newWords()).isEmpty()
    }
}
