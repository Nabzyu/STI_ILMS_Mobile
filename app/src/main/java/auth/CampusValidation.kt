package com.example.stismartlib.ui.auth

/** Exact shared rules from web `apps/web/src/lib/campus-validation.ts` and `id-label.ts` (`main` Dec 10). */
private val OrmocSchoolEmailPattern =
    Regex("^[a-z0-9](?:[a-z0-9._-]{0,62}[a-z0-9])?@ormoc\\.sti\\.edu(?:\\.ph)?$", RegexOption.IGNORE_CASE)
private val NumericStudentIdPattern = Regex("^\\d{6,15}$")
private val NonDigitPattern = Regex("\\D+")
private val EmployeeRoles = setOf("faculty", "staff", "librarian", "admin")

const val ORMOC_EMAIL_HINT = "Use your Ormoc school email (ending in @ormoc.sti.edu.ph or @ormoc.sti.edu)."
const val STUDENT_ID_NUMERIC_HINT = "Student ID uses numbers only (6 to 15 digits)."

fun isOrmocSchoolEmail(value: String): Boolean {
    val normalized = value.trim().lowercase()
    return normalized.length <= 191 && OrmocSchoolEmailPattern.matches(normalized)
}

fun stripNonDigits(value: String): String = value.replace(NonDigitPattern, "")

fun isNumericStudentId(value: String): Boolean = NumericStudentIdPattern.matches(value.trim())

fun idLabel(role: String?): String {
    val normalized = role?.trim()?.lowercase().orEmpty()
    return when {
        normalized == "student" -> "Student ID"
        normalized in EmployeeRoles -> "Employee ID"
        else -> "Student or Employee ID"
    }
}
