# Phone push notifications: deploy checklist

Hi John. This is the step-by-step list for deploying phone push (PR #48, `feat/phone-push`): https://github.com/JohnBazty/StiOrmocLibrary/pull/48

The review notes and decisions are in the other note (`FOR-JOHN-phone-push.md`) and the PR body. This file is only the deploy order. Each step says how to check it worked.

Everything new is behind the switch `MOBILE_PUSH_ENABLED`. While it is off, the server behaves exactly like `main`, so steps 1 to 6 change nothing for students.

---

## Before you start

- [ ] **Firebase access.** Ethan adds you as an **Owner** of the Firebase project `sti-ormoc-library` (console.firebase.google.com). You will get an email invite.
- [ ] **Your own Firebase key.** In that project: gear icon, **Project settings**, **Service accounts**, **Generate new private key**, **Generate key**. A `.json` file downloads.
  - Keep it outside every repo and never commit it or paste it in chat.
  - Do not reuse Ethan's key. His is a local test key and will be deleted.

## 1. Rebase the branch

- [ ] Rebase `feat/phone-push` onto the current `main` (it is a few commits behind).
- Expected conflicts: none in code, at most one line at the end of `.cursor/agent-protocol.md`.
- Check: `npm test` and `npm run typecheck` pass.

## 2. Review and merge

- [ ] Review PR #48 (the PR body lists what to look at, including `FOR UPDATE SKIP LOCKED` and the DB role grants).
- [ ] Merge it. **Leave `MOBILE_PUSH_ENABLED` unset.**

## 3. Apply the migration

- [ ] Run `database/supabase/089_phone_push.sql` on the live database.
- It only adds two tables (`phone_push_devices`, `phone_push_deliveries`) and their indexes. It is safe to run twice, has row level security on, and grants nothing to `anon` or `authenticated`.
- Check: both tables exist.
- Please confirm the API's database role can read and write those two tables (the migration revokes access only from `PUBLIC`, `anon` and `authenticated`).

## 4. Deploy with the switch off

- [ ] Deploy as usual.
- Check: the site and app work as before, and `/api/health` is healthy. With the switch off, `/api/health` does not look at the new tables.

## 5. Add the Firebase settings in Vercel

Vercel project, **Settings**, **Environment Variables**, for **Production**:

| Name | Value |
|------|-------|
| `FCM_PROJECT_ID` | `sti-ormoc-library` |
| `FCM_SERVICE_ACCOUNT_JSON` | the full contents of your downloaded key `.json` file (paste the whole file) |

- [ ] Both added.

## 6. Turn it on

- [ ] Add `MOBILE_PUSH_ENABLED` = `true` (Production).
- [ ] Redeploy so the new variables load.
- Check: `/api/health` is healthy. With the switch on it now also checks the two new tables, so a missing migration shows up here.

## 7. Confirm it works

- [ ] Tell Ethan it is live. He runs two checks on his test phone against production:
  1. The app now shows the "Get alerts for due dates and reservations" card, and turning it on registers the phone.
  2. Signing out leaves that phone's row inactive and deletes its pending pushes.
- [ ] In the admin **Scheduled jobs** panel you should see a job called **"Phone alerts"** (`phone-push`). It runs with the existing jobs; there is no new cron to set up.

No push is sent until a student turns it on in the app and a matching notification appears (announcement, reservation ready, due soon, overdue, a new fine, a clearance change, or a print job ready). Quiet hours are 21:00 to 07:00 Manila; anything in that window goes out together after 07:00.

---

## If something goes wrong

- **Turn it off:** set `MOBILE_PUSH_ENABLED` to `false` (or delete it) and redeploy. The server goes straight back to behaving like `main`; the app hides the card again. Nothing else needs undoing.
- **App card does not appear after step 6:** the phone push status route answers 404 while the switch is off, and 503 when a Firebase setting is missing or the key cannot be read. Check the two Vercel values from step 5.
- **Pushes stop arriving for one phone:** a phone stops getting pushes when its sign-in session ends (password change, deactivation, or another phone signing in to the same account). Signing in again on the phone fixes it.
- **Known limit until PR #39 is deployed:** a web sign-in currently ends the same student's phone session, so phone push stops until they sign in on the phone again.

Thanks!
Ethan
