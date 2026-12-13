package com.ofand04.freehostscanner.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.freehostscanner.data.HostDiagnostics
import com.ofand04.freehostscanner.data.ThreatListStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    LaunchedEffect(initialHost) {
        if (!initialHost.isNullOrBlank()) {
            host = initialHost
            report = null
            error = null
            onInitialHostConsumed()
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageTitle("Host diagnostics", "Use only on systems you own or are authorized to test")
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
            enabled = !scanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (scanning) "Checking…" else "Check host")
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
            InfoCard(
                "Interpretation",
                "These results describe ordinary network reachability. DNS resolution, TLS success and VPN connectivity do not establish zero-rated or free carrier billing."
            )
        }

        InfoCard(
            "Checks performed",
            "DNS resolution, a TCP connection to port 443, and a standard HTTPS HEAD request with normal certificate validation. No custom Host/SNI payloads are generated."
        )
    }
}
