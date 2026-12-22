# Issues to Fix

## Overview

This document tracks bugs, improvements, technical debt, and planned features for the FireBook project. Items are organized by status and priority to help prioritize development work.

## Status Legend

- **🔴 Critical** - Blocks production or core functionality
- **🟠 High** - Significant impact on user experience or stability
- **🟡 Medium** - Nice to have, improves quality or minor features
- **🟢 Low** - Polish, edge cases, future enhancements

## Statuses

- **Planned** - Identified but not started
- **In Progress** - Currently being worked on
- **In Review** - PR open, awaiting review
- **Completed** - Done and merged
- **On hold** - Not wanted for now, kept in case it is decided later
- **Closed** - Not done: replaced by another item, or the code it describes no longer applies (the status says which)

---

## 🧱 Development Order: Platform Foundations

Build these in order. Each item depends on the ones before it, so do not start an item until its dependencies are complete. Every item needs unit tests and documentation updates (see AI_INSTRUCTIONS.md).

### [FOUND-001] Environments (dev, stg, prod)
**Status**: Completed (2026-10-07, [#2](https://github.com/ricardofrango/FireBook/pull/2))
**Depends on**: none
**Scope**: Separate configuration per environment for backend, mobile build variants, database, and Firebase projects. Secrets kept outside the repository.
**Done when**: The backend and app run against each environment, and no environment values are hardcoded.
**Notes**: Covers the server, Android flavors, and iOS build settings (see TECHNICAL.md, Environments). The per-environment database is set up in FOUND-002, and the Firebase projects in FOUND-006 and FOUND-007. The stg and prod backend addresses are still empty until those servers exist.

### [FOUND-002] SQL database (PostgreSQL) with migrations
**Status**: Completed (2026-10-07, [#3](https://github.com/ricardofrango/FireBook/pull/3))
**Depends on**: FOUND-001
**Scope**: A real PostgreSQL instance per environment, versioned migrations, and no H2 anywhere, including tests.
**Done when**: Migrations apply cleanly to an empty database in each environment, and integration tests run against PostgreSQL.
**Notes**: Flyway, HikariCP, and Testcontainers chosen (see TECHNICAL.md, SQL database). Verified locally on an empty dev database. The stg and prod PostgreSQL instances do not exist yet; once they do, the server applies migrations on its first start there, and `GET /health` confirms the connection.

### [FOUND-003] Authentication: login and sessions
**Status**: Completed (2026-10-22, server [#4](https://github.com/ricardofrango/FireBook/pull/4), apps [#5](https://github.com/ricardofrango/FireBook/pull/5))
**Depends on**: FOUND-001, FOUND-002
**Scope**: Login, signed JWT access tokens with rotating refresh tokens, server-side session records for expiry and revocation, and profile-based access (REQUIREMENTS sections 3 and 23.1; TECHNICAL.md Authentication and sessions).
**Done when**: Login works in dev, unauthenticated requests are rejected, tokens expire and can be revoked, and use cases have unit tests.
**Notes**: Done in two parts. Server (#4): login, refresh, logout, current user, sessions, rate limiting, profile checks, and first administrator. Apps (#5): login and home screens on Android, iOS, and the web, secure token storage (Keystore, Keychain, browser session storage), automatic refresh, and logout (see TECHNICAL.md, Authentication and sessions). Verified on the web against a local server. The screens follow the design (UI-001); the web token storage is hardened in TECH-004.

### [FOUND-004] Session ID header and API request logs
**Status**: Completed (2026-11-09, [#8](https://github.com/ricardofrango/FireBook/pull/8))
**Depends on**: FOUND-003
**Scope**: Generate a session ID at app start, send it as `X-Session-Id` on every request, and log user, session, endpoint, and time for each request.
**Done when**: Any user action can be found in the logs by session ID, and logs contain no tokens or passwords.
**Notes**: The apps send an app session ID (`X-Session-Id`, one per app run) and the server writes one log line per request with the request ID, app session, sign-in session (`sid`), user, method, path, status, and duration; JSON in stg and prod (see TECHNICAL.md, Session ID header and API logs). Changed from the plan: the header is not checked against the JWT `sid` claim. It cannot match, because the app ID exists before login, and the server already takes `sid` from the signed token; both IDs are logged instead. Tests: `RequestLoggingTest` (fields, request ID, invalid header, no secrets in logs), app `AuthRepositoryImplTest` and `AppSessionTest`.

### [FOUND-005] Forgot password
**Status**: On hold (2026-11-15): waiting for an email provider (REQUIREMENTS section 21, decisions 9 and 16)
**Depends on**: FOUND-003, decision 9 and 16 (email or SMS provider) in REQUIREMENTS section 21
**Scope**: Request a reset, receive a single-use expiring token, and set a new password. The "Esqueceu-se da palavra-passe?" link on the login screen already exists and opens a temporary "not available yet" screen (`ForgotPasswordRoute` in `App.kt`); replace it with the real screen.
**Done when**: The full reset works in stg, and expired or used tokens are rejected.
**Notes**: Deferred by the client until an email provider is set up. Until then, an administrator resets the password and hands the user a temporary one (MVP-001), which must be changed at the next login.

### [FOUND-006] Push notifications
**Status**: Planned
**Depends on**: FOUND-001, FOUND-003, decision 15 in REQUIREMENTS section 21 (which events notify)
**Scope**: FCM set up per environment, device token registered at login and removed at logout, and notifications sent from the backend.
**Done when**: A test notification reaches an Android device in each environment.

### [FOUND-007] Firebase Analytics
**Status**: Planned
**Depends on**: FOUND-001, decision 17 in REQUIREMENTS section 21 (which events to track)
**Scope**: Analytics per environment, with the agreed event list.
**Done when**: Events appear in each environment's Firebase project.

### [FOUND-008] Create account
**Status**: Closed (2026-12-04, [#35](https://github.com/ricardofrango/FireBook/pull/35)): replaced by administrator-created accounts (MVP-001, decision 18 in REQUIREMENTS section 21). Users do not sign themselves up; an administrator creates each account from "Utilizadores", with a temporary password the user changes at the first login (FOUND-003). The "Criar conta" button was removed from the login screen ([#26](https://github.com/ricardofrango/FireBook/pull/26), 2026-12-02), and the first administrator comes from `BOOTSTRAP_ADMIN_EMAIL`/`_PASSWORD` (see Environments in TECHNICAL.md). Reopen as a new ticket if self sign-up is ever wanted.
**Depends on**: FOUND-003, MVP-001
**Scope**: Let a new user get an account. Decided: only administrators create accounts (requirements section 3.1), so there is no self sign-up screen. The unused `login_create_account` string and the "Criar conta" preview in `ComingSoonScreen.kt` were removed afterwards (cleanup PR).
**Done when**: Nothing more to do here: administrators create accounts (MVP-001) and the login screen has no "Criar conta" button.

### [MVP-001] Users and permissions
**Status**: Completed (2026-11-09, server [#9](https://github.com/ricardofrango/FireBook/pull/9), apps [#10](https://github.com/ricardofrango/FireBook/pull/10))
**Depends on**: FOUND-003
**Scope**: First item of REQUIREMENTS section 20, Phase 1. Administrators list, create, edit, and deactivate users and choose each one's profile (section 3.1). New users and admin password resets get a temporary password that must be changed at the first login. Every user can change their own password. Apps: "Utilizadores" in the navigation (administrators only), user list, create and edit screens, temporary password dialog, and the change password screen, on Android, iOS, and the web.
**Done when**: An administrator can manage users from the apps on all three platforms, a new user can log in with the temporary password and must replace it, and use cases, routes, and ViewModels have tests.
**Notes**: Server: `GET/POST /users`, `PUT /users/{id}`, `POST /users/{id}/reset-password`, `POST /auth/change-password`, migration V3. Apps: the screens from the Claude Design canvas on Android, iOS, and the web (see TECHNICAL.md, User management). The voluntary password change is a button on the home page until there is an account screen. Until FOUND-005, an administrator's password reset is how a user who forgot their password gets back in. Whatever decision 18 says about self sign-up, administrators keep this way to create accounts.

### [MVP-002] Customers and installations
**Status**: Completed (2026-11-10, [#11](https://github.com/ricardofrango/FireBook/pull/11))
**Depends on**: MVP-001
**Scope**: Second item of REQUIREMENTS section 20, Phase 1 (the extinguisher registry follows as its own item). Customers with billing address, contacts, status, and consents; their installations with location, access, maintenance month, and usual technician (sections 4.2 and 4.3). Administrators, coordinators, and administrative staff create and edit; maintenance technicians only view. Apps: "Clientes" in the navigation, customer list with search and status filter, customer details with installations, installation details, and the forms, on Android, iOS, and the web. Built online first; offline access comes with the offline sync item.
**Done when**: The office can register and edit customers and installations on all three platforms, technicians can look them up, and use cases, repositories, routes, and ViewModels have tests.
**Notes**: The client decided 19 to 21 (customer number from the ERP, blocked meaning outstanding payment, consents signed on site) and part of 10 (no initial import; future ERP integration in FEAT-006); signatures and the reminder email are FEAT-004 and FEAT-005. Decision 22: only Portuguese NIF for now. The design's "Tipo de cliente" and "Nome comercial" are not in the requirements and were left out; "Última/Próxima manutenção" come with maintenance visits. See TECHNICAL.md, Customers and installations.

### [MVP-003] Extinguisher registry
**Status**: Completed (2026-11-10, [#12](https://github.com/ricardofrango/FireBook/pull/12))
**Depends on**: MVP-002
**Scope**: Third item of REQUIREMENTS section 20, Phase 1. Each extinguisher has a permanent identity and history in its installation (section 4.4): identification, characteristics, dates, location, and permanent notes. Administrators and coordinators register and edit them and change their registry status (remove temporarily, reactivate, replace, transfer, scrap); everyone else reads. The apps show when the hydraulic test and the charge are next due. Apps: the extinguisher list in the installation details, extinguisher details with "Mais ações", the status dialogs, and the form, on Android, iOS, and the web. Photos are MVP-005. There are no QR codes (decision 24): extinguishers are identified by the customer number and their own number.
**Done when**: The office can register, edit, and change the status of extinguishers on all three platforms, technicians can look them up, and use cases, repositories, routes, and ViewModels have tests.
**Notes**: Server: migration V5, `GET/POST /installations/{id}/extinguishers`, `GET/PUT /extinguishers/{id}`, `POST /extinguishers/{id}/remove|reactivate|scrap|replace|transfer`, and `GET /installations?query=` for transfer destinations. Apps: the extinguisher screens from the Claude Design canvas on Android, iOS, and the web. Differences from the design: the details of a transferred extinguisher show its current status in the installation it moved to, with "Transferido para …" below (the old installation's list shows it as "Transferido"); after a replacement the details show both links instead of a separate "Substituição concluída" screen. The defaults in decision 23 (REQUIREMENTS section 21) and the due date intervals (decision 13) are to confirm with the client. See TECHNICAL.md, Extinguisher registry.

### [MVP-006] Maintenance planning, alerts, and monthly listing
**Status**: Completed (2026-11-11, [#15](https://github.com/ricardofrango/FireBook/pull/15))
**Depends on**: MVP-002, MVP-003
**Scope**: "Schedule, alerts, and monthly listing" of REQUIREMENTS section 20, Phase 1 (sections 5.1 to 5.3 and 12.2). Each installation's next maintenance is worked out from its last maintenance, planned month, and periodicity; until maintenance visits are recorded in the application, the office types the date of the last maintenance. A monthly listing shows the installations due in a month, those overdue, and those not yet scheduled, with filters; the home dashboard shows this month's counts and the alerts (60 and 30 days before, the month, the deadline, overdue). Every profile reads them; technicians can see only their installations. Apps: the dashboard, "Planeamento" in the navigation, and last and next maintenance in the installation details and form, on Android, iOS, and the web.
**Done when**: The office and technicians can see what is due each month and what is overdue on all three platforms, alerts appear on the dashboard, and use cases, repositories, routes, and ViewModels have tests.
**Notes**: Server: migration V6 (`installations.last_maintenance_on`), `GET /planning`, `GET /planning/summary`, and the last and next maintenance on installations. The rules are decision 25 (REQUIREMENTS section 21), to confirm with the client. Also `GET /planning/extinguishers` for "Extintores a vencer". Apps: the dashboard with the account menu, "Planeamento" in the navigation, "Extintores a vencer", and last and next maintenance on installations. Exports (PDF, CSV, Excel; the button says it is not implemented yet) and the statuses that need maintenance visits (in progress, awaiting validation, completed, cancelled) come later. See TECHNICAL.md, Maintenance planning.

### [MVP-005] Extinguisher photos
**Status**: Completed (2026-11-11, [#16](https://github.com/ricardofrango/FireBook/pull/16))
**Depends on**: MVP-003
**Scope**: The equipment photo and the location photo of each extinguisher (REQUIREMENTS section 4.4). Administrators and coordinators add, replace, and delete them; everyone else views them. Replaced and deleted photos stay in the history. Images are kept in an S3-compatible bucket (a Railway bucket in stg and prod) and, for local runs, in `local-storage/` at the project root, ignored by git. Apps: the "Fotografias" section of the extinguisher details, taking or choosing a photo, and a full-screen viewer, on Android, iOS, and the web.
**Done when**: The office can add and replace both photos on all three platforms, every profile can view them, and the storage, use cases, repository, routes, and ViewModels have tests.
**Notes**: Server: migration V7 (`extinguisher_photos`), `GET/PUT/DELETE /extinguishers/{id}/photos/{equipment|location}`, `photos` in extinguisher responses, and the `STORAGE_*` settings. JPEG, PNG, or WebP, up to 10 MB, recognised by their content (the same check in `core`, so the apps refuse a wrong file before sending it). Apps: the "Fotografias" section, "Adicionar foto" (camera or gallery on phones, a file chooser on the web), upload progress and errors, and the viewer with "Substituir" and "Eliminar", from the Claude Design screens. Phones send a JPEG of at most 2048 pixels, upright, so HEIC photos and rotated camera photos work. Also fixed: the server's CORS did not allow DELETE, and on the web a failed request (no connection) left its screen loading forever instead of showing the error. See TECHNICAL.md, File storage and photos.

### [MVP-007] Maintenance visits
**Status**: Completed (2026-11-15, [#19](https://github.com/ricardofrango/FireBook/pull/19))
**Depends on**: MVP-002, MVP-003, MVP-006
**Scope**: The visit itself (REQUIREMENTS sections 6 and 7): preparing it (totals by operation), opening it with the workshop and contacts, recording each extinguisher (measures with the previous values, the 13 verifications, installation conditions, operations, APV or REJ with rejection reasons, or a quick outcome), adding extinguishers on site or moving one from another installation, and concluding with the signatures and "Submeter para validação". Apps: the "Manutenção" screens of the Claude Design canvas, on Android, iOS, and the web.
**Done when**: A technician can carry out and submit a visit on all three platforms, the registry follows, and use cases, repositories, routes, and ViewModels have tests.
**Notes**: Server: migration V8, `GET /installations/{id}/visit-preparation`, `POST /installations/{id}/visits`, `GET /installations/{id}/visit`, `GET /visits/{id}`, `PUT /visits/{id}/extinguishers/{extinguisherId}`, `POST /visits/{id}/extinguishers` (and `/move`), `POST /visits/{id}/submit`. Defaults to confirm with the client: all 13 verifications for every type, the starting list of rejection reasons, and the coordinator's signature optional on site. Until validation exists, submitting updates the registry. Not yet: photos in conditions and rejections, offline work, validation, and the PDF. Deviation from the design: with no connection the app says the changes are not sent (offline work is later), instead of "Guardado no dispositivo". See TECHNICAL.md, Maintenance visits.

### [MVP-009] Visit validation
**Status**: Completed (2026-11-20, [#21](https://github.com/ricardofrango/FireBook/pull/21))
**Depends on**: MVP-007
**Scope**: "Validation" of REQUIREMENTS section 20, Phase 1 (sections 3.2, 5.1, 9, and 13). A Coordinator Technician or an Administrator sees the visits awaiting validation, reviews one (what was recorded, the rejections, the signatures), corrects an extinguisher's record with a mandatory reason, and validates it. The registry follows a visit when it is validated, no longer when it is submitted. Apps: the "Manutenções a aguardar validação" card on the dashboard, "Validação de manutenções", "Validar manutenção", and the correction of an extinguisher, on Android, iOS, and the web.
**Done when**: A coordinator can correct and validate a submitted visit on all three platforms, the registry follows the validated visit, technicians cannot validate, and use cases, repositories, routes, and ViewModels have tests.
**Notes**: Decision 27 (REQUIREMENTS section 21): the coordinator corrects the visit themselves; sending it back to the technician may come later. Server: migration V9, `GET /visits?status=submitted`, `PUT /visits/{id}/extinguishers/{extinguisherId}/correction`, `POST /visits/{id}/validate`, and `visitsAwaitingValidation` in `GET /planning/summary`. To confirm with the client: a coordinator may validate their own visit; a validated visit cannot be reopened. Not yet: the planning listing's statuses that depend on visits, the report number and the PDF (decision 5), and the screens in the Claude Design canvas (they reuse the existing components). See TECHNICAL.md, Visit validation.

### [MVP-010] Extinguisher annual history
**Status**: Completed (2026-11-25, [#22](https://github.com/ricardofrango/FireBook/pull/22))
**Depends on**: MVP-003, MVP-009
**Scope**: The "Histórico" of an extinguisher's details (REQUIREMENTS section 9, Phase 1 "Checklist and annual history"): the validated maintenance visits it took part in, newest first, with its result or outcome, its measures, the rejection note, and the corrections made. Apps: the "Histórico" section on Android, iOS, and the web, from the Claude Design canvas "Extintores".
**Done when**: Every profile sees the history of an extinguisher on all three platforms; submitted or open visits do not appear; and the server and apps have tests.
**Notes**: Server: `GET /extinguishers/{id}/history` (`ExtinguisherHistoryUseCase`). Only validated visits count, so the history changes when a visit is validated. Not yet: the PDF of each visit (with the report item, decision 5) and the changes to the extinguisher's registry (the extinguisher's change history is a separate block, designed on the canvas). See TECHNICAL.md, Extinguisher history.

### [MVP-011] Offline visits on Android
**Status**: Completed (2026-12-01, [#23](https://github.com/ricardofrango/FireBook/pull/23))
**Depends on**: MVP-007
**Scope**: Offline work of REQUIREMENTS section 20, Phase 1, for maintenance visits on Android: "Preparar para sair" downloads the technician's installations due this month or overdue; with no connection a visit is opened, recorded and submitted on the device; the changes are sent in order when the connection returns, each applied once on the server; the "Sincronização" screens show what waits, conflicts and failures. iOS and the web stay online.
**Done when**: A technician carries out and submits a whole visit in airplane mode on Android, and it reaches the server exactly once, with the device's date, when the connection returns, also after the app is closed while sending; the server, the store, the repository, the sync engine and the view models have tests.
**Notes**: Server: migration V10 (`visit_extinguishers.version`), device IDs and dates on open and add, `If-Match` on record saves (`409 visit_changed`), repeated writes accepted, `GET /technician/offline-package`. App: encrypted SQLDelight database (SQLCipher, key wrapped by the Android Keystore), outbox, `SyncEngine`, `SyncScheduler` (connectivity and WorkManager). Deviation from the design: each visit write is made safe to repeat on its own instead of an `Idempotency-Key` table. If the database key is lost, the device data is deleted and the technician is told once that unsent changes were lost. Copy not on the canvas, for design to confirm: the error of "Preparar para sair", the discard dialogs, the change names, and the lost-data notice. Manual airplane-mode run on an emulator still to do. See TECHNICAL.md, Offline & Sync Architecture, and PROCESS_FLOWS.md, Offline Sync Flow.

### [MVP-008] Charge and hydraulic test rules per NP 4413
**Status**: Planned (waiting for the norm's rules from the company)
**Depends on**: MVP-003
**Scope**: Replace the placeholder due dates (hydraulic test every 10 years, charge every 5 years, for every extinguisher) with the NP 4413 rules by extinguisher type, extinguishing agent, and characteristics (decision 13, REQUIREMENTS section 21). The client asked that 5 and 10 years not be applied automatically to all equipment.
**Done when**: Each extinguisher's next charge and hydraulic test follow the rule for its agent and type on the server, the apps show them, and the rules have tests.
**Notes**: The rules live in `DueDates` on the server; the apps only show what the server computes.

### [MVP-012] Maintenance report PDF: generate, store and send
**Status**: In Progress (2026-12-18/22, spec `documentation/specs/2026-12-18-report-pdf-design.md`, plan `documentation/plans/2026-12-18-report-pdf.md`). PR: https://github.com/ricardofrango/FireBook/pull/48. Generating, numbering (provisional series `PROV`), storing and opening the PDF on Android, iOS and the web are built, and the PDF is drawn like the client's template with its images (Termo in portrait, equipment pages in landscape). Also built (addendum of 2026-12-21): the "Técnico responsável" profile and several profiles per user, saved signatures (the technician chooses the technician in charge and the coordinator when concluding, also offline), and the "A minha conta" screen. The technician in charge's name, NIF and signature now come from the users, so they are no longer asked of the client or configured. Next: emailing the report with Resend (decision 9, decided 2026-12-21), in its own PR. Still open:
- Client decisions: 5 (official numbering and ATCUD; then a new series code, never `PROV`, see TECHNICAL.md, Maintenance reports), 7 (ORIGINAL/CÓPIA);
- To confirm against the `.doc` template: the template code and revision, 11 or 12 rows per page, the Termo sentence "nomeadamente sistema de deteção de incêndio", litre capacities under "Cap.";
- Gaps: the equipment pages have no report title (the spec asked for "RELATÓRIO DE MANUTENÇÃO DE EXTINTORES (segundo o NP 4413:2019)"); the rejection reason is not printed on REJ rows; the general observations box is always empty (a visit has no remarks field); the quick-outcome codes NE, IN, RO and SB are ours, not the client's;
- The Claude Design screens for the report are not applied yet.
**Depends on**: MVP-009, MVP-010 (the report's signatures are already collected when a visit is concluded; the consent form, FEAT-004, is a separate document)
**Scope**: "Validation and PDF according to template" of REQUIREMENTS section 20, Phase 1, following the client's template `Relatório Extintores tipo AL24` (REQUIREMENTS section 8):
- **Generate** the Individualized Extinguisher Maintenance Report when a visit is validated:
  - A4, the statement of responsibility in portrait and the equipment pages in landscape, ORIGINAL and COPY;
  - the statement of responsibility (8.4.1);
  - the header (8.2);
  - the equipment grid with up to 11 extinguishers per page and the header repeated on the next pages (8.3);
  - the footer with the code legend, the signatures and the workshop (8.4).
- **Number** it at validation: unique and sequential per series, never reused (8.5).
- **Store** the PDF in the bucket, named `RIME_<number>_<customer>_<date>.pdf`, together with the data used to build it. A correction creates a new version linked to the original, with the reason, the user and the date (8.5). Any profile can open a visit's report; the extinguisher's "Histórico" links to it (MVP-010).
- **Send** it by email to the customer's contacts when the customer consented to receive reports by email (decision 21). The office issues and sends validated reports (REQUIREMENTS section 3.4).
**Done when**: Validating a visit produces a numbered PDF that matches the template, it is stored in the bucket and can be opened on Android, iOS and the web, a correction creates a new version without changing the old one, customers with consent receive it by email, and the generation, numbering, storage and sending have tests.
**Notes**: Today nothing is generated, stored or sent: the bucket holds only extinguisher photos, and the server has no PDF library and no email provider. Blockers:
- Decision 5 (REQUIREMENTS section 21): the official rules for report numbering and ATCUD, from the client. The number goes in the header, so the PDF cannot be final without it.
- Decision 9: decided 2026-12-21, Resend. Sending is not built yet.
Compare the PDF with the original `.doc` template page by page before marking it done. Automatic sending without the office is Phase 2 ("Automatic document sending").

### [FOUND-009] Save login in the password manager
**Status**: In progress: Android saves after login and after a password change ([#27](https://github.com/ricardofrango/FireBook/pull/27)) and signs in with a saved login ([#28](https://github.com/ricardofrango/FireBook/pull/28)); the web saves and signs in with a saved login in Chromium-based browsers (2026-12-03, [#31](https://github.com/ricardofrango/FireBook/pull/31); a pasted or autofilled login is offered for saving too, 2026-12-04, [#33](https://github.com/ricardofrango/FireBook/pull/33)); iOS is open and not a priority yet
**Depends on**: FOUND-003; the stg and prod web domains (for linking the apps to the website)
**Scope**: After a successful login, offer to save the email and password in the platform's password manager, and let the login screen fill them in from it, on Android, iOS, and the web (REQUIREMENTS section 23.1). Only after the server accepts the login, never after a failed one; the user can refuse; the app keeps only its tokens, never the password. See TECHNICAL.md, Authentication and sessions, Still open, for the approach per platform.
**Done when**: On each platform, a successful login offers to save, a saved login can be used to fill in the form, a refused or failed login saves nothing, and the save and fill steps have unit tests where the platform allows.

### [FOUND-010] Deployment on Railway (stg and prod)
**Status**: In progress: stg is deployed from `develop` (the server and web app on Railway, the Android stg build on Firebase App Distribution, [#24](https://github.com/ricardofrango/FireBook/pull/24), [#25](https://github.com/ricardofrango/FireBook/pull/25)). Production is not set up yet: it needs the production Railway services and a `develop` → `main` release PR
**Depends on**: FOUND-001, FOUND-002, MVP-005
**Scope**: Host the stg and prod environments on Railway, each with its own project or environment: the backend service (Ktor), a PostgreSQL database, a bucket for photos and files, and the web app's static files. GitHub Actions pipelines: tests on every pull request; `develop` deploys to stg; `main` deploys to prod after a manual approval. Secrets and settings live in Railway and GitHub, never in the repository.
**Done when**: A merge to `develop` deploys stg and a merge to `main` deploys prod after approval; each deploy runs the migrations and passes `GET /health`; photos are stored in that environment's bucket; the Android and iOS stg and prod builds and the web app point to their backend.
**Notes**: The backend reads its settings from environment variables (TECHNICAL.md, Environments): `FIREBOOK_ENV`, `PORT` (set by Railway), `DATABASE_URL` (JDBC form, `jdbc:postgresql://...`), `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS` (the web app's HTTPS address), `BOOTSTRAP_ADMIN_EMAIL`/`_PASSWORD` for the first administrator, and `STORAGE_S3_ENDPOINT`, `_BUCKET`, `_ACCESS_KEY_ID`, `_SECRET_ACCESS_KEY` from the bucket's credentials; the server refuses to start without them. Railway gives PostgreSQL a `postgresql://` URL, which has to be given in the JDBC form. The apps' stg and prod backend addresses are filled in once the services exist. The web app's nginx sends `Cache-Control: no-cache` for the files that keep their name between releases and a one-year `immutable` header for the content-hashed `.wasm` files, so a new release reaches browsers on their next load (2026-12-04, [#34](https://github.com/ricardofrango/FireBook/pull/34)). App store publishing is not part of this item. TECH-004 (web refresh token in an HttpOnly cookie) should be done before the web app goes to prod.

---

## 🔴 Critical Issues

### [CRITICAL-001] QR Code Scanner Crashes on Low Light
**Status**: On hold (2026-11-10): the application does not use QR codes for now (REQUIREMENTS section 21, decision 24)
**Priority**: 🔴 Critical
**Description**: Camera scanner crashes or freezes when light conditions are poor (<50 lux)
**Impact**: Cannot scan equipment in basements or poorly lit areas
**Related Components**: Camera/QR module, exception handling
**Acceptance Criteria**:
- Scanner handles low light gracefully
- Shows user-friendly error message with suggestions (move to better light)
- Does not crash the app

**Technical Notes**:
- May need camera flash toggle
- Check camera API behavior on different device models (Samsung, Apple, Xiaomi)

**Estimated Effort**: Medium
**Related Issues**: None

---

### [CRITICAL-002] Sync Fails When Visit Has Large Photo
**Status**: Completed for large photo uploads on Android and iOS (2026-12-03, [#29](https://github.com/ricardofrango/FireBook/pull/29)) and on the web (2026-12-04, [#36](https://github.com/ricardofrango/FireBook/pull/36)). Not done: the visit-sync parts (see Not covered below)
**Priority**: 🔴 Critical
**Description**: When visit contains high-resolution photos (>5MB), sync to backend fails with timeout
**Impact**: Users cannot submit completed visits with photos, stuck offline
**Related Components**: PhotoUpload, SyncUseCase, NetworkRepository
**Acceptance Criteria**:
- Photos automatically compressed before upload (max 2MB per photo): done on Android, iOS, and the web
- Sync handles large batches with chunking: not done
- User receives progress notification: not done (the extinguisher photo upload already shows progress)

**Done in #29**:
- `UploadPhotoUseCase` compresses a photo over 2 MB before upload: on Android (decoded already scaled down, made upright from its EXIF rotation, longest side at most 2048 px, JPEG quality 90 to 50 to fit 2 MB) and on iOS (redrawn upright at most 2048 px, same quality steps). A photo still over the server's 10 MB limit is refused.
- The HTTP client sets a 15 s connect timeout and a 30 s socket timeout. Photo uploads fail only after 120 s without data, with no total time limit.

**Done on the web ([#36](https://github.com/ricardofrango/FireBook/pull/36))**: the browser decodes the photo upright (`createImageBitmap`), draws it at most 2048 px over a white background on an `OffscreenCanvas`, and encodes JPEG at quality 90 to 50 to fit 2 MB. A browser that cannot (no `OffscreenCanvas`) or an image it cannot read sends the photo as it is, as before. Tested in headless Chrome (`WebImageCompressorTest`).

**Not covered**:
- Visits carry no photos: the photos that fail are extinguisher photos, uploaded online only. Chunking, progress, and retries for visit sync have no photo path to apply to yet.
- The Android and iOS pickers already send phone photos as a JPEG of at most 2048 px at quality 85, so most phone photos are under 2 MB before the compressor sees them.

**Technical Notes**:
- Compression lives in `photos/ImageCompressor` (expect/actual), called by `UploadPhotoUseCase`
- Retry logic for partial uploads is still open

**Estimated Effort**: Medium
**Related Issues**: None

---

## 🟠 High Priority

### [HIGH-001] Office Changes to a Technician's Installations Not Seen Until the Offline Package Is Prepared Again
**Status**: Closed (2026-12-06, PR #37): the Android offline package refreshes by itself every 6 hours (`OfflineConfig.packageMaxAge`) when a connection is available, and at app start, after pending changes are sent. The manual emulator check is still open (not run yet).
**Priority**: 🟠 High
**Description**: On Android, the technician's offline package (the installations due this month or overdue, with their extinguishers and last visits) is downloaded when the technician taps "Preparar para sair". If the office changes the installations assigned to the technician later, the device keeps the old list until the technician prepares again. The app does not poll or receive a notification.
**Impact**: Technicians may miss installations or extinguishers the office assigned to them while they work offline.
**Related Components**: DownloadOfflinePackageUseCase, PrepareOfflineModule (Android), SyncEngine, SyncScheduler (Android)
**Acceptance Criteria**:
- The device shows the office's changes after a sync when it has a connection, without a new "Preparar para sair" (to decide: is an automatic refresh needed, or is preparing again enough?)
- A refresh never removes or overwrites changes the technician has not sent yet
- Offline changes are handled correctly

**Technical Notes**:
- Check what the package download fetches and when it runs (`PrepareOfflineModule`, `DownloadOfflinePackageUseCase`)
- Changes to appear without the technician's action need a server push (FOUND-006) or a periodic refresh

**Estimated Effort**: Medium (depends on the decision above)
**Related Issues**: MVP-011, FOUND-006
---

### [HIGH-002] Location Change Not Reflected in Validation
**Status**: Closed (2026-12-03): the code this ticket describes does not exist. The app has no location validation: a visit copies the extinguisher's location text (`locationDetail`) and checks nothing against it. Reopen as a new ticket if a similar problem appears in the current app.
**Priority**: 🟠 High
**Description**: After technician changes location in app, equipment validation still uses old location. Causes false "not assigned to location" errors
**Impact**: Technician cannot scan equipment after changing location
**Related Components**: none in the current code
---

### [HIGH-003] Offline Feature Flag Not Working
**Status**: Closed (2026-12-03): no offline toggle exists in the app, and the requirements (section 11) ask for none. Offline work is built into Android (MVP-011): visits are recorded and sent when a connection returns. iOS and the web are online only. Reopen if a settings toggle is wanted.
**Priority**: 🟠 High
**Description**: Offline mode toggle in settings doesn't properly enable/disable network calls. App attempts network even when offline mode is on
**Impact**: Cannot properly test offline scenarios, battery drain from unnecessary network attempts
**Related Components**: none in the current code
---

### [HIGH-004] Offline Mode Unreachable When the App Starts Without a Connection
**Status**: Done (2026-12-14, [#39](https://github.com/ricardofrango/FireBook/pull/39)): without a connection the home lists the installations of the downloaded package (see TECHNICAL.md, Offline & Sync). The manual check on a phone is still open.
**Priority**: 🟠 High
**Description**: On Android the home screen loaded the planning summary from the server. Without a connection it showed only "Sem ligação ao servidor", and the "Preparar para sair" card sat inside the normal dashboard. After a restart with airplane mode on, nothing offline could be reached: no installation could be opened, even one that had been prepared.
**Impact**: The offline work (MVP-011) could not be used in the field after a restart without a connection.
**Related Components**: `HomeViewModel`, `HomeScreen`, `OfflineHomeRepository`, `OfflineModule.android.kt`
**Acceptance Criteria**:
- Without a connection, the home lists the installations of the downloaded package, each with a start action ("Iniciar manutenção", or "Continuar visita" when a visit is open on the device)
- The date of the last download is shown, and "Preparar para sair" stays (it needs a connection)
- Without a downloaded package, the error stays as before
**Related Issues**: MVP-011, HIGH-001

### [HIGH-005] Refused Offline Changes Are Retried in the Background Forever
**Status**: Done (2026-12-17, [#43](https://github.com/ricardofrango/FireBook/pull/43)): refusals are parked, a pass with nothing to send makes no request, and the periodic job runs only while a change can be sent (see TECHNICAL.md, Offline & Sync). Parked changes are also tried again by themselves when the app opens and after each package refresh. Step 3 of `documentation/plans/2026-12-16-railway-cost-reduction.md`. The manual check on a phone is still open.
**Priority**: 🟠 High
**Description**: On Android the 15-minute sync job runs while any change waits in the outbox, including conflicts and changes the server refused, which only the user can resolve on the Sincronização screen. With the app closed, each run first asks the server for the signed-in user (`GET auth/me`), even when it then sends nothing. A refusal that is not a conflict (a 4xx such as a duplicate number) is also sent again on every run and refused the same way. The home row of such a submit keeps saying "A enviar".
**Impact**: One stuck change makes the phone call the server every 15 minutes until the user resolves it. This wastes battery and mobile data and keeps the stg server from sleeping (TECH-005).
**Related Components**: `SyncEngine`, `SyncScheduler.android.kt`, `OfflineVisitStore`, `Offline.sq`, `OfflineHomeRepository`
**Acceptance Criteria**:
- A 4xx refusal that is not a conflict, `401`, `408` or `429` is parked with the server's message and is not sent again in the background; `5xx` and network failures are still retried
- A background run with nothing that can be sent makes no request, `auth/me` included
- The periodic job runs only while a change can be sent; conflicts and refusals still show on the Sincronização screen and still block logout
- "Enviar agora" and "Tentar novamente" send parked changes again; so do the app opening and each package refresh, in case the cause was fixed meanwhile
- The home row of a refused or conflicting submit shows «Por resolver: veja "Sincronização"»
**Related Issues**: MVP-011, HIGH-004, TECH-005

---

## 🟡 Medium Priority

### [MED-001] Improve Error Messages for Network Failures
**Status**: Planned (partly done: a lost connection already shows a Portuguese message, `error_no_connection`)
**Priority**: 🟡 Medium
**Description**: Some failures still reach the user as technical text or as a generic error (for example a server error, a session that expired, or a timeout). Each failure should show a clear Portuguese message with a way to act on it.
**Impact**: Better user experience, reduced support tickets
**Related Components**: `sendOrNull` and `bodyOrNull` (`network/ApiCalls.kt`), the error mapping in each repository, `composeResources/values/strings.xml`
**Acceptance Criteria**:
- Every repository maps no connection, timeout, expired session, and server error to a message in `strings.xml`
- Every error message offers a retry or another action where one makes sense
- The wording is agreed with the product owner before it is added

**Technical Notes**:
- The app's text is Portuguese only (see LOW-002)
- Errors are mapped per repository; a shared mapping would need to keep each screen's own actions

**Estimated Effort**: Small
**Related Issues**: None
---

### [MED-002] Add Support for Multiple Photo Formats
**Status**: Completed (2026-11-11, [#16](https://github.com/ricardofrango/FireBook/pull/16)): the server accepts JPEG, PNG and WebP, recognised by their content (`ImageType`). Phones send a JPEG, so HEIC photos are converted by the picker. A format choice in settings was not built; the app chooses the format.
**Priority**: 🟡 Medium
**Description**: Currently only supports JPEG. Should support PNG, HEIF, and WEBP for better quality/size tradeoffs
**Impact**: Users can choose best format for their device, reduce storage usage
**Related Components**: `ImageType`, `PhotoPicker`, `ImageCompressor`
**Acceptance Criteria**:
- Accept multiple formats on camera capture: done for JPEG, PNG, WebP, and HEIC (converted on the phone)
- Auto-convert to consistent format for storage: done on phones (JPEG, 2048 px, quality 85); the web stores the file as it is
- Maintain quality settings per format: not needed, since phones send one format

**Estimated Effort**: Medium
**Related Issues**: CRITICAL-002
---

### [MED-003] Create Unit Tests for Equipment Validation
**Status**: Closed (2026-12-03): `EquipmentValidationUseCase` does not exist. The extinguisher form's rules are tested in `ExtinguisherUseCasesTest` (`SaveExtinguisherUseCase`: required fields, numbers, dates, dates before manufacture). Reopen as a new ticket for the rules that still have no test.
**Priority**: 🟡 Medium
**Description**: EquipmentValidationUseCase has no unit tests. Need comprehensive test coverage for edge cases
**Impact**: Catch regression bugs, ensure reliability of validation logic
**Related Components**: none in the current code
**Related Issues**: HIGH-002 (closed)
---

## 🟢 Low Priority / Polish

### [LOW-001] Dark Mode Support
**Status**: In Progress (the theme follows the system light or dark setting since UI-001; manual override in settings is still open)
**Priority**: 🟢 Low
**Description**: App doesn't have dark mode. Should support system dark mode preference
**Impact**: Better user experience on AMOLED screens, reduced battery usage
**Related Components**: Theme, Compose Styling, Settings
**Acceptance Criteria**:
- App respects system dark mode setting
- All screens look good in both light and dark
- Color contrast meets accessibility standards
- User can manually override in settings

**Technical Notes**:
- Use Compose Material 3 theme system
- Test on actual devices with AMOLED
- Consider dynamic colors (Material You)

**Estimated Effort**: Medium
**Related Issues**: None

---

### [LOW-002] Localization: Add Portuguese (PT-PT) Support
**Status**: Closed (2026-12-03): the app already shows Portuguese (Portugal) text, from a single file (`composeResources/values/strings.xml`). It has no English or Brazilian Portuguese text and no language setting. Reopen if a second language is asked for.
**Priority**: 🟢 Low
**Description**: App is in English and Portuguese (Brazil). Should add Portuguese (Portugal) variant
**Impact**: Better experience for European users
**Related Components**: `composeResources/values/strings.xml`
---

### [LOW-003] Add Loading Skeletons to Report Screens
**Status**: Planned
**Priority**: 🟢 Low
**Description**: Report generation currently shows blank screen while loading. Should show skeleton loading state
**Impact**: Perceived performance improvement, better UX
**Related Components**: ReportScreenUiState, ReportLoadingState
**Acceptance Criteria**:
- Skeleton layout matches final report structure
- Animation is smooth and not distracting
- Transitions smoothly to loaded content

**Estimated Effort**: Small
**Related Issues**: None

---

## 📋 Improvements & Technical Debt

### [UI-001] Apply the designed login and home screens
**Status**: Completed (2026-10-22, [#5](https://github.com/ricardofrango/FireBook/pull/5))
**Description**: Applied the Claude Design design system ("FireBook — Ecrãs iniciais"): colors (light and dark), Inter font, shapes, buttons, text fields, error messages, environment banner, and the login and home layouts for phones and wide screens (see TECHNICAL.md, Design system). The "Esqueceu-se da palavra-passe?" link and the "Criar conta" button were added later ([#7](https://github.com/ricardofrango/FireBook/pull/7)); both open a temporary screen until FOUND-005 and FOUND-008. Not included yet: the account button in the top bar (no account screen yet).

### [TECH-004] Web: keep the refresh token in an HttpOnly cookie
**Status**: Planned
**Priority**: 🟠 High (before the web app goes to prod)
**Description**: The web app keeps its tokens in browser session storage, which a script injected into the page could read. The server should set the refresh token as an `HttpOnly`, `Secure`, `SameSite=Strict` cookie for web clients and read it on `POST /auth/refresh`, so page scripts never see it. Needs CORS with credentials for the web origin. See TECHNICAL.md, Authentication and sessions.

### [TECH-005] Reduce the Railway costs of stg
**Status**: In Progress (2026-12-17, plan in `documentation/plans/2026-12-16-railway-cost-reduction.md`). Step 3 done ([#43](https://github.com/ricardofrango/FireBook/pull/43), HIGH-005). Step 2 done ([#44](https://github.com/ricardofrango/FireBook/pull/44), pool idle settings and a `GET` retry on a cold start). Since 2026-12-17 the stg server runs serverless, with `DATABASE_MAX_POOL_SIZE=3`, `DATABASE_MIN_IDLE=0` and `DATABASE_IDLE_TIMEOUT_MS=10000`. Still open: step 0 (usage figures before and after), the usage limits, and the Postgres serverless experiment (step 4).
**Priority**: 🟡 Medium
**Description**: Run stg for as little as possible, ideally inside the Hobby plan's included usage, without changing how prod will run. The plan covers:
- measuring current usage;
- Railway settings: usage limits, PR environments off, JVM memory flags, per-service memory caps, a smaller database pool, and the web app on serverless;
- server pool settings that let the stg server sleep, and a `GET` retry in the apps for the first request after a sleep;
- HIGH-005;
- a Postgres serverless experiment.
Photos served from the bucket directly is left for before prod.
**Related Issues**: FOUND-010, HIGH-005

### [TECH-001] Refactor MaintenanceViewModel Into Smaller Components
**Status**: Closed (2026-12-03): `MaintenanceViewModel` does not exist. The visit flow already has one ViewModel per step (`presentation/visit`: start, record, review, validation, conclude, and the visit itself). Reopen as a new ticket if one of them grows too large.
**Priority**: 🟡 Medium
**Description**: MaintenanceViewModel is too large (~500 lines). Should split into a list, a detail, and a create ViewModel
**Impact**: Better maintainability, easier testing, clearer separation of concerns
**Related Components**: none in the current code
---

### [TECH-002] Add Request Logging for Debugging
**Status**: Planned (the server already logs each request, FOUND-004; the app does not log its requests)
**Priority**: 🟢 Low
**Description**: Add optional request/response logging in the app for easier debugging (currently hard to trace network issues on the device)
**Impact**: Faster debugging of API issues
**Related Components**: `network/HttpClientFactory.kt`, `network/ApiCalls.kt`
**Acceptance Criteria**:
- Can enable/disable in settings (to decide: a build-only switch may be enough)
- Logs request/response body (masked sensitive data)
- Configurable log level
- Performance overhead minimal

**Technical Notes**:
- Use Ktor's Logging plugin on the shared client
- Exclude tokens and passwords from logs for security

**Estimated Effort**: Small
**Related Issues**: FOUND-004
---

### [TECH-003] Update Dependencies (Compose to Latest)
**Status**: Planned
**Priority**: 🟡 Medium
**Description**: Compose libraries are 2 minor versions behind. Update to latest stable
**Impact**: Bug fixes, performance improvements, new features available
**Related Components**: build.gradle, all UI code
**Acceptance Criteria**:
- All dependencies updated
- No breaking changes
- All tests pass
- No Lint warnings

**Estimated Effort**: Medium
**Related Issues**: None

---

## 🤔 Open Decisions

Product decisions for MVP-011 (offline visits), raised in PR #23. Each needs a yes or a change of rule before the PR is merged.

### [DEC-001] Logout when offline data is kept but cannot be opened (F-3)
**Status**: Completed
**Decision**: Accepted (2026-12-01). Logout is allowed; the data is kept on the device and nothing is deleted.
**Priority**: 🟡 Medium
**Description**: If the offline database cannot be opened (the key is missing but not lost, or storage is unavailable), the technician's unsent data stays on the device and logout is allowed. Nothing is deleted. The data cannot be sent or shown until it can be opened.
**Impact**: Unsent visit changes can stay on a device with no way to send them until the database opens again.
**Related Components**: AccountViewModel, LogoutGuard, OfflineDatabaseOpener, DatabaseKey.android
**Decision needed**: Accept logout with unreadable offline data kept on the device, or block logout until the data can be opened?
**Estimated Effort**: Small (decision, then a small change if blocked)
**Related Issues**: MVP-011, PR #23

### [DEC-002] A visit waits while an added extinguisher duplicates a serial (N-1)
**Status**: Completed
**Decision**: Accepted (2026-12-01). The visit and logout wait until the office fixes the duplicate.
**Priority**: 🟡 Medium
**Description**: A technician adds an extinguisher on the device that duplicates a serial number in the registry. The visit is blocked until the office fixes the duplicate, and the technician cannot log out until then.
**Impact**: The technician can be stuck with a visit and no logout until the office acts.
**Related Components**: SyncEngine, OfflineVisitsRepository, AccountViewModel
**Decision needed**: Accept that the visit (and logout) waits for the office to fix the duplicate, or let the technician continue and resolve it later?
**Estimated Effort**: Small (decision, then a small change if it changes)
**Related Issues**: MVP-011, PR #23

### [DEC-003] Wording for other technicians' changes (L-2)
**Status**: Planned
**Priority**: 🟢 Low
**Description**: The message about changes made by another technician also counts changes from before the owner of a visit was recorded, so old unowned rows can be included.
**Impact**: The message may describe changes the current technician did not make.
**Related Components**: OfflineVisitStore (visit owner), sync and logout copy
**Decision needed**: Which copy or policy should apply to unowned changes from before the owner was recorded?
**Estimated Effort**: Small
**Related Issues**: MVP-011, PR #23

---

## 📌 Features Planned

### [FEAT-004] Consent form and report signatures
**Status**: Planned
**Depends on**: maintenance report finalisation (REQUIREMENTS section 7.7; Phase 1 "Signatures")
**Scope**: During report finalisation on the technician's device, the customer reviews and signs the consent form, then reviews and signs the report, in one step or two consecutive steps, without leaving the workflow (REQUIREMENTS section 23.5). Consent records and report signatures are stored separately. The signed consent sets the customer's consent values (today typed by the office in the customer form).
**Done when**: A technician can collect both signatures on site in one flow, and both records can be consulted later.

### [FEAT-005] Maintenance reminder email
**Status**: Planned
**Depends on**: email provider (REQUIREMENTS section 21, item 9), maintenance schedule, customer consent to receive emails
**Scope**: One month before an installation's scheduled maintenance, send the customer an email reminder (REQUIREMENTS section 23.6).
**Done when**: Customers with consent receive the reminder one month ahead, once per scheduled maintenance.

### [FEAT-006] ERP integration
**Status**: Planned (future; which ERP and the field mapping are open, REQUIREMENTS section 21 item 10)
**Scope**: Transfer customer data (number, name, tax number, address, other details) from the company's ERP automatically. The customer number, already the ERP's, is the matching key (see TECHNICAL.md, Customers and installations).
**Done when**: Customers created or changed in the ERP appear in the application without typing them again.

### [FEAT-007] Configurable company profile for the reports
**Status**: Planned
**Depends on**: MVP-012 (report PDF)
**Scope**: The report PDF uses the client's images from its template, committed in `server/src/main/resources/report/` (`header.png`, `footer.png`, `certification.jpg`), and fixed company data in `CompanyProfile` (name, NIF, head office, branch, telephones, ANEPC registration, NP 4413). The header and footer images have the NIF, addresses and telephones baked in. Make all of it configurable by an administrator (REQUIREMENTS section 2 asks for these values in the backoffice): the logo, certification image and banners uploaded to the bucket, the text values stored in the database, and the header drawn from the logo plus the configured text so a change of address or telephone needs no new image. A report keeps the values it was issued with (copied into its snapshot, like the technician in charge's).
**Done when**: An administrator changes the company's logo, NIF, address or telephone in the app, new reports show the change, and reports already issued stay as they were.

### [FEAT-001] Offline Report Generation
**Status**: Planned
**Priority**: 🟡 Medium
**Description**: Generate maintenance reports from local data without needing server connection
**Impact**: Can prepare reports while offline, sync when online
**Related Components**: ReportGenerationUseCase, LocalDatabase, OfflineRepository
**Acceptance Criteria**:
- Reports can be generated offline
- Uses local data only
- Clearly marked as "Offline Report"
- Syncs when online

**Technical Notes**:
- Requires querying local SQLite database
- May need to limit date ranges for performance
- Document query performance expectations

**Estimated Effort**: Medium
**Related Issues**: None

---

### [FEAT-002] Equipment Barcode Printing
**Status**: On hold (2026-11-10): the application does not use QR codes or barcodes for now (REQUIREMENTS section 21, decision 24)
**Priority**: 🟢 Low
**Description**: Generate printable barcodes for equipment for bulk creation
**Impact**: Faster setup for new locations with multiple equipment
**Related Components**: BarcodeGeneratorUseCase, PrintService
**Acceptance Criteria**:
- Can generate QR/barcode PDF
- Can print directly to printer
- Supports batch printing
- QR codes match equipment database

**Technical Notes**:
- Consider using Zxing or similar library
- May need server-side generation for bulk
- Test printer compatibility across brands

**Estimated Effort**: Medium
**Related Issues**: None

---

### [FEAT-003] Technician Route Optimization
**Status**: Planned
**Priority**: 🟡 Medium
**Description**: Given technician's assigned equipment locations, suggest optimal route to minimize travel time
**Impact**: Increased technician productivity, reduced travel time/cost
**Related Components**: RouteOptimizerUseCase, MapsRepository, LocationEntity
**Acceptance Criteria**:
- Optimal route calculated based on current location
- Route displayed on map
- Time/distance estimates shown
- Works offline with cached map data

**Technical Notes**:
- May need Google Maps API integration
- Consider time windows for each visit
- Factor in lunch/break times

**Estimated Effort**: Large
**Related Issues**: None

---

## ✅ Completed Features

### Login & Authentication System (2026-10-01)
- Email/password authentication
- Token refresh mechanism
- Session management with timeouts
- Secure token storage
**Tests**: 95% coverage
**Documentation**: Updated in PROCESS_FLOWS.md with sequence diagram

---

### QR Code Scanning for Equipment (2026-09-28)
- Camera integration
- QR code validation
- Equipment lookup
- Error handling for invalid codes
**Tests**: 90% coverage
**Documentation**: Added to PROCESS_FLOWS.md

---

### Create Maintenance Visit (2026-09-25)
- Form for inspection data
- Equipment association via QR code
- Photo attachment
- Local database storage
- Pending sync flag
**Tests**: 88% coverage
**Documentation**: Complete in PROCESS_FLOWS.md

---

## How to Use This Document

1. **When planning sprint**: Pick items from the priority/status matrix
2. **When starting work**: Move item to "In Progress" and link to PR
3. **When PR opened**: Move to "In Review" with PR link
4. **When merged**: Move to "Completed" with merge date
5. **When reporting progress**: Update status and add notes

**Template for adding new issue**:
```
### [PREFIX-###] Short Title
**Status**: Planned
**Priority**: [🔴/🟠/🟡/🟢]
**Description**: [What is the issue]
**Impact**: [Why does it matter]
**Related Components**: [Which parts of code affected]
**Acceptance Criteria**:
- [Criterion 1]
- [Criterion 2]

**Technical Notes**: [Implementation hints, gotchas]
**Estimated Effort**: [Small/Medium/Large]
**Related Issues**: [Link to other issues]
```

---

## Statistics

- **Total Issues**: 50 (not counting the "Completed Features" list)
- **By status**: Completed 18 (CRITICAL-002 counted for the large-photo part), In Progress 5 (LOW-001, FOUND-009, FOUND-010, TECH-005, MVP-012), On hold 3, Planned 15, Closed 7 (FOUND-008, HIGH-001, HIGH-002, HIGH-003, MED-003, TECH-001, LOW-002), Done in PR #39 1 (HIGH-004), Done in PR #43 1 (HIGH-005)
- **By area**: Foundations 10, MVP 11, Features 7, Technical debt 5, Critical 2, High 5, Medium 3, Low 3, Decisions 3, UI 1

---

## Related Documentation

- Business requirements: See `REQUIREMENTS_EN.md`
- Process flows: See `PROCESS_FLOWS.md`
- Technical architecture: See `TECHNICAL.md`
- AI guidelines: See `AI_INSTRUCTIONS.md`
- Project navigation: See `CLAUDE.md`
