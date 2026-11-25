# Offline maintenance visits on Android — design

Status: Approved and implemented on feature/offline-visits (2026-11-25)
Requirements: REQUIREMENTS sections 11 (offline operation and synchronization), 14 (offline package download), 18 (local database encrypted), 19 (open the intervention on Android, including offline; synchronize without duplicating data).

## Why

Technicians work in basements, warehouses and rural sites with no signal. Today the app needs a connection for every step of a visit, and a save that cannot reach the server is kept only on the open screen. The first offline slice lets a technician carry out a whole visit with no connection and have it reach the server, once, when the connection returns.

## Goals

- Before leaving, the technician downloads what their visits need: their installations, the extinguishers there, the previous values, the workshops and the rejection reasons ("Preparar para sair").
- With no connection, the technician opens a visit, records every extinguisher, uses the quick outcomes, concludes it with the signatures, and submits it.
- Every change is saved on the device first, in an encrypted database, and sent in order when there is a connection; sending the same change twice has no effect on the server.
- The app shows what is still waiting to be sent, and why a send failed (the "Sincronização" canvas).
- A conflict (the visit was changed or closed elsewhere) is shown and waits for the technician; nothing is overwritten silently.

## Non-goals (this slice)

- iOS and web offline: they keep working online, as today. The design keeps them possible later (shared code), but only Android stores data on the device.
- Photos offline (conditions, rejections, extinguisher photos), the report and its PDF, offline search, offline dashboard and planning.
- Registry changes offline: creating, editing or transferring extinguishers and installations outside a visit stay online-only.
- Validation offline (coordinators work online).

## Anti-goals

- A visit recorded on site must never be lost or duplicated on the server, whatever happens to the connection or the app.
- No silent last-write-wins on registry data (requirements section 11).

## Constraints

- The app is Kotlin Multiplatform; the offline layer lives in `app/shared` so iOS can use it later.
- The server is the authority. A report can be numbered and closed only after the visit is fully on the server (section 11).
- Local data is encrypted (sections 11 and 18).

## Approaches

| | What | Trade-off |
|---|---|---|
| **SQLDelight (chosen)** | One typed SQL schema in common code; Android driver now, native driver for iOS later | Shared with iOS; typed queries; one more build plugin |
| Room | Android's standard database | Mature, but Android-only: iOS offline would need a second layer |
| Cached JSON files | Store responses as files | Simplest start, but poor for queues, partial updates and search |

Chosen by the client on 2026-11-25: SQLDelight.

## Design

### Local database (SQLDelight, encrypted)

Tables (`Offline.sq`); payloads are the API's JSON, stored as text:
- `package_meta` (one row: `downloaded_at`, `workshops`, `rejection_reasons`) and `package_installation` (`installation_id`, `payload`: the preparation, the extinguishers with their previous values, and the visit in progress, if any): the downloaded package, replaced as a whole on each download.
- `local_visit` (`id`, `installation_id`, `payload`, `opened_by`): visits worked on this device, each as the visit JSON with the client IDs and, per extinguisher, its record and `version` (the server's version the device's next save is based on). `opened_by` is the technician whose changes the visit holds; the sync sends them only while that technician is signed in.
- `outbox`: the changes waiting to be sent, in order: `seq`, `visit_id`, `kind` (open, save record, add extinguisher, submit), `method`, `path`, `body` (JSON), `if_match`, `attempts`, `last_error`, `conflict`, `created_at`.
- `sync_log`: what was sent and when (the latest 200), for the "Sincronização" screen.

Encryption: on Android, SQLCipher through SQLDelight's Android driver; the database key is generated once and kept in the Android Keystore. iOS later: SQLCipher linked into the native driver, with the key in the Keychain (to confirm when iOS offline starts).

### Offline-first visit repository (Android)

- `VisitsRepository` gets an offline implementation for Android: reads come from the local database; writes go to the local database and the outbox in one transaction, then the screen updates at once. iOS and web keep `VisitsRepositoryImpl` (online). Chosen per platform in Koin.
- Visits and extinguishers added on site get client-generated UUIDs, so they can be referred to before the server knows them.
- What the server computes today (blockers, statuses) is computed on the device from the same rules; the rules move to `core` so the server and the app share them.

### Download ("Preparar para sair")

- From the home screen and the planning list: downloads the technician's installations for the month (their usual installations due or overdue), with extinguishers, previous values, workshops and rejection reasons. Shows the date of the last download.
- Downloaded data is refreshed on each download; it is kept until the next one.

### Sync

- A `SyncEngine` sends the outbox in order, one visit at a time, when the app has a connection: on start, when connectivity returns (Android `ConnectivityManager`), and periodically with WorkManager while changes are pending.
- Each request is safe to repeat (see Server changes). On success the row is removed and the local visit is replaced by the server's reply when nothing else is queued for it; on a network failure it stays and is retried with backoff; on a refusal it is marked failed with the reason.
- Conflicts: if the server says the visit is no longer in progress (submitted, validated) or was changed elsewhere, the outbox stops for that visit and the "Conflito" screen offers "Manter a minha versão" or "Ver a versão do servidor".

### Server changes

- `POST /installations/{id}/visits` accepts the client's `visitId`; opening twice with the same ID returns the same visit.
- Each visit write is safe to repeat on its own, instead of an `Idempotency-Key` header and table (decided in planning; same guarantee, no extra table): opening with the same `visitId` returns the same visit; a record save equal to the stored record is accepted with no change and no version bump; adding the same extinguisher ID again adds nothing; submitting a submitted visit with the same signatures is accepted.
- `POST /installations/{id}/visits` also accepts the device's `visitDate`, used when it is not after the server's Lisbon today.
- `POST /visits/{id}/extinguishers` accepts the client's extinguisher ID.
- `GET /technician/offline-package`: the download in one response.
- Version check: each record save sends the version it was based on; a mismatch returns `409 visit_changed`.

### Screens

From the "FireBook — Sincronização" canvas: the status in the header ("Sem ligação · 3 alterações guardadas no dispositivo"), "Por enviar", sync in progress, conflict, and sync failed. The visit screens drop "Tentar enviar agora" on Android, since saving is always local.

### Testing

- Shared rule tests (blockers, statuses) run against the same cases on the server and the app.
- Outbox and sync engine with a fake network: order, retries, idempotency, conflicts, app restart mid-sync.
- Server: idempotent opens and saves, version conflicts, the offline package.
- Manual: airplane mode on an Android emulator for a whole visit, then reconnect.

## Open questions for the client

1. Which installations the download includes: only the technician's usual ones due this month and overdue (proposal), or every installation planned for the month.
2. How long downloaded data may stay on a device before it must be refreshed (proposal: until the next download; warn after 7 days).

## Left to the builder

- The exact SQLDelight schema and migrations, the backoff timings, the WorkManager constraints, and how the rules move to `core`.
