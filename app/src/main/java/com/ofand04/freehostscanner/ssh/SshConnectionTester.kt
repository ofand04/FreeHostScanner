package com.ofand04.freehostscanner.ssh

import org.apache.sshd.client.SshClient
import org.apache.sshd.client.keyverifier.ServerKeyVerifier
import org.apache.sshd.common.config.keys.KeyUtils
import java.security.PublicKey
import java.util.concurrent.TimeUnit

object SshConnectionTester {
    fun authenticate(
        host: String,
        port: Int,
        username: String,
        password: String,
        expectedSha256Fingerprint: String
    ): String {
        require(host.isNotBlank()) { "SSH host is required." }
        require(port in 1..65535) { "SSH port is invalid." }
        require(username.isNotBlank()) { "SSH username is required." }
        require(password.isNotEmpty()) { "SSH password is required." }
        require(expectedSha256Fingerprint.startsWith("SHA256:")) {
            "Enter a SHA256 host-key fingerprint beginning with SHA256:."
        }

        val expected = expectedSha256Fingerprint.trim()
        val client = SshClient.setUpDefaultClient()
        client.setServerKeyVerifier(ServerKeyVerifier { _, _, serverKey ->
            fingerprint(serverKey) == expected
        })
        client.start()
        try {
            val connectFuture = client.connect(username, host, port).verify(15, TimeUnit.SECONDS)
            val session = connectFuture.session
            session.addPasswordIdentity(password)
            session.auth().verify(15, TimeUnit.SECONDS)
            session.close(false)
            return "SSH host key matched and password authentication succeeded. No proxy or VPN tunnel was started."
        } finally {
            client.stop()
        }
    }

    fun fingerprint(publicKey: PublicKey): String = KeyUtils.getFingerPrint(publicKey)
}
