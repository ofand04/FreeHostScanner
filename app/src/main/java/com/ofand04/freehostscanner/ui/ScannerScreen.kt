package com.ofand04.freehostscanner.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.freehostscanner.data.BatchScanControl
import com.ofand04.freehostscanner.data.BatchScanEngine
import com.ofand04.freehostscanner.data.BatchScanResult
import com.ofand04.freehostscanner.data.BatchScanTargets
import com.ofand04.freehostscanner.data.DomainCatalog
import com.ofand04.freehostscanner.data.DomainListStore
import com.ofand04.freehostscanner.data.HostDiagnostics
import com.ofand04.freehostscanner.data.ThreatListStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlin.math.roundToInt

private const val MAX_BATCH_SIZE = 500

@Composable
fun ScannerScreen(
    context: Context,
    modifier: Modifier = Modifier,
    initialHost: String? = null,
    onInitialHostConsumed: () -> Unit = {}
) {
    var host by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<HostDiagnostics.Report?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val batchResults = remember { mutableStateListOf<BatchScanResult>() }
    val activeHosts = remember { mutableStateListOf<String>() }
    var batchJob by remember { mutableStateOf<Job?>(null) }
    var batchControl by remember { mutableStateOf<BatchScanControl?>(null) }
    var batchRunning by remember { mutableStateOf(false) }
    var batchPaused by remember { mutableStateOf(false) }
    var batchStatus by remember { mutableStateOf("Ready to scan saved domains.") }
    var batchSize by remember { mutableIntStateOf(250) }
    var concurrency by remember { mutableIntStateOf(4) }
    var batchOffset by remember { mutableIntStateOf(0) }
    var totalAvailable by remember { mutableIntStateOf(0) }
    var blockedCount by remember { mutableIntStateOf(0) }
    var batchRunTotal by remember { mutableIntStateOf(0) }
    var batchRunCompleted by remember { mutableIntStateOf(0) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = buildBatchCsv(batchResults.toList())
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(csv)
                }
            }.onFailure {
                batchStatus = "Could not export results: ${it.message ?: "storage error"}"
            }
        }
    }

    LaunchedEffect(initialHost) {
        if (!initialHost.isNullOrBlank()) {
            host = initialHost
            report = null
            error = null
            onInitialHostConsumed()
        }
    }

    fun startBatch() {
        if (batchRunning || scanning) return

        val selection = BatchScanTargets.build(
            catalogEntries = DomainCatalog.entries,
            importedDomains = DomainListStore.load(context),
            blockedHosts = ThreatListStore.load(context)
        )
        totalAvailable = selection.targets.size
        blockedCount = selection.blockedCount

        val startOffset = batchOffset.coerceAtMost(selection.targets.size)
        batchOffset = startOffset
        val batchRange = selection.targets.drop(startOffset).take(batchSize)
        if (batchRange.isEmpty()) {
            batchStatus = if (selection.targets.isEmpty()) {
                "No usable domains are available. Check your imported threat list."
            } else {
                "All ${selection.targets.size} usable domains have been scanned. Reset the scan session to start again."
            }
            return
        }

        val previouslyCompleted = batchResults.map { it.target.host }.toSet()
        val pendingTargets = batchRange.filterNot { it.host in previouslyCompleted }
        if (pendingTargets.isEmpty()) {
            batchOffset = (startOffset + batchRange.size).coerceAtMost(selection.targets.size)
            batchStatus = "This batch already has results. Start the next batch."
            return
        }

        val control = BatchScanControl()
        batchControl = control
        batchRunning = true
        batchPaused = false
        batchRunTotal = pendingTargets.size
        batchRunCompleted = 0
        activeHosts.clear()
        batchStatus = "Starting ${pendingTargets.size} hosts with $concurrency workers."

        batchJob = scope.launch {
            var finishedNormally = false
            try {
                BatchScanEngine.scan(
                    targets = pendingTargets,
                    concurrency = concurrency,
                    control = control,
                    onStarted = { target ->
                        if (target.host !in activeHosts) activeHosts.add(target.host)
                        batchStatus = "Checking ${target.host}"
                    },
                    onResult = { result ->
                        activeHosts.remove(result.target.host)
                        batchResults.add(result)
                        batchRunCompleted += 1
                    }
                )
                finishedNormally = true
            } catch (exception: CancellationException) {
                batchStatus = "Scan cancelled. Completed results are retained; unfinished hosts remain in this batch."
            } catch (exception: Exception) {
                batchStatus = "Batch scan stopped: ${exception.message ?: exception.javaClass.simpleName}"
            } finally {
                batchRunning = false
                batchPaused = false
                activeHosts.clear()
                batchControl = null
                batchJob = null
                if (finishedNormally) {
                    batchOffset = (startOffset + batchRange.size).coerceAtMost(selection.targets.size)
                    batchStatus = "Batch complete: $batchRunCompleted hosts checked."
                }
            }
        }
    }

    val respondingCount = batchResults.count { it.report.httpsMillis != null }
    val failedCount = batchResults.size - respondingCount

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageTitle("Host diagnostics", "Quick checks and controlled batch scanning")

        Text("Single-host check", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = host,
            onValueChange = { host = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Hostname") },
            placeholder = { Text("example.com") },
            singleLine = true
        )
        Button(
            onClick = {
                report = null
                error = null
                try {
                    val normalized = HostDiagnostics.normalizeHost(host)
                    if (ThreatListStore.isBlocked(context, normalized)) {
                        error = "Blocked by your imported local threat list. No connection attempt was made."
                    } else {
                        scanning = true
                        scope.launch {
                            try {
                                report = withContext(Dispatchers.IO) {
                                    HostDiagnostics.scan(normalized)
                                }
                            } catch (exception: Exception) {
                                error = exception.message ?: "The check failed."
                            } finally {
                                scanning = false
                            }
                        }
                    }
                } catch (exception: Exception) {
                    error = exception.message ?: "Enter a valid hostname."
                }
            },
            enabled = !scanning && !batchRunning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (scanning) "Checking…" else "Check one host")
        }

        if (scanning) CircularProgressIndicator()
        error?.let { InfoCard("Result", it) }

        report?.let { result ->
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(result.host, style = MaterialTheme.typography.titleLarge)
                    KeyValueRow("DNS", result.dnsMillis?.let { "$it ms" } ?: "Failed")
                    KeyValueRow("TCP port 443", result.tcp443Millis?.let { "$it ms" } ?: "Failed")
                    KeyValueRow("HTTPS request", result.httpsMillis?.let { "$it ms" } ?: "Failed")
                    KeyValueRow("HTTP status", result.httpStatus?.toString() ?: "No response")
                    if (!result.tlsSubject.isNullOrBlank()) {
                        Text("TLS certificate: ${result.tlsSubject}")
                    }
                    if (result.addresses.isNotEmpty()) {
                        Text("Resolved addresses: ${result.addresses.joinToString()}")
                    }
                    result.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        HorizontalDivider()
        PageTitle("Batch scanner", "Scan saved domains in controlled batches")
        InfoCard(
            "Scan sources and limits",
            "The batch queue combines the built-in catalog with imported Tranco and custom domains. Locally blocked hosts are excluded. Each host receives DNS, TCP/443 and a standard HTTPS HEAD check only. Each batch is limited to 500 hosts and concurrency is capped at 8."
        )

        Text("Batch size: $batchSize hosts")
        Slider(
            value = batchSize.toFloat(),
            onValueChange = { batchSize = it.roundToInt().coerceIn(50, MAX_BATCH_SIZE) },
            valueRange = 50f..MAX_BATCH_SIZE.toFloat(),
            steps = 8,
            enabled = !batchRunning
        )

        Text("Concurrent checks: $concurrency")
        Slider(
            value = concurrency.toFloat(),
            onValueChange = { concurrency = it.roundToInt().coerceIn(1, 8) },
            valueRange = 1f..8f,
            steps = 6,
            enabled = !batchRunning
        )

        Button(
            onClick = { startBatch() },
            enabled = !batchRunning && !scanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (batchOffset == 0) "Start batch scan" else "Scan next batch")
        }

        if (batchRunning) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (batchPaused) {
                            batchControl?.resume()
                            batchPaused = false
                            batchStatus = "Resuming batch scan."
                        } else {
                            batchControl?.pause()
                            batchPaused = true
                            batchStatus = "Pausing after active host checks finish."
                        }
                    }
                ) {
                    Text(if (batchPaused) "Resume" else "Pause")
                }
                OutlinedButton(
                    onClick = {
                        batchControl?.resume()
                        batchJob?.cancel()
                        batchStatus = "Stopping after current network checks."
                    }
                ) {
                    Text("Cancel")
                }
            }
            CircularProgressIndicator()
        }

        Text(batchStatus, style = MaterialTheme.typography.bodyMedium)
        if (batchRunTotal > 0) {
            Text("This batch: $batchRunCompleted / $batchRunTotal completed")
        }
        if (activeHosts.isNotEmpty()) {
            Text("Active: ${activeHosts.take(6).joinToString()}")
        }
        if (totalAvailable > 0) {
            Text("Usable hosts: $totalAvailable · Blocked and skipped: $blockedCount · Next position: ${batchOffset + 1}")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${batchResults.size}", style = MaterialTheme.typography.headlineSmall)
                Text("Checked", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("$respondingCount", style = MaterialTheme.typography.headlineSmall)
                Text("HTTPS response", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("$failedCount", style = MaterialTheme.typography.headlineSmall)
                Text("No HTTPS response", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (batchResults.isNotEmpty()) {
            OutlinedButton(
                onClick = { exportLauncher.launch("freehostscanner-batch-results.csv") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export batch results as CSV")
            }
            if (!batchRunning) {
                OutlinedButton(
                    onClick = {
                        batchResults.clear()
                        batchOffset = 0
                        batchRunTotal = 0
                        batchRunCompleted = 0
                        batchStatus = "Results cleared. Ready to scan from the beginning."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reset scan session and results")
                }
            }

            Text("Latest results", style = MaterialTheme.typography.titleMedium)
            batchResults.asReversed().take(30).forEach { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(item.target.host, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (item.target.rank != null) "Popularity rank #${item.target.rank}" else "Built-in or custom domain",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            if (item.report.httpsMillis != null) {
                                "HTTPS responded · ${item.report.httpStatus ?: "status unavailable"} · ${item.report.httpsMillis} ms"
                            } else {
                                "No HTTPS response"
                            }
                        )
                        Text(
                            "DNS ${item.report.dnsMillis?.let { "$it ms" } ?: "—"} · TCP/443 ${item.report.tcp443Millis?.let { "$it ms" } ?: "—"}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        item.report.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (batchResults.size > 30) {
                Text("Showing the latest 30 of ${batchResults.size} results. Export CSV for the full set.")
            }
        }

        InfoCard(
            "Interpretation",
            "An HTTPS response means the website answered a normal request. It does not prove a host is zero-rated, safe, faster, or usable as a VPN gateway. A carrier's published offer and billing confirmation are needed to verify free or included data."
        )
        InfoCard(
            "Authorized use",
            "Only scan domains you own, administer, or are otherwise permitted to test. The batch scanner does not perform broad port scans, brute force, custom Host/SNI payloads, or carrier-bypass tests."
        )
    }
}

private fun buildBatchCsv(results: List<BatchScanResult>): String = buildString {
    appendLine("host,rank,dns_ms,tcp_443_ms,https_ms,http_status,tls_subject,addresses,error")
    results.forEach { item ->
        val report = item.report
        val values = listOf(
            report.host,
            item.target.rank?.toString().orEmpty(),
            report.dnsMillis?.toString().orEmpty(),
            report.tcp443Millis?.toString().orEmpty(),
            report.httpsMillis?.toString().orEmpty(),
            report.httpStatus?.toString().orEmpty(),
            report.tlsSubject.orEmpty(),
            report.addresses.joinToString(";"),
            report.error.orEmpty()
        )
        appendLine(values.joinToString(",") { csvCell(it) })
    }
}

private fun csvCell(value: String): String {
    val flattened = value.replace('\r', ' ').replace('\n', ' ')
    val safe = if (flattened.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) {
        "'$flattened"
    } else {
        flattened
    }
    return "\"${safe.replace("\"", "\"\"")}\""
}
