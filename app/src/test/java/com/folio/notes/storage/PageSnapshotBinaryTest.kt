package com.folio.notes.storage

import com.folio.notes.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class PageSnapshotBinaryTest {
    private val stroke = Stroke(Tool.PEN, 0xFF123456.toInt(), 2f,
        listOf(InkPoint(1f, 2f, 0.5f), InkPoint(3f, 4f, 1f)))

    private fun snapshot(): ByteArray {
        val edit = PageEdit(strokes = StrokesEdit.Remove(listOf(0)),
            groupId = "group-1", actionSequence = 42)
        val page = NotePage(strokes = listOf(stroke), revision = 7)
        return ByteArrayOutputStream().also {
            PageSnapshotBinary.write(it, page, 9, PageJournal.History(listOf(edit), listOf(edit)))
        }.toByteArray()
    }

    @Test fun everyTruncationAndSingleByteCorruptionIsRejected() {
        val bytes = snapshot()
        assertEquals(listOf(stroke), PageSnapshotBinary.read(bytes).strokes)
        for (size in bytes.indices) {
            assertThrows(BinaryFormatException::class.java) { PageSnapshotBinary.read(bytes.copyOf(size)) }
        }
        for (at in bytes.indices) {
            val damaged = bytes.copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }
            assertThrows(BinaryFormatException::class.java) { PageSnapshotBinary.read(damaged) }
        }
    }
}
