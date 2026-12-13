package com.ofand04.freehostscanner.ui

import android.app.Activity
import android.content.Context
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ofand04.freehostscanner.security.EncryptedProfileStore
import com.ofand04.freehostscanner.ssh.SshConnectionTester
import com.ofand04.freehostscanner.vpn.WireGuardController
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader

@Composable
fun VpnScreen(context: Context, modifier: Modifier = Modifier) {
    var profileMessage by remember { mutableStateOf<String?>(null) }
    var storedProfiles by remember { mutableStateOf(EncryptedProfileStore.names(context)) }
    var selectedWireGuard by remember { mutableStateOf(storedProfiles.firstOrNull { it.startsWith("wireguard-") }) }
    var wireGuardConnected by remember { mutableStateOf(WireGuardController.isConnected()) }
    var wireGuardMessage by remember { mutableStateOf<String?>(null) }
    var pendingWireGuardConfig by remember { mutableStateOf<String?>(null) }
    var sshHost by remember { mutableStateOf("") }
    var sshPort by remember { mutableStateOf("22") }
    var sshUser by remember { mutableStateOf("") }
    var sshPassword by remember { mutableStateOf("") }
    var sshFingerprint by remember { mutableStateOf("") }
    var sshResult by remember { mutableStateOf<String?>(null) }
    var testingSsh by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun connectWireGuard(config: String) {
        scope.launch {
            wireGuardMessage = "Starting WireGuard…"
            try {
                withContext(Dispatchers.IO) {
                    WireGuardController.connect(context, config)
                }
                wireGuardConnected = true
                wireGuardMessage = "WireGuard tunnel connected."
            } catch (exception: Exception) {
                wireGuardConnected = false
                wireGuardMessage = exception.message ?: "WireGuard connection failed."
            }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val config = pendingWireGuardConfig
        pendingWireGuardConfig = null
        if (result.resultCode == Activity.RESULT_OK && config != null) {
            connectWireGuard(config)
        } else {
            wireGuardMessage = "VPN permission was not granted."
        }
    }

    val profileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: error("Could not read the selected file.")

                val wireGuardValid = runCatching {
                    Config.parse(BufferedReader(StringReader(content)))
                }.isSuccess

                val isOpenVpn =
                    content.lineSequence().any {
                        it.trim().equals("client", ignoreCase = true)
                    } && (content.contains("remote ") || content.contains("<connection>"))

                val profileName = when {
                    wireGuardValid -> "wireguard-${System.currentTimeMillis()}"
                    isOpenVpn -> "openvpn-${System.currentTimeMillis()}"
                    else -> error("The file is not a valid WireGuard or recognizable OpenVPN profile.")
                }

                EncryptedProfileStore.save(context, profileName, content)
                storedProfiles = EncryptedProfileStore.names(context)

                if (wireGuardValid) {
                    selectedWireGuard = profileName
                }

                profileMessage = "Encrypted and saved $profileName in app-private storage."
            } catch (exception: Exception) {
                profileMessage = exception.message ?: "Profile import failed."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PageTitle(
            "VPN and SSH",
            "WireGuard connection, encrypted profiles and SSH identity checks"
        )

        Button(
            onClick = {
                profileLauncher.launch(
                    arrayOf(
                        "text/plain",
                        "application/octet-stream",
                        "application/x-openvpn-profile"
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import WireGuard or OpenVPN profile")
        }

        profileMessage?.let {
            InfoCard("Profile import", it)
        }

        Text("Saved profiles: ${storedProfiles.joinToString().ifBlank { "None" }}")

        InfoCard(
            "Encrypted profiles",
            "Imported configuration contents are encrypted with AES-GCM. The AES key is generated and held by Android Keystore. The app does not upload profile files or credentials."
        )

        Text(
            "WireGuard",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
        )

        val wireGuardProfiles = storedProfiles.filter {
            it.startsWith("wireguard-")
        }

        if (wireGuardProfiles.isEmpty()) {
            Text("Import a valid WireGuard .conf profile to enable the connection controls.")
        } else {
            wireGuardProfiles.forEach { name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = selectedWireGuard == name,
                        onClick = { selectedWireGuard = name }
                    )
                    Text(name)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    val name = selectedWireGuard
                    val config = name?.let {
                        EncryptedProfileStore.read(context, it)
                    }

                    if (config == null) {
                        wireGuardMessage = "Select an imported WireGuard profile."
                    } else {
                        pendingWireGuardConfig = config
                        val permissionIntent = VpnService.prepare(context)

                        if (permissionIntent == null) {
                            connectWireGuard(config)
                        } else {
                            vpnPermissionLauncher.launch(permissionIntent)
                        }
                    }
                },
                enabled = !wireGuardConnected && wireGuardProfiles.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Connect")
            }

            Button(
                onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                WireGuardController.disconnect(context)
                            }
                            wireGuardConnected = false
                            wireGuardMessage = "WireGuard disconnected."
                        } catch (exception: Exception) {
                            wireGuardMessage = exception.message ?: "Disconnect failed."
                        }
                    }
                },
                enabled = wireGuardConnected,
                modifier = Modifier.weight(1f)
            ) {
                Text("Disconnect")
            }
        }

        Text(
            if (wireGuardConnected) "State: Connected"
            else "State: Disconnected"
        )

        wireGuardMessage?.let {
            InfoCard("WireGuard status", it)
        }

        InfoCard(
            "OpenVPN support status",
            "OpenVPN .ovpn files can be imported and encrypted, but OpenVPN 3 Core, its Android JNI bridge and TUN integration are not included in this build. OpenVPN connection is not available yet."
        )

        Text(
            "SSH server identity and authentication test",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
        )

        OutlinedTextField(
            value = sshHost,
            onValueChange = { sshHost = it },
            label = { Text("SSH hostname") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = sshPort,
            onValueChange = { sshPort = it },
            label = { Text("Port") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        OutlinedTextField(
            value = sshUser,
            onValueChange = { sshUser = it },
            label = { Text("Username") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = sshPassword,
            onValueChange = { sshPassword = it },
            label = { Text("Password (used only for this test)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )

        OutlinedTextField(
            value = sshFingerprint,
            onValueChange = { sshFingerprint = it },
            label = { Text("Pinned host fingerprint: SHA256:…") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Button(
            onClick = {
                val port = sshPort.toIntOrNull()

                if (port == null) {
                    sshResult = "Enter a valid SSH port."
                } else {
                    testingSsh = true
                    sshResult = null

                    scope.launch {
                        try {
                            sshResult = withContext(Dispatchers.IO) {
                                SshConnectionTester.authenticate(
                                    sshHost.trim(),
                                    port,
                                    sshUser.trim(),
                                    sshPassword,
                                    sshFingerprint.trim()
                                )
                            }
                        } catch (exception: Exception) {
                            sshResult = exception.message ?: "SSH check failed."
                        } finally {
                            sshPassword = ""
                            testingSsh = false
                        }
                    }
                }
            },
            enabled = !testingSsh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (testingSsh) "Checking SSH…"
                else "Verify SSH host and authenticate"
            )
        }

        sshResult?.let {
            InfoCard("SSH result", it)
        }

        InfoCard(
            "SSH tunnel status",
            "SSH host-key pinning and password authentication are implemented. SOCKS5 port forwarding and full-device SSH VPN mode are not wired to this build."
        )

        InfoCard(
            "Safety note",
            "Only connect to servers you own or are authorized to use. A domain's popularity or HTTPS reachability does not make it an authorized tunnel endpoint or prove that mobile data is free."
        )
    }
}
