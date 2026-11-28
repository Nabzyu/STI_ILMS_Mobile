package com.example.stismartlib.push

/** Lock-screen and unknown-code text. Shown whenever the app cannot or should not say more. */
const val PUBLIC_PUSH_TITLE = "STI Library: new update"

private const val MAX_TYPE_LENGTH = 32
private const val MAX_COUNT = 999

data class PushMessage(val type: String, val count: Int)

enum class PushChannel(val id: String, val displayName: String) {
    Reminders("reminders", "Reminders"),
    Announcements("announcements", "Announcements"),
}

/** Never throws: the payload is network input, so anything odd falls back to a generic notice. */
fun parsePush(data: Map<String, String>): PushMessage =
    PushMessage(
        type = data["type"].orEmpty().trim().take(MAX_TYPE_LENGTH),
        count = data["count"]?.trim()?.toIntOrNull()?.coerceIn(1, MAX_COUNT) ?: 1,
    )

/** "updates" is the server's code for a mixed reminder batch; announcements always arrive alone (D-29). */
fun PushMessage.channel(): PushChannel =
    if (type == "announcement") PushChannel.Announcements else PushChannel.Reminders

/** Fixed strings only: nothing from the payload is ever displayed (D-18). */
fun PushMessage.title(): String =
    if (count > 1) {
        "You have $count library updates"
    } else {
        when (type) {
            "announcement" -> "New announcement"
            "reservation_ready" -> "Reservation ready"
            "due_soon" -> "Book due soon"
            "overdue" -> "Book overdue"
            "fine" -> "New fine"
            "clearance" -> "Clearance update"
            "print_ready" -> "Print job ready"
            else -> PUBLIC_PUSH_TITLE
        }
    }
