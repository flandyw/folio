package com.folio.notes.library.files

import org.junit.Assert.assertEquals
import org.junit.Test

class FileBrowseRulesTest {
    private data class Entry(
        val size: Long = -1,
        val directory: Boolean = false,
        val pdf: Boolean = false,
        val importable: Boolean = false,
        val name: String = "",
    ) {
        val archive get() = !directory && isFolioArchiveName(name)
    }

    private val pdf = Entry(name = "Study notes.PDF", size = 100, pdf = true, importable = true)
    private val folio = Entry(name = "Study notes.FOLIO", size = 200, importable = true)
    private val zip = Entry(name = "Study backup.ZIP", size = 300, importable = true)
    private val text = Entry(name = "Study notes.txt", size = 400)
    private val folder = Entry(name = "Study notes folder", directory = true)

    private fun visible(entries: List<Entry>, format: FileFormat, query: String = "", showHiddenFolders: Boolean = false) =
        visibleFiles(entries, query, format, showHiddenFolders, Entry::name, Entry::directory, Entry::pdf, Entry::archive)

    @Test fun eachFormatKeepsFoldersAndShowsOnlyTheRequestedFiles() {
        val entries = listOf(folder, pdf, folio, zip, text)
        assertEquals(entries, visible(entries, FileFormat.ALL))
        assertEquals(listOf(folder, pdf, folio, zip), visible(entries, FileFormat.PDF_AND_ARCHIVES))
        assertEquals(listOf(folder, pdf), visible(entries, FileFormat.PDF))
        assertEquals(listOf(folder, folio, zip), visible(entries, FileFormat.ARCHIVES))
        assertEquals(listOf(folder), visible(listOf(folder, text), FileFormat.PDF))
        assertEquals(emptyList<Entry>(), visible(listOf(text), FileFormat.ARCHIVES))
    }

    @Test fun fileFormatsCombineWithSearchAndHiddenFolderSettings() {
        val hidden = Entry(name = ".Study notes folder", directory = true)
        val entries = listOf(folder, hidden, pdf, folio, zip, text)
        assertEquals(listOf(folder, pdf), visible(entries, FileFormat.PDF, " NOTEs  study "))
        assertEquals(listOf(folder, hidden, folio), visible(entries, FileFormat.ARCHIVES, " NOTEs  study ", showHiddenFolders = true))
        assertEquals(listOf(zip), visible(entries, FileFormat.ARCHIVES, "backup"))
        assertEquals(emptyList<Entry>(), visible(entries, FileFormat.PDF, "backup"))
    }

    @Test fun summaryAndSelectionFollowTheVisibleFiles() {
        val entries = listOf(folder, pdf, folio, zip, text)
        val selected = listOf(pdf.name, folio.name, text.name)
        val archives = visible(entries, FileFormat.ARCHIVES)
        assertEquals(FolderSummary(2, 1, 500), summarizeFolder(archives, Entry::directory, Entry::size))
        assertEquals(listOf(folio.name), keptSelection(selected, archives.map(Entry::name), loaded = true))
        assertEquals(emptyList<Entry>(), importablePdfs(archives, Entry::pdf, Entry::importable))
        val pdfs = visible(entries, FileFormat.PDF, "notes")
        assertEquals(FolderSummary(1, 1, 100), summarizeFolder(pdfs, Entry::directory, Entry::size))
        assertEquals(listOf(pdf), importablePdfs(pdfs, Entry::pdf, Entry::importable))
        assertEquals(FolderSummary(4, 1, 1_000), summarizeFolder(visible(entries, FileFormat.ALL), Entry::directory, Entry::size))
        assertEquals(emptyList<String>(), keptSelection(selected, emptyList(), loaded = true))
        assertEquals(selected, keptSelection(selected, emptyList(), loaded = false))
    }

    @Test fun formatPreferenceRestoresEachModeAndFallsBackToTheExistingBoolean() {
        assertEquals(FileFormat.ALL, FileFormat.fromPreference(null, legacyPdfOnly = false))
        assertEquals(FileFormat.PDF_AND_ARCHIVES, FileFormat.fromPreference(null, legacyPdfOnly = true))
        assertEquals(FileFormat.ALL, FileFormat.fromPreference("unknown", legacyPdfOnly = false))
        assertEquals(FileFormat.PDF_AND_ARCHIVES, FileFormat.fromPreference("unknown", legacyPdfOnly = true))
        for (format in FileFormat.entries) {
            assertEquals(format, FileFormat.fromPreference(format.name, legacyPdfOnly = false))
            assertEquals(format, FileFormat.fromPreference(format.name, legacyPdfOnly = true))
        }
    }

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

    @Test fun sharingUniformFilesKeepsTheirMimeType() {
        assertEquals("application/pdf", fileShareMimeType(listOf("application/pdf", "application/pdf")))
        assertEquals("application/pdf", fileShareMimeType(listOf("application/pdf", "Application/PDF")))
        assertEquals("image/png", fileShareMimeType(listOf("image/png")))
    }

    @Test fun sharingMixedFilesUsesWildcardMimeType() {
        assertEquals("*/*", fileShareMimeType(listOf("application/pdf", "image/png")))
        assertEquals("*/*", fileShareMimeType(listOf("image/jpeg", "image/png")))
    }

    @Test fun emptyOrMissingShareTypesUseWildcardMimeType() {
        assertEquals("*/*", fileShareMimeType(emptyList()))
        assertEquals("*/*", fileShareMimeType(listOf("")))
        assertEquals("*/*", fileShareMimeType(listOf("application/pdf", "")))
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
