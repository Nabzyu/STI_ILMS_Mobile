package com.example.stismartlib

import com.example.stismartlib.data.models.UserType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserTypeTest {
    @Test
    fun fromServerRoleMapsUserRoles() {
        assertEquals(UserType.FACULTY, UserType.fromServerRole("Faculty"))
        assertEquals(UserType.STUDENT, UserType.fromServerRole("Student"))
        assertEquals(UserType.STUDENT, UserType.fromServerRole(null))
    }

    @Test
    fun userTypesAreStudentAndFacultyOnly() {
        assertEquals(listOf(UserType.STUDENT, UserType.FACULTY), UserType.entries)
    }

    @Test
    fun staffAccountRolesAreRecognisedTrimmedAndCaseInsensitive() {
        listOf(
            "Admin", "Librarian", "System Administrator", "Staff", "Library Staff",
            " staff ", "LIBRARIAN", " Library Staff ",
        ).forEach { assertTrue(it, UserType.isStaffAccountRole(it)) }
        // Inner spacing is not normalised: two spaces is not the "Library Staff" role.
        listOf("Student", "Faculty", null, "", "  ", "Library  Staff")
            .forEach { assertFalse(it, UserType.isStaffAccountRole(it)) }
    }
}
