package com.example.data.firebase

sealed interface UsernameStatus {
    data object Idle : UsernameStatus
    data object Checking : UsernameStatus
    data class Available(val normalized: String) : UsernameStatus
    data class Taken(val normalized: String) : UsernameStatus
    data class Reserved(val normalized: String) : UsernameStatus
    data class Invalid(val reason: String) : UsernameStatus
}

object UsernameValidator {
    private val FORMAT_REGEX = Regex("^[a-z0-9][a-z0-9._]{1,28}[a-z0-9]$")

    private val RESERVED_HANDLES = setOf(
        "admin", "administrator", "bable", "support", "help", "system",
        "official", "staff", "moderator", "root", "security", "privacy",
        "terms", "about", "api", "app", "auth", "login", "signup",
        "settings", "discover", "messages", "notifications", "profile",
    )

    fun normalize(raw: String): String {
        return raw.trim().removePrefix("@").lowercase()
    }

    fun validateLocally(raw: String): UsernameStatus? {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return UsernameStatus.Idle
        if (normalized.length < 3) {
            return UsernameStatus.Invalid("Must be at least 3 characters")
        }
        if (normalized.length > 30) {
            return UsernameStatus.Invalid("Must be 30 characters or fewer")
        }
        if (normalized.startsWith(".") || normalized.endsWith(".")) {
            return UsernameStatus.Invalid("Cannot start or end with a period")
        }
        if (normalized.contains("..")) {
            return UsernameStatus.Invalid("Cannot contain consecutive periods")
        }
        if (!FORMAT_REGEX.matches(normalized)) {
            return UsernameStatus.Invalid("Use lowercase letters, numbers, underscores, or periods")
        }
        if (normalized in RESERVED_HANDLES) {
            return UsernameStatus.Reserved(normalized)
        }
        return null
    }
}
