# Phase 14: Borrowing, Reservations and Clearance Actions - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-10
**Phase:** 14-borrowing-reservations-and-clearance-actions
**Areas discussed:** Scheduled borrowing entry point & date picker, Report a lost book entry point & flow, Requests & reservations parity, Clearance schedule & calendar display

---

## Scheduled borrowing entry point & date picker

### Entry points
| Option | Description | Selected |
|--------|-------------|----------|
| Match web exactly: Book Detail + Catalog icon (update BRW-01 wording) | Per-book schedule button on BookDetailScreen and calendar icon on BookCatalogScreen cards; Cart stays for immediate desk borrowing only | ✓ |
| Book Detail + Catalog icon, PLUS a per-item Schedule button in BookCart | Same per-book API, with an extra shortcut on each cart item row | |
| Book Detail only (no Catalog card icon) | Keeps catalog cards uncluttered on small phone screens; users tap a book to schedule it | |

### Form & date-picker presentation
| Option | Description | Selected |
|--------|-------------|----------|
| Inline section on BookDetailScreen with selectable date chips | Matches web's inline ScheduleBorrowingForm (Catalog icon opens BookDetail with the form expanded at top); only the ≤7 server-allowed open dates are shown so no invalid dates can be picked | ✓ |
| Modal bottom sheet / dialog with selectable date chips | Opens over BookDetailScreen (or directly over BookCatalogScreen) without scrolling the detail page | |
| Material 3 DatePickerDialog restricted to server open dates | Closer to web's calendar-grid CalendarDateButton, disabling all closed/past days | |
| You decide | Use whichever fits ElmsSectionCard and mobile ergonomics best | |

### Confirmation & post-save behavior
| Option | Description | Selected |
|--------|-------------|----------|
| Exact web two-step confirm + success banner with link | "Review schedule" opens AppDialog ("Confirm scheduled pickup?" / "Save schedule"), reuses clientRequestId UUID per date on retry, then shows success ElmsBanner with a "View requests & reservations" button | ✓ |
| Direct save without confirm dialog | Tapping "Save schedule" submits immediately and shows the success banner | |
| Two-step confirm, then auto-navigate to Requests & reservations | Skips staying on BookDetailScreen after saving | |

### Guards & refresh behavior
| Option | Description | Selected |
|--------|-------------|----------|
| All web guards (closed, unpaid fines, duplicate, 2-pending limit) + load on open (no 30s polling) | Disables Schedule button with inline reason when closed or unpaid fines exist, shows web warning banners for duplicate/limit, and reloads on screen open or retry instead of polling every 30s | ✓ |
| All web guards + 30s foreground polling while form is open | Matches ScheduleBorrowingForm.tsx's 30s interval exactly while visible | |
| Server-enforced guards only | Always allow opening the form and let the server return errors | |

**User's choice:** Exact web entry points (Book Detail + Catalog icon), inline section with selectable open-date chips, two-step confirm + UUID retry safety + success banner link, and all web guards with load-on-open (no 30s polling).
**Notes:** Scouting revealed web `ScheduleBorrowingForm` is per-book on `BookOverview` (date only, no time slots), not in `BookCart`; BRW-01 wording will be aligned accordingly.

---

## Report a lost book entry point & flow

### Trigger placement
| Option | Description | Selected |
|--------|-------------|----------|
| Match web exactly: Borrowing History + "View active loans" link on Clearance (update CLR-01 wording) | "Report as lost" on Borrowed/Overdue rows in BorrowingHistoryScreen (when not already reported) and a "View active loans" link on ClearanceScreen matching StudentClearancePage | ✓ |
| Both Borrowing History AND Clearance's Unreturned books list | Offer "Report as lost" on both screens using the same ReportLostDialog and endpoint | |
| ClearanceScreen only | Put "Report as lost" only on Clearance's Unreturned books list | |

### Post-submit refresh
| Option | Description | Selected |
|--------|-------------|----------|
| Update row to Pending + success banner + reloadAfterWrite(history, clearance, myBooks) | Matches web's optimistic Pending badge and banner, and quietly refreshes Clearance and My Books too without reporting a failed reload as a failed report | ✓ |
| Reload Borrowing History only | Matches BorrowingHistory.tsx directly; Clearance refreshes when opened | |
| You decide | Follow the existing reloadAfterWrite pattern used in Phase 11 renewals | |

### Existing dialog upgrade
| Option | Description | Selected |
|--------|-------------|----------|
| Keep dialog open while submitting + inline error + exact web ReportLostDialog wording | Stay open with "Submitting…" during the POST, show inline error banner on failure for easy retry, and match web's exact copy | ✓ |
| Keep dismiss-on-confirm, only align wording and verify endpoint | Dismiss immediately on tap and report any failure in BorrowingHistoryScreen's top banner | |
| You decide | Follow the Phase 11 RenewLoanDialog / web ReportLostDialog pattern | |

### Clearance lost-book display
| Option | Description | Selected |
|--------|-------------|----------|
| Match StudentClearancePage's exact filtering & links | "Outstanding charges" lists only confirmed unpaid Quoted/Book Price lost books (plus fines) with "Total outstanding" footer, "Lost book awaiting quotation" card when applicable, and "View active loans" / "View fines" links | ✓ |
| Show all lost-book statuses on Clearance too (including Pending & Awaiting Replacement) | Keep non-billed lost-book reports visible in their own status rows on ClearanceScreen | |
| You decide | Match web's StudentClearancePage rules exactly | |

**User's choice:** Borrowing History entry point + Clearance links, optimistic Pending + `reloadAfterWrite(history, clearance, myBooks)`, upgraded non-dismissing `ReportLostDialog` with inline error and web copy, and `StudentClearancePage` charge filtering.
**Notes:** Scouting revealed `ConfirmLossDialog.tsx` is staff-only (`AdminClearancePage.tsx`), while students use `ReportLostDialog.tsx` from `BorrowingHistory.tsx`, and `BorrowingHistoryScreen.kt` already had a basic `reportLostBook` dialog.

---

## Requests & reservations parity

### Section & filter layout
| Option | Description | Selected |
|--------|-------------|----------|
| Top "Scheduled borrowing" section + Active / History ElmsPillTab filter | Matches StudentReservations.tsx layout: pending/unfulfilled/cancelled schedules sit above the list (hidden when empty), and requests filter between "Active requests" (default) and "Request history" using ElmsPillTab | ✓ |
| Separate tab for "Scheduled" alongside Active and History | Three pill tabs ("Scheduled", "Active requests", "Request history") | |
| Single flat list with Scheduled borrowing at top (no Active/History filter) | Keeps today's flat list and only adds Scheduled borrowing above it | |

### Cancel dialogs & error handling
| Option | Description | Selected |
|--------|-------------|----------|
| Keep both cancel dialogs open while busy + show inline error + exact web wording | Match "Cancel this schedule?" and "Cancel this book request?", disable controls during API call, display sanitized errors via userFacingMessage, and reload via reloadAfterWrite | ✓ |
| Keep dialogs open with inline error, use AppDialog style | Same busy/error guarantees, styled with AppDialog | |
| You decide | Ensure busy-guarding, exact web wording, and surfaced errors | |

### Reservation card details
| Option | Description | Selected |
|--------|-------------|----------|
| Full web card parity (cover thumbnail, Scheduled pickup, Expires on, collapsible Request history, View location button) | Reuses BookCoverPlaceholder and existing BookLocation/{titleId} route (text location today, auto-gains map highlight in Phase 17) | ✓ |
| Metadata parity only | Add Scheduled pickup + Expires on, keep current icon & expanded history, skip View location until Phase 17 | |
| You decide | Match web's visible information and actions using existing components | |

### Parallel loading & unavailable states
| Option | Description | Selected |
|--------|-------------|----------|
| Load schedules & reservations in parallel + soft-fail schedules if unavailable | Pull-to-refresh and screen open reload both in parallel (independent errors, per Phase 2), and if GET /borrowing-schedules fails or returns empty, main list still loads normally | ✓ |
| Hide Scheduled borrowing section completely on any schedule API error | Silently hide section rather than showing its own error banner | |
| You decide | Follow Phase 2's per-list independent error pattern and web's exact unavailable copy | |

**User's choice:** Stacked `Scheduled borrowing` section + Active/History `ElmsPillTab`, busy-guarded cancel dialogs with inline errors and exact web wording, full card parity including `"View location"`, and parallel independent loading with soft-fail.

---

## Clearance schedule & calendar display

### Schedule card placement
| Option | Description | Selected |
|--------|-------------|----------|
| Replace the top banner with ClearanceCalendar's card below the hero | Decode group and windows in ClearanceScheduleDto and render "Your clearance schedule" ElmsSectionCard below the status hero with Opens/Closes rows and Upcoming/Open/Closed StatusBadges | ✓ |
| Keep the top deadline banner AND add the windows card below the hero | Keeps deadline banner at top plus windows card below | |
| Compact expandable card below the hero | Show next/current window by default with expand toggle | |

### Fallback states & copy
| Option | Description | Selected |
|--------|-------------|----------|
| Match all ClearanceCalendar.tsx states and copy verbatim | Exact header, empty-window, deadline, and null-schedule copy while keeping initial load clean with ElmsLoadingBlock | ✓ |
| Hide the schedule card when schedule is null or has no windows | Only show when server returns windows or deadline | |
| You decide | Match ClearanceCalendar.tsx states while keeping loading clean | |

### Additional ClearanceScreen alignment
| Option | Description | Selected |
|--------|-------------|----------|
| Align ClearanceScreen hero, override card, and row details to StudentClearancePage.tsx | Brand-blue hero with web's exact badge/headline + "Checked ..." line, dedicated authorized-override card, accession/overdue hours on loans, and verified summary fields | ✓ |
| Only change what CLR-01 and CLR-02 require | Leave existing hero color/copy and stat cards untouched | |
| You decide | Match StudentClearancePage.tsx wherever DTO provides fields | |

### UI spec & verification strategy
| Option | Description | Selected |
|--------|-------------|----------|
| Same as Phase 13: skip UI-SPEC, verify on emulator in light & dark with fake API/previews | Treat 14-RESEARCH.md + web components as design contract; verify mutations via JVM fake-API tests and check light/dark UI on emulator with seeded previews | ✓ |
| Run /gsd-ui-phase first to write a formal 14-UI-SPEC.md before planning | Add explicit UI contract step before planning | |
| JVM fake-API unit tests + Compose previews only | Skip emulator check | |

**User's choice:** Replace top banner with `ClearanceCalendar` card below hero, verbatim fallback states, full `StudentClearancePage.tsx` alignment on `ClearanceScreen`, skip `UI-SPEC`, and verify with JVM fake-API tests + light/dark emulator checks.

---

## Claude's Discretion

- Compose layout details for date chips and collapsible Request history using existing `Elms*`/`Portal*`/`AppDialog` components.
- Feature-repository placement for borrowing schedule state behind `LibraryRepository` (must clear on logout and satisfy `LogoutClearsStateTest`).
- Plan split, wave structure, and tracer slice ordering.
- Verifying any additional web screens referencing `scheduledPickupDate` / `borrowingScheduleApi` during Phase 14 research.

## Deferred Ideas

- Online `Pay` action on unpaid fines/lost-book charges — Phase 15.
- Interactive floor-plan image with highlighted shelf for `"View location"` — Phase 17.
