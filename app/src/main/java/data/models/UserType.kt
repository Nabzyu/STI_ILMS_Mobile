package com.example.stismartlib.data.models

enum class UserType(val displayName: String) {
    STUDENT("Student"),
    FACULTY("Faculty");

    companion object {
        fun fromServerRole(role: String?): UserType {
            val normalized = role?.trim().orEmpty()
            return when {
                normalized.equals("Faculty", ignoreCase = true) -> FACULTY
                else -> STUDENT
            }
        }

        private val staffAccountRoles =
            listOf("Admin", "Librarian", "System Administrator", "Staff", "Library Staff")

        /**
         * Admin, Librarian, System Administrator, Staff and Library Staff use the library website.
         * They are refused at sign-in and dropped at restore. Matched by name, trimmed and case-insensitive.
         */
        fun isStaffAccountRole(role: String?): Boolean {
            val normalized = role?.trim().orEmpty()
            return staffAccountRoles.any { normalized.equals(it, ignoreCase = true) }
        }
    }
}
