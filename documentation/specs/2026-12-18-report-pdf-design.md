# Maintenance report PDF (MVP-012) — Design

**Date:** 2026-12-18
**Status:** Approved by the user (2026-12-18): option A, PDFBox.
**Ticket:** MVP-012 in `documentation/ISSUES_TO_FIX.md`.
**Requirements:** REQUIREMENTS section 8 (the report), 15.3 (PDF on the server), 20 Phase 1 ("Validation and PDF according to template"), 21 decisions 1–7 and 9.
**Template:** the client's `Relatório Extintores tipo AL24.doc` (not in the repo; the user has it).

## Why

The maintenance report is the document the company hands to its customer and keeps for the authorities: it proves the extinguishers were maintained under NP 4413:2019 by an ANEPC-registered company. Today a visit is carried out, submitted and validated in the app, but no report comes out of it. Without the report, the app cannot replace the paper process, which makes this the main Phase 1 item still missing.

## Goals

- When a coordinator or administrator validates a visit, the server produces the report as a PDF that follows the AL24 template.
- The report gets its number at validation, unique and sequential per series, never reused (8.5).
- The PDF and the data it was built from are kept, so the same report can always be produced again, byte for byte the same content (8.5).
- Any signed-in profile can open a visit's report on Android, iOS and the web, from three places (agreed with the user):
  1. the validated visit (after "Validar manutenção", and when opening a validated visit);
  2. the installation's page, in a new "Relatórios" list, newest first;
  3. the extinguisher's "Histórico", on each validated visit.

## Non-goals (this design)

- **Sending by email.** Waits for the email provider (decision 9). The design keeps room for it (see Later).
- **Reissue and correction versions.** A validated visit cannot be corrected today (decision 27), so there is nothing to version yet. The data model allows versions so they can be added without a migration of existing reports.
- **An administrator screen for company data, series and PDF models** (REQUIREMENTS 3.1). The company data is fixed configuration for now.
- **A report preview on the technician's device** (REQUIREMENTS 3.3). Separate item if wanted.
- **The consent form** (FEAT-004). A separate document; not part of the report.
- **Offline access to reports.** Reports are opened online; the offline package is not changed.

## Anti-goals (fails even if it "works")

- A report whose content changes after it was issued (for example because the customer's address or an extinguisher's data changed later).
- Two reports with the same number, or a gap caused by a failed upload being renumbered.
- A validation that fails because the PDF could not be built or the bucket was down. Validation is the business act; the PDF must follow it, not block it.
- Personal data of the technical lead (tax number, scanned signature) committed to the public repository.

## Constraints

- The repo is public on GitHub. Anything personal (the technical lead's NIF and signature) lives outside it.
- Stg runs serverless on Railway (TECH-005): no background workers or timers; work happens inside requests.
- The bucket is private; files are served through the server to signed-in users (same as photos, `FileStorage`).
- Signatures are stored as SVG path data in a 600×200 box, made only of `M x y` and `L x y` commands (`SignaturePad`).
- Dates and text are Portuguese (pt-PT); dates as `dd/MM/yyyy`.

## Approaches considered

| | Approach | Trade-off |
|---|---|---|
| **A (chosen)** | Draw the PDF directly with **Apache PDFBox** (Apache 2.0) | Exact, stable layout; signatures drawn as vectors from the stored path data; small dependency. Changing the layout means changing Kotlin code; text wrapping in cells needs a small helper. |
| B | HTML page converted with OpenHTMLtoPDF (LGPL 2.1) | Easier to restyle with CSS, but a community fork with irregular releases; fixed rows per page and repeated headers depend on its print-CSS support; signatures need an SVG module. |
| C | Fill the Word template and convert with LibreOffice (MPL 2.0) | Reuses the `.doc`, but adds several hundred MB and slow starts to the server container (against TECH-005), and repeating rows across pages in Word is fragile. |

The user chose A (2026-12-18): the report is a legal document, so being exact and stable matters more than being quick to restyle. All three are free; iText was excluded (AGPL or a paid licence).

## Design

### 1. When a report is made

`ValidateVisitUseCase` already moves a visit to `VALIDATED`. After it succeeds:

1. **Number and snapshot (in the same database transaction as the validation).** Today `ValidateVisitUseCase` writes through several repositories, each in its own transaction; the builder wraps the validation, the counter and the report row in one transaction, so a visit is never validated without a number, and a number is never taken for a visit that did not validate. The server takes the next number of the series and saves a `visit_reports` row with the number and a **snapshot**: a JSON document with every value printed on the report (company, customer, installation, workshop, visit date, each extinguisher's row, signatures, names, the legend's codes). From this point the report's content is frozen.
2. **Render and store (after the transaction).** The server builds the PDF from the snapshot (never from live tables) and puts it in the bucket. On success it records the file's key, size and SHA-256 in the row.
3. **If rendering or storing fails**, validation still answers success; the row keeps no file key. The first request that opens the report builds it again from the snapshot and stores it (lazy repair). Because the snapshot and the renderer are deterministic, the result is the same document.

Two requests repairing the same report at once write the same file to the same key, which is harmless. The PDF's metadata (creation date, document ID) is set from the snapshot, not the clock, so a repaired file has the same content.

The number is never given back: a failed render does not free it, and no other visit can get it.

### 2. Data

Migration `V11__visit_reports.sql`:

- `report_series(code text primary key, prefix text not null, yearly boolean not null, official boolean not null)`.
- `report_counters(series text references report_series, year int, last_number int not null, primary key (series, year))`. The next number is taken with `INSERT ... ON CONFLICT DO UPDATE SET last_number = last_number + 1 RETURNING last_number`, inside the same transaction as the report row, so two validations at once never get the same number.
- `visit_reports(id uuid pk, visit_id uuid references visits not null, version int not null default 1, series text, year int, number int, display_number text not null, issued_at timestamptz not null, issued_by uuid not null, snapshot jsonb not null, renderer_version int not null, file_key text, file_size bigint, file_sha256 text, unique (visit_id, version), unique (series, year, number))`.

`renderer_version` is stored so a later layout change can still reproduce old reports with the old layout if ever needed (for now there is one version; old reports are kept as stored files).

### 3. Numbering until the client decides (decision 5)

The series is configuration (`REPORT_SERIES`, `REPORT_SERIES_PREFIX`, `REPORT_SERIES_YEARLY`, `REPORT_SERIES_OFFICIAL`):

- **Stg (now):** series `PROV`, not official. The number reads like `PROV 2026/0001`, and every page carries a light diagonal "PROVISÓRIO" mark and the line "Numeração provisória: documento sem validade legal".
- **Prod:** the server refuses to start if `REPORT_SERIES_OFFICIAL` is not `true` (prod never issues provisional reports). Once the client answers decision 5, the official series is configured, and ATCUD is added to the header if required.

The display format (`<prefix> <year>/<4-digit number>`) is my call until decision 5; the file name follows 8.1: `RIME_<display number without spaces or slashes>_<customer number>_<yyyy-MM-dd>.pdf`.

### 4. The document (following the AL24 template)

Landscape A4, Inter embedded (OFL, same font as the apps), black and white friendly.

**Page 1: Termo de Responsabilidade** (8.4.1). The template's text with the blanks filled from the snapshot:
- building/site (installation name and building), its address, the customer's name and NIF;
- the technical lead's name and NIF, the company's name, NIF, head office and ANEPC registration;
- "foi concluída no dia <visit date>";
- "Castelo Branco, <issue date>";
- the technical lead's signature image, when configured (see 6); otherwise a blank line to sign.

**Equipment pages** (8.2–8.4). Header on every page:
- the company logo and banners (8.2), the title "RELATÓRIO DE MANUTENÇÃO DE EXTINTORES (segundo o NP 4413:2019)" (removed on 2026-12-21 at the user's request: the client's template has no title);
- ORIGINAL or CÓPIA, the report number (and ATCUD when decided), page *n*/*total*;
- customer name, NIPC, customer number, intervention address, intervention date, ANEPC number.

Grid: **11 extinguishers per page** (as the template; the requirements said 12, to confirm with the client), each with its two lines "Localização" and "Observação" under the row. Columns in the template's order:
Nº identificação, Nº cadastro, Data de fabrico, Nº série, Marca, Tipo, Cap. kg, Última P. hidráulica, Último carregamento, Lote pó químico, Estado, Pres. ench. (bar), CV, MD, PQ, VM, TP, SU, IF, BA, ES, SE, TC, CE, ME, Peso final (kg), Peças subst., Operação efetuada, Resultado final.

Values: checks as `S`, `N` or `N/A`; result as `APV` or `REJ`; quick outcomes (for example "retirado para oficina") in the result cell as a short code with the legend; long text wraps inside its cell and is cut with "…" only past the cell's lines (the full text is in the snapshot).

Footer on every page: the full legend of codes (including `SE`, decision 4), the general "Observações", the workshop (fixed: its address; mobile: its license plate; decision 6), the template code and revision (from the client), and the three signatures with names: Cliente, Técnico de Manutenção, Técnico Coordenador de Manutenção (the coordinator's may be empty, decision 26).

**ORIGINAL and CÓPIA** (decision 7, open): one PDF holding the full set twice, first ORIGINAL then CÓPIA, each with its own page numbering. If the client prefers two files, only the storage step changes.

Signatures are drawn as vector lines from the `M`/`L` path data, scaled from the 600×200 box into the signature cell.

### 5. Storage and access

- Bucket key: `reports/<visit id>/v<version>/<file name>.pdf`; content type `application/pdf`.
- Routes (every signed-in profile reads, as visits):
  - `GET /visits/{id}/report` → the report's metadata (`ReportDto`: number, issued at, issued by, file name, provisional flag), `404` if the visit has none.
  - `GET /visits/{id}/report/pdf` → the PDF bytes, `Content-Disposition: inline; filename="..."`. Builds and stores it first if the file is missing (lazy repair). `Cache-Control: private, no-store`.
  - `GET /installations/{id}/reports` → the installation's reports, newest first (for the "Relatórios" list).
- `VisitResponse` gains `report: ReportDto?` and the extinguisher history entries gain the visit's report number, so the apps can show "Relatório" without another call.

### 6. Company data and the technical lead

- **Company data** (public information already on the company's banners): a `CompanyProfile` in the server code (name, NIF, addresses, telephones, ANEPC, NP 4413:2019, template code and revision). Logos and banners as images in `server/src/main/resources/report/`, once the client sends good-quality files.
- **Technical lead** (personal data, kept out of the repo): `REPORT_TECHNICAL_LEAD_NAME` and `REPORT_TECHNICAL_LEAD_NIF` as environment variables; the scanned signature, if the client agrees, as a PNG in the bucket at `company/technical-lead-signature.png`, uploaded once by hand. Without it, page 1 shows a blank signature line.
- The snapshot copies these values at issue time, so a later change of technical lead does not change old reports.

### 7. Apps (Android, iOS, web)

- **Opening a PDF:** the shared code downloads the bytes with the signed-in client (`VisitsRepository.reportPdf(visitId)`), and a platform `PdfOpener` shows it:
  - Android: saves to the app's cache and opens it with the system PDF viewer through a `FileProvider` (`ACTION_VIEW`); if none is installed, offers to share.
  - iOS: Quick Look (`QLPreviewController`), which also offers share and print.
  - Web: a `blob:` URL opened in a new tab (the browser's PDF viewer), with the file name for download.
- **The validated visit** (`VisitReviewScreen` after validating, and any validated visit): a "Relatório" card with the number, "Emitido em <date> por <name>", the "Provisório" chip when not official, and "Abrir relatório".
- **The installation's page** (`InstallationScreen`): a "Relatórios" section: number, visit date, result summary (APV/REJ counts), opening the PDF on tap. Empty state: "Ainda não há relatórios".
- **The extinguisher's "Histórico"**: each validated visit shows its report number as a link that opens the PDF.
- Loading shows progress in the button; errors use the existing patterns (no connection, server error with "Tentar novamente").
- The new screens and states are designed in Claude Design first (prompts below).

### 8. Tests

- **Server, unit:** snapshot from a visit (every column, quick outcomes, missing optional values, coordinator signature absent); pagination (1, 11, 12, 23 extinguishers → pages and totals); file name; signature path scaling; provisional mark present only when not official; prod config refuses a non-official series.
- **Server, rendering:** render a fixed snapshot and check the PDF with PDFBox's text extraction (number, page count, ORIGINAL/CÓPIA, key values on the right pages). A golden PNG of page 1 and 2 is produced by a Gradle task for visual review, not compared pixel by pixel.
- **Server, database (Testcontainers):** numbering under concurrent validations (no duplicates, no gaps from rollbacks of the counter), report row saved with validation, lazy repair when the file is missing, report unchanged after the customer's data changes.
- **Routes:** metadata, PDF bytes and headers, 404 without a report, every profile can read.
- **Apps:** repository and view models (report card states, installation list, history link); `PdfOpener` per platform checked by hand on the Fold 5, an iPhone simulator and Chrome.
- **Manual:** compare the PDF with the `.doc` template page by page before marking MVP-012 done.

## Later (kept possible by this design)

- **Email** (decision 9): an "Enviar ao cliente" action and automatic sending to customers with `reportEmailConsent`, reading the stored PDF; a `report_sends` table records who, when and to whom.
- **Versions:** a correction after validation creates `version` 2 with its own snapshot, linked to the first (8.5).
- **Administrator configuration** of company data, series and models (3.1).

## Calls made by me (to check)

- 11 rows per page (template) instead of 12 (requirements).
- One PDF with ORIGINAL then CÓPIA, until decision 7.
- Provisional series `PROV` on stg with a "PROVISÓRIO" mark; prod refuses to start without an official series.
- Validation never fails because of the PDF; the PDF is repaired on first open.
- The technical lead's NIF and signature outside the repo (environment variable and bucket).
- Reports are online-only.

## Open with the client

Decisions 5 (numbering and ATCUD), 7 (ORIGINAL/CÓPIA), the technical lead's signature, logo files, the NIF to confirm, the template code and revision, 11 or 12 rows, and the email provider (9). The list in Portuguese was given to the user on 2026-12-18.

## Claude Design prompts

Three prompts for the FireBook canvas, to run before the app screens are built. Each assumes the existing design system (colors, Inter, components) and pt-PT copy.

**1. Visit: report card**
> No ecrã "Validar manutenção" (e ao abrir uma manutenção já validada), acrescenta um cartão "Relatório" por baixo do resumo. Estados: (a) a gerar, logo a seguir a "Validar manutenção" (indicador de progresso e "A preparar o relatório…"); (b) pronto: número do relatório (ex.: "PROV 2026/0001"), "Emitido em 18/12/2026 por Ana Silva", um chip "Provisório" quando a numeração ainda não é oficial, e o botão principal "Abrir relatório"; (c) erro ao abrir: mensagem curta e "Tentar novamente". Mostra em telemóvel (vertical) e em ecrã largo (o cartão na coluna lateral). Usa os componentes existentes de cartão, chip e botão.

**2. Installation: "Relatórios" list**
> Na página da instalação, acrescenta uma secção "Relatórios" depois de "Extintores". Cada linha: número do relatório, data da manutenção, um resumo "12 APV · 1 REJ", e um ícone de PDF; tocar na linha abre o relatório. Mais recente primeiro; mostra no máximo 5 e um "Ver todos" que abre a lista completa. Estado vazio: "Ainda não há relatórios. O relatório é emitido quando a manutenção é validada." Mostra o estado de carregamento (esqueleto das linhas). Telemóvel e ecrã largo.

**3. Extinguisher "Histórico": report link**
> Na secção "Histórico" dos detalhes do extintor, cada manutenção validada passa a mostrar, na linha da data, o número do relatório como ligação ("Relatório PROV 2026/0001") com um ícone de PDF; tocar abre o relatório. Manutenções sem relatório não mostram a ligação. Mostra um exemplo com três manutenções, uma delas REJ.

## Addendum (2026-12-21): technician in charge and saved signatures

Approved by the user on 2026-12-21. It replaces section 6's technical lead from configuration and the on-site coordinator signature.

**Why.** The Termo is signed by the company's technician in charge ("técnico responsável"), who must hold ANEPC recognition; a coordinator may not. Signing every maintenance by hand is unnecessary: each person's signature is the same every time.

**Profiles.**
- New profile `TECHNICIAN_IN_CHARGE` ("Técnico responsável", id `technician_in_charge`). It has every permission the coordinator has (validate visits, manage customers and extinguishers, do visits) and always holds ANEPC recognition.
- `COORDINATOR_TECHNICIAN` keeps its permissions and may not hold ANEPC recognition.
- Users get a NIF, typed by an administrator in the user form. It is required for a technician in charge (the Termo prints it) and optional for others; when given it must pass the Portuguese NIF check digit.

**Saved signature.**
- Every user can save their own signature once on a new "A minha assinatura" screen (menu, every profile), with the existing full-screen pad (SVG path data, 600×200 box), and replace it later. Only the user sets their own signature; an administrator cannot.
- `GET /me` says whether the user has a saved signature and returns it; `PUT /me/signature` saves it.

**Concluding a visit (technician, works offline).**
- Customer: signs on site, as today.
- Maintenance technician: their saved signature is used; if they have none, the pad is shown as today.
- Technician in charge and coordinator: the app offers the active users of each profile who have a saved signature ("signers", `GET /signers` and in the offline package). With one, it is chosen and shown; with several, the technician chooses. With none, that line stays blank and the screen says so; concluding is still allowed.
- The on-site coordinator pad and the typed coordinator name are removed from the app. The visit stores `technician_in_charge_id` and `coordinator_id`.
- The server checks each chosen id is an active user of that profile with a saved signature (`400` otherwise).

**PDF.**
- Termo: "Eu <name>, contribuinte n.º <NIF>…" and the signature under "O responsável técnico" are the chosen technician in charge's.
- Equipment pages: "Técnico Coordenador de Manutenção" shows the chosen coordinator's saved signature and name; "Técnico de Manutenção" the technician's.
- The snapshot copies names, NIF and signature paths at validation, so later changes never alter a report (signatures are vector paths in the snapshot; no image file is involved).
- Removed: `REPORT_TECHNICAL_LEAD_NAME`, `REPORT_TECHNICAL_LEAD_NIF`, the bucket file `company/technical-lead-signature.png` and the per-report signature copy.

**Older visits.** A visit concluded before this change keeps its on-site coordinator signature and name; it has no technician in charge, so its Termo shows blank lines.

### Several profiles per user (2026-12-21)

Approved by the user on 2026-12-21: a person can hold several profiles at once (for example technician in charge and maintenance technician).
- A user has a set of profiles (`roles`, at least one), chosen by an administrator in the user form (checkboxes). Existing users are migrated with their current single profile.
- Permissions are the union of the user's profiles: a route or screen allowed to any of them is allowed.
- The access token carries the list of profiles. A token issued before the change (single `role` claim) is still accepted until it expires.
- The API returns `roles`, and keeps `role` (the first profile, in the order of the `Role` enum; a technician in charge is sent as `coordinator_technician`, which older apps know) so installed app versions keep working; requests that send only `role` are read as a one-profile set.
- Signers: the technicians in charge are the active users holding that profile with a saved signature; same for coordinators. A person holding both profiles can be chosen for both lines.
- At least one active administrator must remain (the existing rule, now "holding the administrator profile").
