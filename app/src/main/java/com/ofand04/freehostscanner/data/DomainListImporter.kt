package com.ofand04.freehostscanner.data

data class ImportedDomain(
    val host: String,
    val rank: Int?,
    val source: String
)

data class DomainImportResult(
    val entries: List<ImportedDomain>,
    val rejectedLines: Int
)

object DomainListImporter {
    fun parseTrancoCsv(text: String, source: String = "Tranco"): DomainImportResult {
        val entries = linkedMapOf<String, ImportedDomain>()
        var rejected = 0

        text.lineSequence().forEach { line ->
            val value = line.substringBefore('#').trim()
            if (value.isBlank()) return@forEach

            val columns = value.split(',', limit = 3)
            if (columns.size < 2) {
                rejected++
                return@forEach
            }

            val rank = columns[0].trim().toIntOrNull()
            val host = normalize(columns[1].trim())

            if (rank == null || rank < 1 || host == null) {
                rejected++
                return@forEach
            }

            val previous = entries[host]
            if (previous == null || rank < (previous.rank ?: Int.MAX_VALUE)) {
                entries[host] = ImportedDomain(host, rank, source)
            }
        }

        return DomainImportResult(entries.values.sortedBy { it.rank }, rejected)
    }

    fun parsePlainText(text: String, source: String = "Imported list"): DomainImportResult {
        val entries = linkedMapOf<String, ImportedDomain>()
        var rejected = 0

        text.lineSequence().forEach { line ->
            val value = line.substringBefore('#').trim()
            if (value.isBlank()) return@forEach

            val rawHost = value.split(',', ';', '\t', ' ').firstOrNull().orEmpty()
            val host = normalize(rawHost)

            if (host == null) {
                rejected++
            } else {
                entries.putIfAbsent(host, ImportedDomain(host, null, source))
            }
        }

        return DomainImportResult(entries.values.toList(), rejected)
    }

    private fun normalize(value: String): String? =
        runCatching { HostDiagnostics.normalizeHost(value) }.getOrNull()
}
