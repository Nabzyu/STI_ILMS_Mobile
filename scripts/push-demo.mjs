#!/usr/bin/env node
// Demo mode for phone push: sends one real push through Firebase straight to the app on a
// connected emulator or phone, without the server (which is not deployed yet, PR #48).
// It mirrors the server's message: data only, {type, count}; the app writes its own text.
//
// Before: install a debug build that shows the push UI, sign in, and turn push on once:
//   ./gradlew :app:installDebug "-Ppush.debugAvailable=true"   (quotes needed in PowerShell)
//   (Profile > Phone notifications, or the dashboard card; the "not available" banner is expected)
//
// Usage (Git Bash; key = Firebase service-account .json, kept OUTSIDE every repo):
//   FCM_SERVICE_ACCOUNT_FILE=/path/to/key.json node scripts/push-demo.mjs --type reservation_ready
//   node scripts/push-demo.mjs --key /path/to/key.json --type updates --count 3
//
// Prints only the FCM status. Never prints the key, the token or the phone's id.
import { createSign } from 'node:crypto'
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import path from 'node:path'

const TYPES = ['announcement', 'reservation_ready', 'due_soon', 'overdue', 'fine', 'clearance', 'print_ready', 'updates']
const PACKAGE = 'com.example.stismartlib'

function fail(message) { console.error(message); process.exit(1) }

function args(argv) {
  const out = { type: 'reservation_ready', count: '1', key: process.env.FCM_SERVICE_ACCOUNT_FILE }
  for (let i = 0; i < argv.length; i += 2) {
    const [flag, value] = [argv[i], argv[i + 1]]
    if (flag === '--type') out.type = value
    else if (flag === '--count') out.count = value
    else if (flag === '--key') out.key = value
    else fail(`Unknown option ${flag}. Options: --type <${TYPES.join('|')}> --count <1-999> --key <file>`)
  }
  if (!TYPES.includes(out.type)) fail(`--type must be one of: ${TYPES.join(', ')}`)
  const count = Number(out.count)
  if (!Number.isInteger(count) || count < 1 || count > 999) fail('--count must be a whole number from 1 to 999')
  if (!out.key) fail('Give the Firebase service-account key: --key <file> or FCM_SERVICE_ACCOUNT_FILE')
  return { ...out, count: String(count) }
}

function adbPath() {
  const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT ||
    (process.env.LOCALAPPDATA && path.join(process.env.LOCALAPPDATA, 'Android', 'Sdk'))
  return sdk ? path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb') : 'adb'
}

// The app's Firebase installation id lives in no_backup/PersistedInstallation*.json (debug build only: run-as).
function phoneId() {
  const adb = adbPath()
  const run = (...command) => execFileSync(adb, ['shell', 'run-as', PACKAGE, ...command], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] })
  let name
  try { name = run('ls', 'no_backup').split(/\s+/).find(file => file.startsWith('PersistedInstallation')) } catch { name = undefined }
  if (!name) fail('No Firebase id on the device. Is a debug build installed, and was push turned on once in the app?')
  const fid = JSON.parse(run('cat', `no_backup/${name}`)).Fid
  if (!fid) fail('The app has no Firebase id yet. Turn push on in the app, then try again.')
  return fid
}

async function accessToken(account) {
  const now = Math.floor(Date.now() / 1000)
  const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url')
  const unsigned = `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode({ iss: account.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging', aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600 })}`
  const signature = createSign('RSA-SHA256').update(unsigned).sign(account.private_key, 'base64url')
  const reply = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${unsigned}.${signature}` }),
  })
  if (!reply.ok) fail(`Google sign-in for the key failed (HTTP ${reply.status}). Check the key file.`)
  return (await reply.json()).access_token
}

const options = args(process.argv.slice(2))
let account
try { account = JSON.parse(readFileSync(options.key, 'utf8')) } catch { fail('Could not read the key file.') }
if (!account.client_email || !account.private_key || !account.project_id) fail('That file is not a Firebase service-account key.')

const reply = await fetch(`https://fcm.googleapis.com/v1/projects/${encodeURIComponent(account.project_id)}/messages:send`, {
  method: 'POST',
  headers: { authorization: `Bearer ${await accessToken(account)}`, 'content-type': 'application/json' },
  body: JSON.stringify({ message: { fid: phoneId(), data: { type: options.type, count: options.count }, android: { priority: 'HIGH', ttl: '21600s' } } }),
})
let reason = ''
if (!reply.ok) { try { reason = (await reply.json()).error?.details?.find(detail => detail.errorCode)?.errorCode ?? '' } catch {} }
console.log(`FCM status ${reply.status} ${reply.ok ? 'ok' : reason}`.trim())
process.exit(reply.ok ? 0 : 1)
