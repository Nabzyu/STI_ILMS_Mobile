---
title: Data layer
tags: [data, state]
---

# Data layer

Back to [index](README.md). Related: [Networking and API](networking-and-api.md), [Screens](screens.md).

## `LibraryRepository` facade (`data/LibraryRepository.kt`)

One instance per process (see [Architecture](architecture.md#object-lifetime-and-wiring)). It is still the one object screens read (`rememberLibraryRepository()`), but it is now a thin facade: it declares no Compose state and makes no API call. Every public member forwards to one of five feature repositories in `data/`, each of which owns its state and its `load*` functions. Screens read the facade's properties and recompose when the owner's state changes.

| Repository | Owns |
|---|---|
| `AuthSessionRepository` | `session`, `isLoading`, `lastError`, sign-in, activation and password reset, restore, logout, the idle timer, the session lock (declared once) |
| `CatalogRepository` | `books`, `research`, `bookCategories`, their cursors, `catalogViewer`, `cart`, `reservations`; borrow submit, reserve and cancel |
| `DashboardListsRepository` | borrowing history, fines and receipts, my books, notifications, in-library uses, clearance, attendance pass, dashboard summary, library schedule |
| `PrintingRepository` | print history, receipts, service status, quote, submit and cancel |
| `ProfileRepository` | profile, avatar, save and upload state |

The four non-auth repositories and the facade share one `AuthSessionRepository` instance (and so one session lock); `CatalogRepository` also holds the facade's `DashboardListsRepository` so a borrow submit can reload history. `refreshStudentData()` stays on the facade and fans out across them. Sign-out, idle sign-out and a server-ended session run one facade call, `clearFeatureData()`, inside the session lock; it calls `clear()` on the catalog, lists, printing and profile repositories, so no account's data survives into the next. Shared helpers (`downloadPdf`, `formatDate`) live in `RepositoryHelpers.kt`. `LibraryRepositoryFacadeTest` pins the shape: no state on the facade, one shared auth.


Every `load*` runs on `Dispatchers.IO`, calls the API, then **clears and replaces** the list. State is written from the IO thread; Compose snapshot state tolerates this, but it is not formally main-thread confined.

### Refresh

`refreshStudentData()` runs the startup loaders **in parallel** (books, research, history, reservations, fines, notifications, print history and receipts, schedule, dashboard summary, attendance pass). A failing list records its own error and never stops the others; the call throws only when every load failed. `DashboardScreen` wraps the call in `runCatching`. Screens show "loading" when `isLoading && list.isEmpty()` and an error banner when `lastError != null && list.isEmpty()`.

### Actions

| Function | API | Then |
|---|---|---|
| `submitBorrowCart()` | `POST borrow/submit-request` with the cart's title ids | clears cart, reloads history, returns the server's `instructions` (or a default message) |
| `reserveBook(book)` | `POST catalog/books/{id}/reservations` | reloads reservations |
| `cancelReservation(id)` | `PUT reservations/{id}/cancel` | reloads reservations |

### Cart rules

- Students can hold **2** books (`cartLimit()`); faculty have no limit.
- `addToCart` returns `Success`, `AlreadyInCart` or `LimitReached`.
- An item records `isAvailable = availableCopies > 0` at the time it was added; checkout is enabled only when every item is available (`allCartItemsAvailable()`).
- The cart is in memory only — it is lost on process death and on logout.

## Domain models

Domain models live in `data/models/LibraryModels.kt`: `Book`, `Research`, `BorrowingRecord`, `Reservation`, `FineRecord`, `NotificationItem`, `PrintRequest`, `CartItem`, `LibrarySession`, `AttendancePass`, plus enums:

- `BorrowStatus`: Pending, Borrowed, Returned, Overdue, Cancelled
- `FineStatus`: No Fine, Unpaid, Paid
- `PrintStatus`: Pending, Printing, Ready for Pickup, Completed, Cancelled
- `NotificationCategory`: Books, Printing, Reminders, General

Helpers: `Book.apaCitation()`, `Research.apaCitation()` (school name defaults to "STI College"), `Book.availabilityLabel()` ("N of M available" / "Unavailable").

IDs are strings in the domain model even though the API uses integers; they are parsed back with `toIntOrNull()` when calling the API.

## Mapping

Notable conversions when turning DTOs into models:

- **Dates:** `formatDate()` keeps the first 10 characters (`YYYY-MM-DD`); missing dates become "—". Screens then format with `ui/format/LibraryDates.kt` (`formatDateShort` → "Sep 15", `formatDateMedium` → "Sep 15, 2026", raw string on parse failure).
- **Books:** missing category → "General"; missing publisher/shelf → "—"; `description` is filled with the server's *availability status*, not a real description.
- **Borrow status:** lower-cased server string → enum; anything unrecognised becomes `BORROWED`. `fineStatus` is always `NONE` (fines are a separate list).
- **Fines:** unpaid when `balance > 0` or status contains "unpaid" or equals "Open"; amount = balance, else assessed.
- **Notifications:** category guessed from the `type` string (contains "print" / "book" / "remind").
- **Print requests:** `isColored` when print type contains "color"; `note` holds the *paper size*; `amountPaid` is the full cost when payment status is "Paid", else 0.
- **Attendance pass:** profile and summary fields fall back to the current session; the QR PNG is fetched separately and decoded to a `Bitmap` (failures leave it null).
- Borrowing-history and reservation rows embed a mostly empty `Book` (only id, title, author).
