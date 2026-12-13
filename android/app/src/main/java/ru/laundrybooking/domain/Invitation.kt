package ru.laundrybooking.domain

import ru.laundrybooking.BuildConfig

internal object Invitation {
    private const val WEB_PREFIX = "${BuildConfig.API_URL}/join/"
    private const val LEGACY_PREFIX = "laundrybooking://join/"
    private val codePattern = Regex("[A-Za-z0-9]{6}")

    fun link(code: String): String = WEB_PREFIX + code

    fun fromLink(link: String): String? {
        val code = when {
            link.startsWith(WEB_PREFIX) -> link.removePrefix(WEB_PREFIX)
            link.startsWith(LEGACY_PREFIX) -> link.removePrefix(LEGACY_PREFIX)
            else -> return null
        }
        return normalizeCode(code.removeSuffix("/"))
    }

    fun fromInput(input: String): String? {
        val trimmed = input.trim()
        return normalizeCode(trimmed) ?: fromLink(trimmed)
    }

    private fun normalizeCode(code: String): String? =
        code.takeIf(codePattern::matches)?.uppercase()
}
