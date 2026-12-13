package com.ofand04.freehostscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ofand04.freehostscanner.ui.DashboardScreen
import com.ofand04.freehostscanner.ui.PerformanceScreen
import com.ofand04.freehostscanner.ui.ScannerScreen
import com.ofand04.freehostscanner.ui.VpnScreen
import com.ofand04.freehostscanner.ui.WordlistScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FreeHostScannerApp() }
    }
}

@Composable
private fun FreeHostScannerApp() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingHost by remember { mutableStateOf<String?>(null) }
    val titles = listOf("Home", "Scan", "Domains", "VPN", "Speed")

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF145DA0),
            secondary = Color(0xFF2E8B82),
            background = Color(0xFFF6F8FA),
            surface = Color.White
        )
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        titles.forEachIndexed { index, title ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Text(listOf("⌂", "◎", "≡", "⇄", "↗")[index]) },
                                label = { Text(title) }
                            )
                        }
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    0 -> DashboardScreen(
                        Modifier.padding(padding),
                        onScan = { selectedTab = 1 },
                        onVpn = { selectedTab = 3 }
                    )
                    1 -> ScannerScreen(
                        context,
                        Modifier.padding(padding),
                        initialHost = pendingHost,
                        onInitialHostConsumed = { pendingHost = null }
                    )
                    2 -> WordlistScreen(
                        context,
                        Modifier.padding(padding),
                        onScanHost = { host ->
                            pendingHost = host
                            selectedTab = 1
                        }
                    )
                    3 -> VpnScreen(context, Modifier.padding(padding))
                    else -> PerformanceScreen(context, Modifier.padding(padding))
                }
            }
        }
    }
}
