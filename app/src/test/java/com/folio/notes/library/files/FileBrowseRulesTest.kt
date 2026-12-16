package com.folio.notes.library.files

import org.junit.Assert.assertEquals
import org.junit.Test

class FileBrowseRulesTest {
    private data class Entry(val size: Long = -1, val directory: Boolean = false, val pdf: Boolean = false, val importable: Boolean = false)

    @Test fun folderSummaryCountsVisibleFilesAndFoldersButOnlySumsKnownFileSizes() {
        val visible = listOf(Entry(size = 100, directory = true), Entry(size = 250), Entry(), Entry(size = 0), Entry(size = 500))
        assertEquals(FolderSummary(fileCount = 4, folderCount = 1, totalBytes = 750),
            summarizeFolder(visible, Entry::directory, Entry::size))
        assertEquals(FolderSummary(0, 0, 0), summarizeFolder(emptyList(), Entry::directory, Entry::size))
    }

    @Test fun selectedFileBytesSumsOnlyTheSelectionAndIgnoresUnknownSizes() {
        val visible = listOf(Entry(size = 4_000_000_000), Entry(size = -2), Entry(size = 100), Entry(size = 200))
        assertEquals(4_000_000_200L, selectedFileBytes(listOf(visible[0], visible[1], visible[3]), Entry::size))
        assertEquals(0L, selectedFileBytes(emptyList(), Entry::size))
    }

    @Test fun quickSelectKeepsOnlyImportablePdfsInVisibleOrder() {
        val firstPdf = Entry(size = 300, pdf = true, importable = true)
        val secondPdf = Entry(size = 200, pdf = true, importable = true)
        val archive = Entry(importable = true)
        val virtualPdf = Entry(pdf = true)
        val visible = listOf(archive, firstPdf, virtualPdf, Entry(directory = true), Entry(), secondPdf)
        assertEquals(listOf(firstPdf, secondPdf), importablePdfs(visible, Entry::pdf, Entry::importable))
        assertEquals(emptyList<Entry>(), importablePdfs(listOf(archive, virtualPdf), Entry::pdf, Entry::importable))
    }
}
