package com.folio.notes.settings

import org.junit.Assert.*
import org.junit.Test

class SettingsSearchTest {
    @Test fun exactTitleRanksBeforeOtherTitleAndKeywordMatches() {
        listOf("text size", " TEXT  SIZE ", "text\u00a0size").forEach { query ->
            assertEquals(
                listOf("Text size", "Typed text size", "Sticky note text size"),
                SettingsIndex.search(query).map { it.title },
            )
        }
        assertEquals(
            listOf("Updates", "Focal integration", "Check on launch", "Experimental builds"),
            SettingsIndex.search("updates").map { it.title },
        )
    }

    @Test fun titlePrefixesAndTitleTermsRankBeforeOtherFieldsWithStableTies() {
        assertEquals(
            listOf(
                "Automatic line return", "Automatic backup", "Detect answer areas automatically",
                "Follow on pages", "Check on launch",
            ),
            SettingsIndex.search("automatic").map { it.title },
        )
    }

    @Test fun unicodeSpacesSeparateWordsAcrossTitleKeywordsAndPage() {
        listOf("sticky text", "sticky text", "STICKY text", " sticky  \ttext ").forEach {
            assertTrue(it, SettingsIndex.search(it).any { hit -> hit.title == "Sticky note text size" })
        }
        // "font" is only a keyword and "editor" only the page name.
        assertTrue(SettingsIndex.search("sticky font editor").any { it.title == "Sticky note text size" })
        assertTrue(SettingsIndex.search("sticky chemistry").isEmpty())
        assertTrue(SettingsIndex.search("   ").isEmpty())
    }
}
