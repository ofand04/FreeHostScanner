package com.ofand04.freehostscanner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HostDiagnosticsTest {
    @Test
    fun normalizesUrlToHostname() {
        assertEquals("example.com", HostDiagnostics.normalizeHost("https://Example.com/path?q=1"))
    }

    @Test
    fun rejectsEmptyHost() {
        assertThrows(IllegalArgumentException::class.java) {
            HostDiagnostics.normalizeHost("   ")
        }
    }

    @Test
    fun rejectsSingleLabelHost() {
        assertThrows(IllegalArgumentException::class.java) {
            HostDiagnostics.normalizeHost("localhost")
        }
    }
}
