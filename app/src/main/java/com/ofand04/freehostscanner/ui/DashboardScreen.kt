package com.ofand04.freehostscanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DashboardScreen(modifier: Modifier = Modifier, onScan: () -> Unit, onVpn: () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PageTitle("FreeHost Scanner", "Network diagnostics and authorized tunnel profile tools")
        InfoCard(
            "What this app does",
            "Checks DNS, TCP/443, TLS and HTTPS reachability; builds domain lists; filters hosts against a local blocklist; and stores imported VPN profiles encrypted on this device."
        )
        InfoCard(
            "Important distinction",
            "A reachable host, a successful HTTPS response, or a working VPN does not prove that a mobile operator treats the traffic as free or zero-rated. This app does not bypass carrier billing."
        )
        Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) { Text("Run host diagnostics") }
        OutlinedButton(onClick = onVpn, modifier = Modifier.fillMaxWidth()) { Text("VPN profiles and SSH check") }
        InfoCard(
            "Privacy",
            "No account, ads, analytics, Android ID collection or automatic scan uploads. Scan checks run from this device. Imported profile contents are encrypted with Android Keystore."
        )
    }
}
