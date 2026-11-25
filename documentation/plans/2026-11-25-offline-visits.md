# Offline maintenance visits on Android — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A technician carries out and submits a whole maintenance visit on Android with no connection, and it reaches the server exactly once when the connection returns.

**Architecture:** The visit rules move to `core`, shared by the server and the app. The server accepts IDs and dates made on the device, makes each visit write safe to repeat, checks versions with `If-Match`, and serves an offline package. The app gets an encrypted SQLDelight database, an offline-first `VisitsRepository` (Android only) that writes locally and queues each change in an outbox, and a sync engine that sends the outbox in order.

**Tech Stack:** Kotlin Multiplatform, SQLDelight 2 (Android driver, JDBC sqlite driver for host tests), SQLCipher for Android (`net.zetetic:sqlcipher-android`), Android Keystore, WorkManager, Ktor client (MockEngine in tests), Ktor server, Exposed, PostgreSQL, Flyway.

**Spec:** `documentation/specs/2026-11-25-offline-visits-design.md` (approved 2026-11-25, with the proposals for both open questions accepted).

## Global Constraints

- Only Android stores data on the device; iOS and web keep the online `VisitsRepositoryImpl` and behave exactly as today.
- Offline code lives in `app/shared` (commonMain), with only the database driver, the key store, connectivity and WorkManager in `androidMain`.
- The local database is encrypted with SQLCipher; its key is a random 32-byte value kept with the Android Keystore, never written in plain text.
- Library versions are pinned exactly in `gradle/libs.versions.toml` (no `+`, no ranges).
- Download scope: the technician's own installations (usual technician = the user) whose next maintenance is due this month or overdue; kept until the next download; a warning after 7 days.
- The server is the authority. Nothing on the device numbers or closes a report.
- Copy is pt-PT and comes from the "FireBook — Sincronização" canvas: "Sem ligação · %1$d alterações guardadas no dispositivo", "Tudo enviado", "Por enviar", "Enviar agora", "A enviar %1$d de %2$d…", "Esta manutenção foi alterada noutro dispositivo.", "Manter a minha versão", "Ver a versão do servidor", "Não foi possível enviar. Tente novamente.", "Tentar novamente".
- Branch `feature/offline-visits` from `develop`; one PR into `develop`. Commits end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Deviation from the spec, decided in planning:** instead of a generic `Idempotency-Key` table, each visit write is made safe to repeat on its own (same visit ID, same record, same extinguisher ID, same submission). Same guarantee, no extra table; the spec's "Server changes" section is updated in Task 10.

## Review Focus

1. **App killed after the server applied a change but before the outbox row was removed** → the resend succeeds and changes nothing (Task 2 test `resendingTheSameSave_isANoOp`, Task 7 test `resendAfterRestart_isAccepted`).
2. **A visit opened offline for an installation where someone else opened one online meanwhile** → a conflict for that visit, no second visit on the server (Task 2 test `openWithClientId_whenAnotherIsInProgress_conflicts`, Task 7 test `conflict_stopsOnlyThatVisit`).
3. **A visit opened offline on one day and sent the next** → it keeps the device's date (Task 2 test `open_keepsTheDateSentByTheDevice`).
4. **Starting a visit for an installation that was not downloaded, with no connection** → a clear "no connection" result, not a crash or an empty visit (Task 6 test `preparation_notDownloadedAndOffline_isNoConnection`).
5. **An extinguisher added offline whose serial number belongs to another installation** → that visit stops with the reason shown, and the other visits still send (Task 7 test `addedExtinguisherElsewhere_marksConflict_othersContinue`).

---

### Task 1: Visit rules shared in `core`

**Files:**
- Create: `core/src/commonMain/kotlin/com/ricardofrango/firebook/visits/VisitRules.kt`
- Create: `core/src/commonTest/kotlin/com/ricardofrango/firebook/visits/VisitRulesTest.kt`
- Modify: `server/src/main/kotlin/com/ricardofrango/firebook/visits/domain/Visit.kt` (`VisitRecord.status` and `blockers()` delegate to the core functions)

**Interfaces:**
- Produces: `fun extinguisherStatus(result: VisitResult?, outcome: QuickOutcome?, recordedAnything: Boolean): VisitExtinguisherStatus` and `fun recordBlockers(result: VisitResult?, outcome: QuickOutcome?, answeredChecks: Set<CheckCode>, conditions: Map<ConditionCode, CheckValue>, conditionsNote: String?, rejectionCount: Int): List<Pair<VisitBlockerKind, Int>>`. `recordedAnything` is true when anything other than the operations was recorded.

- [ ] **Step 1: Write the failing tests** `status_followsWhatWasRecorded` and `blockers_untilEverythingIsAnswered`, with the cases of the server's `VisitRecordTest` (empty → `PLANNED`; observations only → `VERIFIED`; `APPROVED`/`REJECTED`; each quick outcome; missing checks counted; `REJECTED` without reasons → `MISSING_REJECTION_REASON`; a non-conforming condition without a note → `MISSING_CONDITIONS_NOTE`; any outcome → no blockers).
- [ ] **Step 2: Run** `./gradlew :core:jvmTest --tests '*VisitRulesTest*'` → FAIL (unresolved references).
- [ ] **Step 3: Implement both functions** in `VisitRules.kt`, moving the logic from `VisitRecord`; make `VisitRecord.status` and `blockers()` call them.
- [ ] **Step 4: Run** `./gradlew :core:jvmTest --tests '*VisitRulesTest*' :server:test --tests '*VisitRecordTest*' --tests '*VisitsRoutesTest*'` → PASS.
- [ ] **Step 5: Commit** `refactor: visit rules shared in core`.

### Task 2: Server accepts device IDs and dates, repeats safely, checks versions

**Files:**
- Create: `server/src/main/resources/db/migration/V10__offline_visits.sql` (`ALTER TABLE visit_extinguishers ADD COLUMN version INT NOT NULL DEFAULT 0`)
- Modify: `core/.../visits/api/VisitsApi.kt` (`OpenVisitRequest` gains `visitId: String? = null`, `visitDate: String? = null`; `VisitExtinguisherDto` gains `version: Int = 0`), `core/.../auth/api/AuthApi.kt` (`ErrorCodes.VISIT_CHANGED = "visit_changed"`)
- Modify: `server/.../visits/domain/Visit.kt` (`VisitExtinguisher.version: Int`), `VisitUseCases.kt`, `data/PostgresVisitRepository.kt` (`saveRecord` and `correctRecord` add 1 to `version`), `routes/VisitsRoutes.kt`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/visits/routes/OfflineVisitsRoutesTest.kt`

**Interfaces:**
- Produces (HTTP):
  - `POST /installations/{id}/visits` with `visitId`: an existing visit with that ID on the same installation → `201` with it again; another visit in progress → `409 visit_in_progress`. With `visitDate` (ISO): used as the visit date when it is not after the server's Lisbon today, otherwise `400 invalid_request`.
  - `PUT /visits/{id}/extinguishers/{extinguisherId}` with header `If-Match: <version>`: if the stored record equals the body → `200` (no change, no version bump); else if the version differs → `409 visit_changed`; no header → as today.
  - `POST /visits/{id}/extinguishers?extinguisherId=<uuid>`: creates the extinguisher with that ID; the same ID again in the same visit → `200` with the visit.
  - `POST /visits/{id}/submit` on a visit already submitted with equal signatures → `200`; different signatures → `409 visit_not_in_progress` as today.
- Produces (Kotlin): `OpenVisitUseCase.invoke(actorId, installationId, workshopId, contactsConfirmed, charges, hydraulicTests, visitId: UUID? = null, visitDate: LocalDate? = null)`, `SaveVisitRecordUseCase.invoke(actorId, visitId, extinguisherId, record, expectedVersion: Int? = null)`, `VisitError.CHANGED` mapped to `409 visit_changed`.

- [ ] **Step 1: Write the failing tests:** `open_withClientId_twice_returnsTheSameVisit`, `openWithClientId_whenAnotherIsInProgress_conflicts`, `open_keepsTheDateSentByTheDevice` (send yesterday's Lisbon date → `visitDate` is yesterday), `open_withAFutureDate_isRefused`, `resendingTheSameSave_isANoOp` (same body with the old `If-Match` → `200`, version unchanged), `save_onAStaleVersion_conflicts` (`409 visit_changed`), `addExtinguisher_withClientId_twice_addsOnce`, `submit_twice_isAccepted`.
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*OfflineVisitsRoutesTest*'` → FAIL.
- [ ] **Step 3: Implement** the migration, the DTO fields, the use case parameters and the routes listed above. `CreateExtinguisherUseCase` gains an optional `id: UUID?`.
- [ ] **Step 4: Run** `./gradlew :server:test` → all PASS (existing visit tests unchanged).
- [ ] **Step 5: Commit** `feat: visit writes safe to repeat, with device IDs, dates and versions`.

### Task 3: Offline package on the server

**Files:**
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/visits/domain/OfflinePackageUseCase.kt`
- Modify: `core/.../visits/api/VisitsApi.kt`, `server/.../visits/routes/VisitsRoutes.kt`, `server/.../Application.kt`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/visits/routes/OfflinePackageRoutesTest.kt`

**Interfaces:**
- Consumes: `PlanningRepository.plannable()`, `MaintenanceSchedule.next(installation, today)`, `PrepareVisitUseCase`, `GetVisitUseCase`.
- Produces: `GET /technician/offline-package` (maintenance roles) → `OfflinePackageResponse(downloadedAt: String, installations: List<OfflineInstallationDto>, workshops: List<WorkshopDto>, rejectionReasons: List<RejectionReasonDto>)`, where `OfflineInstallationDto(preparation: VisitPreparationResponse, extinguishers: List<VisitExtinguisherDto>, visitInProgress: VisitResponse? = null)`. `extinguishers` are the active ones, each `status = PLANNED`, empty `record`, and `previous` from the last validated visit.

- [ ] **Step 1: Write the failing tests:** `package_hasTheTechniciansInstallationsDueOrOverdue` (own due → in; own scheduled next year → out; another technician's due → out), `package_extinguishersCarryThePreviousValues`, `package_includesTheVisitInProgress`, `package_isRefusedToAdministrativeStaff` (`403`).
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*OfflinePackageRoutesTest*'` → FAIL.
- [ ] **Step 3: Implement** `OfflinePackageUseCase.invoke(technicianId: UUID): OfflinePackage` (selection: `usualTechnicianId == technicianId` and next status `DUE` or `OVERDUE`) and the route.
- [ ] **Step 4: Run** `./gradlew :server:test` → all PASS.
- [ ] **Step 5: Commit** `feat: offline package for technicians`.

### Task 4: Encrypted SQLDelight database

**Files:**
- Modify: `gradle/libs.versions.toml` (SQLDelight plugin, `android-driver`, `sqlite-driver`; `net.zetetic:sqlcipher-android`; `androidx.sqlite:sqlite`; `androidx.work:work-runtime-ktx`), `app/shared/build.gradle.kts` (plugin; database `FireBookDatabase`, package `com.ricardofrango.firebook.offline.db`; `androidMain` gets the Android driver and SQLCipher; `androidHostTest` gets `sqlite-driver`)
- Create: `app/shared/src/commonMain/sqldelight/com/ricardofrango/firebook/offline/db/Offline.sq`
- Create: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/EncryptedDatabase.android.kt`, `DatabaseKey.android.kt`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflineDatabaseTest.kt`

**Interfaces:**
- Produces: tables `package_meta(id INTEGER PRIMARY KEY CHECK (id = 1), downloaded_at TEXT NOT NULL, workshops TEXT NOT NULL, rejection_reasons TEXT NOT NULL)`; `package_installation(installation_id TEXT PRIMARY KEY, payload TEXT NOT NULL)` (JSON of `OfflineInstallationDto`); `local_visit(id TEXT PRIMARY KEY, installation_id TEXT NOT NULL, payload TEXT NOT NULL)` (JSON of `VisitResponse`); `outbox(seq INTEGER PRIMARY KEY AUTOINCREMENT, visit_id TEXT NOT NULL, kind TEXT NOT NULL, method TEXT NOT NULL, path TEXT NOT NULL, body TEXT, if_match INTEGER, attempts INTEGER NOT NULL DEFAULT 0, last_error TEXT, conflict INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL)`; `sync_log(id INTEGER PRIMARY KEY AUTOINCREMENT, at TEXT NOT NULL, visit_id TEXT NOT NULL, kind TEXT NOT NULL, outcome TEXT NOT NULL, message TEXT)`. Named queries for each read and write the store in Task 5 needs.
- Produces: `fun createEncryptedDriver(context: Context): SqlDriver` (androidMain), `class DatabaseKey(context: Context) { fun get(): ByteArray }` (32 random bytes, stored wrapped by a Keystore AES key, like `KeystoreTokenStorage`).

- [ ] **Step 1: Write the failing test** `schema_creates_andOutboxKeepsInsertionOrder` (JDBC in-memory driver; insert three outbox rows; `pendingOutbox()` returns them by `seq`).
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*OfflineDatabaseTest*'` → FAIL.
- [ ] **Step 3: Implement** the Gradle setup, the schema and the Android driver and key.
- [ ] **Step 4: Run** the test → PASS; `./gradlew :app:shared:compileKotlinIosSimulatorArm64 :app:shared:compileKotlinWasmJs` → builds (the schema compiles for every target; only Android has a driver).
- [ ] **Step 5: Commit** `build: encrypted SQLDelight database for offline work`.

### Task 5: Offline store

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflineVisitStore.kt`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflineVisitStoreTest.kt`

**Interfaces:**
- Consumes: `FireBookDatabase` (Task 4), the DTOs of Tasks 2 and 3.
- Produces: `enum class ChangeKind { OPEN, SAVE_RECORD, ADD_EXTINGUISHER, SUBMIT }`; `data class OutboxChange(val kind: ChangeKind, val visitId: String, val method: String, val path: String, val body: String?, val ifMatch: Int?)`; `data class OutboxEntry(val seq: Long, val change: OutboxChange, val attempts: Int, val lastError: String?, val conflict: Boolean)`; `data class PackageInfo(val downloadedAt: Instant, val installationIds: Set<String>)`; and `class OfflineVisitStore(database: FireBookDatabase, json: Json)` with:
  `replacePackage(pkg: OfflinePackageResponse)`, `packageInfo(): PackageInfo?`, `packageInstallation(installationId: String): OfflineInstallationDto?`, `workshops(): List<WorkshopDto>`, `rejectionReasons(): List<RejectionReasonDto>`, `visit(id: String): VisitResponse?`, `visitInProgress(installationId: String): VisitResponse?`, `saveVisit(visit: VisitResponse)`, `saveAndEnqueue(visit: VisitResponse, change: OutboxChange)` (one transaction), `pending(): List<OutboxEntry>`, `pendingCount(): Flow<Int>`, `remove(seq: Long)`, `markFailed(seq: Long, error: String, conflict: Boolean)`, `dropVisitChanges(visitId: String)`, `log(visitId: String, kind: ChangeKind, outcome: String, message: String?)`.

- [ ] **Step 1: Write the failing tests:** `replacePackage_replacesTheEarlierOne` (installations of the old package are gone; local visits stay), `saveAndEnqueue_isAllOrNothing` (a failing enqueue leaves the visit unchanged), `pending_inOrder_andCountFollows`, `dropVisitChanges_leavesOtherVisits`.
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*OfflineVisitStoreTest*'` → FAIL.
- [ ] **Step 3: Implement** `OfflineVisitStore` over the named queries, storing payloads as JSON with the app's `Json`.
- [ ] **Step 4: Run** the test → PASS.
- [ ] **Step 5: Commit** `feat: offline visit store`.

### Task 6: Offline-first visits repository

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/OfflineVisitsRepository.kt`
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/visits/data/VisitsRepositoryImpl.kt` (make `VisitResponse.toDomain()`, `VisitPreparationResponse.toDomain()` and `VisitRecord.toDto()` `internal` so this repository reuses them)
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/OfflineVisitsRepositoryTest.kt`

**Interfaces:**
- Consumes: `OfflineVisitStore` (Task 5), `extinguisherStatus` and `recordBlockers` (Task 1), `VisitsRepository` (the online one).
- Produces: `class OfflineVisitsRepository(store: OfflineVisitStore, online: VisitsRepository, currentUser: () -> UserRef?, clock: Clock, newId: () -> String) : VisitsRepository` with:
  - `preparation`, `visit`, `visitInProgress`: from the store when the installation or visit is there; otherwise from `online`.
  - `open`: needs the installation in the package; builds the visit locally (client ID, Lisbon today via `CalendarDate.inPortugal`, technician = `currentUser()`, extinguishers from the package with their planned operations), saves it with an `OPEN` change whose body is `OpenVisitRequest(... visitId, visitDate)`.
  - `saveRecord`: updates the record, the extinguisher's status and the blockers with the core rules, adds 1 to the local version, enqueues `SAVE_RECORD` with `ifMatch` = the version before the change.
  - `addExtinguisher`: adds it locally with a client ID (`addedOnSite = true`) and enqueues `ADD_EXTINGUISHER` (path with `?extinguisherId=`); `moveExtinguisher` stays online-only.
  - `submit`: refuses with `INCOMPLETE` or `MISSING_SIGNATURE` as the server would; otherwise marks it submitted locally and enqueues `SUBMIT`.
  - `awaitingValidation`, `correctRecord`, `validate`, `extinguisherHistory`: delegate to `online`.

- [ ] **Step 1: Write the failing tests:** `open_offline_createsTheVisitAndOneChange` (visit date = the fake clock's Lisbon date, technician = current user), `save_updatesStatusAndBlockers_andEnqueuesWithIfMatch`, `submit_withBlockers_isRefusedLocally`, `submit_queuedAfterTheSaves`, `preparation_notDownloadedAndOffline_isNoConnection` (online fake returns `NoConnection`).
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*OfflineVisitsRepositoryTest*'` → FAIL.
- [ ] **Step 3: Implement** the repository.
- [ ] **Step 4: Run** the test and `./gradlew :app:shared:testAndroidHostTest` → all PASS.
- [ ] **Step 5: Commit** `feat: offline-first visits repository`.

### Task 7: Sync engine and Android triggers

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/SyncEngine.kt`
- Create: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/SyncScheduler.android.kt`, `SyncWorker.android.kt`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/SyncEngineTest.kt`

**Interfaces:**
- Consumes: `OfflineVisitStore`, the app's `HttpClient` (base URL and auth already configured).
- Produces: `sealed interface SyncState { data object Idle; data class Sending(val done: Int, val total: Int); data class Waiting(val pending: Int); data class Failed(val visitId: String, val message: String); data class Conflict(val visitId: String) }`; `class SyncEngine(store: OfflineVisitStore, client: HttpClient, json: Json)` with `val state: StateFlow<SyncState>`, `suspend fun syncOnce()`, `suspend fun keepMine(visitId: String)` (fetch the server's versions, rewrite `ifMatch` on that visit's rows, clear the conflict, send), `suspend fun useServer(visitId: String)` (drop the visit's rows, replace the local visit with the server's). `class SyncScheduler(context: Context, engine: SyncEngine)` with `fun start()`: a `ConnectivityManager` callback calls `syncOnce()` when the network comes back, and a periodic WorkManager job (15 minutes, `NetworkType.CONNECTED`) runs while `pendingCount() > 0`.
- Behaviour: rows go in `seq` order; one visit's rows stop at its first failure or conflict, other visits go on; `2xx` → `remove`, log, and when no rows remain for the visit, save the returned `VisitResponse` locally; `409` with `visit_changed`, `visit_in_progress`, `visit_not_in_progress` or `extinguisher_in_other_installation` → `markFailed(conflict = true)` → `Conflict`; other `4xx` → `markFailed(conflict = false)` → `Failed`; network error → stop, keep rows, `Waiting`.

- [ ] **Step 1: Write the failing tests** (Ktor `MockEngine`): `sendsInOrder_andEmptiesTheOutbox`, `resendAfterRestart_isAccepted` (first call times out after the server applied it; the resend gets `200`; outbox empty), `networkFailure_keepsTheRows`, `conflict_stopsOnlyThatVisit`, `addedExtinguisherElsewhere_marksConflict_othersContinue`, `keepMine_resendsWithTheServerVersion`, `useServer_dropsTheLocalChanges`.
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*SyncEngineTest*'` → FAIL.
- [ ] **Step 3: Implement** `SyncEngine`, then the Android scheduler and worker.
- [ ] **Step 4: Run** the test → PASS; `./gradlew :app:androidApp:assembleDebug` → builds.
- [ ] **Step 5: Commit** `feat: sync engine with Android triggers`.

### Task 8: "Preparar para sair"

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/offline/DownloadOfflinePackageUseCase.kt`, `.../presentation/offline/PrepareViewModel.kt`, `PrepareCard.kt`
- Modify: `.../presentation/home/HomeScreen.kt` (the card under the dashboard, Android only), `composeResources/values/strings.xml`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/PrepareViewModelTest.kt`

**Interfaces:**
- Consumes: `OfflineVisitStore.replacePackage`, `packageInfo`; `GET /technician/offline-package` (Task 3).
- Produces: `class DownloadOfflinePackageUseCase(client: HttpClient, store: OfflineVisitStore)` with `suspend operator fun invoke(): DownloadResult` (`Done(installations: Int)`, `NoConnection`, `Failed`); `class PrepareViewModel(download: DownloadOfflinePackageUseCase, store: OfflineVisitStore, clock: Clock)` with `state: StateFlow<PrepareUiState>` (`lastDownloadedAt: Instant?`, `installations: Int`, `stale: Boolean` = older than 7 days, `working`, `error`).
- Copy: button "Preparar para sair"; "Última preparação: %1$s às %2$s · %3$d instalações"; "Ainda não preparou os dados para trabalhar sem ligação."; warning "Dados preparados há mais de 7 dias. Prepare de novo antes de sair."; error "Não foi possível preparar os dados. Verifique a ligação." (not on the canvas; see the hand-off note).

- [ ] **Step 1: Write the failing tests:** `prepare_storesThePackage_andShowsTheDate`, `prepare_withoutConnection_keepsTheOldPackage_andSaysSo`, `stale_after7Days` (fake clock 7 days + 1 minute later → `stale = true`; 6 days → `false`).
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*PrepareViewModelTest*'` → FAIL.
- [ ] **Step 3: Implement** the use case, the view model and the card.
- [ ] **Step 4: Run** the test → PASS.
- [ ] **Step 5: Commit** `feat: prepare data before leaving`.

### Task 9: Sync screens

**Files:**
- Create: `.../presentation/offline/SyncViewModel.kt`, `SyncStatusChip.kt`, `PendingChangesScreen.kt`, `ConflictScreen.kt`
- Modify: `.../App.kt` (route `SyncRoute`, serial name `sincronizacao`; the chip in the home and visit top bars, Android only), `.../presentation/visit/VisitRecordScreen.kt` (no "Tentar enviar agora" when offline mode is on), `composeResources/values/strings.xml`
- Test: `app/shared/src/androidHostTest/kotlin/com/ricardofrango/firebook/offline/SyncViewModelTest.kt`

**Interfaces:**
- Consumes: `SyncEngine.state`, `keepMine`, `useServer`, `syncOnce` (Task 7); `OfflineVisitStore.pending`, `pendingCount` (Task 5).
- Produces: `class SyncViewModel(engine: SyncEngine, store: OfflineVisitStore)` with `state: StateFlow<SyncUiState>` (`pending: List<OutboxEntry>`, `sync: SyncState`, `online: Boolean`), `fun sendNow()`, `fun keepMine(visitId: String)`, `fun useServer(visitId: String)`.
- Screens follow the canvas "FireBook — Sincronização" artboards 1 to 5, with the copy in Global Constraints.

- [ ] **Step 1: Write the failing tests:** `pendingCount_drivesTheHeaderText`, `sendNow_runsSync`, `conflict_offersBothChoices_andKeepMineCallsTheEngine`.
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*SyncViewModelTest*'` → FAIL.
- [ ] **Step 3: Implement** the view model and the screens.
- [ ] **Step 4: Run** the test → PASS.
- [ ] **Step 5: Commit** `feat: sync status, pending changes and conflicts`.

### Task 10: Wiring, docs, and an airplane-mode run

**Files:**
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/di/Koin.kt` (`initKoin(config, tokenStorage, extraModules: List<Module> = emptyList())`), `app/androidApp/src/main/kotlin/com/ricardofrango/firebook/FireBookApplication.kt` (passes `offlineModule(this)`)
- Create: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/offline/OfflineModule.android.kt` (`fun offlineModule(context: Context): Module`: driver, `FireBookDatabase`, store, engine, scheduler started, and `VisitsRepository` bound to `OfflineVisitsRepository` over the online one)
- Modify: `documentation/TECHNICAL.md` ("Offline & Sync Architecture" rewritten to what was built), `documentation/PROCESS_FLOWS.md` ("Offline Sync Flow"), `documentation/ISSUES_TO_FIX.md` (new item MVP-011 Offline visits on Android, In Review; HIGH-003 closed as superseded), `documentation/specs/2026-11-25-offline-visits-design.md` (server section: idempotency per operation)

- [ ] **Step 1: Wire** Koin as above; iOS and web call `initKoin` unchanged.
- [ ] **Step 2: Run** `./gradlew :server:test :app:shared:testAndroidHostTest :app:shared:compileKotlinIosSimulatorArm64 :app:shared:compileKotlinWasmJs :app:androidApp:assembleDebug` → all PASS and build.
- [ ] **Step 3: Manual run** on an Android emulator against a local server: prepare; airplane mode on; open a visit, record every extinguisher (one APV, one REJ, one quick outcome, one added on site), sign and submit; the header shows the pending count; airplane mode off; the outbox empties; the server shows the visit submitted once, with the device's date. Then repeat with the app force-stopped while sending.
- [ ] **Step 4: Update the docs** listed above.
- [ ] **Step 5: Commit** `feat: offline visits on Android` and open the PR into `develop`.
