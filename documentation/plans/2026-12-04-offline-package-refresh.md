# Offline package refresh (HIGH-001) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On Android, a prepared offline package is downloaded again by itself when a connection is available, so the office's changes reach the technician without tapping "Preparar para sair" again.

**Architecture:** A pure staleness rule and an `OfflinePackageRefresher` in `commonMain`, built on the existing `DownloadOfflinePackageUseCase` and run inside `SyncEngine.whenNotSyncing`. The Android `SyncScheduler` and a new periodic `PackageRefreshWorker` call it on app start, on network return and every `packageMaxAge`.

**Tech Stack:** Kotlin Multiplatform, SQLDelight (offline store), Ktor client with MockEngine in host tests, WorkManager, Koin, kotlin.time.

**Spec:** `documentation/specs/2026-12-04-offline-package-refresh-design.md` (approved 2026-12-04).

## Global Constraints

- Android only. iOS and the web keep their current behaviour; no server change.
- The age limit is `OfflineConfig.packageMaxAge = 6.hours`, the only place it is defined.
- A refresh never changes `local_visit` or `outbox`; a failed refresh keeps the stored package.
- A refresh never runs while a sync pass runs (`SyncEngine.whenNotSyncing`).
- Branch `feature/offline-package-refresh` from `develop`; one PR into `develop`. Docs are updated in the same PR.

## Review Focus

1. **Device clock moved back, package stamped in the future** → the package is treated as due once it is `packageMaxAge` ahead of now (Task 1 test `futureStamp_beyondTheAge_isDue`).
2. **Technician never prepared** → no request is made and no package is created (Task 2 test `neverPrepared_makesNoRequest`).
3. **Refresh while a sync pass is sending** → the download waits for the pass to end (Task 2 test `refresh_waitsForARunningSync`).
4. **Refresh replaces a package while a visit has unsent changes** → the visit and its outbox rows are unchanged and still sendable (Task 3 test `refresh_keepsUnsentVisitChanges`).
5. **Server unreachable or refused during refresh** → the old package is kept and the result says so (Task 2 tests `refresh_noConnection_keepsOldPackage`, `refresh_failed_keepsOldPackage`).

## Task 1: Staleness rule and configuration

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflineConfig.kt`
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/PackageRefreshPolicy.kt`
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/offline/PackageRefreshPolicyTest.kt`

**Interfaces:**
- Produces: `object OfflineConfig { val packageMaxAge: Duration = 6.hours }`
- Produces: `fun isPackageDue(downloadedAt: Instant?, now: Instant, maxAge: Duration): Boolean`. Returns false when `downloadedAt` is null. Returns true when `now - downloadedAt >= maxAge`, or when `downloadedAt - now > maxAge`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class PackageRefreshPolicyTest {
    private val now = Instant.parse("2026-12-04T12:00:00Z")
    private val age = 6.hours

    @Test fun neverPrepared_isNotDue() = assertFalse(isPackageDue(null, now, age))
    @Test fun justDownloaded_isNotDue() = assertFalse(isPackageDue(now - 1.hours, now, age))
    @Test fun exactlyTheAge_isDue() = assertTrue(isPackageDue(now - age, now, age))
    @Test fun olderThanTheAge_isDue() = assertTrue(isPackageDue(now - 7.hours, now, age))
    @Test fun futureStamp_beyondTheAge_isDue() = assertTrue(isPackageDue(now + 7.hours, now, age))
    @Test fun futureStamp_withinTheAge_isNotDue() = assertFalse(isPackageDue(now + 1.hours, now, age))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:testAndroidHostTest --tests "*PackageRefreshPolicyTest*"` (from `app/`, or the module's host test task used in TECHNICAL.md)
Expected: FAIL, `isPackageDue` not defined.

- [ ] **Step 3: Implement `OfflineConfig` and `isPackageDue`**

`OfflineConfig` holds `packageMaxAge` with a KDoc saying it controls how often the package refreshes. `isPackageDue` follows the rule in the spec, using `Instant` arithmetic.

- [ ] **Step 4: Run to verify pass**

Run the same command. Expected: PASS, 6 tests.

- [ ] **Step 5: Commit**

```bash
git add app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflineConfig.kt app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/PackageRefreshPolicy.kt app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/offline/PackageRefreshPolicyTest.kt
git commit -m "feat: add the offline package staleness rule"
```

## Task 2: The refresher

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresher.kt`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresherTest.kt`

**Interfaces:**
- Consumes: `isPackageDue` (Task 1); `DownloadOfflinePackageUseCase`, `DownloadResult` (existing); `OfflineVisitStore.packageInfo()` (existing); `SyncEngine.whenNotSyncing` (existing).
- Produces: `class OfflinePackageRefresher(store: OfflineVisitStore, download: DownloadOfflinePackageUseCase, engine: SyncEngine, clock: Clock, maxAge: Duration)` with `suspend fun refreshIfDue(): DownloadResult?`. It returns null when nothing was due, and otherwise the download result. The check and the download both run inside `engine.whenNotSyncing`.

Build the store, client (MockEngine) and engine the way `PrepareViewModelTest` and `SyncEngineTest` already do; do not add a new test helper.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun neverPrepared_makesNoRequest() = runTest {
    // store has no package; the mock engine counts requests
    assertNull(refresher.refreshIfDue())
    assertEquals(0, requests)
}

@Test fun fresh_makesNoRequest() = runTest {
    // package downloaded 1 hour ago
    assertNull(refresher.refreshIfDue())
    assertEquals(0, requests)
}

@Test fun due_downloadsAndReplaces() = runTest {
    // package downloaded 7 hours ago; server answers with 2 installations
    assertEquals(DownloadResult.Done(2), refresher.refreshIfDue())
    assertEquals(1, requests)
}

@Test fun refresh_noConnection_keepsOldPackage() = runTest {
    // due; mock engine throws a connection error
    assertEquals(DownloadResult.NoConnection, refresher.refreshIfDue())
    assertEquals(oldIds, store.packageInfo()?.installationIds)
}

@Test fun refresh_failed_keepsOldPackage() = runTest {
    // due; server answers 500
    assertEquals(DownloadResult.Failed, refresher.refreshIfDue())
    assertEquals(oldIds, store.packageInfo()?.installationIds)
}

@Test fun refresh_waitsForARunningSync() = runTest {
    // start a syncOnce whose first request is held by a gate; call refreshIfDue; assert no download request
    // has been sent while the gate is closed; open the gate; the refresh then completes with Done
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:testAndroidHostTest --tests "*OfflinePackageRefresherTest*"`
Expected: FAIL, `OfflinePackageRefresher` not defined.

- [ ] **Step 3: Implement `OfflinePackageRefresher`**

`refreshIfDue` calls `engine.whenNotSyncing { ... }`. Inside, it reads `store.packageInfo()?.downloadedAt`, returns null if `isPackageDue(...)` is false, and otherwise returns `download()`.

- [ ] **Step 4: Run to verify pass**

Expected: PASS, 5 tests.

- [ ] **Step 5: Commit**

```bash
git add app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresher.kt app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresherTest.kt
git commit -m "feat: refresh the offline package when it is older than the limit"
```

## Task 3: Unsent changes survive a refresh

**Files:**
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresherTest.kt` (add)
- Modify only if the test fails: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflineVisitStore.kt`

**Interfaces:**
- Consumes: `OfflinePackageRefresher` (Task 2); `OfflineVisitsRepository` and `OfflineVisitStore` (existing).

- [ ] **Step 1: Write the test**

```kotlin
@Test fun refresh_keepsUnsentVisitChanges() = runTest {
    // open a visit offline for installation A and record one change (outbox row + local_visit)
    // server's next package no longer contains installation A; due; refresh
    refresher.refreshIfDue()
    assertNotNull(store.visit(visitId))          // local visit still there
    assertEquals(1, store.pendingCount().first()) // outbox row still there
    assertNotNull(offlineRepo.visitInProgress(installationA)) // still readable (not a crash, not an empty visit)
}
```

- [ ] **Step 2: Run**

Expected: PASS. If it fails, `replacePackage` has changed in a way that touches `local_visit` or `outbox`. Fix there, not in the test.

- [ ] **Step 3: Commit**

```bash
git add app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflinePackageRefresherTest.kt
git commit -m "test: a refresh keeps the visits and changes not yet sent"
```

## Task 4: Wire the triggers (Android)

**Files:**
- Modify: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/OfflineModule.android.kt` (`offlineCoreModule` lives here: add the refresher's `single`)
- Modify: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/SyncScheduler.android.kt`
- Create: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/PackageRefreshWorker.android.kt`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflineModuleTest.kt` (add one assertion)

**Interfaces:**
- Consumes: `OfflinePackageRefresher` (Task 2), `OfflineConfig.packageMaxAge` (Task 1), `SyncEngine.syncOnce` (existing), `DownloadResult` (existing).
- Produces: `object PackageRefreshWorker` analogous to `SyncWorker`: a `@Volatile var refresher: OfflinePackageRefresher?` set by `SyncScheduler.start()`; `doWork()` returns `Result.retry()` when the refresher is null or the result is `NoConnection`, and `Result.success()` otherwise.

- [ ] **Step 1: Write the failing test**

In `OfflineModuleTest`, add an assertion that `OfflinePackageRefresher` resolves in the graph built with an in-memory driver (same setup as the existing test).

- [ ] **Step 2: Run to verify failure**, then implement the Koin `single` for the refresher in `offlineCoreModule`, using `OfflineConfig.packageMaxAge` and `Clock.System`.

- [ ] **Step 3: Scheduler changes**
  - In `start()`, after the connectivity callback is registered, launch one `refresher.refreshIfDue()`.
  - In `onAvailable`, launch `engine.syncOnce()` and then `refresher.refreshIfDue()`, in that order.
  - Enqueue the periodic `offline-package-refresh` work with `ExistingPeriodicWorkPolicy.KEEP`, period `OfflineConfig.packageMaxAge.inWholeMinutes` minutes, constraint `NetworkType.CONNECTED`. WorkManager's minimum period is 15 minutes; 360 minutes is above it.
  - Set `PackageRefreshWorker.refresher` in `start()`.

- [ ] **Step 4: Run the host test suite**

Run: `./gradlew :shared:testAndroidHostTest`
Expected: PASS, all previous tests plus the new assertion. Report the count and any failure verbatim.

- [ ] **Step 5: Commit**

```bash
git add app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflineModuleTest.kt
git commit -m "feat: refresh the offline package on start, on network return and periodically"
```

Note: the Android triggers are not covered by host tests (WorkManager and ConnectivityManager). They are checked manually in Task 5.

## Task 5: Docs and manual check

**Files:**
- Modify: `documentation/TECHNICAL.md` (the "Download (Preparar para sair)" paragraph, and add the refresh triggers and `OfflineConfig`)
- Modify: `documentation/ISSUES_TO_FIX.md` (HIGH-001: Status to `Closed (2026-12-04, PR #<n>)`, the acceptance criteria answered: automatic refresh, 6 hours; statistics counts)
- Modify: `documentation/REQUIREMENTS_EN.md` and `documentation/REQUIREMENTS_PT.md` (section 11, one bullet each, the wording in the spec)

- [ ] **Step 1: Update the three docs.** The ticket number gets the PR number once the PR is open; update the status in the same PR.

- [ ] **Step 2: Manual check on an Android emulator (not automatable here)**
  - Prepare the package with a technician who has installations due.
  - Change one installation's assignment on the server (stg).
  - Put the emulator online and wait for the start-of-app refresh, or force a restart. Confirm the change appears in the prepare card's "last download" time and in the list.
  - Turn the network off, make a change on the device, turn it on, and confirm the change is sent before the refresh.
  - Report what was observed; do not state it as passed unless it was run.

- [ ] **Step 3: Commit**

```bash
git commit -am "docs: HIGH-001 closed, the offline package refreshes by itself"
```

## Final verification

- Run `./gradlew :shared:testAndroidHostTest` and `./gradlew :shared:compileKotlinIosSimulatorArm64` (or the iOS compile task in TECHNICAL.md) and report the output.
- Open the PR into `develop` with the test results and the manual-check status in the description.
