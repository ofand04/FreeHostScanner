package com.ofand04.freehostscanner.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchScanTargetsTest {
    @Test
    fun importedRankReplacesCatalogEntryAndTargetsAreRanked() {
        val selection = BatchScanTargets.build(
            catalogEntries = listOf(
                DomainEntry("example.com", "Built-in"),
                DomainEntry("catalog.example", "Built-in")
            ),
            importedDomains = listOf(
                ImportedDomain("example.com", 20, "Tranco"),
                ImportedDomain("ranked.example", 3, "Tranco")
            ),
            blockedHosts = emptySet()
        )

        assertEquals(
            listOf("ranked.example", "example.com", "catalog.example"),
            selection.targets.map { it.host }
        )
        assertEquals(3, selection.totalCount)
        assertEquals(0, selection.blockedCount)
        assertEquals(20, selection.targets[1].rank ?: -1)
    }

    @Test
    fun blockedDomainsAndTheirSubdomainsAreExcluded() {
        val selection = BatchScanTargets.build(
            catalogEntries = listOf(
                DomainEntry("blocked.example", "Built-in"),
                DomainEntry("sub.blocked.example", "Built-in"),
                DomainEntry("safe.example", "Built-in")
            ),
            importedDomains = emptyList(),
            blockedHosts = setOf("blocked.example")
        )

        assertEquals(listOf("safe.example"), selection.targets.map { it.host })
        assertEquals(2, selection.blockedCount)
        assertEquals(3, selection.totalCount)
    }

    @Test
    fun duplicateImportedHostsKeepTheBestRank() {
        val selection = BatchScanTargets.build(
            catalogEntries = emptyList(),
            importedDomains = listOf(
                ImportedDomain("example.com", 900, "First"),
                ImportedDomain("EXAMPLE.com", 25, "Second")
            ),
            blockedHosts = emptySet()
        )

        assertEquals(1, selection.targets.size)
        assertEquals("example.com", selection.targets.single().host)
        assertEquals(25, selection.targets.single().rank ?: -1)
    }
}
