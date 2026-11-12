package com.example.stismartlib

import com.example.stismartlib.data.models.LibrarySession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** WR-01: a reply started for one account must not be written back once another account signs in. */
class LateReplyAccountGuardTest {

    @Test
    fun sameAccountStillSignedInMayWriteBack() {
        assertTrue(LibrarySession(accountId = 7, isAuthenticated = true).isStillSignedInAs(7))
    }

    @Test
    fun signedOutRejectsLateReply() {
        assertFalse(LibrarySession(accountId = 7, isAuthenticated = false).isStillSignedInAs(7))
    }

    @Test
    fun differentAccountSignedInRejectsLateReply() {
        assertFalse(LibrarySession(accountId = 8, isAuthenticated = true).isStillSignedInAs(7))
    }
}
