# Offline home (HIGH-004) — Design

**Date:** 2026-12-14
**Status:** Approved by the user (2026-12-14): option A.
**Ticket:** HIGH-004 in `documentation/ISSUES_TO_FIX.md`.

## Problem

On Android, the home screen loads the planning summary from the server. Without a connection it is replaced by the
"Sem ligação ao servidor" error, and the "Preparar para sair" card sits inside the normal dashboard. So after a restart
with no network, nothing offline is reachable: the package is not shown, and no installation can be opened.

## Decision

Option A: when the server cannot be reached and the device holds an offline package, the home shows an offline view:

- the "Preparar para sair" card (its last download date; the download itself needs a connection);
- a line saying the data shown is from the last download;
- the installations of the downloaded package, each with its customer and name, and one action: "Iniciar manutenção"
  ("Continuar visita" when a visit of that installation is open on the device);
- the action opens the visit start screen directly, which already works from the device's package. The installation
  detail screen is not used offline, because it loads from the server.

When the device has no package, or the platform has no offline storage (iOS, web), the home keeps the error as before.

## Approach

- `OfflineHome` and `OfflineHomeSource` in `commonMain/.../offline`. `NoOfflineHome` answers null on platforms without
  offline data. `OfflineHomeRepository` (commonMain) reads the package and the open visits from `OfflineVisitStore`.
- `HomeViewModel` takes an `OfflineHomeSource` (default `NoOfflineHome`). When the user or the planning cannot be
  loaded because there is no connection, it shows `HomeUiState.Offline` if the source has a package, otherwise the error.
- Koin: the shared `HomeViewModel` takes `getOrNull<OfflineHomeSource>()`. The Android module registers the repository
  only when the offline storage is ready (same guard as the other offline bindings).

## Not in this change

- Offline installation detail, offline planning lists and customers. They stay online.
- Refreshing the package from the offline home (it needs a connection, as before).
- Showing the number of pending changes on this screen (the sync chip already shows it).
