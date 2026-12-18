package com.example.stismartlib

import com.example.stismartlib.data.models.UserType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun onlyStudentAndFacultyAreAllowedTrimmedAndCaseInsensitive() {
        assertEquals(UserType.STUDENT, UserType.fromAllowedRole(" student "))
        assertEquals(UserType.FACULTY, UserType.fromAllowedRole("FACULTY"))
        listOf("Admin", "Librarian", "Staff", "Visitor", "Students", null, "", "  ")
            .forEach { assertNull(it, UserType.fromAllowedRole(it)) }
    }
}
