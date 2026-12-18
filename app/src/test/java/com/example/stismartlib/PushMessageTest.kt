package com.example.stismartlib

import com.example.stismartlib.push.PUBLIC_PUSH_TITLE
import com.example.stismartlib.push.PushChannel
import com.example.stismartlib.push.PushDisplay
import com.example.stismartlib.push.channel
import com.example.stismartlib.push.parsePush
import com.example.stismartlib.push.pushDisplayFor
import com.example.stismartlib.push.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PushMessageTest {
    private fun push(type: String?, count: String? = null): Map<String, String> =
        buildMap {
            type?.let { put("type", it) }
            count?.let { put("count", it) }
        }

    private val fixedTitles = setOf(
        "New announcement", "Reservation ready", "Book due soon", "Book overdue", "New fine",
        "Clearance update", "Print job ready", PUBLIC_PUSH_TITLE,
    )

    @Test
    fun everyServerCodeHasItsTitleAndChannel() {
        val expected = listOf(
            Triple("announcement", "New announcement", PushChannel.Announcements),
            Triple("reservation_ready", "Reservation ready", PushChannel.Reminders),
            Triple("due_soon", "Book due soon", PushChannel.Reminders),
            Triple("overdue", "Book overdue", PushChannel.Reminders),
            Triple("fine", "New fine", PushChannel.Reminders),
            Triple("clearance", "Clearance update", PushChannel.Reminders),
            Triple("print_ready", "Print job ready", PushChannel.Reminders),
        )
        for ((code, title, channel) in expected) {
            val message = parsePush(push(code, "1"))
            assertEquals(code, title, message.title())
            assertEquals(code, channel, message.channel())
        }
    }

    @Test
    fun countAboveOneBecomesCombinedTitleOnReminders() {
        val message = parsePush(push("reservation_ready", "3"))
        assertEquals("You have 3 library updates", message.title())
        assertEquals(PushChannel.Reminders, message.channel())
    }

    @Test
    fun updatesCodeIsAReminderBatch() {
        val message = parsePush(push("updates", "2"))
        assertEquals("You have 2 library updates", message.title())
        assertEquals(PushChannel.Reminders, message.channel())
    }

    @Test
    fun announcementBatchStaysOnAnnouncementsWithCombinedTitle() {
        val message = parsePush(push("announcement", "2"))
        assertEquals("You have 2 library updates", message.title())
        assertEquals(PushChannel.Announcements, message.channel())
    }

    @Test
    fun unknownBlankMissingAndLongTypesGetTheGenericNotice() {
        val types = listOf("mystery", "", "   ", null, "x".repeat(200))
        for (type in types) {
            val message = parsePush(push(type, "1"))
            assertEquals(type, PUBLIC_PUSH_TITLE, message.title())
            assertEquals(type, PushChannel.Reminders, message.channel())
        }
    }

    @Test
    fun typeIsTrimmedAndCappedAt32Characters() {
        assertEquals("fine", parsePush(push("  fine  ")).type)
        assertEquals(32, parsePush(push("a".repeat(200))).type.length)
    }

    @Test
    fun countIsClampedAndDefaultsToOne() {
        assertEquals(1, parsePush(push("fine", "0")).count)
        assertEquals(1, parsePush(push("fine", "-5")).count)
        assertEquals(1, parsePush(push("fine", "abc")).count)
        assertEquals(1, parsePush(push("fine", null)).count)
        assertEquals(1, parsePush(push("fine", "")).count)
        assertEquals(999, parsePush(push("fine", "5000")).count)
        assertEquals(1, parsePush(push("fine", "99999999999999999999")).count) // overflows Int: garbage, so default
    }

    @Test
    fun emptyMapNeverThrows() {
        val message = parsePush(emptyMap())
        assertEquals(PUBLIC_PUSH_TITLE, message.title())
        assertEquals(PushChannel.Reminders, message.channel())
    }

    @Test
    fun hostileInputsOnlyEverProduceFixedTitles() {
        val hostile = listOf(
            "<b>Ana Reyes</b>", "<script>alert(1)</script>", "Juan Dela Cruz", "02000123456",
            "\${jndi:ldap://x}", "fine\nSTI", "%s%s%s", "9".repeat(40),
        )
        for (type in hostile) {
            for (count in listOf("1", "7", "<i>9</i>", type)) {
                val title = parsePush(push(type, count)).title()
                val combined = Regex("You have \\d{1,3} library updates").matches(title)
                assertTrue("$type/$count -> $title", combined || title in fixedTitles)
            }
        }
    }

    @Test
    fun channelIdsAreStable() {
        assertEquals("reminders", PushChannel.Reminders.id)
        assertEquals("announcements", PushChannel.Announcements.id)
    }

    @Test
    fun aPushShowsOnlyForASignedInStudentWhoChoseYes() {
        val data = push("reservation_ready")

        assertEquals(PushDisplay.Show(parsePush(data)), pushDisplayFor(data, signedIn = true, signedInChoseYes = true, foreground = false))
        assertEquals(PushDisplay.Drop, pushDisplayFor(data, signedIn = true, signedInChoseYes = false, foreground = false))
    }

    @Test
    fun aPushRefreshesTheListInPlaceWhileTheAppIsOpen() {
        val data = push("reservation_ready")

        assertEquals(PushDisplay.Refresh, pushDisplayFor(data, signedIn = true, signedInChoseYes = true, foreground = true))
    }

    @Test
    fun aPushIsDroppedWhenNobodyIsSignedInWhateverTheChoiceOrForeground() {
        val data = push("reservation_ready")

        for (foreground in listOf(true, false)) {
            assertEquals(PushDisplay.Drop, pushDisplayFor(data, signedIn = false, signedInChoseYes = false, foreground = foreground))
            assertEquals(PushDisplay.Drop, pushDisplayFor(data, signedIn = false, signedInChoseYes = true, foreground = foreground))
        }
    }

    @Test
    fun aPushIsDroppedForASignedInStudentWhoDidNotChooseYesEvenInTheForeground() {
        val data = push("reservation_ready")

        assertEquals(PushDisplay.Drop, pushDisplayFor(data, signedIn = true, signedInChoseYes = false, foreground = true))
    }
}
