# Phase 12: Account and Sign-in Parity - Context

**Gathered:** 2026-12-09
**Status:** Ready for planning

<domain>
## Phase Boundary

Students and faculty can change their password in the app, use the web's forgot-password flow, are made to change a temporary password set by the library, and see the web's exact wording on these screens and on the "signed in on another device" prompt. Requirements: ACC-01, ACC-02, ACC-03, VER-01. Staff stays out of scope.

Facts found during discussion (2026-12-09):
- A production probe (POST with empty body, no email sent) shows all of these are mounted: `auth/password-recovery/request` (422), `/link` (422), `/verify` (422), `/reset` (422), `auth/change-password` (401 `JWT_REQUIRED`). ACC-02's suspected "request vs link mismatch" was wrong: both exist. The web now uses `link`.
- The app already has an in-app code reset (`ForgotPasswordScreen`: request, verify code, new password) and a device-switch dialog (`LoginScreen`, "Signed in somewhere else" / "Continue here"). Its only truly missing feature is Change password.

</domain>

<decisions>
## Implementation Decisions

### Password reset
- **D-01:** Forgot password switches to the web's link flow. It calls `POST auth/password-recovery/link` with `{identifier}`, shows the server's message, and then disables the button for 60 seconds with the web's "Wait one minute before requesting again" label. The student opens the emailed link and saves the new password on the web's "Create new password" page in the phone's browser, then signs in on the app. — **Reversibility:** reversible — the code routes are still mounted today, but bringing the in-app reset back means rebuilding the deleted steps.
- **D-02:** Remove the in-app code reset: the verify-code and new-password steps of `ForgotPasswordScreen`, the `passwordRecoveryRequest`, `passwordRecoveryVerify` and `passwordReset` calls in `LibraryApi`, their DTOs in `AuthDtos.kt`, the repository methods (`requestPasswordReset`, `verifyPasswordResetCode`, `resetPassword` in `AuthSessionRepository` and the `LibraryRepository` facade), and the matching previews. Keep anything that is shared with sign-in or account activation (for example `LoginCodeStep`, `newPasswordError` if other screens use them).
- **D-03:** The forgot-password field accepts a School ID or a registered school email, as the web's field does ("School ID or registered school email", max 254 characters, trimmed). It no longer runs School-ID-only validation.
- **D-04:** ACC-03 and Phase 12 success criterion 2 are reworded to match D-01: the student finishes the reset through the emailed link on the web page, then signs in on the phone. Phase 7's D-13 still applies (a reset clears device trust, so the next sign-in needs the emailed code).

### Change password
- **D-05:** A "Change password" row in the Profile screen opens a full Change password screen with three fields: Current password, New password, Confirm new password. It is not in the drawer.
- **D-06:** It calls `POST auth/change-password` with `current_password`, `new_password` and `confirm_password` (the web's body). It checks first locally, like the web: at least 8 characters and the two new fields match; the reset page also caps the password at 72 bytes, so reuse the existing byte-limit rule if `newPasswordError` already has it.
- **D-07:** On success the app ends the session locally and returns to sign-in, showing the server's success message there. This follows the web ("You will sign in again afterwards") and Phase 7 D-07: a password change kills every session and refresh token for the account. It uses the existing sign-out clearing path (lists, cart, refresh token, push registration as already handled at sign-out) so no account data stays behind.
- **D-08:** A wrong current password, or any other server error, shows the server's message through the existing user-facing error mapping; the form stays filled except the password fields are not saved across process death.

### Temporary password
- **D-09:** When the server says the account must change its password (the library set a temporary password), the app opens the Change password screen before the dashboard, with the web's wording: the field label "Temporary password" and the text "The library set a temporary password for you. Choose your own password to continue." The student cannot reach the dashboard until the change succeeds.
- **D-10:** Leaving that forced screen (back or close) signs the student out, because the web never lets them past it either.
- **D-11:** The researcher must find how the server tells a Bearer-token (phone) sign-in that a change is required. The web reads it from the stored claims (`passwordChangeRequired()` in `auth-storage`). If production gives a phone sign-in no such signal, report it rather than guessing.

### Wording
- **D-12:** Copy the web's text word for word: headings, labels, buttons, helper text and local error messages on Forgot password, Change password and the device-switch prompt. Change only words that make no sense in the app (browser-only words) and drop links to the staff portal.
- **D-13:** The device-switch prompt stays an `AppDialog`, with the web's words: title "This account is signed in on another device.", text "Switching will sign out the other device. Cancel to leave it signed in.", buttons "Switch to this device" (busy: "Switching…") and "Cancel". Its behaviour does not change: confirm calls `auth/device/switch`, cancel goes back to the first sign-in step.

### Claude's Discretion
- Show/hide toggles on password fields (follow the app's existing password fields).
- Exact placement of the Profile row and the screen's Compose layout, using `PortalScreen`/`PortalField`/`PortalButton`/`ElmsBanner`.
- How the forced change is wired into navigation (a route guard after sign-in, or a flag on the session), as long as D-09 and D-10 hold.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Web source (JohnBazty/StiOrmocLibrary, read-only, via `gh api repos/JohnBazty/StiOrmocLibrary/contents/<path>`)
- `apps/web/src/features/auth/ChangePasswordPage.tsx` — change-password form, rules, temporary-password wording, sign-in-again behaviour
- `apps/web/src/features/auth/PasswordRecoveryPage.tsx` — link request form, 60-second wait, wording
- `apps/web/src/features/auth/ResetPasswordPage.tsx` — the web page the emailed link opens (not rebuilt in the app)
- `apps/web/src/features/auth/DeviceSwitchPrompt.tsx` — device-switch wording and buttons
- `apps/web/src/features/auth/auth-api.ts` — request bodies for `password-recovery/link` and `auth/change-password`, the device switch call
- `apps/web/src/features/auth/auth-storage.ts` — `passwordChangeRequired()` and the claims it reads (D-11)
- `apps/api/src/modules/auth/` — server handlers for change-password and password-recovery (find the change-password response and any password-change-required flag)

### Project
- `.planning/REQUIREMENTS.md` — ACC-01, ACC-02, ACC-03 (reword per D-04), VER-01
- `.planning/ROADMAP.md` — Phase 12 goal and success criteria (criterion 2 reworded per D-04)
- `.planning/phases/07-mobile-session-refresh-token/07-CONTEXT.md` — D-07 (password change kills all sessions), D-13 (reset clears device trust), D-11 (device ID)
- `.planning/codebase/CONCERNS.md` — "Web parity gaps" rows 1, 3, 4
- `.claude/skills/sti-design-system/SKILL.md` — components and tokens for the new screen

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/auth/LoginRules.kt`: `newPasswordError(password, confirmation)` for local password checks; `normalizeSchoolId`/`loginSchoolIdError` are School-ID-only and must not gate the forgot-password field any more (D-03).
- `app/src/main/java/auth/LoginScreen.kt` (around lines 120-150): the device-switch `AppDialog` to reword (D-13).
- `app/src/main/java/auth/ForgotPasswordScreen.kt` (398 lines): staged recovery screen; shrinks to the single link-request step (D-01, D-02).
- `app/src/main/java/dashboard/account/ProfileScreen.kt`: home for the Change password row (D-05).
- `components/` `PortalScreen`, `PortalField`, `PortalButton`, `ElmsBanner`, `AppDialog`; `ui/feedback/UserFacingErrors.kt` `userFacingMessage`.

### Established Patterns
- Auth calls live in `data/AuthSessionRepository.kt` behind the `LibraryRepository` facade; endpoints in `network/LibraryApi.kt`, bodies in `network/dto/AuthDtos.kt`.
- Coroutine code rethrows `CancellationException`; screen state uses `rememberSaveable`, never for passwords.
- Sign-out clearing is covered by `LogoutClearsStateTest`; reuse that path for D-07 and D-10.

### Integration Points
- `navigation/NavGraph.kt` and `navigation/Screen.kt`: new Change password route, and the forced-change gate after sign-in (D-09).
- Sign-in completion in `AuthSessionRepository` / `LoginFlow.kt`: where a password-change-required signal would be read (D-11).
- `ui/preview/ScreenPreviews.kt`: remove the deleted reset-step previews and add one for Change password.

</code_context>

<specifics>
## Specific Ideas

- Verification on production uses only Ethan's test account, with Ethan signing in (Phase 12 success criterion 5). A real change-password check changes that account's password, so Ethan decides when to run it. Sending a reset link to a real student's email is never part of verification.

</specifics>

<deferred>
## Deferred Ideas

- An Android App Link so the emailed reset link opens the app instead of the browser. It needs John to host an `assetlinks.json` file on the Vercel domain. Not chosen (D-01); revisit only if students find the browser step confusing.

</deferred>

---

*Phase: 12-account-and-sign-in-parity*
*Context gathered: 2026-12-09*
