package com.andrin.examcountdown.data

import java.net.InetAddress
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale

internal fun normalizeAndValidateIcalUrl(url: String): String {
    val raw = url.trim()
    require(raw.isNotBlank()) { "Ungültige URL" }

    val uri = runCatching { URI(raw) }
        .getOrElse { throw IllegalArgumentException("Ungültige URL", it) }

    val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
    require(scheme == "https") { "Nur sichere HTTPS-Links sind erlaubt." }
    require(uri.userInfo.isNullOrBlank()) { "Ungültige URL" }

    val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
    require(host.isNotBlank()) { "Ungültige URL" }
    require(uri.port == -1 || uri.port == 443) { "Ungültige URL" }
    require(!isLocalOrPrivateHost(host)) {
        "Lokale/private Hostnamen oder IPs sind nicht erlaubt."
    }

    val normalizedPath = uri.rawPath?.takeIf { it.isNotBlank() } ?: "/"
    return URI(
        "https",
        null,
        host,
        -1,
        normalizedPath,
        uri.rawQuery,
        null
    ).toASCIIString()
}

internal fun normalizeImportedIcalUrlOrNull(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return null
    return runCatching { normalizeAndValidateIcalUrl(value) }.getOrNull()
}

private fun isLocalOrPrivateHost(host: String): Boolean {
    val normalized = host.trim().trimEnd('.').lowercase(Locale.ROOT)
    if (normalized.isBlank()) return true
    if (normalized == "localhost") return true
    if (
        normalized.endsWith(".localhost") ||
        normalized.endsWith(".local") ||
        normalized.endsWith(".internal")
    ) return true
    if (normalized.all { it.isDigit() || it == '.' }) return isPrivateIpv4Literal(normalized)
    if (':' in normalized) return isPrivateIpv6Literal(normalized)
    return false
}

private fun isPrivateIpv4Literal(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return true
    if (parts.any { it.length > 1 && it.startsWith('0') }) return true
    val octets = parts.map { it.toIntOrNull() ?: return true }
    if (octets.any { it !in 0..255 }) return true
    return isPrivateIpv4(octets)
}

private fun isPrivateIpv4(octets: List<Int>): Boolean {

    val first = octets[0]
    val second = octets[1]

    return when {
        first == 0 -> true
        first == 10 -> true
        first == 127 -> true
        first == 169 && second == 254 -> true
        first == 172 && second in 16..31 -> true
        first == 192 && second == 168 -> true
        first == 198 && second in 18..19 -> true
        first == 100 && second in 64..127 -> true
        first >= 224 -> true
        else -> false
    }
}

private fun isPrivateIpv6Literal(host: String): Boolean {
    val address = host.removePrefix("[").removeSuffix("]")
    if ('%' in address) return true
    return try {
        !isPublicIcalAddress(InetAddress.getByName(address))
    } catch (_: UnknownHostException) {
        true
    }
}

internal fun validateIcalDns(host: String, addresses: List<InetAddress>): List<InetAddress> {
    if (addresses.isEmpty()) throw UnknownHostException(host)
    require(addresses.all(::isPublicIcalAddress)) {
        "Lokale/private Hostnamen oder IPs sind nicht erlaubt."
    }
    return addresses
}

private fun isPublicIcalAddress(address: InetAddress): Boolean {
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress
    ) return false

    val bytes = address.address.map { it.toInt() and 0xff }
    if (bytes.size == 4) return !isPrivateIpv4(bytes)
    if (bytes.size != 16) return false
    if (bytes.take(10).all { it == 0 } && bytes[10] == 0xff && bytes[11] == 0xff) {
        return !isPrivateIpv4(bytes.takeLast(4))
    }
    if (bytes[0] !in 0x20..0x3f) return false
    if (bytes[0] == 0x20 && bytes[1] == 0x02) return false
    if (bytes.take(4) == listOf(0x20, 0x01, 0, 0)) return false
    return true
}
