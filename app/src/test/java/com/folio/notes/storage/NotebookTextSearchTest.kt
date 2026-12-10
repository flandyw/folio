package com.folio.notes.storage

import com.folio.notes.model.NotePage
import com.folio.notes.model.TextBox
import org.junit.Assert.*
import org.junit.Test

class NotebookTextSearchTest {
    @Test fun unicodeCaseExpansionCannotShiftSnippetOffsetsOrCrashSearch() {
        val text = "İ".repeat(120) + " Target answer"
        val page = NotePage(texts = listOf(TextBox(x = 0f, y = 0f, text = text)))
        val hit = NotebookTextSearch.search(listOf(page), "target").single()
        assertTrue(hit.snippet.contains("Target answer"))
        assertEquals(1, hit.matchCount)
    }

    @Test fun allTermsCanMatchAcrossBoxesAndCountsIgnoreCase() {
        val page = NotePage(texts = listOf(TextBox(x = 0f, y = 0f, text = "Answer ANSWER"),
            TextBox(x = 0f, y = 20f, text = "Working")))
        assertEquals(3, NotebookTextSearch.search(listOf(page), "answer working").single().matchCount)
        assertTrue(NotebookTextSearch.search(listOf(page), "missing working").isEmpty())
    }

    private fun box(text: String, id: String = "box") = TextBox(id = id, x = 0f, y = 0f, text = text)

    @Test fun snippetOffsetsReferToOriginalTextWhenLowercaseChangesItsLength() {
        val text = "İ".repeat(100) + " target"
        val hit = NotebookTextSearch.search(listOf(NotePage(texts = listOf(box(text)))), "target").single()
        assertEquals(1, hit.matchCount)
        assertTrue(hit.snippet.endsWith(" target"))
        assertTrue(hit.snippet.startsWith("…"))
    }

    @Test fun caseInsensitiveSearchHandlesDottedIWithoutExpandingOffsets() {
        val page = NotePage(texts = listOf(box("İstanbul and İSTANBUL")))
        assertEquals(2, NotebookTextSearch.search(listOf(page), "istanbul").single().matchCount)
    }

    @Test fun allWordsCanMatchAcrossBoxesAndTheStrongestBoxSuppliesTheSnippet() {
        val first = NotePage(texts = listOf(box("Algebra", "a"), box("Solve SOLVE", "b")))
        val second = NotePage(texts = listOf(box("algebra solve")))
        val missing = NotePage(texts = listOf(box("algebra")))
        val hits = NotebookTextSearch.search(listOf(first, second, missing), "Algebra solve")
        assertEquals(listOf(0, 1), hits.map { it.pageIndex })
        assertEquals(listOf(3, 2), hits.map { it.matchCount })
        assertEquals("b", hits.first().boxId)
        assertEquals("Solve SOLVE", hits.first().snippet)
    }

    @Test fun unicodeSpacesSeparatePastedSearchWordsAndCollapseInSnippets() {
        val page = NotePage(texts = listOf(box("Algebra\u00a0\u2003revision")))
        val hit = NotebookTextSearch.search(listOf(page), "algebra\u00a0revision").single()
        assertEquals(2, hit.matchCount)
        assertEquals("Algebra revision", hit.snippet)
    }

    @Test fun repeatedQueryWordsCountTheirMatchesOnce() {
        val page = NotePage(texts = listOf(box("Energy and energy")))
        assertEquals(2, NotebookTextSearch.search(listOf(page), "energy ENERGY energy").single().matchCount)
    }

    @Test fun emptyQueriesAndUnloadedSummariesHaveNoHits() {
        val page = NotePage(texts = listOf(box("Algebra")))
        assertTrue(NotebookTextSearch.search(listOf(page), " \u00a0 ").isEmpty())
        assertTrue(NotebookTextSearch.search(listOf(page.copy(loaded = false, texts = emptyList())), "Algebra").isEmpty())
    }

    @Test fun caseVariantsThatMatchEachOtherAreOneTerm() {
        // Greek final sigma: lowercase strings differ, but ignoreCase matching treats σ and ς as equal.
        val page = NotePage(texts = listOf(box("σ")))
        assertEquals(1, NotebookTextSearch.search(listOf(page), "σ ς").single().matchCount)
    }

    @Test fun excerptWindowAndCapKeepWholeCodePoints() {
        val term = "b".repeat(100)
        // The 160-character cap lands between the halves of an emoji.
        val snippet = NotebookTextSearch.search(listOf(NotePage(texts = listOf(box("a".repeat(60) + term + "😀".repeat(40))))), term).single().snippet
        assertTrue(snippet.codePoints().noneMatch { Character.isSurrogate(it.toChar()) })
        assertEquals(159, snippet.length)
        assertTrue(snippet.startsWith("…a") && snippet.endsWith("😀"))
        // A window that starts inside a pair drops the half character.
        assertEquals("…" + "😀".repeat(20) + " x", NotebookTextSearch.excerpt("😀".repeat(30) + " x", 61, 1))
    }
}
