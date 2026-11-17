package com.example.stismartlib.data.models

enum class UserType(val displayName: String) {
    STUDENT("Student"),
    FACULTY("Faculty");

    companion object {
        /** Maps a role the app already accepted (stored session, profile); anything unrecognised reads as STUDENT. */
        fun fromServerRole(role: String?): UserType = fromAllowedRole(role) ?: STUDENT

        /**
         * Only Student and Faculty accounts may use the app. Any other role, or none, returns null and is
         * refused at sign-in and dropped at restore. Matched by name, trimmed and case-insensitive.
         */
        fun fromAllowedRole(role: String?): UserType? {
            val normalized = role?.trim().orEmpty()
            return entries.firstOrNull { normalized.equals(it.displayName, ignoreCase = true) }
        }
    }
}
