# Offline package refresh (HIGH-001) — Design

**Date:** 2026-12-04
**Status:** Approved by the user (2026-12-04): automatic refresh, 6-hour interval kept as configuration.
**Ticket:** HIGH-001 in `documentation/ISSUES_TO_FIX.md`.

## Intent

A technician who has prepared the offline package on Android should see the office's changes to their installations
without tapping "Preparar para sair" again. Today the package is downloaded only on that tap, so changes made by the
office stay invisible until the technician remembers to prepare again.

## Goals

- After a technician has prepared once, the package on the device is downloaded again when a connection is available
  and the stored package is older than the configured age (6 hours).
- The refresh never removes or overwrites changes the technician has not sent yet.
- The age limit is one named configuration value, in one place.

## Non-goals

- Server push (FOUND-006). The device learns of office changes at its next refresh, not instantly.
- Per-user package scoping (already a documented follow-up in TECHNICAL.md).
- A visible "refresh now" button. The existing "Preparar para sair" card stays as it is.
- Downloading for a technician who has never prepared: nothing is downloaded for them.

## Anti-goals

- A refresh that fails must not clear or shrink the package on the device.
- A refresh must not run in the middle of a sync pass.

## Constraints

- Android only (the offline database exists only there). iOS and the web are unchanged.
- No server change: `GET /technician/offline-package` already serves the package.

## Approaches considered

1. **Automatic refresh (chosen).** A refresh runs when the app starts, when a network becomes available, and in a
   periodic WorkManager job that needs a connection. Each run first checks the age of the stored package and does
   nothing if it is younger than the limit. Changes reach the device within about one refresh period, with no action
   by the technician.
2. **Button only.** Nothing changes for the technician. Rejected: it does not fix the problem in the ticket.
3. **Server push (FOUND-006).** Most immediate, but needs push infrastructure that does not exist. Deferred.

## Design

- **Configuration.** `OfflineConfig.packageMaxAge: Duration = 6.hours` in `commonMain/.../offline/OfflineConfig.kt`.
  It is passed to the refresher where it is wired; changing it is a one-line edit.
- **Staleness rule.** A stored package is due when it is at least `packageMaxAge` old. A package stamped in the
  future by more than `packageMaxAge` (the device clock was moved back) is also due, so it cannot stay stale
  until the clock catches up. No package stored means nothing is due.
- **Refresher.** `OfflinePackageRefresher` (commonMain) runs the staleness check and, when due, calls the existing
  `DownloadOfflinePackageUseCase`. It runs inside `SyncEngine.whenNotSyncing`, so it never overlaps a sync pass. Its
  result is returned as a `DownloadResult`, or null when nothing was due.
- **Triggers (Android `SyncScheduler` and a new `PackageRefreshWorker`).**
  - On `start()`: one refresh check.
  - On network available: send pending changes first (`syncOnce`), then one refresh check.
  - Periodic WorkManager job `offline-package-refresh`, interval = `packageMaxAge`, needs a connection, enqueued
    once at start with `KEEP`. Its worker returns retry on `NoConnection`, success otherwise.
- **Unsent changes.** The download replaces only the package tables (`package_meta`, `package_installation`), never
  `local_visit` or `outbox`. A visit in progress on the device stays readable and sendable even if its installation
  left the package (the repository reads visits from `local_visit` first).

## Decisions made without the user

- The refresh runs after the outbox is sent on network return, so the download seldom overlaps pending changes. The
  guarantee does not depend on this order.
- A `Failed` refresh (server refused, unreadable body) also keeps the old package and waits for the next trigger.
- The worker treats `Failed` as success, not retry, to avoid retrying a refused request every few minutes.

## Requirements impact

Section 11 of `REQUIREMENTS_EN.md` and `REQUIREMENTS_PT.md` gains one bullet: the offline package refreshes by itself
when the device has a connection, at most about every 6 hours, and never overwrites changes not yet sent.

## Open for later

- Server push (FOUND-006) to make changes visible at once.
- Refresh on Android only, as the offline database is Android only.
