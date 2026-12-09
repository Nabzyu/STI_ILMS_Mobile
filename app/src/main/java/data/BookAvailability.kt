package com.example.stismartlib.data

/** The web's BookAvailabilityInfo wording; null while a copy is available. */
fun bookAvailabilityMessage(available: Int, total: Int, borrowed: Int = 0, reserved: Int = 0): String? = when {
    available > 0 -> null
    total <= 0 -> "No physical copies are recorded."
    borrowed == total -> "All copies are currently borrowed."
    reserved == total -> "All copies are currently reserved."
    borrowed > 0 -> "No copies available. Some copies are still borrowed."
    else -> "No copies are currently available."
}

/** The web's BookOverview chip tone: a copy to take, no copies at all, or all copies out. */
fun bookAvailabilityTone(available: Int, total: Int): StatusTone = when {
    available > 0 -> StatusTone.Success
    total == 0 -> StatusTone.Error
    else -> StatusTone.Warning
}
