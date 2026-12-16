package io.github.beniox.wledalarm.wled

import java.net.URI

@JvmInline
value class DeviceAddress private constructor(val host: String) {
    companion object {
        private const val LOCAL_SUFFIX_LENGTH = 6
        private const val IPV4_PARTS = 4
        private const val MAX_OCTET_DIGITS = 3
        private const val MAX_OCTET = 255
        private const val TEN_NETWORK = 10
        private const val ONE_NINETY_TWO_NETWORK = 192
        private const val ONE_SIXTY_EIGHT_NETWORK = 168
        private const val ONE_SEVENTY_TWO_NETWORK = 172
        private const val PRIVATE_172_START = 16
        private const val PRIVATE_172_END = 31

        fun parse(input: String): DeviceAddress? {
            val candidate = input.trim().removePrefix("http://").trimEnd('/')
            val hasInvalidCharacters = candidate.any { it.isWhitespace() || it in "/:@?#" }
            val isValid = candidate.isNotEmpty() && !hasInvalidCharacters &&
                (isPrivateIpv4(candidate) || isLocalHostname(candidate))
            return if (isValid) DeviceAddress(canonicalHost(candidate)) else null
        }

        private fun canonicalHost(host: String): String = if (isLocalHostname(host)) {
            host.lowercase()
        } else {
            host.split('.').joinToString(".") { it.toInt().toString() }
        }

        private fun isLocalHostname(host: String): Boolean = host.endsWith(".local", ignoreCase = true) &&
            host.dropLast(LOCAL_SUFFIX_LENGTH).matches(Regex("[A-Za-z0-9][A-Za-z0-9.-]{0,62}"))

        private fun isPrivateIpv4(host: String): Boolean {
            val parts = host.split('.')
            val octets = parts.mapNotNull { it.toIntOrNull() }
            val hasFourParts = parts.size == IPV4_PARTS && octets.size == IPV4_PARTS
            val hasNumericParts = parts.all { it.length in 1..MAX_OCTET_DIGITS && it.all(Char::isDigit) }
            val isWellFormed = hasFourParts && hasNumericParts && octets.all { it in 0..MAX_OCTET }
            return isWellFormed && when (octets[0]) {
                TEN_NETWORK -> true
                ONE_NINETY_TWO_NETWORK -> octets[1] == ONE_SIXTY_EIGHT_NETWORK
                ONE_SEVENTY_TWO_NETWORK -> octets[1] in PRIVATE_172_START..PRIVATE_172_END
                else -> false
            }
        }
    }

    fun stateUri(): URI = URI("http://$host/json/state")

    fun infoUri(): URI = URI("http://$host/json/info")

    fun presetsUri(): URI = URI("http://$host/presets.json")
}
