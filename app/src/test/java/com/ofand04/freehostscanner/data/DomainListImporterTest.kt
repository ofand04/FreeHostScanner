package com.ofand04.freehostscanner.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainListImporterTest {
    @Test
    fun parsesTrancoCsvAndPreservesRank() {
        val result = DomainListImporter.parseTrancoCsv(
            """
            1,google.com
            2,youtube.com
            3,github.com
            """.trimIndent()
        )
        assertEquals(3, result.entries.size)
        assertEquals("google.com", result.entries[0].host)
        assertEquals(1, result.entries[0].rank)
        assertEquals("youtube.com", result.entries[1].host)
        assertEquals(0, result.rejectedLines)
    }

    @Test
    fun removesDuplicatesAndKeepsBestRank() {
        val result = DomainListImporter.parseTrancoCsv(
            """
            20,example.com
            5,example.com
            """.trimIndent()
        )
        assertEquals(1, result.entries.size)
        assertEquals(5, result.entries[0].rank)
    }

    @Test
    fun rejectsInvalidRows() {
        val result = DomainListImporter.parseTrancoCsv(
            """
            invalid,example.com
            0,example.org
            3,not a hostname
            """.trimIndent()
        )
        assertEquals(0, result.entries.size)
        assertEquals(3, result.rejectedLines)
    }

    @Test
    fun parsesPlainDomainLists() {
        val result = DomainListImporter.parsePlainText(
            """
            example.com
            https://github.com/
            # ignored
            example.com
            """.trimIndent()
        )
        assertEquals(2, result.entries.size)
        assertEquals("example.com", result.entries[0].host)
        assertEquals("github.com", result.entries[1].host)
    }

    @Test
    fun rejectsMalformedHosts() {
        val result = DomainListImporter.parsePlainText(
            """
            not a hostname
            .
            """.trimIndent()
        )
        assertEquals(0, result.entries.size)
        assertEquals(2, result.rejectedLines)
    }
}
