package com.ofand04.freehostscanner.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

data class BatchScanTarget(
    val host: String,
    val rank: Int?
)

data class BatchTargetSelection(
    val targets: List<BatchScanTarget>,
    val blockedCount: Int,
    val totalCount: Int
)

data class BatchScanResult(
    val target: BatchScanTarget,
    val report: HostDiagnostics.Report
)

object BatchScanTargets {
    fun build(
        catalogEntries: List<DomainEntry>,
        importedDomains: List<ImportedDomain>,
        blockedHosts: Set<String>
    ): BatchTargetSelection {
        val blocked = blockedHosts.mapNotNull { value ->
            runCatching { HostDiagnostics.normalizeHost(value) }.getOrNull()
        }.toSet()

        val unique = linkedMapOf<String, BatchScanTarget>()

        fun add(rawHost: String, rank: Int?) {
            val host = runCatching { HostDiagnostics.normalizeHost(rawHost) }.getOrNull() ?: return
            val existing = unique[host]
            if (
                existing == null ||
                (rank != null && (existing.rank == null || rank < existing.rank))
            ) {
                unique[host] = BatchScanTarget(host, rank)
            }
        }

        catalogEntries.forEach { add(it.host, null) }
        importedDomains.forEach { add(it.host, it.rank) }

        fun isBlocked(host: String): Boolean {
            var candidate = host
            while (candidate.isNotEmpty()) {
                if (candidate in blocked) return true
                val separator = candidate.indexOf('.')
                if (separator < 0) break
                candidate = candidate.substring(separator + 1)
            }
            return false
        }

        val all = unique.values.toList()
        val usable = all.filterNot { isBlocked(it.host) }
            .sortedWith(compareBy<BatchScanTarget>({ it.rank ?: Int.MAX_VALUE }, { it.host }))

        return BatchTargetSelection(
            targets = usable,
            blockedCount = all.size - usable.size,
            totalCount = all.size
        )
    }
}

class BatchScanControl {
    private val running = MutableStateFlow(true)

    fun pause() {
        running.value = false
    }

    fun resume() {
        running.value = true
    }

    suspend fun awaitRunning() {
        running.first { it }
    }
}

object BatchScanEngine {
    suspend fun scan(
        targets: List<BatchScanTarget>,
        concurrency: Int,
        control: BatchScanControl,
        onStarted: (BatchScanTarget) -> Unit,
        onResult: (BatchScanResult) -> Unit
    ) = coroutineScope {
        require(concurrency in 1..8) { "Concurrency must be between 1 and 8." }
        if (targets.isEmpty()) return@coroutineScope

        val nextIndex = AtomicInteger(0)
        val workerCount = minOf(concurrency, targets.size)
        val workers = List(workerCount) {
            launch(Dispatchers.IO) {
                while (true) {
                    control.awaitRunning()
                    currentCoroutineContext().ensureActive()

                    val index = nextIndex.getAndIncrement()
                    if (index >= targets.size) break

                    val target = targets[index]
                    withContext(Dispatchers.Main.immediate) {
                        onStarted(target)
                    }

                    val report = try {
                        HostDiagnostics.scan(target.host)
                    } catch (exception: Exception) {
                        HostDiagnostics.Report(
                            host = target.host,
                            addresses = emptyList(),
                            dnsMillis = null,
                            tcp443Millis = null,
                            httpsMillis = null,
                            httpStatus = null,
                            tlsSubject = null,
                            error = "Scan failed: ${exception.message ?: exception.javaClass.simpleName}"
                        )
                    }

                    withContext(NonCancellable + Dispatchers.Main.immediate) {
                        onResult(BatchScanResult(target, report))
                    }
                }
            }
        }
        workers.joinAll()
    }
}
