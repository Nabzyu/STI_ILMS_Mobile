---
phase: "3"
slug: "security-hardening"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-14"
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4.13.2, JVM unit tests only (no Robolectric/MockK) |
| **Config file** | none (`testImplementation(libs.junit)` in `app/build.gradle.kts`) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "com.example.stismartlib.<Class>"` |
| **Full suite command** | `./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest` |
| **Estimated runtime** | ~90 seconds |

---

## Sampling Rate

- **After every task commit:** quick command for the touched test class
- **After every plan wave:** full suite command
- **Before `/gsd-verify-work`:** full suite green, static APK checks done, emulator checks recorded
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

Filled in by the planner per task. Requirement-level map:

| Requirement | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|-------------|-----------------|-----------|-------------------|-------------|--------|
| SEC-01 | Retry wipes once (file + master key alias), both-fail falls back to memory-only, legacy fallback file deleted at launch, no secrets logged | unit | `./gradlew :app:testDebugUnitTest --tests "*SessionStoreFallbackTest"` | ❌ W0 | ⬜ pending |
| SEC-02 | `allowBackup=false`; both rule files exclude all domains for cloud-backup and device-transfer | static | `aapt2 dump xmltree` on release APK / grep on XML | n/a | ⬜ pending |
| SEC-03 | No `HttpLoggingInterceptor` in release; BASIC in debug | unit | `./gradlew :app:testDebugUnitTest --tests "*ApiClientInterceptorsTest"` | ❌ W0 | ⬜ pending |
| SEC-04 | `securityCrypto = "1.1.0"`, build compiles | static/build | `grep securityCrypto gradle/libs.versions.toml && ./gradlew :app:assembleDebug` | n/a | ⬜ pending |
| SEC-05 | Release config: base-config false plus explicit localhost/127.0.0.1 false; debug override allows the three local hosts | static | `aapt2 dump xmltree` on both APKs | n/a | ⬜ pending |
| SEC-06 | `normalizeBaseUrl` adds one trailing `/`; release URL is production even with `api.baseUrl` set | unit | `./gradlew :app:testDebugUnitTest --tests "*ApiConfigTest" :app:testReleaseUnitTest --tests "*ApiConfigTest"` | extend existing | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/com/example/stismartlib/SessionStoreFallbackTest.kt` — SEC-01
- [ ] `app/src/test/java/com/example/stismartlib/ApiClientInterceptorsTest.kt` — SEC-03
- [ ] Extend `app/src/test/java/com/example/stismartlib/ApiConfigTest.kt` — SEC-06, guard `baseUrlTargetsHostedWebApi` against a debug override
- [ ] API 26 emulator image — download only after Ethan approves (D-14)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Corrupt encrypted file → sign-in prompt, no crash | SEC-01 | Needs a real Keystore | Debug build: overwrite `shared_prefs/smartlib_session.xml` via `adb shell run-as`, relaunch |
| No OkHttp lines in release logcat | SEC-03 | Runtime logcat | Release build, make an API call, `adb logcat -d` filtered for okhttp is empty |
| Session restores after restart on API 26 and API 36 | SEC-04 | Needs emulators and Keystore | Sign in with a test account, force-stop, relaunch, no sign-in screen |
| Release rejects cleartext to localhost/10.0.2.2; debug allows | SEC-05 | Runtime network policy | Point at `http://10.0.2.2:<port>`, expect `CLEARTEXT communication ... not permitted` in release |
| Debug build uses `api.baseUrl` | SEC-06 | Build-time generated code | Set key, `assembleDebug`, inspect generated `BuildConfig` |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
