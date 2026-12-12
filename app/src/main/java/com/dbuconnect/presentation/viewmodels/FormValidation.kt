package com.dbuconnect.presentation.viewmodels

/**
 * Issue #7: validation rules for sign-up and profile setup, kept free of Android
 * types so they can be unit tested and shown inline next to each field.
 */
object EmailRules {
    /** Shown under the email field before the user submits. */
    const val HINT = "Any email you can access, e.g. name@gmail.com. Password-reset codes are sent here."

    private val pattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** Returns an inline error message, or null when [email] is acceptable. */
    fun error(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Enter your email address"
            trimmed.contains(' ') -> "Email can't contain spaces"
            !trimmed.contains('@') -> "Email must include an @, e.g. name@gmail.com"
            !pattern.matches(trimmed) -> "Enter a full email address, e.g. name@gmail.com"
            else -> null
        }
    }
}

const val MIN_PASSWORD_LENGTH = 6

fun passwordError(password: String): String? =
    if (password.length < MIN_PASSWORD_LENGTH) "Password must be at least $MIN_PASSWORD_LENGTH characters" else null

data class ProfileFieldErrors(
    val name: String? = null,
    val college: String? = null,
    val department: String? = null,
    val year: String? = null
) {
    val isValid: Boolean get() = name == null && college == null && department == null && year == null
}

/** Required fields for profile setup step 1: name, college, department, year. */
fun validateRequiredProfileFields(
    name: String,
    college: String,
    department: String,
    year: Int,
    maxYear: Int
): ProfileFieldErrors = ProfileFieldErrors(
    name = if (name.isBlank()) "Enter your full name" else null,
    college = if (college.isBlank()) "Select your college" else null,
    department = if (department.isBlank()) "Select your department" else null,
    year = if (year !in 1..maxYear) "Select your year (1–$maxYear)" else null
)
