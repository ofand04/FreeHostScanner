package com.ofand04.freehostscanner.ui

import android.content.Context
import android.content.Intent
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
import com.ofand04.freehostscanner.data.ThreatListStore

@Composable
fun WordlistScreen(context: Context, modifier: Modifier = Modifier) {
    val selected = remember { mutableStateListOf<String>().apply { addAll(DomainCatalog.categories) } }
    var importedCount by remember { mutableStateOf<Int?>(null) }
    val visibleDomains = DomainCatalog.entries.filter { it.category in selected }.map { it.host }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(visibleDomains.joinToString(separator = "\n"))
        }
    }
    val blocklistLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            importedCount = ThreatListStore.addFromText(context, content)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PageTitle("Domain lists", "Curated public domains and local threat filtering")
        Text("Choose categories to include in your export.")
        DomainCatalog.categories.forEach { category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = category in selected, onCheckedChange = { checked ->
                    if (checked) selected.add(category) else selected.remove(category)
                })
                Text(category)
            }
        }
        Text("${visibleDomains.size} domains selected")
        Button(onClick = { exportLauncher.launch("freehostscanner-domains.txt") }, modifier = Modifier.fillMaxWidth()) {
            Text("Export domain list")
        }
        HorizontalDivider()
        OutlinedButton(onClick = { blocklistLauncher.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Import local threat blocklist")
        }
        importedCount?.let { Text("Imported $it unique host entries.") }
        Text("Current local blocklist: ${ThreatListStore.load(context).size} entries")
        InfoCard(
            "Source and limits",
            "This starter catalog is a small curated list, not a live popularity ranking or Domain Rating database. Domain Authority and Domain Rating are proprietary metrics. Import your own licensed lists for broader coverage."
        )
        InfoCard(
            "Threat handling",
            "Entries in your imported local blocklist are skipped by the scanner. Hosts not present in that list remain unverified; absence from a blocklist is not proof that a host is safe."
        )
    }
}
