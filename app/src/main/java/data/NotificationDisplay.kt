package com.example.stismartlib.data

/** Which icon a notification row shows. */
enum class NotificationIconKind { Calendar, Reservation, Printing, Announcement, Bell }

/** Port of notification-display.ts notificationIcon: exact, case-sensitive type names, anything else is a bell. */
fun notificationIconKind(type: String?): NotificationIconKind = when (type) {
    "Due Date", "Overdue Penalty" -> NotificationIconKind.Calendar
    "Reservation Arrival" -> NotificationIconKind.Reservation
    "Printing Update" -> NotificationIconKind.Printing
    "Announcement" -> NotificationIconKind.Announcement
    else -> NotificationIconKind.Bell
}
