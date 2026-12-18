---
title: Screens
tags: [ui, screens]
---

# Screens

Back to [index](README.md). Related: [Startup and navigation](startup-and-navigation.md), [Data layer](data-layer.md), [Known gaps](known-gaps.md).

"Server" means the action calls the API; "local" means it only changes on-device state.

## Auth

| Screen | File | Does |
|---|---|---|
| Login | `auth/LoginScreen.kt` | School ID + password, show-password toggle, link to register. Server: login with portal fallback. See [Authentication](authentication-and-session.md#sign-in--one-form-two-server-portals). |
| Activate account | `auth/ActivateAccountScreen.kt` | Student account activation against the semester roster: Student ID → emailed code → password, then back to sign-in. |

## Staff (Librarian / Admin)

| Screen | File | Does |
|---|---|---|

## Student / Faculty dashboard

All are hosted inside `DashboardScreen` (top bar, bottom bar, drawer).

| Route | Screen | Reads | Actions |
|---|---|---|---|
| `overview` | `dashboard/overview/DashboardOverviewScreen.kt` | `dashboard` (`GET /dashboard`), session | The web's full dashboard for students and faculty alike: header and subtitle (faculty wording for faculty), KPI strip, recommendations with the web's borrow guards, current loan, book request, print service, recent borrowing, latest update, QR pass, live campus status, clearance status and announcement. Refreshes every 5 s in the foreground. |
| `book_catalog` | `dashboard/catalog/BookCatalogScreen.kt` | `books` | Search (server `q`, reloads on each change), category chips (client-side), cart shortcut, retry on error. |
| `book_detail/{bookId}` | `dashboard/catalog/BookDetailScreen.kt` | `books`, `GET catalog/books/{id}`, public catalog record | The web's availability chip, metadata cells, stock message, individual copies and Catalog information and digital books panel; re-read every 30 s. Add to cart and reserve are disabled with a message while the library is closed. |
| `book_cart` | `dashboard/catalog/BookCartScreen.kt` | `cart` | Remove items (local), submit borrow request (server) → dialog with the server's pickup instructions. |
| `borrow_process` | `dashboard/borrow/BorrowProcessScreen.kt` | `cart` | Explains the borrow steps; links to catalogue and cart. |
| `return_book` | `dashboard/returnbook/ReturnBookScreen.kt` | active loans | Pick a loan → confirm → "Return submitted". **Local only**: nothing is sent; the user is told to bring the book to the counter. |
| `reserve_book` | `dashboard/reserve/ReserveBookScreen.kt` | `reservations` | Lists reservations with queue position; cancel (server). |
| `borrowing_history` | `dashboard/history/BorrowingHistoryScreen.kt` | `borrowingHistory`, `fines` | All / Active / Returned filter; shows outstanding fines total. |
| `research_catalog` | `dashboard/research/ResearchCatalogScreen.kt` | `research` | Search (server), list. |
| `research_detail/{researchId}` | `dashboard/research/ResearchDetailScreen.kt` | `research` (by id) | Abstract, metadata, APA citation. |
| `notifications` | `dashboard/notifications/NotificationsScreen.kt` | `notifications` | The web's header, Inbox, icons, priority chip, unread dot and dialogs; mark read, mark all read and delete go to the server; 12-hour library hours and closures; refreshed every 30 s in the foreground. |
| `attendance` | `dashboard/qr/AttendanceScreen.kt` | `attendancePass` | QR attendance (drawer item for students and faculty): the server-generated QR image, name, school ID, visits this month, today's check-in in 12-hour time, common purpose, and a closed-library notice. The pass refreshes every 30 s while the screen is open. |
| `library_schedule` | `dashboard/schedule/LibraryScheduleScreen.kt` | `librarySchedule` | Library schedule (drawer item): weekly hours and closures in 12-hour time as on the web, refreshed every 30 s. While the library is closed every dashboard screen shows the view-only banner with a link here. |
| `printing_service` | `dashboard/printing/PrintingServiceScreen.kt` | `printHistory` | Students and faculty (drawer). New-request form with cost estimate; **submit is local only** (shows a "Request submitted" card, no API call). Recent history below. |
| `printing_history` | `dashboard/printing/PrintingHistoryScreen.kt` | `printHistory` | Full print request list. |
| `fines` | `dashboard/account/FinesScreen.kt` | `fines`, `GET user/service-charges` | The server's summary, the web's row fields and words, How to pay notice, other service charges and digital receipts for paid fines; payment is cash at the counter. Refreshed every 30 s in the foreground. |
| `clearance` | `dashboard/account/ClearanceScreen.kt` | loans, fines | Cleared when there are no borrowed/overdue loans **and** zero unpaid fines; otherwise a red blocked banner listing what is outstanding. Computed on the device. |

## Detail screens depend on the list

`BookDetailScreen` and `ResearchDetailScreen` look the item up in the already-loaded list. If the list was not loaded (or was replaced by a search that excludes the item), the detail screen has nothing to show. `GET catalog/books/{titleId}` exists in the API interface but is not used.
