# Requirements - Fire Safety Systems (SCIE) Maintenance Application

**Company:** Alarmes 24 - Proteção e Incêndios, Lda.  
**Desired Technology:** Kotlin Multiplatform  
**Document Version:** 2.0  
**Date:** 29-08-2026  
**Status:** Functional and technical requirements for development

## 1. Objective

Develop an application to manage customers, installations, and Fire Safety Systems in Buildings (SCIE) equipment, plan and execute maintenance, maintain annual history, and generate PDF reports.

The solution must allow technicians, when starting a maintenance task, to automatically retrieve data and results from the customer's last intervention, confirm or update each piece of equipment, and issue a Individualized Extinguisher Maintenance Report according to the provided template.

## 2. Scope

### 2.1 Equipment covered

The initial application is intended **exclusively for extinguisher maintenance according to NP 4413**. Hose reels, hydrants, signage, emergency lighting, fire-rated doors, detection, smoke extraction, and other SCIE systems are expressly outside the scope of this version.

The possibility of adding other systems should be kept as an idea for future evolution, to be evaluated only after the extinguisher application is implemented and validated. This future preparation should not increase the functional complexity or cost of the current MVP.

### 2.2 Platforms

- Android mobile application for technicians, using Kotlin Multiplatform and Compose Multiplatform;
- Backoffice for administration and Responsible Technician, preferably web or desktop in Compose Multiplatform;
- Shared code for business rules, models, validations, data access, synchronization, and report data generation;
- Architectural preparation for future iOS application, without making it mandatory in the MVP;
- Centralized backend service and remote database.

## 3. Profiles and permissions

### 3.1 Administrator

- Manage users, profiles, and permissions;
- Configure company data, certifications, workshops, documentary series, and PDF models;
- Consult, create, edit, and archive any record;
- Validate and close interventions;
- Issue, reissue, and cancel documents, maintaining history;
- Export data and consult audit logs.

### 3.2 Maintenance Coordinator Technician

- Manage customers, installations, and equipment;
- Plan, assign, and validate interventions;
- Consult anomalies, reports, and history;
- Sign or validate the report as Coordinator Technician;
- Correct interventions not yet closed;
- Authorize reopening of closed documents.

The Coordinator Technician participates and performs maintenance together with the Maintenance Technician, both being identified and signing the report.

### 3.2.1 Technician in charge

The company's technician in charge ("técnico responsável"), who signs the statement of responsibility of the report (section 8.4.1). Decided 2026-12-21:

- Always holds ANEPC recognition. The Coordinator Technician may not hold it;
- Has every permission of the Coordinator Technician;
- Must have a tax number (NIF) on their user, typed by an administrator, because the statement of responsibility prints it. It is optional for other users.

### 3.3 Maintenance Technician

- Consult assigned interventions;
- Access customer data and previous maintenance data;
- Identify equipment by the customer number and the extinguisher's number (no QR codes, decision 24);
- Execute checklists, record results, materials, photographs, and observations;
- Sign the intervention;
- Collect customer signature;
- Generate a report preview.

### 3.4 Administrative

- Create and update customers and installations;
- Consult alerts and maintenance listings;
- Schedule interventions and assign technicians;
- Issue and send validated reports;
- Not alter technical results of closed interventions.

### 3.5 Several profiles, saved signatures, and account

Decided 2026-12-21:

- A person can hold several profiles at once (for example technician in charge and maintenance technician), chosen by an administrator. Their permissions are those of all their profiles together;
- Each user saves their own signature once in the application, and can replace it later. Nobody else can set it. It is used in every report they sign, so they do not sign each maintenance by hand. The customer still signs on site;
- When concluding a maintenance (section 7.7), the technician chooses the technician in charge and the Coordinator Technician among the active users of each profile who have a saved signature. With only one, that person is chosen automatically; with none, that signature line stays blank and the maintenance can still be concluded;
- Every user has an account screen: name, email and profiles (changed only by an administrator), their saved signature, change of password, the data kept for offline work (technicians, Android), appearance (system, light, or dark), the application version and environment, and logout.

## 4. Data structure

### 4.1 Service provider company

The following data must be configurable and never hardcoded:

- Legal name and commercial name;
- Tax number (NIF);
- Logo;
- Head office address;
- Contacts and email;
- ANEPC registration number;
- NP 4413 certification identification and logo;
- Certifying entity and respective logo;
- Certification number/code;
- Fixed workshops: designation, address, and identification;
- Mobile workshops: license plate and identification;
- Template model, revision, and internal document code;
- Report series and numbering rules;
- Tax/documentary data required for issuance, including ATCUD when applicable.

The header of the provided template should be replaced with the identity of **Alarmes 24 - Proteção e Incêndios, Lda.**. Tax number, registrations, certifications, logos, and other data should be entered in the backoffice before production launch.

### 4.1.1 Registration and qualifications

The application must control:

- Company registration number with ANEPC;
- Activity and authorized scope for extinguisher maintenance;
- Registration validity/renewal date, when applicable;
- NP 4413 Certificate, certifying entity, number, scope, and validity;
- Digital certificate of each certification;
- Recognized Responsible Technician for extinguishers and respective validity;
- Authorized Coordinator Technician and Maintenance Technicians;
- Initial and continuing training, certificates, and validity dates;
- Authorized fixed and mobile workshops;
- Measurement equipment subject to calibration, serial number, and certificate validity.

The system must prevent or subject to administrative authorization the issuance of an official report when the entity registration, NP 4413 certification, mandatory qualification, or required calibration has expired.

### 4.2 Customer

- Immutable internal identifier;
- Customer number: the number the company's ERP already assigned, typed by the office; unique;
- Name or company denomination;
- Tax number/Company ID;
- Billing address;
- Postal code, city, municipality, and district;
- Main contact;
- Telephone and email;
- Additional contacts;
- Status: active, inactive, or blocked. A customer is blocked when, for example, an invoice for a previous service is unpaid. The customer's maintenance stays in the schedule and visible to the technician, but the application clearly shows that the customer is blocked: the technician tells the customer that there is an outstanding payment and that the maintenance cannot be done until the overdue invoice is paid;
- Administrative observations;
- Consents: use of the customer's personal data exclusively within the application, and receiving maintenance reports by email. The customer gives them by signing a consent form on site (section 23.5);
- Creation date and last modification date.

### 4.3 Installation

A customer can have multiple installations.

- Internal identifier;
- Associated customer;
- Place name/designation;
- Complete address;
- On-site contact;
- Building, block, floor, and zone;
- Optional GPS coordinates;
- Access instructions;
- Standard maintenance periodicity;
- Planned maintenance month;
- Usual technician or team;
- Installation status;
- Technical observations.

### 4.4 Extinguisher registry

Each extinguisher must maintain permanent identity and own history.

- Internal UUID identifier;
- Visible identification number;
- Registry number;
- ~~Unique QR Code~~ (not used, decision 24);
- Serial number;
- Brand/manufacturer;
- Extinguisher type/extinguishing agent;
- Capacity in kg or liters;
- Manufacturing date;
- Date of last hydraulic test;
- Date of last charge;
- Chemical powder batch, for powder extinguishers (the batch of the last charge; it changes when the extinguisher is charged);
- Extinguisher status;
- Extinguisher pressure in bar, when applicable;
- Tare, nominal charge, and expected weight, when applicable;
- Detailed location;
- Associated customer and installation;
- Building, block, floor, and zone;
- Service entry date;
- Equipment photograph and location photograph (JPEG, PNG, or WebP, up to 10 MB; administrators and coordinators add and replace them, and replaced or deleted photos stay in the history);
- Registry status: active, temporarily removed, replaced, scrapped, or transferred;
- Equipment that replaces or was replaced by;
- Permanent observations;
- Creation and modification dates and respective users.

An extinguisher with history should not be physically deleted. Deactivation must preserve all previous interventions.

## 5. Maintenance planning and alerts

### 5.1 Annual rule

- Each installation must have an annual maintenance month;
- The next maintenance must be calculated from the date of validated maintenance and the configured periodicity;
- By default, the periodicity is annual;
- The calculation must allow for exceptions and additional periodicities in the future;
- Changing the future date cannot modify the history.

### 5.2 Alerts

The system must create configurable automatic alerts, for example:

- 60 days before;
- 30 days before;
- On the first day of the planned month;
- On the deadline;
- After the deadline, as overdue maintenance.

Alerts should appear on the dashboard and can, through future configuration, be sent via email or push notification.

### 5.3 Monthly listing

The user should be able to obtain a list of customers/installations with maintenance:

- Scheduled for a specific month and year;
- Overdue;
- To be scheduled;
- Scheduled;
- In progress;
- Completed awaiting validation;
- Validated with issued report;
- Canceled or postponed.

Minimum filters: month, year, customer, city, municipality, technician, status, equipment type, and priority.

Minimum exports: PDF, CSV, and XLSX.

### 5.4 Schedule

- Create intervention from alert or listing;
- Select customer, installation, date, technician, and workshop;
- Display total number of planned equipment;
- Allow rescheduling with reason and history;
- Prevent two simultaneous interventions assigned to the same technician, unless authorized.

## 6. Recovery of previous year's data

When selecting a customer/installation for new maintenance, the application must:

1. Locate the last validated intervention;
2. Create the new intervention with the current list of active equipment;
3. Present, in reference mode, the data from the last maintenance of each piece of equipment;
4. Pre-fill registry data that normally does not change;
5. Require the technician to confirm or update the technical fields of the new intervention;
6. Flag new, removed, transferred, or not found equipment;
7. Keep the previous values immutable in the history;
8. Clearly indicate the origin and date of copied data.

The system should not simply duplicate the old report. It should generate a new working version linked to the previous intervention and require confirmation of current results.

### 6.1 Quantitative summary before maintenance

Immediately after selecting the customer and installation, the application must analyze the registry, the last intervention, and applicable deadlines and present a simple summary with:

- Total quantity of extinguishers to consider in maintenance;
- Quantity of annual maintenance to be performed;
- Quantity of charges to be performed;
- Quantity of hydraulic tests to be performed;
- Estimated quantity of new extinguishers to consider;
- List of extinguishers included in each quantity;
- Reason that placed each extinguisher in its respective category;
- Possibility to confirm or correct the forecast before opening the intervention.

The same extinguisher may be included in maintenance and, simultaneously, need charging or hydraulic testing. Therefore, totals must be presented by operation and not summed as if they necessarily represent distinct equipment.

The indication of new extinguishers corresponds to a forecast of needs identified in the registry or in service preparation. The final decision should be confirmed during the intervention.

### 6.2 Configurable normative rules

Periodicities, operations, checklists, and rejection criteria should not be fixed in code. The backoffice should allow maintaining sets of rules with:

- Standard/reference, including NP 4413;
- Applicable edition or version;
- Start and end date of application;
- Type, agent, and capacity of covered extinguisher;
- Required operation and periodicity;
- Selection criteria for maintenance, charging, hydraulic test, or new equipment;
- Mandatory checklist fields;
- Associated rejection criteria;
- Status: draft, active, or replaced;
- User who approved activation.

Each intervention must preserve the exact version of the rule set used. Updating rules can never retroactively alter previous reports.

## 7. Maintenance execution

### 7.1 Opening

- Selection from schedule or customer search;
- Confirmation of installation and contacts;
- Selection of fixed or mobile workshop;
- Registration of time, technician, and GPS location, when authorized;
- Prior synchronization of data for offline work.

### 7.2 Equipment identification

- ~~QR Code reading~~ (not used, decision 24): the technician finds the customer by its number and the extinguisher by its number;
- Search by identification number, registry, or serial;
- Inclusion of new extinguisher on-site;
- ~~Duplicate QR Code detection~~ (not used, decision 24);
- Alert if equipment belongs to another installation;
- Possibility to replace an extinguisher while maintaining the relationship between both.

### 7.3 Checklist values

Each verification must accept:

- Y - Yes / Compliant;
- N - No / Non-compliant;
- N/A - Not applicable;
- Not verified, only while the intervention is in draft.

Closure must be blocked when a mandatory field is marked as not verified.

### 7.4 Extinguisher report verifications

The provided template requires, per extinguisher:

| Code | Field | Value type |
| --- | --- | --- |
| CV | Pin conformity | Y / N / N/A |
| MD | Hose conformity | Y / N / N/A |
| PQ | Chemical powder conformity | Y / N / N/A |
| VM | Handles conformity | Y / N / N/A |
| TP | Dip tube conformity | Y / N / N/A |
| SU | Extinguisher support conformity | Y / N / N/A |
| IF | Operating conformity | Y / N / N/A |
| BA | Base conformity | Y / N / N/A |
| ES | Extinguisher tightness conformity | Y / N / N/A |
| SE | Extinguisher safety confirmation | Y / N / N/A |
| TC | Charge tolerance conformity | Y / N / N/A |
| CE | Extinguisher CE mark conformity | Y / N / N/A |
| ME | Extinguisher manometer conformity | Y / N / N/A |

The template's legend does not explain `SE`; the company confirmed it is the extinguisher safety confirmation ("Confirmação de segurança do extintor", decision 4, section 21), and the report legend must include it.

Which of these verifications apply, and which are mandatory, depends on the extinguisher's agent and characteristics, per the applicable NP 4413 (decision 11). The company's official extinguisher maintenance report is the basis for the final checklists.

### 7.5 Result per extinguisher

- Final weight in kg;
- Replaced parts;
- Operation performed;
- Free observation;
- Final result: APV - Approved or REJ - Rejected;
- Before/after photographs, optional or mandatory according to rule;
- Anomalies found;
- Consumed materials;
- Need for quotation or corrective action;
- Technician identification and date/time.

The REJ result must require at least one non-compliance or justifying observation.

### 7.5.1 Rejection criteria

The application must possess a configurable catalog of extinguisher rejection criteria, according to the current edition of NP 4413 and procedures approved by Alarmes 24 - Proteção e Incêndios.

When the result is `REJ`, selecting at least one criterion must be mandatory. The record must include:

- Criterion code and designation;
- Version of NP 4413 or procedure on which it is based;
- Affected component/element;
- Complementary description;
- Photographic evidence, when defined as mandatory;
- Recommended operation: repair, charge, submit to hydraulic test, replace, scrap, or other configured;
- Date, Coordinator Technician, and Maintenance Technician;
- Indication of whether the extinguisher remained or not operational on-site.

The catalog must allow for, according to the standard and approved internal procedures, situations such as container deficiencies, accessories, extinguishing agent, pressure, tightness, markings, components, operation, hydraulic test, or technical/economic impossibility of restoring compliance. The wording and final application of each criterion must be validated by the Responsible/Coordinator Technician based on the licensed copy of NP 4413 used by the company.

It should not be possible to classify an extinguisher as approved if it has an active blocking rejection criterion.

### 7.5.2 Installation conditions verification

For each extinguisher, there must be an additional checklist, distinct from internal maintenance operations, to record:

- Existence in the registered location;
- Visibility and accessibility;
- Absence of obstructions;
- Existing and visible signage;
- Support or niche in working order;
- Regulatory installation height;
- Apparent adequacy of type/agent to identified risk;
- External integrity and absence of evident damage;
- Location altered since last maintenance;
- Observation and photograph, when non-compliance exists.

The report must clearly distinguish between `extinguisher maintenance result` and `its installation conditions`.

### 7.6 Status of each equipment in the intervention

- Planned;
- Verified;
- Not found;
- Inaccessible;
- Removed to workshop;
- Replaced;
- New;
- Rejected;
- Approved.

### 7.7 On-site closure

- Summary of approved, rejected, replaced, and unverified equipment;
- List of anomalies;
- Confirmation of operation performed;
- Maintenance Technician signature (their saved signature; signed on site if they have none);
- Choice of the technician in charge and of the Coordinator Maintenance Technician, whose saved signatures are used (section 3.5);
- Customer or representative signature, on site;
- Customer representative legible name;
- Submission for Coordinator Technician validation.

## 8. Individualized Extinguisher Maintenance Report

### 8.1 Format

- Horizontal A4 PDF;
- Header with Alarmes 24 - Proteção e Incêndios identity;
- ORIGINAL and COPY version, according to the provided template;
- Page numbering;
- Up to 12 extinguishers per page, maintaining location and observation lines;
- For more than 12 extinguishers, generate additional pages with repeated header;
- Content legible in black and white printing;
- Non-editable PDF after validation;
- Normalized file name, for example: `RIME_<number>_<customer>_<date>.pdf`.

### 8.2 Report header

- Document type: ORIGINAL or COPY;
- Title: Individualized Extinguisher Maintenance Report;
- Report number;
- ATCUD, when applicable;
- Current and total page number;
- Customer;
- Customer number;
- Installation address;
- Intervention date;
- Alarmes 24 - Proteção e Incêndios logo and data;
- ANEPC registration;
- NP 4413 Certification and certifying entity;
- Other legal or certification elements configured.

### 8.3 Equipment grid

For each extinguisher, the PDF must display:

1. Identification number;
2. Registry number;
3. Manufacturing date;
4. Serial number;
5. Extinguisher brand;
6. Extinguisher type;
7. Capacity in kg;
8. Date of last hydraulic test;
9. Date of last charge, and chemical powder batch ("Lote Pó Químico") for powder extinguishers;
10. Extinguisher status;
11. Extinguisher pressure in bar;
12. CV, MD, PQ, VM, TP, SU, IF, BA, ES, SE, TC, CE, and ME;
13. Final weight in kg;
14. Replaced parts;
15. Operation performed;
16. Final result;
17. Location;
18. Observation.

### 8.4 Footer

- Full legend of codes;
- Template code and revision;
- Coordinator Maintenance Technician signature;
- Maintenance Technician signature;
- Customer signature;
- Selection of fixed or mobile workshop;
- Fixed workshop address or mobile workshop license plate;
- Configurable mandatory legal elements.

### 8.4.1 Statement of responsibility

The company's report (`Relatório Extintores tipo AL24`) starts with a statement of responsibility ("Termo de Responsabilidade") by the company's technician in charge (section 3.2.1), recognised by ANEPC under Portaria 773/2009. It states that the maintenance of the listed equipment ("Meios de 1ª Intervenção (Extintores)") was completed on a date at the identified building, following the applicable technical rules, Decree-Law 220/2008 (republished by Law 123/2019) and Portaria 1532/2008 (updated by Portaria 135/2020), and that the equipment list is part of it. It shows:

- Building or site, its address, the customer, and the customer's tax number;
- The technician in charge's name and tax number (from their user), and the company's name, tax number, head office, and ANEPC registration (configuration, not typed per report);
- The completion date, the place and date of signature, and the technician in charge's saved signature.

### 8.5 Numbering and immutability

- Unique and sequential number per series;
- Numbering should only be assigned at closure/validation;
- The number cannot be reused;
- Reissuance must maintain link to original document;
- A later correction must create a new version and record reason, user, and date;
- Structured data used in generating each PDF must be preserved.

### 8.6 Sending and archiving

- Download and printing;
- Email to customer;
- Recording of recipients, date, sending result, and resends;
- Archiving by customer, installation, year, and intervention;
- Search by report number, customer, tax number, registry, series, or date.

## 8-A. Autonomous report of security registries and rejections

In addition to the Individualized Extinguisher Maintenance Report, the application must generate a separate PDF, intended to support the customer's security registries.

### 8-A.1 Content

- Customer and installation;
- Intervention date;
- Associated individualized report number;
- Coordinator Maintenance Technician;
- Maintenance Technician;
- List of intervened extinguishers;
- Type and reason for each operation;
- Maintenance, charges, hydraulic tests, replacements, and new extinguishers effectively performed;
- Verified anomalies;
- Anomaly impact/effect on operability;
- Detection date;
- Corrective action performed or recommended;
- Status: resolved or pending;
- Resolution date, when applicable;
- Specific list of rejected extinguishers;
- Rejection criterion or criteria applied to each extinguisher;
- Final result and operability indication;
- Observations;
- Signatures of Coordinator Technician, Maintenance Technician, and customer.

### 8-A.2 Rules

- Should be generated only as a separate document, without overloading the individualized report grid;
- Can be issued even when no rejections exist, expressly indicating `No extinguishers rejected`;
- Rejection criteria must be reproduced with code, designation, and version of applicable reference;
- The document must be associated with the same intervention and available in customer history;
- Must be exportable in isolation or together with the individualized report;
- Reports and respective data must be kept for a minimum period of 10 years.

## 9. History and traceability

- Timeline per customer, installation, and equipment;
- Comparison between current and previous maintenance;
- Registry of cadastral changes;
- Identification of who created, modified, validated, reopened, or canceled;
- Date/time and device of relevant actions;
- Mandatory reason for changes after submission;
- Prohibition of deleting audit logs for common users;
- Quick access to all previous PDFs.

## 10. Anomalies, quotations, and stock

### 10.1 Anomalies

- Type, severity, description, and photograph;
- Associated equipment and intervention;
- Recommended action;
- Status: open, reported, quoted, approved, resolved, or rejected;
- Recommended deadline;
- Resolution evidence.

### 10.2 Quotation/budget

- Create quotation request from anomalies;
- Group anomalies by customer and installation;
- Avoid duplication of already quoted items;
- Associate later with number/status of quotation from commercial system.

### 10.3 Stock

- Parts, charges, and equipment;
- Stock per fixed workshop, mobile workshop, and technician;
- Automatic consumption associated with intervention;
- Transfers and adjustments with audit trail;
- Minimum stock alerts;
- Operation prepared for future ERP integration.

## 11. Offline operation and synchronization

- The technician should be able to execute maintenance without internet;
- Before travel, customer, installation, equipment, last maintenance, checklists, and necessary documents must be downloaded;
- Photographs, signatures, and results must be encrypted on the device;
- Synchronization must automatically resume after failure;
- Each change must have unique identifier and version;
- Cadastral conflicts must be flagged for resolution, never silently overwritten;
- A final report can only be numbered and closed after complete server synchronization;
- Clear indicator of pending synchronization data must exist.
- The offline package refreshes by itself when the device has a connection, at most about every 6 hours, and never overwrites changes not yet sent.

## 12. Search and dashboards

### 12.1 Global search

Search by:

- Customer or tax number;
- Customer number;
- Address or city;
- Identification/registry number;
- Serial number;
- Report number;
- Technician;
- Date or date range.

### 12.2 Dashboard

- Monthly maintenance;
- Overdue maintenance;
- Today's interventions;
- Interventions awaiting validation;
- Rejected extinguishers;
- Open anomalies;
- Unreported reports;
- Technician synchronization status.

### 12.3 Alarmes 24 compliance dashboard

The backoffice must present company-specific alerts for:

- ANEPC registration validity;
- NP 4413 certificate validity;
- Recognized Responsible Technician validity;
- Initial and continuing training of Coordinator Technician and Maintenance Technicians;
- Workshop certificates and documentation;
- Measurement equipment calibration;
- Missing documentation;
- Upcoming renewal deadlines;
- Changes to technician, scope, or other data that should be communicated to ANEPC.

Warning periods should be configurable, with initial values of 90, 60, and 30 days before validity.

## 13. Essential validation rules

- Dates cannot be later than intervention date, except for next maintenance;
- Date of last hydraulic test and last charge must be consistent with history;
- Capacity, pressure, and weight must respect unit and limits configured by type;
- Registry and serial number must have configurable uniqueness rules;
- Rejected equipment requires reason;
- Replaced part should allow associating article and quantity;
- Signatures must preserve author, date/time, and link to document version;
- Not allow closing intervention without technician, customer, installation, date, workshop, and mandatory results;
- Coordinator Technician must validate intervention before final issuance, unless specially authorized flow;
- Equipment customer or installation changes must generate transfer event.

## 14. Minimum data model

Main entities:

- `CompanyProfile`;
- `Certification`;
- `Workshop`;
- `User`, `Role`, `Permission`;
- `Customer`, `CustomerContact`;
- `Site`, `Building`, `Floor`, `Zone`;
- `Equipment`, `ExtinguisherDetails`, `EquipmentLocation`;
- `MaintenancePlan`, `Alert`, `WorkOrder`;
- `MaintenanceVisit`, `EquipmentInspection`;
- `ChecklistTemplate`, `ChecklistItem`, `ChecklistAnswer`;
- `ComplianceRuleSet`, `RejectionCriterion`, `Qualification`, `CalibrationCertificate`;
- `Anomaly`, `Photo`, `Signature`;
- `Part`, `StockLocation`, `StockMovement`;
- `Report`, `ReportVersion`, `DocumentNumberSequence`;
- `AuditEvent`, `SyncOperation`.

All synchronizable entities must include at least `id`, `createdAt`, `createdBy`, `updatedAt`, `updatedBy`, `version`, and deletion status when applicable.

## 15. Kotlin Multiplatform Architecture

### 15.1 Suggested organization

- `shared/domain`: entities, value objects, and business rules;
- `shared/data`: repositories, local database, API, and synchronization;
- `shared/presentation`: view models and shared states;
- `shared/reporting`: models and data transformation for reports;
- `composeApp`: Android and desktop/web interfaces;
- `androidApp`: Android-specific integrations;
- `backend`: API, authentication, scheduled tasks, PDF generation/archiving, and notifications.

### 15.2 Recommended technologies

- Kotlin Multiplatform;
- Compose Multiplatform;
- Coroutines and Flow;
- Ktor Client for API;
- Kotlinx Serialization;
- SQLDelight or Room KMP for local database;
- Dependency injection compatible with KMP;
- Kotlin backend with Ktor or Spring Boot;
- PostgreSQL on server;
- Object storage for PDFs, photographs, and signatures;
- Versioned REST API, possibly supporting events/webhooks in the future.

### 15.3 PDF generation

It is recommended to generate the definitive PDF on the server to ensure:

- Identical layout across all platforms;
- Transactional numbering;
- Controlled use of logos and certifications;
- Integrity, archiving, and versioning;
- Lower risk of font or pagination differences on devices.

The mobile application can generate a preview, but the official document should result from synchronized and validated data on the server.

## 16. Minimum API

- Authentication and session renewal;
- Users and permissions;
- Customers, contacts, and installations;
- Equipment;
- Plans, alerts, and work orders;
- Offline package download;
- Intervention submission/synchronization;
- Photo and signature upload;
- Validation and closure;
- Report generation, consultation, download, and sending;
- Anomalies, stock, and movements;
- Audit and exports.

All write operations must accept idempotency keys to prevent duplicates during synchronization.

## 17. Security and data protection

- Secure authentication and profile-based control;
- Sessions with expiration and revocation;
- Encryption in transit and at rest;
- Local database and offline files encrypted;
- PIN/biometric lock on device;
- Logging of accesses and critical actions;
- Automatic backups and restoration tests;
- Retention policy with minimum of 10 years for reports and security registries;
- Minimization of personal data and GDPR compliance;
- Ability to export customer data;
- Secure removal of local data after completion/synchronization, according to policy;
- Secrets, keys, and credentials outside code and repositories.

## 18. Non-functional requirements

- Interface in Portuguese (Portugal);
- Dates in `dd/MM/yyyy` format;
- Configurable time zone, default Europe/Lisbon;
- Common operations responding in less than 2 seconds under normal conditions;
- Paginated search capable of managing tens of thousands of equipment;
- Central service availability adequate for company operation;
- Accessibility: contrast, minimum touch size, and text enlargement support;
- Initial compatibility with current Android tablets and mobile phones;
- Technical logs without exposure of sensitive data;
- Error monitoring and scheduled task monitoring;
- Automated tests of rules, synchronization, numbering, and PDF generation.

## 19. MVP acceptance criteria

The MVP will be accepted when it is possible to:

1. Create a customer with one or more installations;
2. Register extinguishers;
3. Define the annual maintenance month;
4. View alerts and monthly listing;
5. Create and assign an intervention;
6. Open the intervention on Android, including offline;
7. Retrieve the last maintenance and confirm current data;
8. Previously display quantities of maintenance, charges, hydraulic tests, and new extinguishers;
9. Fill all fields and verifications of the provided template;
10. Apply configurable rejection criteria;
11. Register anomalies, photographs, parts, and operations;
12. Collect the three foreseen signatures;
13. Synchronize without duplicating data;
14. Validate the intervention and assign unique number;
15. Generate horizontal A4 PDF with ORIGINAL and COPY and correct pagination;
16. Generate the autonomous security registry and rejections report;
17. Archive, search, download, and send PDFs;
18. Consult complete history by customer and extinguisher;
19. Automatically create the next annual maintenance;
20. Alert for registration, certificate, training, and calibration validity;
21. Record all critical actions in audit.

## 20. Suggested phases

### Phase 1 - Extinguisher MVP

- Users and permissions;
- Customers, installations, and extinguisher registry;
- ~~QR Code~~ (dropped, decision 24);
- Schedule, alerts, and monthly listing;
- Offline Android application;
- Checklist and annual history;
- Signatures;
- Validation and PDF according to template;
- Audit and archiving;
- Deployment of the stg and prod environments on Railway (backend, database, file bucket, and web app), with automatic pipelines.

### Phase 2 - Integrated operation

- Stock and workshops;
- Anomalies and quotation requests;
- Automatic document sending;
- Advanced dashboards and exports;
- ERP integration.

### Future evolutions not included

- Other equipment and SCIE systems, only after validating the extinguisher application;
- Customer portal;
- iOS application, if needed;
- Performance indicators and predictive maintenance.

## 21. Pending decisions before development

1. Final legal data of Alarmes 24 - Proteção e Incêndios. Decided: Alarmes 24 - Proteção e Incêndios, Lda., tax number (NIF) 519 150 112; head office Quinta Dr. Beirão, Lote 14, Loja 2 R/C, 6000-140 Castelo Branco, telephone 272 240 960; branch Rua Prof. Henrique Barros 26A, Loja 10, 2685-338 Prior Velho, telephone 217 279 561. The company's report template shows NIF 519159112, which fails the check digit; 519 150 112, from the header images, is used (to confirm);
2. ANEPC registration number and exact data of NP 4413 certification. Decided: ANEPC registration 3452651 (Portaria 773/2009); reports follow NP 4413:2019;
3. Authorized logos and graphic rules of the new header. Decided: the company's shield logo ("Alarmes 24 - Proteção e Incêndios") and its header banners with the company name, NIF, ANEPC registration, head office, branch, and telephones;
4. Meaning and final designation of column `SE`. Decided: extinguisher safety confirmation ("SE - Confirmação de segurança do extintor"), a verification like the others (section 7.4);
5. Official rules for report numbering and ATCUD application;
6. Workshops. Decided: one fixed workshop, Quinta Dr. Beirão, Lote 14, Loja R/C, 6000-140 Castelo Branco, and one mobile workshop, the vehicle with license plate 70-LA-05. The technician selects the workshop when opening a maintenance intervention (section 7.1). Workshops are configuration, so others can be added later;
7. Whether ORIGINAL and COPY should be integrated in a single PDF or separate files;
8. Mandatory backoffice platforms: web, desktop, or both;
9. Email and notification provider. Decided (2026-12-21): Resend. The API key is set in Railway, never in the repository; the sending domain must be verified in Resend with DNS records;
10. ERP to integrate and field mapping. Decided: no initial data import; customers and installations are entered manually at launch. A future integration with the company's ERP (customer number, name, tax number, address, and other details) must be possible, and the architecture must make it easy (which ERP and the field mapping are still open);
11. Final checklists rules by extinguisher type/capacity. Decided in principle: the company's official extinguisher maintenance report is the basis of the mandatory verification fields for each extinguisher type and capacity; the checklists are adapted to the extinguishing agent and the equipment's characteristics, per the applicable NP 4413. Waiting for the report, which the company will send;
12. Rejection criteria. Decided: the criteria of NP 4413, edition in force; the application lets the technician select the rejection reasons that apply to the equipment. Waiting for the list of criteria of the edition the company applies;
13. Exact rules that determine charging, hydraulic test, and new extinguisher forecast. Decided: the periodicity and conditions follow NP 4413, according to the extinguisher type, the extinguishing agent, and the equipment's characteristics; 5 and 10 years must not be applied automatically to all equipment. Waiting for the norm's rules from the company. Until then, the application still shows the placeholders (hydraulic test every 10 years from the last one or manufacture, charge every 5 years from the last one, service entry, or manufacture, warning 90 days before), which must be replaced by rules per agent and type;
14. Exact deadlines and documents to control on the compliance dashboard;
15. Events that trigger push notifications;
16. Password reset channel (email or SMS), depending on item 9;
17. Analytics events and indicators to measure in the application (Firebase Analytics);
18. Whether users can create their own account from the login screen (the design shows a "Criar conta" button). Decided: only administrators create accounts (section 3.1); the login screen has no "Criar conta" button;
19. Customer number. Decided: it is generated by the company's ERP and typed into the application manually (section 4.2);
20. What "blocked" means for a customer. Decided: for example an unpaid invoice; maintenance stays scheduled and visible, the application flags the customer, and maintenance is not carried out until the invoice is paid (section 4.2);
21. Consents and sending preferences. Decided: consent to use personal data only within the application and to receive reports by email, signed by the customer on site, separately from the report (section 23.5); plus a reminder email one month before the scheduled maintenance (section 23.6);
22. Whether foreign tax numbers must be accepted. Decided: for now only Portuguese tax numbers (NIF), checked with their check digit; foreign numbers may be added later;
23. Extinguisher registry rules (section 4.4). Defaults in use, to confirm: only the Administrator and the Coordinator Technician register and change extinguishers, other profiles read; the visible identification number is unique among an installation's extinguishers in service and the serial number unique across all; the types are a fixed list (ABC powder, BC powder, CO₂, water, water with additive, foam, other with a description); an extinguisher can be transferred to any active installation. Decided: technicians may register on site, during a maintenance intervention, an extinguisher missing from the customer's registry, with its identification and characteristics; it joins the customer's registry and is linked to the intervention in progress;
24. QR codes. Decided for now: the application does not use QR codes. Equipment is identified by the customer number and the extinguisher's visible number (sections 4.4 and 7.2). QR codes may be adopted later, so the QR items are kept, marked as not used, instead of removed;
25. Maintenance planning rules (sections 5.1 to 5.3). Defaults in use, to confirm: until maintenance visits are recorded in the application, the office types each installation's last maintenance date; the next maintenance is the first planned month (the planned month, then every periodicity) at least half a period after the last one, or the last one's month plus the periodicity without a planned month, or the first planned month from now without a last maintenance; without either it is "to be scheduled"; it is overdue once its month has passed; alerts 60 and 30 days before the first day of that month (configurable), during the month, on its last day, and once overdue.
26. Maintenance visits (sections 6 and 7). Defaults in use, to confirm: every extinguisher type gets the 13 verifications, with N/A where they do not apply; a starting list of rejection reasons, all blocking APV, until the NP 4413:2019 criteria arrive (decision 12); the Maintenance Technician's and the customer's (with the legible name) signatures are required; the technician in charge and the Coordinator Technician are chosen when concluding and their saved signatures used, a line with nobody to choose staying blank (decided 2026-12-21, section 3.5); the registry follows a visit when it is validated (decision 27).
27. Validation of maintenance visits (sections 3.2, 5.1, 9, and 13). Decided: a Coordinator Technician, a technician in charge, or an Administrator validates each submitted visit. When they find a mistake they correct the record themselves before validating, with a mandatory reason kept with who, when, and the record as it was; the signatures collected on site stay. Sending the visit back to the technician may be added later if needed. Defaults in use, to confirm: validating updates the registry (last maintenance, charge and hydraulic test dates, extinguishers taken to the workshop out of service); a validated visit can no longer be corrected; a coordinator may validate a visit they carried out themselves; the report number and the PDF come with the report item (decision 5).

## 22. Reference document

This requirement was prepared based on the file `RelatorioIndividualizadoManutencao_PN02.pdf`, composed of two pages: first page ORIGINAL and second page COPY. The existing PDF serves as reference for fields and structure; the header and identity will be replaced with those of Alarmes 24 - Proteção e Incêndios.

## 23. Accounts, notifications, and traceability

Items marked "(to confirm)" are proposals that still need validation with the client.

### 23.1 Login and authentication

- Each user accesses the application with their own credentials;
- Users see only the functions allowed by their profile (section 3);
- Users without an active account cannot access the application;
- Sessions expire and can be revoked (section 17). Sessions are kept with signed JWT tokens (to confirm);
- Administrators create users and choose their profiles (at least one, section 3.5). A new user receives a temporary password from the administrator and must choose their own at the first login, before using the application (to confirm);
- Administrators can give a user a new temporary password, for example when they forgot it; the user's sessions end on every device (to confirm);
- Users are deactivated, never deleted, so their history is kept. Deactivating a user ends their sessions at once;
- An administrator cannot change their own profiles or deactivate their own account, and there is always at least one active administrator;
- Every user can change their own password. Passwords have at least 12 characters;
- After a successful login, the application offers to save the email and password in the device's or browser's password manager, and the login screen can fill them in from it. Saving is the user's choice, and the application itself never stores the password.

### 23.2 Forgot password

- A user who cannot access the application can request a password reset;
- The reset is completed through a secure, single-use link or code sent to the user's registered contact (channel defined in section 21, item 16);
- Expired or already-used reset links are rejected (to confirm).

### 23.3 Push notifications

- Mobile users receive push notifications about events relevant to their work (events defined in section 21, item 15);
- Notifications do not contain sensitive customer data and direct the user to the application (to confirm).

### 23.5 Consent and report signatures

- The customer signs the consent form on the technician's device, on site, while the maintenance report is being finalised;
- The consent form and the maintenance report are signed separately, in the same workflow, in one step or two consecutive steps: first the customer reviews and signs the consent form, then reviews and signs the report;
- The technician never leaves the report finalisation to collect them;
- Consent records and report signatures are stored separately, for future reference.

### 23.6 Maintenance reminder

- One month before an installation's scheduled maintenance, the application sends the customer an email reminding them that their next maintenance is approaching (depends on the email provider, section 21 item 9, and on the customer's consent to receive emails).

### 23.4 Activity traceability

- Every request made by the application is traceable to the user and to the application session in which it occurred;
- Records allow reconstructing the sequence of actions a user performed, complementing section 9;
- Logs follow the retention policy in section 17.
