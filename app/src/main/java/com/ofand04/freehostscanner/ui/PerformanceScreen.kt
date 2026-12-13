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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.freehostscanner.data.HostDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PerformanceScreen(context: Context, modifier: Modifier = Modifier) {
    var host by remember { mutableStateOf("cloudflare.com") }
    var result by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageTitle("Performance check", "Repeatable HTTPS response-time sampling")
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Test hostname") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(
            onClick = {
                running = true
                result = null
                scope.launch {
                    try {
                        result = withContext(Dispatchers.IO) {
                            val samples = (1..3).mapNotNull { HostDiagnostics.scan(host).httpsMillis }
                            if (samples.isEmpty()) "All three HTTPS checks failed."
                            else {
                                val sorted = samples.sorted()
                                val median = sorted[sorted.size / 2]
                                "Samples: ${samples.joinToString(" ms, ")} ms\nMedian HTTPS response time: $median ms"
                            }
                        }
                    } catch (exception: Exception) {
                        result = exception.message ?: "The performance check failed."
                    } finally {
                        running = false
                    }
                }
            },
            enabled = !running,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (running) "Measuring…" else "Run 3 checks") }
        result?.let { InfoCard("Latency result", it) }
        InfoCard(
            "Measurement limits",
            "This screen measures HTTPS response time only. It does not measure download speed, upload speed, jitter, packet loss or VPN overhead. Compare tests using the same host, network and time window. A VPN cannot increase the physical capacity of the mobile radio link."
        )
    }
}
