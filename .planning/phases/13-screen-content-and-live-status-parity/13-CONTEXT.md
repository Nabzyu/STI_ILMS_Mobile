# Phase 13: Screen Content and Live Status Parity - Context

**Gathered:** 2026-12-10
**Status:** Ready for planning (after D-08: Ethan's retheme is committed first)

<domain>
## Phase Boundary

Every existing student and faculty screen shows the web portal's content, wording, states, colours and live status, laid out for a phone. Screens in scope: the dashboard (UIX-01), book detail (UIX-02), fines (UIX-03), notifications (UIX-04), research citation copy (UIX-05), status chips, colours, empty/loading/error states and cart-policy messages (UIX-06), faculty items and wording (VER-02), and live updates of the attendance pass and the library open status (VER-03).

The navigation pattern stays: drawer and bottom bar, no web sidebar. No new actions: scheduled pickup, reservation cancel, lost-book report and clearance days are Phase 14; Pay on fines is Phase 15; the floor-plan map is Phase 17.

</domain>

<decisions>
## Implementation Decisions

### Carried forward
- **D-00:** Copy the web's text word for word (Phase 12 D-12): headings, labels, buttons, helper text, empty/loading/error copy. Change only words that make no sense in the app (browser-only words) and drop staff-portal links. Same content, mobile layout (PROJECT.md decision 2026-12-09).

### Dashboard
- **D-01:** The dashboard shows every card, task and count that the web's `UserDashboardPage` shows for the same account, stacked in the web's order. Analytics charts become simple phone-sized versions of the same data, not dropped.
- **D-02:** Strict parity: app-only dashboard content that the web dashboard does not show (for example the Library pulse cards: occupancy, announcements) is removed from the dashboard, unless the web shows that content elsewhere, in which case it moves to the matching app screen. The researcher lists each app-only card and where (if anywhere) the web shows it. — **Reversibility:** costly — bringing removed cards back means restoring their composables, previews and repository loads.
- **D-03:** When one card's data fails to load, that card shows the web's own error or empty state and wording for it; the other cards keep loading (Phase 2's per-list errors stay).

### Live status
- **D-04:** The attendance pass and the library open status use the web's own update mechanism (`attendance-updates.ts`, `useLibraryOpenStatus.ts`) if a Bearer-token phone session can use it; the researcher must check this against production (no cookies, see PROJECT.md S3). If it cannot, refresh on a short timer only while the screen is in the foreground, stopping when it is not. Report what the web actually does (realtime channel, polling interval, or refetch on focus) before choosing.
- **D-05:** Live updates apply everywhere these values appear: the dashboard, the attendance screen and the library schedule screen, without restarting the app.
- **D-06:** When updates cannot connect (offline, server down), keep showing the last known pass or status, retry quietly in the background, and add no extra notice unless the web shows one. Updates must stop on sign-out and must never write another account's data (Core Value; use the existing `auth.tracked` account guard).

### Colours and theme
- **D-07:** The web's tokens are the reference for colours, status chips, and empty, loading and error states. They are mapped into `Color.kt` and `MaterialTheme`; no raw hex in screens.
- **D-08:** Ethan's uncommitted retheme (17 files: navy `#003399`, the web's dark backgrounds, error `#b42318`/dark `#ffb4ab`, success `#166534`) is committed as its own change BEFORE Phase 13 planning starts, after a build and test run, so plans build on it and executors no longer stage around it. — **Reversibility:** reversible — a single commit that can be reverted.
- **D-09:** The dark theme matches the web's dark palette exactly. Screens are checked on the emulator in light and dark, not only in previews (success criterion 4).

### Faculty
- **D-10:** Faculty items and wording are proven with fake-API tests and previews that use a faculty session, plus an emulator check of those previews. No faculty sign-in on production in this phase.
- **D-11:** Faculty see exactly what the web's faculty routes show (`App.tsx` faculty routes). Items the web hides from faculty (for example printing, student-only on the web) are hidden for faculty in the drawer and on the dashboard. "Drawer and bottom bar stay as they are" (success criterion 5) means the navigation pattern, not the item list. — **Reversibility:** reversible — a role check per item.

### Claude's Discretion
- How each web card is laid out on a phone (stacking, chart style), using `ElmsSectionCard`, `ElmsBanner`, `ElmsEmptyState`, `ElmsLoadingBlock` and the other house components.
- The polling interval if D-04 falls back to a timer, chosen from what the web does and battery cost.
- Citation copy interaction (copy button, toast or snackbar), as long as the text equals `research-citation.ts` output.
- Plan split and order.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Web source (JohnBazty/StiOrmocLibrary, read-only, via `gh api repos/JohnBazty/StiOrmocLibrary/contents/<path>`)
- `apps/web/src/features/dashboard/UserDashboardPage.tsx` — dashboard cards, tasks, counts, order, states (D-01 to D-03)
- `apps/web/src/features/catalog/BookAvailabilityInfo.tsx`, `CatalogDetailsPanel.tsx`, `BookDetailDrawer.tsx` — book detail availability and wording (UIX-02)
- `apps/web/src/features/fines/StudentFinesPage.tsx`, `ViolationProgress.tsx` — fines, violation progress, fine terms (UIX-03; no Pay button, that is Phase 15)
- `apps/web/src/features/notifications/notification-display.ts`, `NotificationCenterPage.tsx` — labels, grouping, wording (UIX-04)
- `apps/web/src/features/catalog/research-citation.ts`, `ResearchCatalog.tsx` — citation text (UIX-05)
- `apps/web/src/features/catalog/catalog-cart-policy.ts` — cart-policy messages (UIX-06)
- The web's design tokens / CSS variables (`--sl-*`) and status-chip components — colours and states (D-07, D-09)
- `apps/web/src/features/attendance/attendance-updates.ts`, `DashboardQrPass.tsx`, `apps/web/src/features/notifications/useLibraryOpenStatus.ts` — live update mechanism (D-04)
- `apps/web/src/App.tsx` — student routes (about lines 99-123) and faculty routes (about lines 193-212) (D-11)

### Project
- `.planning/REQUIREMENTS.md` — UIX-01 to UIX-06, VER-02, VER-03
- `.planning/ROADMAP.md` — Phase 13 goal and success criteria
- `.planning/codebase/CONCERNS.md` — "Web parity gaps" rows 6, 8, 9, 10, 15, 22, 23, 24, 28, 29
- `docs/wiki/web-vs-mobile-comparison.md` — earlier web-vs-app comparison
- `.planning/phases/12-account-and-sign-in-parity/12-CONTEXT.md` — D-12 wording rule
- `.planning/phases/02-*/` — per-list error fields (D-03)
- `.claude/skills/sti-design-system/SKILL.md` — tokens and shared components
- `.claude/skills/android-visual-verification/SKILL.md` — emulator light/dark checks (D-09, D-10)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `dashboard/overview/DashboardOverviewScreen.kt`, `LibraryPulseCards.kt` — current dashboard (to be reworked per D-01, D-02)
- `dashboard/catalog/BookDetailScreen.kt`, `CopyDetailsSection.kt` — book detail (full screen; web uses a drawer)
- `dashboard/account/FinesScreen.kt` — fines (read-only today)
- `dashboard/notifications/NotificationsScreen.kt` — notifications (mark read and delete exist)
- `dashboard/research/ResearchCatalogScreen.kt`, `ResearchDetailScreen.kt` — research (no citation copy yet)
- `dashboard/qr/AttendanceScreen.kt`, `dashboard/schedule/LibraryScheduleViews.kt`, `data/LibrarySchedule.kt` — pass and open status
- `data/CartLimit.kt`, `data/CartSync.kt` — cart policy (`CartFlowTest`)
- `components/PortalUi.kt` (`Elms*`, `Portal*`), `com/example/stismartlib/ui/theme/Color.kt`, `Theme.kt` — tokens and components
- `ui/preview/ScreenPreviews.kt`, `PreviewScaffold.kt` (`PreviewApp(userType, …)`) — faculty previews (D-10)

### Established Patterns
- Repository state as `mutableStateOf` on feature repositories behind the `LibraryRepository` facade; no ViewModels.
- Per-list `*Error` fields and `reloadAfterWrite`; `auth.tracked` account guard for loads (D-06).
- Server copy through `userFacingMessage`; no raw `ApiException.message` in UI.

### Integration Points
- `dashboard/DashboardScreen.kt` drawer and bottom bar items (role-based visibility, D-11)
- `auth/UserType` / `data/models` role for faculty checks

</code_context>

<specifics>
## Specific Ideas

- Ethan's retheme already follows the web's tokens (`#003399`, dark `#000d2b` / elevated `#001a4d`, text `#f7f9ff`); commit it first (D-08).

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 13-screen-content-and-live-status-parity*
*Context gathered: 2026-12-10*
