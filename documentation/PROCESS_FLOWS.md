# Process Flows

## Overview

This document describes the business logic flows and processes of the FireBook application. Each flow includes:
- Overview and purpose
- Sequence diagram showing interactions
- Step-by-step description
- Related business rules
- Affected entities/data

---

## Authentication & Login Flow

### Overview
The login flow handles user authentication using email and password credentials. It establishes a session and provides authentication tokens for subsequent requests.

### Sequence Diagram
```
┌─────────┐                ┌──────────────┐              ┌──────────────┐
│ Mobile  │                │ Login UseCase│              │ Auth Service │
│ App     │                │              │              │ (Backend)    │
└────┬────┘                └──────┬───────┘              └──────┬───────┘
     │                            │                             │
     │─── Enter Credentials ─────>│                             │
     │                            │                             │
     │                            │─── POST /login ────────────>│
     │                            │                             │
     │                            │                             │ Validate
     │                            │                             │ credentials
     │                            │                             │
     │                            │<─── Auth Token + Refresh ───│
     │                            │                             │
     │<─── Save Token & Refresh ──│                             │
     │                            │                             │
     │─── Show Home Screen ──────>│                             │
```

### Process Steps
1. User enters email and password
2. LoginUseCase validates input (not empty, valid email format)
3. Calls AuthRepository to authenticate
4. AuthRepository calls backend API with credentials
5. Backend validates credentials and returns authentication tokens
6. Tokens stored securely on the device (Android Keystore, iOS Keychain, browser session storage on the web)
7. User session established, app navigates to home screen
8. Future API calls include token in Authorization header

### Business Rules
- Email must be valid format
- Password must not be empty
- Email is not case-sensitive; password is case-sensitive
- Unknown email, wrong password, and inactive account give the same error, so the app cannot reveal which emails exist
- Failed login attempts are rate-limited: after 5 failures for an email within 15 minutes, login returns "too many attempts"
- Access tokens last 60 minutes and sessions 24 hours without a refresh (backend configuration)
- Refresh token used to obtain new access token without re-entering password. Each refresh token works once; reusing an old one ends the session
- Logout ends the current session on the server; other devices stay signed in
- Logout needs a connection: the device ends its session only after the server has. With no connection the app says a connection is needed to sign out, and the user stays signed in
- The signed-in user (ID, name, profiles, saved signature) is kept with the session, so after a restart with no connection the app still knows who is signed in

### API
See TECHNICAL.md, Authentication and sessions: `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `GET /auth/me`.

### Related Entities
- User (email, password hash)
- AuthToken (access_token, refresh_token, expires_at)
- Session (user_id, refresh_token_hash, created_at, last_refreshed_at, expires_at, revoked_at)
- Failed login (email, attempted_at)

### Affected Use Cases
- LoginUseCase
- ValidateEmailUseCase
- RefreshTokenUseCase (backend: RefreshSessionUseCase)
- Backend: LogoutUseCase, ValidateSessionUseCase, BootstrapAdminUseCase

### Storage/Database
- Local: access and refresh tokens in secure storage (Android Keystore, iOS Keychain, browser session storage on the web; see TECHNICAL.md)
- Backend: `users` (bcrypt password hashes), `sessions` (hashed refresh tokens), `failed_logins`

---

## User Management Flow

### Overview
Administrators create users and give each one or more profiles (REQUIREMENTS sections 3.1 and 23.1). A new user starts with a temporary password and must choose their own at the first login.

### Sequence Diagram
```
┌──────────────┐          ┌──────────────┐          ┌──────────────┐
│ Administrator│          │ Backend      │          │ New user     │
└──────┬───────┘          └──────┬───────┘          └──────┬───────┘
       │── POST /users ─────────>│                         │
       │   (email, name, roles,  │ store user,             │
       │                         │ must_change_password    │
       │<── temporary password ──│                         │
       │   (shown once)          │                         │
       │── hands it over ─────────────────────────────────>│
       │                         │<── POST /auth/login ────│
       │                         │── tokens, mustChange ──>│
       │                         │                         │ change password
       │                         │<── POST /auth/change-password
       │                         │── 204 ─────────────────>│
       │                         │                         │ home screen
```

### Process Steps
1. The administrator opens "Utilizadores" and creates a user with email, name, one or more profiles (checkboxes), and the NIF (required for a technician in charge, optional otherwise)
2. The backend stores the user with a temporary password and returns it once
3. The administrator hands the temporary password to the user
4. The user logs in; the response says the password must be changed
5. The app shows the change password screen; other features are refused by the backend until then
6. After the change, the user continues to the home screen
7. Later, the administrator can edit the user, deactivate them (ending their sessions), or reset the password (back to step 3)

### Business Rules
- Only administrators manage users
- Temporary passwords are shown once and never stored in readable form
- Passwords have 12 to 256 characters, and a new one must differ from the current one
- A user's permissions are those of all their profiles together; the technician in charge has the coordinator's
- Administrators cannot change their own profiles, deactivate themselves, or reset their own password; at least one active administrator always remains
- Deactivation and password resets end the user's sessions on every device; a password change ends the user's other sessions
- Users are deactivated, never deleted

### API
See TECHNICAL.md, User management: `GET /users`, `POST /users`, `PUT /users/{id}`, `POST /users/{id}/reset-password`, and `POST /auth/change-password`.

### Affected Use Cases
- Backend: ListUsersUseCase, CreateUserUseCase, UpdateUserUseCase, ResetUserPasswordUseCase, ChangePasswordUseCase
- Apps: GetUsersUseCase, CreateUserUseCase, UpdateUserUseCase, ResetUserPasswordUseCase, ChangePasswordUseCase (with UsersViewModel, UserFormViewModel, ChangePasswordViewModel)

### Storage/Database
- Backend: `users` (with `must_change_password`, `nif`, `signature`), `user_roles` (one row per profile), `sessions`

---

## Saved Signature Flow

### Overview
Each user saves their own signature once, on "A minha conta" (opened from their initials), and it is used on every report they sign (MVP-012).

### Process Steps
1. The user opens "A minha conta", which shows their name, email, profiles, and saved signature.
2. "Assinar" (or "Assinar novamente") opens the full-screen pad; closing it saves the drawing (`PUT /auth/me/signature`). This needs a connection; a failed save keeps the drawing for "Tentar novamente".
3. From then on a technician concludes visits with it, and, if they hold the technician in charge or coordinator profile, they are offered to whoever concludes a visit (`GET /signers`, and the offline package).

### Business Rules
- Only the user sets their own signature; an administrator cannot.
- Replacing it never changes a report already issued: each report keeps the copy taken at validation.
- The same screen has the change of password, the offline data (technicians, Android), the appearance, the version, and logout.

### Related Entities
- User (signature)

### Affected Use Cases
- Server: SaveOwnSignatureUseCase, ListSignersUseCase
- App: SaveSignatureUseCase, GetSignersUseCase (AccountViewModel, VisitConcludeViewModel)

### Storage/Database
- Server: `users.signature` (migration V12)
- App: kept with the stored session, so it is known offline

---

## Customer and Installation Registration Flow

### Overview
The office registers customers and their installations before maintenance can be planned (REQUIREMENTS sections 4.2 and 4.3). Technicians look them up.

### Process Steps
1. An administrator, coordinator, or administrative user opens "Clientes" and creates a customer: number, name, NIF, billing address, contacts, status, sending preferences, notes
2. The app checks the form (required fields, NIF check digit, postal code, emails) and the server checks it again; a number already in use is refused
3. The customer's details open; from there the office adds installations: location, access, site contact, periodicity, planned month, usual technician
4. Later edits replace the record and record who changed it and when; making a customer inactive or blocked is confirmed first
5. Maintenance technicians search customers and open their installations, without editing

### Business Rules
- Customers and installations are never deleted; they become inactive (or blocked, for customers)
- The customer number is the one the ERP assigned, typed by the office, unique regardless of case
- A blocked customer (outstanding payment) keeps its maintenance scheduled and visible; the apps flag it on the customer and its installations, and the maintenance is not carried out until the invoice is paid
- The usual technician must be an active coordinator, technician in charge, or maintenance technician

### API
See TECHNICAL.md, Customers and installations: `GET/POST /customers`, `GET/PUT /customers/{id}`, `POST /customers/{id}/installations`, `GET/PUT /installations/{id}`, `GET /technicians`.

### Affected Use Cases
- Backend: SearchCustomersUseCase, GetCustomerUseCase, CreateCustomerUseCase, UpdateCustomerUseCase, GetInstallationUseCase, CreateInstallationUseCase, UpdateInstallationUseCase, ListTechniciansUseCase
- Apps: SearchCustomersUseCase, GetCustomerUseCase, SaveCustomerUseCase, GetInstallationUseCase, SaveInstallationUseCase, GetTechniciansUseCase

### Storage/Database
- Backend: `customers`, `customer_contacts`, `installations` (migration V4)

---

## Extinguisher Registry Flow

### Overview
Each extinguisher in an installation is registered with a permanent identity and history (REQUIREMENTS section 4.4), so maintenance can later be recorded against it. Technicians look extinguishers up.

### Process Steps
1. An administrator or coordinator opens an installation's extinguishers and adds one: identification and serial numbers, type and capacity, weights, dates, location, permanent notes
2. The app checks the form and the server checks it again; a number in use in the installation or a serial number already registered is refused
3. The details show when the hydraulic test and the charge are next due, flagged when due within the warning period or overdue
4. Registry changes, from "Mais ações": remove temporarily (optional reason) and reactivate; replace by another extinguisher of the installation (both linked); transfer to another installation; scrap (reason required, final)
5. Each change is recorded with who made it and when; nothing is deleted

### Business Rules
- Extinguishers are never deleted; scrapped and replaced ones stay in the installation's list, and transferred ones stay listed in the installation they left
- Only extinguishers in service (active or removed) keep their identification number reserved in the installation
- A scrapped extinguisher cannot be reactivated, transferred, or replaced
- Who manages, uniqueness, types, transfer scope, and due date intervals are defaults to confirm with the client (decisions 13 and 23)

### API
See TECHNICAL.md, Extinguisher registry: `GET/POST /installations/{id}/extinguishers`, `GET/PUT /extinguishers/{id}`, `POST /extinguishers/{id}/remove|reactivate|scrap|replace|transfer`, `GET /installations?query=`.

### Affected Use Cases
- Backend: ListExtinguishersUseCase, GetExtinguisherUseCase, CreateExtinguisherUseCase, UpdateExtinguisherUseCase, ChangeExtinguisherStatusUseCase, SearchInstallationsUseCase
- Apps: ListExtinguishersUseCase, GetExtinguisherUseCase, SaveExtinguisherUseCase, ChangeExtinguisherStatusUseCase, SearchInstallationsUseCase

### Storage/Database
- Backend: `extinguishers`, `extinguisher_events` (migration V5)

---

## Maintenance Planning Flow

### Overview
The office and technicians see which installations are due for maintenance each month, which are overdue, and which have no plan yet, and the dashboard warns ahead of time (REQUIREMENTS sections 5.1 to 5.3).

### Process Steps
1. The office sets each installation's periodicity and planned month and, until visits are recorded in the application, the date of its last maintenance
2. The next maintenance is worked out from those: the first planned month at least half a period after the last maintenance
3. The dashboard shows this month's counts and the alerts: 60 and 30 days before the due month, during it, on its last day, and once overdue
4. The monthly listing ("Planeamento") shows the installations due in a chosen month, those overdue, and those unscheduled, filtered by customer, city, municipality, or technician
5. Technicians can restrict both to their installations (where they are the usual technician)

### Business Rules
- Only active installations of customers that are not inactive are planned; blocked customers stay planned and are flagged
- An overdue installation is listed as overdue only, not projected into later months
- The days before which alerts start are configurable
- The rules are decision 25, to confirm with the client

### API
See TECHNICAL.md, Maintenance planning: `GET /planning`, `GET /planning/summary`, and `lastMaintenanceOn` / `nextMaintenance` on installations.

### Affected Use Cases
- Backend: ListPlanningUseCase, PlanningSummaryUseCase, ListDueExtinguishersUseCase, CreateInstallationUseCase, UpdateInstallationUseCase
- Apps: GetPlanningUseCase, GetPlanningSummaryUseCase, GetDueExtinguishersUseCase, SaveInstallationUseCase

### Storage/Database
- Backend: `installations.last_maintenance_on` (migration V6)

---

## Maintenance Visit Flow

### Overview
A technician carries out an installation's yearly maintenance (MVP-007, REQUIREMENTS sections 6 and 7): prepares it, opens it, records every extinguisher, and concludes it on site with the signatures. Equipment is found by the customer number and the extinguisher's number (there are no QR codes, decision 24). For now the app works online; offline work on Android comes later (Offline Sync Flow), and visits were designed so it can be added without changing them.

### Sequence Diagram
```
┌──────────────┐             ┌─────────────────┐          ┌──────────────┐
│ Technician   │             │ Server          │          │  Registry    │
│ (App)        │             │                 │          │              │
└──────┬───────┘             └────────┬────────┘          └──────┬───────┘
       │── Iniciar manutenção ───────>│                          │
       │<── Totals by operation ──────│                          │
       │── Confirm/correct, workshop >│                          │
       │<── Visit open (in progress) ─│                          │
       │── Each extinguisher ────────>│                          │
       │   (or a quick outcome)       │── Replace (at once) ────>│
       │── Add one on site / move ───>│── Create / transfer ────>│
       │── Concluir: signers ────────>│                          │
       │<── Technicians in charge, ───│                          │
       │    coordinators              │                          │
       │── Submit: technician and ───>│ check the chosen signers │
       │   customer signatures,       │                          │
       │   chosen signers             │                          │
       │<── A aguardar validação ─────│                          │
       │                              │                          │
┌──────┴───────┐                      │                          │
│ Coordinator, │                      │                          │
│ TIC or admin │── Review, correct ──>│                          │
│              │── Validar ──────────>│── Dates, last maint., ──>│
│              │                      │   out of service         │
│              │                      │ number + snapshot (same  │
│              │                      │ transaction), then draw  │
│              │                      │ and store the PDF        │
│              │<── Report number ────│                          │
└──────────────┘                      │                          │
```

### Process Steps
1. From an installation, "Iniciar manutenção" (administrators, coordinators, technicians in charge, and maintenance technicians). An installation with a visit in progress continues it instead.
2. The preparation shows totals by operation, not summed: every active extinguisher's annual maintenance, the charges and hydraulic tests due by the end of the month, and the forecast of new extinguishers (out of service, or rejected and not left operational last time). "Corrigir" removes charges or hydraulic tests from the plan.
3. The opening form: date and time, the technician, the workshop (fixed or mobile), and the contacts to confirm. Opening the visit lists the installation's active extinguishers, each with its planned operations.
4. For each extinguisher (step by step on phones, all at once beside the list on wide screens): measures, with the previous visit's values and "Igual ao anterior"; the 13 verifications (S, N, N/A, "Tudo S"); installation conditions; operations, parts, observations; APV or REJ. REJ needs at least one rejection reason, each with component, description, and recommended action, and whether the extinguisher stayed operational.
5. Or a quick outcome: "Não encontrado", "Inacessível", "Retirado para oficina", or "Substituir por outro", which links both extinguishers in the registry at once.
6. "Adicionar extintor" registers one missing from the registry; if its serial number belongs to another installation, "Mover para aqui" transfers it.
7. "Concluir manutenção" lists what still blocks it; then the summary, the signatures, and "Submeter para validação":
   - the maintenance technician is whoever concludes the visit, even if someone else opened it: their saved signature is used; with none, they sign on the pad;
   - "Técnico responsável" and "Técnico coordenador" are chosen among the active users of that profile with a saved signature: one is chosen automatically, several are for the technician to choose, and with none that line stays blank and the screen says so;
   - the customer signs on site and their name is typed.
8. A submitted visit waits for validation; nothing reaches the registry yet.
9. A Coordinator Technician, a technician in charge, or an Administrator opens "Validação de manutenções" from the dashboard, reviews the visit (what was recorded, the rejections, the signatures), and corrects an extinguisher's record if needed, giving a reason that is kept with who and when (MVP-009, REQUIREMENTS section 21, decision 27).
10. "Validar manutenção" updates the registry: the installation's last maintenance, the charge and hydraulic test dates, and extinguishers taken to the workshop go out of service. A validated visit no longer changes, and the next visit shows its values as the reference.
11. In the same step the server gives the visit a report number (`<prefix> <year>/<number>`, for example `PROV 2026/0001`, unique and never reused) and freezes the data the report prints, so a visit is validated together with its report or not at all. Afterwards it draws the PDF (the Termo and the equipment pages, ORIGINAL then CÓPIA, with the chosen signers' names and saved signatures and the technician in charge's NIF) and stores it in the bucket; if that fails, the validation stands and the PDF is rebuilt, identical, the first time someone opens it (MVP-012).
12. Every signed-in profile opens "Relatório <número>" from the validated visit, the installation's "Relatórios", or the extinguisher's "Histórico". A provisional number is marked "Provisório". Reports are read online only.

### Business Rules
- One visit in progress per installation.
- Concluding needs, for every extinguisher, a result or a quick outcome; with a result, all 13 verifications answered; REJ with a reason; a non-conforming installation condition with an observation.
- APV is unavailable while a blocking rejection reason is set.
- Signatures: the maintenance technician's and the customer's, with the customer's legible name, are required; the app asks for a technician in charge and a coordinator when someone can be chosen (the server accepts a visit without them, and those lines of the report stay blank). When the app cannot obtain who can sign (no connection and none kept on the device), the visit can be concluded without them, and the screen says so.
- The server accepts a chosen signer only if they are an active user of that profile with a saved signature (`invalid_signer`).
- A visit concluded before the signers were chosen keeps its on-site coordinator signature and name, and its Termo has blank lines.
- A submitted visit cannot change.
- The previous values shown are those of the last submitted visit, and they never change.

### Related Entities
- Visit (installation, status, workshop, technician, date, signatures, technician in charge, coordinator)
- Report (number, snapshot, PDF)
- VisitExtinguisher (measures, checks, conditions, operations, result, rejections, quick outcome)
- Workshop, RejectionReason (configuration)

### Affected Use Cases
- Server: PrepareVisitUseCase, OpenVisitUseCase, GetVisitUseCase, SaveVisitRecordUseCase, AddExtinguisherToVisitUseCase, SubmitVisitUseCase, ListSignersUseCase, CorrectVisitRecordUseCase, ValidateVisitUseCase, IssueReportUseCase
- App: PrepareVisitUseCase, OpenVisitUseCase, GetVisitUseCase, GetVisitInProgressUseCase, SaveVisitRecordUseCase, AddVisitExtinguisherUseCase, SubmitVisitUseCase, GetSignersUseCase

### Storage/Database
- Server: `maintenance_visits`, `visit_extinguishers`, `workshops`, `rejection_reasons` (migration V8), `visit_corrections` (V9), `visit_reports` (V11), and the visit's chosen signers (V12); report PDFs in the bucket
- App: on Android, visits are kept on the device and sent later (see Offline Sync Flow); iOS and the web store nothing

---

## Offline Sync Flow

### Overview
Android only (MVP-011). Before leaving, the technician downloads their installations ("Preparar para sair"). With no connection, a visit is opened, recorded and submitted on the device; each change is saved on the device and queued in the outbox. When the connection returns, the app sends the outbox in order, and the server applies each change once. iOS and the web work online only.

### Sequence Diagram
```
┌──────────┐        ┌──────────────────┐        ┌────────────┐        ┌──────────┐
│Technician│        │ Android app      │        │ SyncEngine │        │ Backend  │
│          │        │ (offline repo)   │        │            │        │ API      │
└────┬─────┘        └────────┬─────────┘        └─────┬──────┘        └────┬─────┘
     │ Preparar para sair    │                        │                    │
     │──────────────────────>│─ GET /technician/offline-package ─────────>│
     │                       │<─ installations, extinguishers, workshops ─│
     │                       │  (replaces the earlier package)            │
     │   (no connection)     │                        │                    │
     │ Open, record, submit  │                        │                    │
     │──────────────────────>│ save visit + outbox row│                    │
     │<─ "Sem ligação · N    │ (one transaction)      │                    │
     │   alterações guardadas│                        │                    │
     │   no dispositivo"     │                        │                    │
     │                       │                        │                    │
     │   (connection back, or every 15 min, or "Enviar agora")             │
     │                       │───────── pass ────────>│                    │
     │                       │                        │─ POST visits ─────>│ (device visitId, visitDate)
     │                       │                        │─ PUT record ──────>│ (If-Match: version)
     │                       │                        │─ POST extinguisher>│ (device extinguisherId)
     │                       │                        │─ POST submit ─────>│
     │                       │                        │<─ 2xx: row removed │
     │                       │                        │<─ 409: conflict ───│ (that visit stops)
     │<─ "Tudo enviado", or the conflict / failure card ─│                  │
```

### Process Steps
1. The technician taps "Preparar para sair" on the home screen. The app downloads their usual installations whose maintenance is due this month or overdue, with who can sign as technician in charge and coordinator, and replaces the earlier download. After 7 days the card asks for a new download.
2. With no connection, opening a visit of a downloaded installation creates it on the device with a device ID and the device's date. An installation that was not downloaded gives "no connection", unless the device already holds a visit in progress for it: the start screen then leads to that visit. After a restart with no connection the app still knows the signed-in technician, so "Iniciar manutenção" stays available.
3. Each record, added extinguisher and the submission is saved on the device and queued in the outbox, in the same transaction. The header shows how many changes wait.
4. A sync pass starts when a network becomes available, every 15 minutes while changes can be sent (WorkManager), or on "Enviar agora". It sends one visit at a time, each visit's changes in order.
5. On success the change leaves the outbox and the device keeps the server's visit. A change sent again after a lost reply (the app was closed mid-send) is accepted with no effect.
6. With no response, the pass stops and every change stays for the next try.
7. A refusal or a server error stops that visit only ("Não foi possível enviar. Tente novamente."); the other visits are sent. A server error or a lost connection is tried again on the next pass. A change the server refuses for good is not sent again in the background: it waits until the technician taps "Tentar novamente" or "Enviar agora", or is tried again by itself when the app opens and after each package refresh, in case the office fixed the cause meanwhile. Until then the home shows that visit as «Por resolver: veja "Sincronização"».
8. A conflict stops that visit, with one message per kind: the visit was changed on another device ("Esta manutenção foi alterada noutro dispositivo."), it is no longer in progress on the server ("Esta manutenção já foi concluída no servidor e não aceita mais alterações."), the server already has another visit in progress for the installation ("Já existe no servidor outra manutenção em curso nesta instalação."), or an added extinguisher is registered in another installation ("Um extintor acrescentado nesta manutenção está registado noutra instalação."). The technician chooses "Manter a minha versão" (send the device's records over the server's) or "Ver a versão do servidor" (after a confirmation that says how many queued changes of that visit are dropped).
9. If the server no longer has a visit it once had, the device keeps the records; they are discarded only if the technician confirms (the confirmation says how many changes are lost).
10. An extinguisher added offline with a number or serial number the installation already has is refused on the device, as online. If the server still refuses a queued add as a duplicate, the visit stops with that message and "Remover este extintor" (after a confirmation) drops only that extinguisher, its add and its records; the visit's other changes are then sent. If another extinguisher of the visit is recorded as replaced by it, the removal is refused with that reason (removing it would leave the replacement refused for good); the visit waits until the office corrects the duplicate and the technician taps "Tentar novamente".
11. If the server refuses a submission because someone chosen can no longer sign, or because the technician's signature is missing, "Concluir de novo" puts the visit back in progress on the device, keeping the records and the customer's signature, and the technician chooses again.
12. A visit's changes are sent only while the technician who made them is signed in; under another technician they wait ("N alterações aguardam o técnico que as registou"), and that technician cannot change the visit meanwhile. While the app cannot tell who is signed in, no change is saved and nothing is sent. Logout (from the account menu, and from the forced change-password screen) always needs a connection, and is refused while any change waits on the device, whoever made it: the app says how many of the signed-in technician's changes wait (changes of another technician are mentioned apart, not counted as theirs) and, when online, offers "Enviar agora"; with no connection the technician cannot log out. Nothing is deleted. Clearing the app's data loses the changes not yet sent; the technician enters them again after the next login.

### Business Rules
- The server is the authority: nothing on the device numbers or closes a report.
- Each visit write is safe to repeat on the server: the same visit ID, the same record, the same extinguisher ID, the same submission. There is no separate idempotency key.
- A visit opened offline keeps the date it was opened on the device, if not in the future.
- Records made on site are never dropped without the technician's confirmation.
- The data on the device is encrypted (SQLCipher, key protected by the Android Keystore). Only if the key is gone (the Keystore no longer has it, or it is no longer stored) is the device data deleted, and the technician is told once that the changes not yet sent were lost. Any other problem opening it keeps the data: the app works online and says "Trabalho sem ligação indisponível" until a later start opens it.

### Related Entities
- Device: `package_meta`, `package_installation`, `local_visit`, `outbox`, `sync_log`
- Server: `maintenance_visits`, `visit_extinguishers` (with `version`, migration V10)

### Affected Use Cases
- `DownloadOfflinePackageUseCase`, `OfflineVisitsRepository`, `SyncEngine` (`syncOnce`, `keepMine`, `useServer`, `discardLocal`)
- Server: `OpenVisitUseCase` (device ID and date), `SaveVisitRecordUseCase` (`If-Match`), `CreateExtinguisherUseCase` (device ID), `SubmitVisitUseCase` (repeat accepted), `OfflinePackageUseCase`

### Storage/Database
- Device: the encrypted offline database; the outbox holds what is not yet sent
- Backend: authoritative state after each change is applied

---

## Report Generation Flow

### Overview
Manager/Administrator generates maintenance reports showing equipment status, compliance, and technician performance across locations.

### Sequence Diagram
```
┌─────────────┐            ┌──────────────────┐        ┌──────────────┐
│ Manager/Web │            │ Report Generation│        │ Backend      │
│ Dashboard   │            │ UseCase          │        │ Database     │
└────────┬────┘            └────────┬─────────┘        └───────┬──────┘
         │                          │                          │
         │─ Select Date Range ─────>│                          │
         │  & Location(s)           │                          │
         │                          │                          │
         │                          │─ Query Visits ──────────>│
         │                          │  (date range, location)  │
         │                          │                          │
         │                          │<─ Visit Records ─────────│
         │                          │                          │
         │                          │ Calculate Metrics:       │
         │                          │ - Compliance rate        │
         │                          │ - Equipment status       │
         │                          │ - Overdue visits         │
         │                          │                          │
         │<─ Report Generated ──────│                          │
         │  (PDF/Excel)             │                          │
         │                          │                          │
         │─ Download/Email ────────>│                          │
```

### Process Steps
1. Manager selects report type (Compliance, Equipment Status, Technician Performance)
2. Selects date range and location(s)
3. ReportGenerationUseCase queries backend for visit data
4. Calculates metrics:
   - Compliance percentage (visits completed / scheduled × 100)
   - Equipment status summary (Good/Fair/Poor/Overdue)
   - Technician performance (visits completed, quality metrics)
   - Outstanding/overdue maintenance
5. Generates report in requested format (PDF, Excel)
6. Includes charts/graphs visualizing trends
7. Report can be downloaded or emailed
8. Report saved for audit trail

### Business Rules
- Only managers/administrators can generate reports
- Reports based on completed/synced visits only
- Compliance calculated per location and time period
- Overdue visits: more than 30 days since last maintenance
- Equipment status reflects most recent visit
- Technician performance shows completion rate and quality metrics
- Reports include timestamp and generated-by information for audit

### Related Entities
- MaintenanceVisit (queried for report data)
- Location (grouped by)
- Equipment (status tracked)
- Technician (performance metrics)
- Report (generated_at, generated_by, format, date_range)

### Affected Use Cases
- GenerateComplianceReportUseCase
- GenerateEquipmentStatusReportUseCase
- GenerateTechnicianPerformanceReportUseCase
- ExportReportUseCase

### Storage/Database
- Backend: All visit and equipment data
- Report storage: Generated reports archived for audit trail

---

## Template for New Flows

### Overview
[Brief description of what the flow does]

### Sequence Diagram
```
[ASCII or text-based sequence diagram showing interactions between actors and systems]
```

### Process Steps
1. [First step]
2. [Second step]
3. [Continue...]

### Business Rules
- [Rule 1]
- [Rule 2]
- [Rule N]

### Related Entities
- [Entity 1] (key fields)
- [Entity 2] (key fields)

### Affected Use Cases
- [UseCase1]
- [UseCase2]

### Storage/Database
- Local: [What's stored locally]
- Backend: [What's stored on server]

---

## Related Documentation

- Business requirements: See `REQUIREMENTS_EN.md`
- Technical implementation: See `TECHNICAL.md`
- Issue tracking: See `ISSUES_TO_FIX.md`
- Project navigation: See `CLAUDE.md`
