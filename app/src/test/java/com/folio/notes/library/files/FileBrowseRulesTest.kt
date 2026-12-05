package com.folio.notes.library.files

import com.folio.notes.storage.SharedStorageRules
import org.junit.Assert.*
import org.junit.Test

class FileBrowseRulesTest {
    @Test fun searchMatchesEveryWordInAnyOrder() {
        assertTrue(matchesFileName("VCAA Methods Exam 2 2025.pdf", "2025 methods"))
        assertTrue(matchesFileName("VCAA Methods Exam 2 2025.pdf", "  METHODS\t2025\n"))
        assertFalse(matchesFileName("VCAA Methods Exam 2 2025.pdf", "methods 2024"))
    }

    @Test fun pastedUnicodeSpacesAndEmptySearchAreSupported() {
        assertTrue(matchesFileName("Methods 2025.pdf", "methods\u00a02025"))
        assertTrue(matchesFileName("Methods 2025.pdf", " \u2003 "))
        assertTrue(matchesFileName("Methods 2025.pdf", ""))
    }

    @Test fun queryIsSplitOnceAndMatchedPerName() {
        val words = fileQueryWords("  METHODS\u00a02025\t")
        assertEquals(listOf("METHODS", "2025"), words)
        assertTrue(matchesFileWords("VCAA Methods Exam 2 2025.pdf", words))
        assertFalse(matchesFileWords("Methods 2024.pdf", words))
        assertTrue(matchesFileWords("anything", fileQueryWords(" \u2003 ")))
    }

    @Test fun archiveFilterKeepsFolioAndZipBackups() {
        listOf("Notes.folio", "Library backup.ZIP", "a.zip").forEach { assertTrue(it, isFolioArchiveName(it)) }
        listOf("Exam.pdf", "zip", "notes.folio.txt").forEach { assertFalse(it, isFolioArchiveName(it)) }
    }

    @Test fun selectionSurvivesTheTransientEmptyListOfAReload() {
        val selected = listOf("a", "b", "c")
        assertEquals(selected, keptSelection(selected, emptyList(), loaded = false))
        assertEquals(listOf("a", "c"), keptSelection(selected, listOf("a", "c", "d"), loaded = true))
        assertEquals(emptyList<String>(), keptSelection(selected, emptyList(), loaded = true))
    }

    @Test fun namesRejectedBeforeClosingTheDialogMatchTheStorageRules() {
        listOf(".", "..", "", " ", "a/b", "a\\b", "a\u0000b").forEach {
            assertTrue(it, runCatching { SharedStorageRules.validateName(it) }.isFailure)
        }
        listOf("Exam 2.pdf", "New folder", ".notes").forEach {
            SharedStorageRules.validateName(it)
        }
    }
}
