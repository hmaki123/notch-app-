package com.falcon.notch

import com.falcon.notch.data.PocketItem
import com.falcon.notch.data.PocketRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketRepositoryTest {

    @Test
    fun deletedClipboardTextCannotBeAutoReimportedEvenAfterOtherCopies() {
        assertTrue(
            PocketRepository.shouldSkipAutoClipboard(
                cleanedText = "Old annoying sentence",
                lastAutoText = "Different newer clip",
                deletedTexts = setOf("Old annoying sentence")
            )
        )
        assertFalse(
            PocketRepository.shouldSkipAutoClipboard(
                cleanedText = "Brand new clip",
                lastAutoText = "Different newer clip",
                deletedTexts = setOf("Old annoying sentence")
            )
        )
    }

    @Test
    fun filterOutDeletedItemRemovesDuplicatesMatchingDeletedText() {
        val items = listOf(
            PocketItem(id = 1L, text = "Repeat phrase", isNote = false, timestamp = 100L),
            PocketItem(id = 2L, text = "  Repeat phrase ", isNote = false, timestamp = 90L),
            PocketItem(id = 3L, text = "Keep this note", isNote = true, timestamp = 80L)
        )
        val (deletedClean, remaining) = PocketRepository.filterOutDeletedItem(items, targetId = 1L)
        assertEquals("Repeat phrase", deletedClean)
        assertEquals(listOf(3L), remaining.map { it.id })
    }
}
