package com.ofand04.freehostscanner.ui

import android.content.Context
import android.net.Uri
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ofand04.freehostscanner.data.DomainCatalog
import com.ofand04.freehostscanner.data.DomainImportResult
import com.ofand04.freehostscanner.data.DomainListImporter
import com.ofand04.freehostscanner.data.DomainListStore
import com.ofand04.freehostscanner.data.ImportedDomain
import com.ofand04.freehostscanner.data.ThreatListStore
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@Composable
fun WordlistScreen(
    context: Context,
    modifier: Modifier = Modifier,
    onScanHost: (String) -> Unit = {}
) {
    val selected = remember {
        mutableStateListOf<String>().apply { addAll(DomainCatalog.categories) }
    }
    val importedDomains = remember(context) {
        mutableStateListOf<ImportedDomain>().apply {
            addAll(DomainListStore.load(context))
        }
    }
    var blockedHosts by remember(context) {
        mutableStateOf(ThreatListStore.load(context))
    }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var threatMessage by remember { mutableStateOf<String?>(null) }

    fun saveImported(result: DomainImportResult) {
        if (result.entries.isNotEmpty()) {
            val saved = DomainListStore.merge(context, result.entries)
            importedDomains.clear()
            importedDomains.addAll(saved)
        }
        importMessage =
            "Added ${result.entries.size} valid entries. Rejected ${result.rejectedLines} lines. " +
            "${importedDomains.size} domains saved in total."
    }

    val trancoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = readDomainFile(context, uri, allowZip = true)
            if (content == null) {
                importMessage = "Could not read a CSV file from the selected document."
            } else {
                saveImported(DomainListImporter.parseTrancoCsv(content))
            }
        }
    }

    val customListLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = readDomainFile(context, uri, allowZip = false)
            if (content == null) {
                importMessage = "Could not read the selected domain list."
            } else {
                saveImported(DomainListImporter.parsePlainText(content))
            }
        }
    }

    val blocklistLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = readDomainFile(context, uri, allowZip = false)
            if (content != null) {
                val count = ThreatListStore.addFromText(context, content)
                blockedHosts = ThreatListStore.load(context)
                threatMessage = "Imported $count threat-list entries."
            } else {
                threatMessage = "Could not read the selected blocklist."
            }
        }
    }

    val importedUsable = importedDomains.filterNot { isBlocked(it.host, blockedHosts) }
    val blockedCount = importedDomains.size - importedUsable.size

    val visibleDomains = (
        DomainCatalog.entries
            .filter { it.category in selected }
            .map { it.host } + importedUsable.map { it.host }
        ).distinct()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                writer.write(visibleDomains.joinToString("\n"))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PageTitle(
            "Domain discovery",
            "Ranked domains, custom lists and local threat filtering"
        )

        Text("Import a Tranco ranking")
        Text(
            "Choose a Tranco CSV file or its ZIP download. Original rank numbers are preserved.",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                trancoLauncher.launch(
                    arrayOf("text/*", "application/zip", "application/octet-stream", "application/*")
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import Tranco CSV / ZIP")
        }

        OutlinedButton(
            onClick = {
                customListLauncher.launch(
                    arrayOf("text/*", "application/octet-stream")
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import custom domain list")
        }

        importMessage?.let { InfoCard("Domain import result", it) }

        HorizontalDivider()

        Text("Imported domains")
        Text("${importedDomains.size} saved · ${importedUsable.size} not locally blocked · $blockedCount blocked")

        importedUsable.take(40).forEach { domain ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(domain.host)
                    Text(
                        if (domain.rank != null) {
                            "#${domain.rank} · ${domain.source}"
                        } else {
                            domain.source
                        },
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(onClick = { onScanHost(domain.host) }) {
                    Text("Scan")
                }
            }
            HorizontalDivider()
        }

        if (importedUsable.size > 40) {
            Text("Showing the first 40 usable imported domains.")
        }

        if (importedDomains.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    DomainListStore.clear(context)
                    importedDomains.clear()
                    importMessage = "Imported domain collection cleared."
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear imported domains")
            }
        }

        HorizontalDivider()

        Text("Built-in domain categories")
        DomainCatalog.categories.forEach { category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = category in selected,
                    onCheckedChange = { checked ->
                        if (checked) selected.add(category)
                        else selected.remove(category)
                    }
                )
                Text(category)
            }
        }

        Text("${visibleDomains.size} domains selected for export")
        Button(
            onClick = { exportLauncher.launch("freehostscanner-domains.txt") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Export combined domain list")
        }

        HorizontalDivider()

        Text("Threat intelligence")
        OutlinedButton(
            onClick = {
                blocklistLauncher.launch(
                    arrayOf("text/plain", "text/*", "application/octet-stream")
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import local threat blocklist")
        }

        threatMessage?.let { Text(it) }
        Text("Current local blocklist: ${blockedHosts.size} entries")

        InfoCard(
            "Ranking is not reputation",
            "A popularity rank only describes relative domain popularity in its source dataset. It does not establish trustworthiness, security, operator zero-rating, or free internet access."
        )
        InfoCard(
            "Threat handling",
            "Imported threat entries are excluded from the usable imported-domain list and scanner attempts. Hosts absent from the local blocklist remain unverified."
        )
        InfoCard(
            "Network limitations",
            "A reachable website is not automatically a free-access host or VPN gateway. Only operator-authorized services and valid VPN endpoints can provide the corresponding service."
        )
    }
}

private fun isBlocked(host: String, blockedHosts: Set<String>): Boolean {
    return blockedHosts.any { blocked ->
        host == blocked || host.endsWith(".$blocked")
    }
}

private fun readDomainFile(
    context: Context,
    uri: Uri,
    allowZip: Boolean
): String? {
    val bytes = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull() ?: return null

    val isZip = bytes.size >= 4 &&
        bytes[0] == 0x50.toByte() &&
        bytes[1] == 0x4b.toByte()

    if (!isZip) return bytes.toString(Charsets.UTF_8)
    if (!allowZip) return null

    return runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.endsWith(".csv", ignoreCase = true)) {
                    return@use zip.readBytes().toString(Charsets.UTF_8)
                }
            }
            null
        }
    }.getOrNull()
}
