package vpnrunner.platform

import org.junit.Assert.*
import org.junit.Test
import vpnrunner.core.CiscoSettings
import java.util.Base64

class CiscoPinChangeTest {
    private fun pin(n: Int) = "pin-sha256:" + Base64.getEncoder().encodeToString(ByteArray(32) { n.toByte() })
    private val config = CiscoSettings(server = "https://vpn.example.org/group", serverCert = pin(1))
    private val ssl = "SSL negotiation with vpn.example.org"
    private val warning = "Server certificate verify failed: signer not found"
    private val mismatch = "None of the 1 fingerprint(s) specified via --servercert match server's certificate: " + pin(2)
    private val log = listOf("Connected to proxy", ssl, warning, mismatch, "SSL connection failure: Error in the certificate.")

    @Test fun recognizesExactFailureAndBindsItToSettings() {
        val change = requireNotNull(CiscoPinChange.parse(config, log))
        assertEquals(pin(1), change.previous)
        assertEquals(pin(2), change.offered)
        assertEquals("vpn.example.org", change.host)
        assertTrue(change.matches(config))
        assertFalse(change.matches(config.copy(server = "other.example.org")))
        assertFalse(change.matches(config.copy(serverCert = pin(3))))
        assertFalse(change.matches(config.copy(enabled = false)))
        assertNotNull(CiscoPinChange.parse(config.copy(server = "vpn.example.org"), log))
    }

    @Test fun rejectsWarningsAndUnrelatedErrors() {
        assertNull(CiscoPinChange.parse(config, listOf(ssl, warning, "Authentication failed")))
        assertNull(CiscoPinChange.parse(config.copy(serverCert = ""), log))
        assertNull(CiscoPinChange.parse(config.copy(serverCert = pin(2)), log))
        assertNull(CiscoPinChange.parse(config, listOf(mismatch)))
    }

    @Test fun rejectsAmbiguousAndMalformedPins() {
        for (invalid in listOf(mismatch.dropLast(1), mismatch + "x", "banner $mismatch", mismatch.dropLast(2) + "B=")) {
            assertNull(CiscoPinChange.parse(config, listOf(ssl, invalid)))
        }
        assertNull(CiscoPinChange.parse(config, log + mismatch))
    }

    @Test fun rejectsRedirectOrStaleAttempt() {
        assertNull(CiscoPinChange.parse(config, listOf(ssl, "SSL negotiation with other.example.org", mismatch)))
        assertNull(CiscoPinChange.parse(config, log + ssl))
    }
}
