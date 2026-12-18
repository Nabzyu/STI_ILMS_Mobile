---
phase: quick-261117-rsx
plan: 01
type: execute
wave: 1
depends_on: []
files_modified:
  - app/src/main/java/network/dto/LibraryDtos.kt
  - app/src/main/java/data/models/LibraryModels.kt
  - app/src/main/java/data/DashboardListsRepository.kt
  - app/src/main/java/dashboard/qr/AttendanceScreen.kt
  - app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt
autonomous: true
requirements: [ATTENDANCE-HISTORY]

estimate:
  tokens: 45000
  raw_tokens: 45000
  tasks: 2
  confidence: low

must_haves:
  truths:
    - "The Attendance screen lists the student's real visits from GET /api/v1/attendance/pass `history`, newest first, one row per visit: date and purpose on the main line, time in and time out below, an Inside or Exited status pill on the right"
    - "A visit whose purpose is \"Book Borrowing\" shows \"Borrow books\"; every other purpose shows the server value as is"
    - "Time out shows \"—\" when the server sends null; a visit closed by the library (checkout_source \"Automatic closing\") also shows the note \"Automatic closing checkout\""
    - "With no history rows (or an older server that omits `history`), the screen keeps the existing \"No attendance records yet.\" empty state"
    - "The QR card tells the student that staff select the service or visit purpose; the app offers no purpose picker"
    - "History is part of attendancePass, so sign-out still clears it and a late reply after sign-out still writes nothing (no new repository state)"
    - "Debug and release unit suites pass (304 baseline plus the new AttendanceHistoryTest cases)"
  artifacts:
    - path: app/src/main/java/network/dto/LibraryDtos.kt
      provides: "AttendancePassDto.history: List<AttendanceHistoryRowDto>? plus AttendanceHistoryRowDto with @SerializedName snake_case fields"
    - path: app/src/main/java/data/models/LibraryModels.kt
      provides: "data class AttendanceVisit and AttendancePass.history: List<AttendanceVisit> = emptyList()"
    - path: app/src/main/java/data/DashboardListsRepository.kt
      provides: "internal fun AttendanceHistoryRowDto.toAttendanceVisit(): AttendanceVisit, used in loadAttendancePass"
    - path: app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt
      provides: "Repository-level test through routedLibraryApi with the real snake_case server shape"
  key_links:
    - from: "AttendanceHistoryRowDto"
      to: "server JSON keys log_id, attendance_date, time_in, time_out, checkout_source, purpose, presence"
      via: "@SerializedName (ApiClient uses a plain Gson() with no naming policy)"
    - from: "DashboardListsRepository.loadAttendancePass"
      to: "AttendancePass.history"
      via: "pass.history.orEmpty().map { it.toAttendanceVisit() } inside the existing auth.tracked write block"
    - from: "AttendanceScreen history SectionCard"
      to: "repository.attendancePass?.history"
      via: "ElmsListRow + StatusBadge per visit, empty state when the list is empty"
---

<objective>
Show the student's real attendance history, with each visit's purpose, on the app's Attendance screen, matching the web student attendance page (apps/web/src/features/attendance/UserAttendancePage.tsx). The app gets no purpose picker: on the web, staff choose the purpose at the scanner, and the QR card says so.

Purpose: the "Attendance history" card today always says "No attendance records yet." even though the server already returns up to 50 visits in the same reply the screen loads.
Output: DTO + model + mapper + repository wiring with a unit test, then the phone-layout history list and the QR card copy line.
</objective>

<execution_context>
@~/.claude/gsd-core/workflows/execute-plan.md
@~/.claude/gsd-core/templates/summary.md
</execution_context>

<context>
@.planning/STATE.md
@CLAUDE.md
@.claude/CLAUDE.md
@.claude/skills/sti-design-system/SKILL.md

Verified facts (do not re-investigate):
- Server `GET /api/v1/attendance/pass` returns `{ profile, credential, summary, history }`. `history` is up to 50 rows, newest first, snake_case keys straight from SQL: `log_id` (number), `attendance_date` ("YYYY-MM-DD"), `time_in` (formatted time string), `time_out` (string or null), `checkout_source` (string or null), `purpose` (one of Library Visit, Study, Research, Book Borrowing, Printing, Photocopy), `presence` ("Inside" | "Exited").
- Web history columns: Date, Time in, Time out, Purpose, Status. Time out adds "Automatic closing checkout" when `checkout_source === 'Automatic closing'`, shows "—" when null. Purpose shows "Borrow books" for "Book Borrowing", else the raw value. Status pill Inside vs Exited. Web QR card text: "Show this QR when staff need to identify you. Staff select the service or visit purpose."
- `ApiClient` builds a plain `Gson()` (no FieldNamingPolicy), so snake_case keys need `@SerializedName`. LibraryDtos.kt already imports `com.google.gson.annotations.SerializedName`.
- Current code: `AttendancePassDto` (app/src/main/java/network/dto/LibraryDtos.kt line 242) has only `profile` and `summary`. `AttendancePass` (app/src/main/java/data/models/LibraryModels.kt line 344). Mapping in `loadAttendancePass` (app/src/main/java/data/DashboardListsRepository.kt lines 375-410) inside `auth.tracked`. DTO-to-model helpers in this codebase are `internal fun XDto.toY()` at the bottom of DashboardListsRepository.kt (see `ClearanceRecordDto.toClearanceStanding` at line 474).
- Screen: app/src/main/java/dashboard/qr/AttendanceScreen.kt. History SectionCard lines 205-240; the always-shown empty Text is lines 229-238. School ID Text in the QR card is lines 158-162. `TextAlign` and Lucide (wildcard) are already imported; `Lucide.Clock3` is already used in the file.
- House components (app/src/main/java/components/PortalUi.kt, package `com.example.stismartlib.ui.components`): `ElmsListRow(title, subtitle, onClick, leading, trailing, modifier, subtitleMaxLines)` at line 318 (leading sits in a 52dp surfaceVariant box) and `StatusBadge(label, warning = false)` at line 230. Usage pattern: app/src/main/java/dashboard/history/BorrowingHistoryScreen.kt lines 303-320.
- Date format: `formatDateMedium(raw)` in app/src/main/java/ui/format/LibraryDates.kt (package `com.example.stismartlib.ui.format`) turns "2026-11-17" into "Nov 17, 2026" and falls back to the raw string.
- Repository test template: app/src/test/java/com/example/stismartlib/CoverImageUrlTest.kt lines 1-55 (FakeSessionStore, `LibraryRepository(store, clock = { 0L })`, `ApiClient.apiOverride = routedLibraryApi(reply = ::reply)`, tearDown resets `apiOverride` and `onSessionEnded`). `routedLibraryApi` is in app/src/test/java/com/example/stismartlib/support/TestDoubles.kt.
- No preview seeds `AttendancePass`; leave previews alone.
- Kotlin files are CRLF: use the Edit tool on existing files.
</context>

<tasks>

<task type="tracer" tdd="true">
  <name>Task 1: Server history rows reach AttendancePass.history (DTO, model, mapper, repository, test)</name>
  <files>app/src/main/java/network/dto/LibraryDtos.kt, app/src/main/java/data/models/LibraryModels.kt, app/src/main/java/data/DashboardListsRepository.kt, app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt</files>
  <behavior>
    - Repository test, pass reply with three history rows in server order: row A `{"log_id":3,"attendance_date":"2026-11-17","time_in":"8:01 AM","time_out":null,"checkout_source":null,"purpose":"Book Borrowing","presence":"Inside"}`; row B `{"log_id":2,"attendance_date":"2026-11-16","time_in":"1:00 PM","time_out":"9:00 PM","checkout_source":"Automatic closing","purpose":"Study","presence":"Exited"}`; row C `{"log_id":1,"attendance_date":"2026-11-15","time_in":"9:00 AM","time_out":"10:15 AM","checkout_source":"Staff","purpose":"Research","presence":"Exited"}`. After loadAttendancePass, history has 3 visits in the same order.
    - Row A maps to date "2026-11-17", purpose "Borrow books", timeIn "8:01 AM", timeOut "—", checkoutNote null, status "Inside".
    - Row B maps to purpose "Study", timeOut "9:00 PM", checkoutNote "Automatic closing checkout", status "Exited".
    - Row C maps to purpose "Research", timeOut "10:15 AM", checkoutNote null (only "Automatic closing" gets the note), status "Exited".
    - A pass reply with no `history` key gives an empty history list and the pass itself still loads (profile name present).
  </behavior>
  <action>
RED first: create app/src/test/java/com/example/stismartlib/AttendanceHistoryTest.kt (package `com.example.stismartlib`) copying the setUp/tearDown shape of CoverImageUrlTest.kt lines 1-55. Hold the pass reply body in a `@Volatile private var passData: String` field; the reply function answers "/api/v1/attendance/pass" with `200 to {"success":true,"data":<passData>}` and everything else (including "/api/v1/attendance/pass.png") with `404 to ""`. passData is a JSON object with a `profile` (`{"schoolId":"TEST0001","name":"Test Student","role":"Student"}`), a `summary` (`{"visitsThisMonth":3}`) and a `history` array of rows A, B, C from the behavior block. Test 1 calls `runBlocking { repository.loadAttendancePass() }` and asserts the three mapped visits field by field per the behavior block. Test 2 sets passData without the `history` key, loads, and asserts `attendancePass` is non-null with fullName "Test Student" and an empty history. Run the filtered test: it must fail to compile (no `history`), which is the expected RED.

GREEN:
1. LibraryDtos.kt: add `val history: List<AttendanceHistoryRowDto>? = null` to `AttendancePassDto`. Add `data class AttendanceHistoryRowDto` right after `AttendanceSummaryDto`, all fields nullable with `= null` defaults: `@SerializedName("log_id") logId: Int?`, `@SerializedName("attendance_date") attendanceDate: String?`, `@SerializedName("time_in") timeIn: String?`, `@SerializedName("time_out") timeOut: String?`, `@SerializedName("checkout_source") checkoutSource: String?`, `purpose: String?`, `presence: String?`. One-line KDoc above it: a row of `history` on GET attendance/pass, snake_case straight from SQL, newest first.
2. LibraryModels.kt: add `data class AttendanceVisit(val date: String, val purpose: String, val timeIn: String, val timeOut: String, val checkoutNote: String?, val status: String)` just above `AttendancePass`, and add `val history: List<AttendanceVisit> = emptyList()` as the last parameter of `AttendancePass` (after `qrBitmap`, defaulted so no other constructor call changes).
3. DashboardListsRepository.kt: add top-level `internal fun AttendanceHistoryRowDto.toAttendanceVisit(): AttendanceVisit` at the bottom next to `toClearanceStanding`. Mapping, matching the web page: date = attendanceDate.orEmpty(); purpose = "Borrow books" when purpose is exactly "Book Borrowing", "—" when null, else the raw value; timeIn = timeIn ?: "—"; timeOut = timeOut ?: "—"; checkoutNote = "Automatic closing checkout" only when checkoutSource == "Automatic closing", else null; status = "Inside" when presence == "Inside", else "Exited". In `loadAttendancePass`, inside the existing `auth.tracked` write lambda, pass `history = pass.history.orEmpty().map { it.toAttendanceVisit() }` to the `AttendancePass(...)` call. Do not add a new state field and do not move the write out of `auth.tracked` (that block is what skips the write after sign-out). Add imports for `AttendanceVisit` and `AttendanceHistoryRowDto` in the existing alphabetical import lists.

Re-run the filtered test: both tests pass.
  </action>
  <verify>
    <automated>cd "/c/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest --tests com.example.stismartlib.AttendanceHistoryTest --console=plain && grep -c '"attendance_date"' app/src/main/java/network/dto/LibraryDtos.kt && grep -c "toAttendanceVisit" app/src/main/java/data/DashboardListsRepository.kt</automated>
  </verify>
  <done>AttendanceHistoryTest passes (2 tests). `"attendance_date"` count in LibraryDtos.kt is 1 (baseline 0). `toAttendanceVisit` count in DashboardListsRepository.kt is 2 (definition + use; baseline 0). Committed as `feat(quick-261117-rsx): map attendance history from the pass reply` staging only the four files above.</done>
</task>

<task type="auto">
  <name>Task 2: Render the visit list and the staff-purpose line on the Attendance screen</name>
  <files>app/src/main/java/dashboard/qr/AttendanceScreen.kt</files>
  <action>
Use the existing house components only (sti-design-system skill: no raw colours, theme tokens only).

1. History list: in the "Attendance history" SectionCard, replace the single always-shown "No attendance records yet." Text (lines 229-238) with: read `val history = pass?.history.orEmpty()`. When empty, render that same Text unchanged (same copy, colour, weight, size, padding, TextAlign.Center). Otherwise render a `Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))` that calls `history.forEach { visit -> ElmsListRow(...) }` (at most 50 rows inside one LazyColumn item, so no nested lazy list and no item keys). Each row: title = "${formatDateMedium(visit.date)} · ${visit.purpose}"; subtitle = "In ${visit.timeIn} · Out ${visit.timeOut}", plus a newline and `visit.checkoutNote` when it is non-null; subtitleMaxLines = 2; leading = an `Icon(Lucide.Clock3, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))`; trailing = `StatusBadge(visit.status)`. Also fix the stray extra indent on the kept empty-state Text.
2. QR card copy (the app copy never says who picks the purpose, so it differs meaningfully from the web): directly after the school ID Text (lines 158-162) and before the `val qr = pass?.qrBitmap` download block, add `Spacer(Modifier.height(8.dp))` and a Text "Show this QR when staff need to identify you. Staff select the service or visit purpose." with color `MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)`, fontSize 12.sp, textAlign `TextAlign.Center`. Leave the PageHeader and the header strip copy as they are.
3. Imports: add `com.example.stismartlib.ui.components.ElmsListRow`, `com.example.stismartlib.ui.components.StatusBadge`, `com.example.stismartlib.ui.format.formatDateMedium` next to the existing component imports.
4. Run the full debug and release unit suites, then `graphify update .` (graphify-out is git-ignored; nothing to stage from it).
5. Commit `feat(quick-261117-rsx): show attendance visits and who picks the purpose` staging only app/src/main/java/dashboard/qr/AttendanceScreen.kt. Never stage .gitignore, .idea/*, .planning/state.json, .planning/config.json, gradle.properties, gradle/wrapper/gradle-wrapper.properties, CLAUDE.md, .cursor/, docs/qa/, ponytail/, AGENTS.md, .handoff/.

Emulator check is done by the orchestrator, not this task.
  </action>
  <verify>
    <automated>cd "/c/Users/Ethan/AndroidStudioProjects/STI ILMS" && ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain && grep -c "Staff select the service or visit purpose" app/src/main/java/dashboard/qr/AttendanceScreen.kt && grep -c "No attendance records yet." app/src/main/java/dashboard/qr/AttendanceScreen.kt && grep -c "ElmsListRow(\|StatusBadge(" app/src/main/java/dashboard/qr/AttendanceScreen.kt</automated>
  </verify>
  <done>Both unit suites pass (304 baseline + 2 new = 306 per variant). "Staff select the service or visit purpose" count is 1 (baseline 0). "No attendance records yet." count stays 1 (empty state kept). `ElmsListRow(` / `StatusBadge(` count is 2 (baseline 0). One commit touching only AttendanceScreen.kt.</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| server -> app | `history` rows are JSON from the production API, parsed by Gson and shown as text |
| account A -> account B | the pass and its history must not survive sign-out or land after a late reply |

## STRIDE Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation Plan |
|-----------|----------|-----------|----------|-------------|-----------------|
| T-rsx-01 | Denial of service | AttendanceHistoryRowDto parsing | low | mitigate | Every DTO field nullable with a default; the mapper turns nulls into "—"/""/"Exited"; a missing `history` key maps to an empty list (Task 1 test 2) |
| T-rsx-02 | Information disclosure | DashboardListsRepository.loadAttendancePass | high | mitigate | History is a field of `attendancePass`, written only inside the existing `auth.tracked` lambda (skips writes after sign-out) and cleared by the existing `attendancePass = null` in `clear()`; no new state field |
| T-rsx-03 | Tampering | AttendanceScreen text rendering | low | accept | Server strings go into Compose `Text` only (no HTML, links or intents), so a hostile value can only change displayed text |
| T-rsx-SC | Tampering | npm/pip/cargo installs | high | accept | No dependency added or changed in this plan |
</threat_model>

<verification>
- `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest --console=plain` passes (306 per variant).
- `git show --stat HEAD~1 HEAD` lists only the five files in `files_modified`.
- Orchestrator emulator check: Attendance screen shows real visit rows (date · purpose, In/Out line, Inside/Exited pill), the automatic-closing note where it applies, the empty state for an account with no visits, and the new staff-purpose line under the school ID, in light and dark mode.
</verification>

<success_criteria>
- A student's visits from the pass reply appear on the Attendance screen with the web's purpose label, time out, automatic-closing note and Inside/Exited status.
- No purpose picker; the QR card states that staff select the purpose.
- Sign-out behaviour unchanged; all unit tests green.
</success_criteria>

<output>
Create `.planning/quick/261117-rsx-show-attendance-history-with-visit-purpo/261117-rsx-SUMMARY.md` when done
</output>
