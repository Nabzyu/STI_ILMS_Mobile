# Phase 10: Push Notifications (FCM) - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-11-24
**Phase:** 10-push-notifications-fcm
**Areas discussed:** Which events push, Email vs push, Permission and opt-out, What the phone shows, Firebase project

---

## Which events push

| Question | Options | Selected |
|----------|---------|----------|
| Which notifications push | Time-sensitive set / Everything / Announcements only | Time-sensitive set |
| Faculty too | Same as students / Students only | Same as students |
| Clearance | Include / No | Include |
| Printing | Ready-for-pickup only / No | Ready-for-pickup only |
| Quiet hours | Hold 9 PM to 7 AM / Send right away | Hold overnight |
| Several at once | One combined push / One each | One combined push |
| Backlog on opt-in | Only new / Also unread | Only new |
| Announcements | All published / High priority only | All published |

## Email vs push

| Question | Options | Selected |
|----------|---------|----------|
| Emails when push is on | Keep both / Push replaces email | Keep both |
| Web push and phone push | Both / Phone only when registered | Both |

## Permission and opt-out

| Question | Options | Selected |
|----------|---------|----------|
| When to ask | Card after sign-in / Prompt right away / Settings switch only | Card after sign-in |
| In-app switch | Yes, in Profile/settings / Android settings only | Yes |
| Re-ask | Never / Once after a week | Never |
| Android 8 to 12 | Same opt-in / On by default | Same opt-in |
| Sign-in again | Same student resumes, new student sees card / Always card | Same student resumes |
| Session ends server-side | Drop push with session / Only on sign-out | Drop with session |
| Phones per account | Latest only / Every phone | Latest only |

## What the phone shows

| Question | Options | Selected |
|----------|---------|----------|
| Text | Safe title, private on lock screen / Always generic | Safe title, private on lock screen |
| Tap | Notifications list / Related screen | Notifications list |
| Channels | Two (Reminders, Announcements) / One / Per category | Two |
| App open | Refresh quietly / Banner anyway | Refresh quietly |

## Firebase project

| Question | Options | Selected |
|----------|---------|----------|
| Who creates it | Ethan, shares with John / John | Ethan, shares with John |

## Claude's Discretion

Ethan gave no preference on three extra areas; Claude's recommended defaults were recorded as D-24 (web sign-in before #39 stops phone push until the next phone sign-in), D-25 (server switch, app hides the card until the server supports push), D-26 (phones without Google Play services get no card). Also: server table shape, FCM sender, endpoint names, channel for mixed batches, card placement, category codes.

## Deferred Ideas

- Background loading of details on push (needs Phase 7 refresh token live)
- Opening the related screen from a push
- Push replacing email
