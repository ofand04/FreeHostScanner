package com.ofand04.freehostscanner.data

import android.os.SystemClock
import java.net.IDN
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object HostDiagnostics {
    data class Report(
        val host: String,
        val addresses: List<String>,
        val dnsMillis: Long?,
        val tcp443Millis: Long?,
        val httpsMillis: Long?,
        val httpStatus: Int?,
        val tlsSubject: String?,
        val error: String?
    )

    fun normalizeHost(input: String): String {
        val candidate = input.trim().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').substringBefore('?').substringBefore('#')
            .substringBefore(':').trim().trimEnd('.')
        require(candidate.isNotBlank()) { "Enter a hostname." }
        val ascii = IDN.toASCII(candidate, IDN.USE_STD3_ASCII_RULES).lowercase()
        require(ascii.length <= 253 && ascii.contains('.')) { "Enter a fully qualified domain name." }
        require(ascii.split('.').all { label ->
            label.length in 1..63 && label.first().isLetterOrDigit() &&
                label.last().isLetterOrDigit() && label.all { it.isLetterOrDigit() || it == '-' }
        }) { "The hostname format is invalid." }
        return ascii
    }

    fun scan(input: String): Report {
        val host = normalizeHost(input)
        var addresses = emptyList<String>()
        var dnsMillis: Long? = null
        var tcpMillis: Long? = null
        var httpsMillis: Long? = null
        var status: Int? = null
        var tlsSubject: String? = null
        var error: String? = null

        try {
            val start = SystemClock.elapsedRealtime()
            addresses = InetAddress.getAllByName(host).map { it.hostAddress ?: "" }.filter { it.isNotBlank() }
            dnsMillis = SystemClock.elapsedRealtime() - start
        } catch (exception: Exception) {
            error = "DNS lookup failed: ${exception.message ?: exception.javaClass.simpleName}"
            return Report(host, addresses, dnsMillis, tcpMillis, httpsMillis, status, tlsSubject, error)
        }

        try {
            val start = SystemClock.elapsedRealtime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, 443), 4_000)
            }
            tcpMillis = SystemClock.elapsedRealtime() - start
        } catch (exception: Exception) {
            error = "TCP/443 failed: ${exception.message ?: exception.javaClass.simpleName}"
        }

        var connection: HttpsURLConnection? = null
        try {
            val start = SystemClock.elapsedRealtime()
            connection = (URL("https://$host/").openConnection() as HttpsURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 5_000
                readTimeout = 5_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "FreeHostScanner/0.1")
            }
            status = connection.responseCode
            httpsMillis = SystemClock.elapsedRealtime() - start
            tlsSubject = connection.serverCertificates.firstOrNull()?.let {
                (it as? java.security.cert.X509Certificate)?.subjectX500Principal?.name
            }
        } catch (exception: Exception) {
            val message = "HTTPS check failed: ${exception.message ?: exception.javaClass.simpleName}"
            error = listOfNotNull(error, message).joinToString("; ")
        } finally {
            connection?.disconnect()
        }

        return Report(host, addresses, dnsMillis, tcpMillis, httpsMillis, status, tlsSubject, error)
    }
}
