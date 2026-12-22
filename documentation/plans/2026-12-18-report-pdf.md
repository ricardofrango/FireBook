# Maintenance Report PDF (MVP-012) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When a visit is validated, the server numbers it, freezes the report's data, draws the AL24 report as a PDF with PDFBox, keeps it in the bucket, and the apps open it from the visit, the installation and the extinguisher's history.

**Architecture:** A `reports` package on the server: numbering and a JSON snapshot saved in the same transaction as the validation; a deterministic `ReportRenderer` (PDFBox) that draws only from the snapshot; a `ReportFiles` service that stores the PDF and rebuilds it on first open when it is missing. DTOs in `core`, a `PdfOpener` per platform in the shared app, and three UI additions.

**Tech Stack:** Kotlin, Ktor, Exposed, Flyway, PostgreSQL (Testcontainers in tests), Apache PDFBox 3.x, Compose Multiplatform, Koin.

**Spec:** `documentation/specs/2026-12-18-report-pdf-design.md`

## Global Constraints

- PDF library: Apache PDFBox (Apache 2.0). No iText, no LibreOffice, no HTML-to-PDF.
- Landscape A4; font Inter (OFL) embedded from the app's `composeResources/font` files; black-and-white legible.
- **11 extinguishers per page**; each row followed by its "Localização" and "Observação" lines.
- Number format: `<prefix> <year>/<4-digit number>`, e.g. `PROV 2026/0001`. File name: `RIME_<prefix><year>-<number>_<customer number>_<yyyy-MM-dd>.pdf`, e.g. `RIME_PROV2026-0001_1042_2026-12-18.pdf`.
- One PDF: the full set as ORIGINAL, then the full set as CÓPIA, each with its own page numbering ("Pág. n/total").
- Non-official series: a light diagonal "PROVISÓRIO" on every page and the line "Numeração provisória: documento sem validade legal".
- Prod (`Environment.PROD`) refuses to start unless `REPORT_SERIES_OFFICIAL=true`.
- Validation never fails because rendering or storing the PDF failed; it does fail (and changes nothing) if numbering or the snapshot cannot be saved.
- A number is never reused or skipped; `unique (series, year, number)`.
- The renderer reads only the snapshot. PDF metadata (creation date, document ID) comes from the snapshot, never the clock.
- Technical lead's name and NIF from `REPORT_TECHNICAL_LEAD_NAME` / `REPORT_TECHNICAL_LEAD_NIF`; signature image from bucket key `company/technical-lead-signature.png` if present. None of these in the repo.
- Bucket key: `reports/<visit id>/v<version>/<file name>`; content type `application/pdf`.
- Every signed-in profile may read reports. Dates in the PDF as `dd/MM/yyyy`; copy in pt-PT.
- UI copy (pt-PT): "Relatório", "Emitido em <dd/MM/yyyy> por <nome>", "Provisório", "Abrir relatório", "A preparar o relatório…", "Relatórios", "Ver todos", "Ainda não há relatórios. O relatório é emitido quando a manutenção é validada.", "Relatório <número>".

## Review Focus

1. A visit with more than 11 extinguishers (12, 23): pages split at 11, header on each, "Pág. n/total" right for ORIGINAL and CÓPIA separately. → Task 4 test.
2. Optional values missing (no NIF, partial address, no powder batch, no coordinator signature, quick outcome instead of a result): the PDF renders with blank cells, never "null" or a crash. → Task 2 and Task 4 tests.
3. Portuguese text and long text: accents, "º", "ç", "—" render with Inter; a 300-character observation wraps and ends with "…" inside its lines. → Task 4 test.
4. Two validations at the same moment get two different consecutive numbers. → Task 1 test.
5. The PDF is missing in the bucket (failed upload, bucket down at validation): opening it rebuilds the same document; a bucket still down answers `503`, not `500`. → Task 5 tests.

---

### Task 1: Numbering, report table and series configuration

**Files:**
- Create: `server/src/main/resources/db/migration/V11__visit_reports.sql`
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/domain/Reports.kt`
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/data/PostgresReportRepository.kt`
- Modify: `server/src/main/kotlin/com/ricardofrango/firebook/config/ServerConfig.kt`, `server/src/main/resources/application.conf`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/data/PostgresReportRepositoryTest.kt`, `server/src/test/kotlin/com/ricardofrango/firebook/config/ServerConfigTest.kt`

**Interfaces:**
- Produces:
  - `data class ReportSeriesConfig(val code: String, val prefix: String, val yearly: Boolean, val official: Boolean)` on `ServerConfig.reportSeries`; defaults `PROV`, `PROV`, `true`, `false`; env `REPORT_SERIES`, `REPORT_SERIES_PREFIX`, `REPORT_SERIES_YEARLY`, `REPORT_SERIES_OFFICIAL`.
  - `data class TechnicalLeadConfig(val name: String?, val nif: String?)` on `ServerConfig.technicalLead`; env `REPORT_TECHNICAL_LEAD_NAME`, `REPORT_TECHNICAL_LEAD_NIF`.
  - `data class ReportNumber(val series: String, val year: Int, val number: Int, val display: String)`.
  - `data class VisitReport(val id: UUID, val visitId: UUID, val version: Int, val number: ReportNumber, val issuedAt: Instant, val issuedBy: UUID, val snapshotJson: String, val rendererVersion: Int, val fileKey: String?, val fileSize: Long?, val fileSha256: String?)`.
  - `interface ReportRepository { fun nextNumber(series: ReportSeriesConfig, year: Int): ReportNumber; fun insert(report: VisitReport); fun findByVisit(visitId: UUID): VisitReport?; fun findByInstallation(installationId: UUID): List<VisitReport>; fun recordFile(id: UUID, key: String, size: Long, sha256: String) }`. `nextNumber` must run inside the caller's transaction (it calls `transaction(database)`, which joins an outer one).

- [ ] **Step 1: Write failing tests**
  - `ServerConfigTest`: `reportSeries_defaultsToProvisional` (code `PROV`, official false); `reportSeries_readsEnvironment`; `prod_refusesANonOfficialSeries` (FIREBOOK_ENV=prod without `REPORT_SERIES_OFFICIAL=true` → `IllegalStateException` with message containing "REPORT_SERIES_OFFICIAL").
  - `PostgresReportRepositoryTest` (Testcontainers): `nextNumber_startsAtOneAndCounts` (1, 2, 3; display `PROV 2026/0001`); `nextNumber_restartsEachYear_whenYearly`; `nextNumber_neverRepeats_underConcurrentCalls` (20 threads, each in its own transaction → numbers 1..20, no duplicates); `nextNumber_isRolledBack_withItsTransaction` (take a number in a transaction that throws, then the next call gives the same number); `insert_rejectsASecondReportWithTheSameNumber`; `findByInstallation_newestFirst`.
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*ReportRepositoryTest' --tests '*ServerConfigTest'` → FAIL (types missing).
- [ ] **Step 3: Implement.** Migration as in the spec (section 2), plus `report_series` seeded by the server at start from config (`INSERT … ON CONFLICT DO NOTHING`). `nextNumber` uses `INSERT INTO report_counters … ON CONFLICT (series, year) DO UPDATE SET last_number = report_counters.last_number + 1 RETURNING last_number`; for a non-yearly series use `year = 0` and display without the year (`<prefix> <number>`).
- [ ] **Step 4: Run** the same command → PASS.
- [ ] **Step 5: Commit** `feat(server): report numbering and report table (MVP-012)`.

### Task 2: The report snapshot

**Files:**
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/domain/ReportSnapshot.kt`, `.../reports/domain/CompanyProfile.kt`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/domain/ReportSnapshotTest.kt`

**Interfaces:**
- Consumes: `VisitDetails` (`visits/domain/VisitUseCases.kt`), `ReportNumber`, `TechnicalLeadConfig`, `ReportSeriesConfig.official`.
- Produces:
  - `@Serializable data class ReportSnapshot(...)` holding only display-ready strings: `number`, `official`, `issuedAt` (ISO instant), `issueDate` (`dd/MM/yyyy`), `visitDate`, `company: CompanySnapshot`, `technicalLead: LeadSnapshot`, `customer: CustomerSnapshot(name, nif, number)`, `site: SiteSnapshot(name, address)`, `workshop: String` (address for fixed, "Oficina móvel <matrícula>" for mobile), `rows: List<ReportRow>`, `generalObservations: String`, `signatures: SignaturesSnapshot(technician, technicianName, coordinator?, coordinatorName?, customer, customerName)`, `templateCode: String`.
  - `ReportRow` has one `String` per grid column in the template's order (spec section 4), plus `location` and `observation`; checks as `S`/`N`/`N/A`; result `APV`/`REJ` or the quick outcome code.
  - `object CompanyProfile` with the company's public data from REQUIREMENTS decisions 1–3 and 6 (name "Alarmes 24 - Proteção e Incêndios, Lda.", NIF "519 150 112", head office, branch, telephones, ANEPC "3452651", "NP 4413:2019") and `TEMPLATE_CODE = "MOD. RIME rev.0"` (placeholder until the client sends it).
  - `fun reportSnapshot(details: VisitDetails, number: ReportNumber, official: Boolean, issuedAt: Instant, lead: TechnicalLeadConfig, coordinatorName: String?, technicianName: String): ReportSnapshot`
  - `fun ReportSnapshot.fileName(): String` (Global Constraints format).
- [ ] **Step 1: Write failing tests:** `snapshot_hasEveryColumn_inTemplateOrder` (a full record → exact `ReportRow`); `snapshot_blankCells_forMissingValues` (no NIF, no batch, no pressure → `""`, never `"null"`); `snapshot_quickOutcome_inResultCell`; `snapshot_mobileWorkshop_showsLicensePlate`; `snapshot_withoutCoordinator_hasNullCoordinator`; `snapshot_roundTripsThroughJson`; `fileName_followsTheRimePattern` (`RIME_PROV2026-0001_1042_2026-12-18.pdf`).
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*ReportSnapshotTest'` → FAIL.
- [ ] **Step 3: Implement.** Measures with a comma decimal (`6,0`), dates `dd/MM/yyyy`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(server): report snapshot from a validated visit`.

### Task 3: Issue the report in the validation transaction

**Files:**
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/domain/IssueReportUseCase.kt`
- Modify: `server/src/main/kotlin/com/ricardofrango/firebook/visits/domain/VisitUseCases.kt` (`ValidateVisitUseCase`), `server/src/main/kotlin/com/ricardofrango/firebook/Application.kt`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/ReportIssueTest.kt` (Testcontainers, through the routes)

**Interfaces:**
- Consumes: Task 1 `ReportRepository`, Task 2 `reportSnapshot`.
- Produces:
  - `fun interface Transactor { fun <T> inTransaction(block: () -> T): T }`, Postgres implementation `transaction(database) { block() }`.
  - `class IssueReportUseCase(reports, series, lead, users, clock) { operator fun invoke(details: VisitDetails, actorId: UUID): VisitReport }` (snapshot + number + insert; no PDF).
  - `ValidateVisitUseCase` gains `transactor: Transactor`, `issueReport: IssueReportUseCase`, and an `afterValidation: (VisitReport) -> Unit` hook (default no-op; Task 5 plugs rendering in). It runs the existing registry updates, the status change and `issueReport` inside `transactor.inTransaction`, then calls `afterValidation` outside it, catching and logging any exception.
- [ ] **Step 1: Write failing tests:** `validating_issuesAReportWithTheNextNumber`; `validating_twoVisits_givesConsecutiveNumbers`; `validation_isUndone_whenTheReportCannotBeSaved` (repository that throws on insert → visit still `SUBMITTED`, registry unchanged, `500`); `validation_succeeds_whenAfterValidationThrows`; `report_isUnchanged_afterTheCustomerChanges` (validate, rename the customer, snapshot still has the old name).
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*ReportIssueTest'` → FAIL.
- [ ] **Step 3: Implement** and wire in `Application.kt`.
- [ ] **Step 4: Run** the new tests and `--tests '*VisitsRoutesTest'` → PASS.
- [ ] **Step 5: Commit** `feat(server): number and freeze the report when a visit is validated`.

### Task 4: The PDF renderer

**Files:**
- Modify: `gradle/libs.versions.toml` (`pdfbox = "3.0.x"` latest 3.0 release), `server/build.gradle.kts` (`implementation(libs.pdfbox)`; a `renderSampleReport` task writing `server/build/reports/sample-report.pdf`)
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/pdf/ReportRenderer.kt`, `.../reports/pdf/PdfText.kt` (text fitting and wrapping), `.../reports/pdf/SignatureDrawing.kt`
- Create: `server/src/main/resources/report/fonts/` (copies of `inter_regular.ttf`, `inter_bold.ttf`), `server/src/main/resources/report/logo.png` (placeholder until the client's files)
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/pdf/ReportRendererTest.kt`, `.../SignatureDrawingTest.kt`, `.../PdfTextTest.kt`

**Interfaces:**
- Consumes: `ReportSnapshot`.
- Produces: `class ReportRenderer(val version: Int = 1) { fun render(snapshot: ReportSnapshot, leadSignature: ByteArray?): ByteArray }`; `fun signatureStrokes(path: String): List<List<Pair<Float, Float>>>` (parses `M x y` / `L x y`, same rules as the app's `SignaturePad`); `fun wrap(text: String, font: PDFont, size: Float, width: Float, maxLines: Int): List<String>` (last line ends with "…" when cut).
- Layout follows spec section 4. Page 1 is the "Termo de Responsabilidade"; then the equipment pages.
- The Termo's text, verbatim from the client's template, with `{…}` filled from the snapshot (keep it in `server/src/main/resources/report/termo.txt`):

```text
Termo de Responsabilidade
(Técnico responsável da entidade prestadora de serviços de manutenção de equipamentos e sistemas de SCIE)

Identificação do edifício/recinto: {site.name}
Morada do edifício/recinto: {site.address}
Identificação do cliente: {customer.name}
Contribuinte: {customer.nif}

Eu {lead.name}, contribuinte n.º {lead.nif}, com reconhecimento da capacidade técnica pela ANEPC, no âmbito da Portaria n.º 773/2009, de 21, de julho, na sua redação atual, declaro que, ao serviço da empresa {company.name}, contribuinte nº {company.nif}, com sede na {company.headOffice}, registada na ANEPC sob o nº {company.anepc}, no âmbito da Portaria nº 773/2009, de 21 de julho. foi concluída no dia {visitDate} no edifício acima referido a manutenção aos seguintes equipamentos:

Meios de 1ª Intervenção (Extintores);
Mais informa que toda a manutenção foi efetuada de forma a dar cumprimento às notas e normas técnicas aplicáveis, assim como o disposto no Decreto-Lei 220/2008 de 12 de novembro, atualizado e republicado na Lei n.º 123/2019 de 18 de outubro e a portaria 1532/2008 de 29 de dezembro, atualizada na Portaria 135/2020 de 02 de junho.
Deste termo de responsabilidade faz parte integrante a lista dos equipamentos objeto das ações de manutenção referidas, nomeadamente sistema de deteção de incêndio.

Castelo Branco, {issueDate}

O responsável técnico
```

  The template's last sentence ends "nomeadamente sistema de deteção de incêndio" although the report covers extinguishers; keep it verbatim and list it for the client to confirm.
- [ ] **Step 1: Write failing tests** (read the output with `PDFTextStripper`):
  - `render_pageCount` — 1, 11, 12, 23 rows → `2*(1+1)`, `2*(1+1)`, `2*(1+2)`, `2*(1+3)` pages.
  - `render_marksOriginalThenCopy_withOwnPageNumbers` — page 2 text has "ORIGINAL" and "Pág. 1/2"; the first CÓPIA equipment page has "CÓPIA" and "Pág. 1/2".
  - `render_headerOnEveryEquipmentPage` — the number and customer name on each.
  - `render_provisionalMark_onlyWhenNotOfficial`.
  - `render_isDeterministic` — two renders of the same snapshot are byte-identical.
  - `render_blankCells_neverNull` — no "null" in the text for a snapshot with empty fields.
  - `render_portugueseCharacters` — "Conceição, nº 3 — 2.º" appears as given.
  - `wrap_cutsWithEllipsis`; `signatureStrokes_parsesMoveAndLine`; `signatureStrokes_ignoresGarbage` (empty or malformed path → no strokes, no exception).
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*reports.pdf*'` → FAIL.
- [ ] **Step 3: Implement.** Fixed `PDDocumentInformation` dates from `snapshot.issuedAt`, a fixed document ID derived from the number; signatures scaled from 600×200 into their cell; lead signature image drawn if present, else a blank line.
- [ ] **Step 4: Run** → PASS; run `./gradlew :server:renderSampleReport` and look at the PDF next to the `.doc`.
- [ ] **Step 5: Commit** `feat(server): draw the maintenance report with PDFBox`.

### Task 5: Store the PDF and rebuild it when missing

**Files:**
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/domain/ReportFiles.kt`
- Modify: `Application.kt` (plug `ReportFiles::store` into `afterValidation`)
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/domain/ReportFilesTest.kt`

**Interfaces:**
- Consumes: `ReportRepository`, `ReportRenderer`, `FileStorage`.
- Produces: `class ReportFiles(reports, renderer, storage) { fun store(report: VisitReport): StoredFile; fun pdf(visitId: UUID): ReportPdf? }` with `data class ReportPdf(val fileName: String, val bytes: ByteArray)`. `store` renders, `put`s at the key from Global Constraints, then `recordFile` (size, SHA-256 hex). `pdf` returns the stored file, or calls `store` when `fileKey` is null or the bucket has no file. `StorageException` propagates.
- [ ] **Step 1: Write failing tests** (in-memory `FileStorage` fake and a real `PostgresReportRepository`): `store_putsThePdf_andRecordsKeySizeAndHash`; `pdf_returnsTheStoredFile`; `pdf_rebuildsAMissingFile_identically` (store, delete from storage, `pdf` → same SHA-256); `pdf_rebuildsWhenNothingWasStored`; `pdf_throwsStorageException_whenTheBucketIsDown`; `pdf_returnsNull_withoutAReport`.
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*ReportFilesTest'` → FAIL.
- [ ] **Step 3: Implement.** Read the lead signature from `company/technical-lead-signature.png` (null if absent or storage fails).
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(server): keep report PDFs in the bucket and rebuild missing ones`.

### Task 6: DTOs and routes

**Files:**
- Modify: `core/src/commonMain/kotlin/com/ricardofrango/firebook/visits/api/VisitsApi.kt`
- Create: `server/src/main/kotlin/com/ricardofrango/firebook/reports/routes/ReportsRoutes.kt`
- Modify: `server/src/main/kotlin/com/ricardofrango/firebook/visits/routes/VisitsRoutes.kt` (fill `report` and `reportNumber`), `Application.kt`
- Test: `server/src/test/kotlin/com/ricardofrango/firebook/reports/routes/ReportsRoutesTest.kt`

**Interfaces:**
- Produces (core, `@Serializable`):
  - `data class ReportDto(val visitId: String, val number: String, val provisional: Boolean, val issuedAt: String, val issuedBy: UserRefDto, val visitDate: String, val fileName: String, val approved: Int, val rejected: Int)`.
  - `VisitResponse.report: ReportDto? = null`; `ExtinguisherHistoryItemDto.reportNumber: String? = null`.
  - `data class InstallationReportsResponse(val items: List<ReportDto>)`.
- Routes: `GET /visits/{id}/report` → `ReportDto` or `404`; `GET /visits/{id}/report/pdf` → bytes, `Content-Type: application/pdf`, `Content-Disposition: inline; filename="<file name>"`, `Cache-Control: private, no-store`; `503` with the existing storage error body on `StorageException`; `GET /installations/{id}/reports` → newest first. Every role.
- [ ] **Step 1: Write failing tests:** `report_appearsAfterValidation` (and `VisitResponse.report` set); `report_404_beforeValidation`; `pdf_hasPdfHeaders` (bytes start with `%PDF`); `pdf_503_whenStorageFails`; `installationReports_newestFirst`; `everyRole_canReadReports` (`MAINTENANCE_TECHNICIAN`, `COORDINATOR_TECHNICIAN`, `ADMINISTRATOR`, `ADMINISTRATIVE`); `history_carriesTheReportNumber`.
- [ ] **Step 2: Run** `./gradlew :server:test --tests '*ReportsRoutesTest'` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :server:test` (full) → PASS.
- [ ] **Step 5: Commit** `feat(server): report routes`.

### Task 7: Shared app data and the PDF opener

**Files:**
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/visits/domain/VisitsRepository.kt`, `VisitModels.kt`, `visits/data/VisitsRepositoryImpl.kt`
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/reports/PdfOpener.kt` (expect), `androidMain/.../reports/PdfOpener.android.kt`, `iosMain/.../reports/PdfOpener.ios.kt`, `webMain/.../reports/PdfOpener.web.kt`
- Modify: `app/androidApp/src/main/AndroidManifest.xml` (a `FileProvider` with `res/xml/report_paths.xml` for `cache/reports/`)
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/visits/data/VisitsRepositoryReportTest.kt`

**Interfaces:**
- Produces:
  - `data class Report(val visitId: String, val number: String, val provisional: Boolean, val issuedAt: String, val issuedByName: String, val visitDate: String, val fileName: String, val approved: Int, val rejected: Int)`; `Visit.report: Report?`; history items gain `reportNumber: String?`.
  - `VisitsRepository`: `suspend fun installationReports(installationId: String): LoadResult<List<Report>>`; `suspend fun reportPdf(visitId: String): LoadResult<ByteArray>`.
  - `interface PdfOpener { fun open(fileName: String, bytes: ByteArray) }`; `@Composable expect fun rememberPdfOpener(): PdfOpener`. Android: write to `cacheDir/reports/<file name>`, `ACTION_VIEW` via `FileProvider`, falling back to `ACTION_SEND` chooser when no viewer. iOS: write to a temp file and present `QLPreviewController`. Web: `Blob` + `URL.createObjectURL`, open in a new tab.
- [ ] **Step 1: Write failing tests** (MockEngine): `visit_mapsTheReport`; `installationReports_mapsTheList`; `reportPdf_returnsTheBytes`; `reportPdf_503_isAServerError`.
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest --tests '*VisitsRepositoryReportTest'` → FAIL.
- [ ] **Step 3: Implement** the repository and the three openers.
- [ ] **Step 4: Run** → PASS; `./gradlew :app:shared:compileKotlinWasmJs :app:shared:compileKotlinIosSimulatorArm64` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `feat(app): load reports and open PDFs on every platform`.

### Task 8: Report UI (after the Claude Design screens)

Prerequisite: the three Claude Design prompts in the spec have been run; follow the resulting screens. If they are not ready, build from the spec's description with the existing components and note the deviation.

**Files:**
- Modify: `presentation/visit/VisitReviewScreen.kt` (+ its view model and UI state), `presentation/installation/InstallationDetailsScreen.kt`, `InstallationDetailsViewModel.kt`, `InstallationDetailsUiState.kt`, `presentation/extinguisher/ExtinguisherDetailsScreen.kt`, `ExtinguisherDetailsUiState.kt`
- Create: `presentation/components/ReportCard.kt`, `presentation/installation/InstallationReports.kt`
- Modify: `app/shared/src/commonMain/composeResources/values/strings.xml` (Global Constraints copy)
- Test: view model tests next to the existing ones for these screens.

**Interfaces:**
- Consumes: Task 7 repository and `rememberPdfOpener()`.
- Produces: `sealed interface ReportOpenState { Idle; Opening; Failed(message) }` shared by the three places; `InstallationDetailsUiState.Content.reports: List<Report>` (first 5) and `allReports` route for "Ver todos".
- [ ] **Step 1: Write failing tests:** `validate_showsTheReportCard_withNumber`; `openReport_showsProgress_thenOpens`; `openReport_failure_offersRetry`; `installation_listsReports_newestFirst_max5`; `installation_withoutReports_showsEmptyText`; `history_itemWithReport_hasLink`.
- [ ] **Step 2: Run** `./gradlew :app:shared:testAndroidHostTest` → the new tests FAIL.
- [ ] **Step 3: Implement** the screens.
- [ ] **Step 4: Run** `./gradlew :app:shared:testAndroidHostTest :app:shared:compileKotlinWasmJs` → PASS. Run the app on the Fold 5 and in Chrome: validate a visit, open the report from the three places.
- [ ] **Step 5: Commit** `feat(app): show and open maintenance reports`.

### Task 9: Docs and stg configuration

**Files:**
- Modify: `documentation/TECHNICAL.md` (new "Maintenance reports" section: flow, tables, routes, env vars; environment table rows for `REPORT_*`), `documentation/ISSUES_TO_FIX.md` (MVP-012 status with the PR link and what is still open), `server/src/main/resources/application.conf` (comments for the new variables), `documentation/PROCESS_FLOWS.md` (validation → report step).
- [ ] **Step 1:** Write the docs.
- [ ] **Step 2:** Run the full check: `./gradlew :server:test :app:shared:testAndroidHostTest :app:shared:compileKotlinWasmJs` → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `docs: maintenance reports (MVP-012)`.
- [ ] **Step 4:** Tell the user which stg variables to set in Railway: `REPORT_TECHNICAL_LEAD_NAME`, `REPORT_TECHNICAL_LEAD_NIF` (the series defaults to `PROV`), and that MVP-012 stays In Progress until decisions 5, 7 and 9 and the client's files arrive.

---

## Addendum (2026-12-21): technician in charge and saved signatures

Spec: the spec's "Addendum (2026-12-21)" section. Same branch and PR.

### Task 11: Profile, NIF, saved signature (server and core)

**Files:** `core/.../auth/Role.kt` (+ `RoleTest`), the users API DTOs in `core/.../users/`, `server/src/main/resources/db/migration/V12__technician_in_charge_and_signatures.sql`, the users and auth routes/use cases/repositories in `server/`, every server role set that lists `COORDINATOR_TECHNICIAN` (`InstallationUseCases.TECHNICIAN_ROLES`, `CustomersRoutes`, `VisitsRoutes` VISIT/VALIDATION roles, `ExtinguishersRoutes`).
- `Role.TECHNICIAN_IN_CHARGE("technician_in_charge")`, everywhere the coordinator is allowed.
- V12: the users role CHECK accepts `technician_in_charge`; `users.nif TEXT`, `users.signature TEXT`; `maintenance_visits.technician_in_charge_id UUID REFERENCES users`, `maintenance_visits.coordinator_id UUID REFERENCES users`.
- User create/update carry `nif` (required for a technician in charge, check digit validated; reuse an existing NIF validator if there is one).
- `GET /me` adds `hasSignature` and `signature`; `PUT /me/signature {signature}` (validated like visit signatures); `GET /signers` → `{techniciansInCharge: [...], coordinators: [...]}` of active users with a saved signature (`id`, `name`, `signature`), every signed-in profile.
- Tests: role permissions for the new profile (validate a visit), NIF required/validated, save and read own signature, signers lists only active users of the profile with a signature.

### Task 12: Visits and report use the chosen signers (server)

**Files:** `core/.../visits/api/VisitsApi.kt` (`SubmitVisitRequest`, `VisitSignaturesDto`, `OfflinePackageResponse`), visits domain/data/routes, `OfflinePackageUseCase`, `reports/domain/*` (snapshot, IssueReportUseCase, ReportFiles), `reports/pdf/ReportRenderer.kt`, `config/ServerConfig.kt`, `application.conf`, `Application.kt`.
- Submit carries `technicianInChargeId?` and `coordinatorId?`; `signatures.technician` becomes optional and defaults to the technician's saved signature (`400` if neither). Each id must be an active user of that profile with a saved signature (`400 invalid_signer`). Offline replays (client ids) keep working.
- Offline package includes the signers.
- Snapshot at validation: technician in charge name, NIF, signature path (Termo); coordinator name and signature from the chosen coordinator, else the visit's old on-site values. Renderer draws the Termo signature from the path with `SignatureDrawing`.
- Remove `TechnicalLeadConfig`, its env vars, the company signature file, `signatureSha256` and the per-report copy (keep snapshots without the new fields decoding).
- Tests: submit with/without saved technician signature; invalid signer → 400; snapshot freezes signer data (change name/signature after validation → report unchanged); old visit with on-site coordinator signature still renders it; Termo shows the technician in charge's name and NIF.

### Task 13: App: profile, NIF, "A minha assinatura"

**Files:** app users/user form, role labels and strings (`role_technician_in_charge` = "Técnico responsável"), every app role set listing `COORDINATOR_TECHNICIAN` (`AppViewModel`, `HomeUiState`, `HomeViewModel`, `DueExtinguishersViewModel`), a new `presentation/signature/MySignatureScreen.kt` + view model + UI state, menu entry for every profile, auth repository for `/me` signature.
- The user form offers the new profile and a NIF field (required for technician in charge).
- "A minha assinatura": shows the saved signature or "Ainda não guardou a sua assinatura."; "Assinar" / "Assinar novamente" opens the full-screen pad; "Guardar".
- Tests: view model save/replace/error; user form NIF validation.

### Task 14: App: concluding a visit with saved signatures

**Files:** `presentation/visit/VisitConclude*`, the visits repository and offline store/outbox, offline package download and local storage of signers.
- Technician signature: the saved one is shown and used; the pad only if none.
- "Técnico responsável" and "Técnico coordenador": auto-chosen when one, a choice when several, a note when none ("Nenhum técnico responsável com assinatura guardada." / "Nenhum técnico coordenador com assinatura guardada."). The coordinator pad and name field are removed.
- Works offline from the package's signers; the outbox sends the ids.
- Tests: one signer auto-chosen; several → must choose; none → note and conclusion allowed; saved technician signature used; offline submit carries ids.

### Task 15: Docs

`documentation/TECHNICAL.md` (profiles, signers, `/me/signature`, `/signers`, V12, removed env vars), `REQUIREMENTS_EN.md` and `REQUIREMENTS_PT.md` (section 3 profiles: technician in charge with ANEPC; saved signatures), `ISSUES_TO_FIX.md` MVP-012 (open items: signature/name now from users), `PROCESS_FLOWS.md` (conclusion step), `application.conf`.

### Task 11b: Several profiles per user (server and core)

**Files:** `core/.../auth/Role.kt` and user/auth DTOs, `server/src/main/resources/db/migration/V13__user_roles.sql`, users repository/use cases/routes, `auth/security/JwtService.kt` and `auth/routes/RoleAuthorization.kt`, every server check that reads a single role, `GET /signers`.
- V13: `user_roles(user_id, role)` (PK both, CHECK on the role ids, FK users) filled from `users.role`; then drop `users.role` (or keep it unused only if dropping breaks something — say why).
- Token claim `roles` (array); a token with only `role` still authorises.
- DTOs: `roles: Set<Role>` plus `role` (first in enum order) for old apps; create/update accept `roles`, falling back to `role`.
- Authorization: allowed if any of the user's roles is allowed. Last-active-administrator rule uses "holds ADMINISTRATOR".
- NIF required when the roles include technician in charge.
- Tests: migration keeps every user's profile; user with {technician in charge, maintenance technician} can do both; old single-role token still works; old-style request with `role` only; cannot remove the last administrator profile; signers include a user holding both profiles in both lists.

### Task 16: "A minha conta" screen (app)

Decided by the user on 2026-12-21: an account screen replaces the avatar's pop-up menu and absorbs "A minha assinatura". Design: the user's Claude Design canvas "FireBook — A minha conta" (phone and wide layouts; 8 phone states, 2 wide states), copied for the implementer to the plan workspace.

**Files:** `presentation/account/` (new `AccountScreen.kt`, `AccountViewModel` reuse or new, `AccountUiState.kt`; `AccountMenu.kt` becomes the avatar button that opens the screen), `presentation/signature/` (folded into the account screen; the route may stay as a deep link or be removed), `presentation/theme/Theme.kt` (theme choice), `App.kt` (route), `strings.xml`.
- Sections, in order: header (avatar initials, name, email, NIF if any, profile chips, "Estes dados são alterados por um administrador."); "Assinatura" (preview / empty state, "Assinar" / "Assinar novamente", saving, error, offline); "Segurança" → "Alterar palavra-passe"; "Dados offline" (technician profiles only: last download, changes waiting with link to "Alterações pendentes", "Atualizar dados offline" with progress, offline note); "Aparência" (Sistema / Claro / Escuro, persisted on the device); "Sobre" (version, environment); "Terminar sessão" (keeps the existing pending-changes warning: "Enviar agora" / "Terminar sessão mesmo assim" / "Cancelar").
- Phone: single column with a back bar. Wide (web, tablet, unfolded foldable): two columns beside the navigation rail.
- Reuse existing view models/use cases for offline data (PrepareViewModel / SyncViewModel / PendingChanges) and logout (LogoutGuard); no new server API.
- Tests: view model states (signature saved/none/saving/error/offline; offline section only for technician profiles; theme choice persisted and applied; logout with pending changes shows the warning).
