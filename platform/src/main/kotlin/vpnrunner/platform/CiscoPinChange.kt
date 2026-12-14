package vpnrunner.platform

import vpnrunner.core.CiscoSettings
import java.net.URI
import java.util.Base64

/** Предложение действует только для сервера и ключа, с которыми запускался OpenConnect. */
class CiscoPinChange private constructor(
    val server: String,
    val host: String,
    val previous: String,
    val offered: String,
) : IllegalStateException("Ключ сервера Cisco изменился. Подключение остановлено.") {
    fun matches(c: CiscoSettings) = c.enabled && c.server == server && c.serverCert == previous

    companion object {
        private val mismatch = Regex(
            """None of the 1 fingerprint\(s\) specified via --servercert match server's certificate: (pin-sha256:[A-Za-z0-9+/]{43}=)"""
        )
        private const val SSL = "SSL negotiation with "

        // При перенаправлении на другой шлюз нельзя заменять ключ исходного сервера.
        fun parse(c: CiscoSettings, lines: List<String>): CiscoPinChange? {
            if (!c.enabled || c.serverCert.isBlank()) return null
            val address = c.server.trim().let { if ("://" in it) it else "https://$it" }
            val uri = runCatching { URI(address) }.getOrNull() ?: return null
            val host = uri.host ?: return null
            if (uri.userInfo != null || !uri.scheme.equals("https", true)) return null
            val index = lines.indexOfLast { it.trim().startsWith(SSL) }
            if (index < 0 || !lines[index].trim().removePrefix(SSL).equals(host, true)) return null
            val message = lines.drop(index + 1).singleOrNull { "--servercert" in it } ?: return null
            val pin = mismatch.matchEntire(message.trim())?.groupValues?.get(1) ?: return null
            val encoded = pin.substringAfter(':')
            if (pin == c.serverCert || Base64.getEncoder().encodeToString(Base64.getDecoder().decode(encoded)) != encoded) return null
            return CiscoPinChange(c.server, uri.rawAuthority, c.serverCert, pin)
        }
    }
}
