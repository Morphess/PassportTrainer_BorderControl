# Passport Trainer project state

This document records Stage 14K.2C-A advanced authored-assessment runtime on top of the controlled activation/professional terminology work, committed Stage 14L integration and Stage 14K.1 full-catalogue Learning. All 521 registered images remain accessible for study; scored eligibility is separately restricted to 27 canonical documents / 15 issuers. The historical South African specimen, Irish Passport Card conflict and other held records remain disabled for generated tests. Native Windows packaging, installation and DPI certification remain Stage 15 work.

### Current technical baseline

- Local JavaFX educational application for passport-document training.
- Development platform: Fedora Linux.
- Target release platform: Windows 10/11 x86_64.
- Target Java release: Java 25.
- Build system: Maven Wrapper 3.3.4, pinned to Maven 3.9.11.
- UI stack: JavaFX 25.0.4, FXML, and CSS.
- Persistence direction: SQLite through JDBC and repository boundaries.
- Main entry point: `ua.passporttrainer.Launcher`.
- JavaFX application class: `ua.passporttrainer.PassportTrainerApplication`.

### Implemented

- Maven project structure and dependency configuration.
- Maven Wrapper scripts for Unix and Windows.
- Early Maven Enforcer guard requiring JDK 25 or newer.
- JavaFX development launch through `exec-maven-plugin` and the existing `Launcher`.
- The primary START surface after login, first-admin completion, or anonymous entry is the reused vector World Map, with explicit WORLD initial selection, six canonical continent choices, a keyboard-equivalent selector, authoritative availability, and scope-preserving learner navigation.
- JavaFX catalogue flow from START through continent/entity selection, document selection, and passport-image details, with back navigation between every screen.
- JavaFX interactive-map flow from START through map or fallback entity selection into the existing document and passport-image screens, with the same instance-local back navigation.
- A reproducibly generated Natural Earth 5.1.1 Ukraine-POV Robinson SVG with 249 unique `ADM0_A3` region IDs, pinned source/output hashes, retained public-domain notice, and a pinned `mapshaper@0.7.61` generation tool that validates staged output before atomic replacement.
- Strict map resource loading and validation covering 249 geometry records, 135 explicit canonical links, 114 intentionally unlinked geographic regions, and 4 list-only entities so that all 139 canonical entities remain reachable without runtime name matching.
- Native JavaFX map interaction with six presentation groups over the seven canonical continents, dateline-aware Australia/Oceania focus, hover/review/no-data/selection states, bounded zoom and pan, reset, keyboard activation, Unicode fallback search, and localized accessible labels and tooltips.
- Central FXML loading, constructor-injected controller creation, scene-root replacement, shared CSS, instance-local navigation history, root replacement without history growth, and history-reset navigation through `NavigationService`.
- JDK-only domain records and enums for countries, passports, users, quiz sessions, validated ordered question sets with required execution descriptors, generic runtime requests/source definitions, authored Question/QuestionVersion/QuestionOption content, resolved runtime media, media metadata including optional decoded dimensions, assessment drafts and immutable published versions with ordered QuestionVersion references and versioned policies, answers, results, generated and authored typed quiz content, and structured provisioning/generation failures; editable authored content remains separate from runtime `QuizQuestion`.
- The serialized internal `DocumentType` compatibility contract remains `ORDINARY_PASSPORT`, `DIPLOMATIC_PASSPORT`, `SERVICE_PASSPORT`, `NATIONAL_ID`, and `UNKNOWN`; these codes are not official document names.
- `QuizQuestionType` retains four generated strategies (`PASSPORT_TO_COUNTRY`, `COUNTRY_TO_PASSPORT`, `DOCUMENT_TYPE`, `FIND_ORDINARY_PASSPORT`) and adds `AUTHORED_MULTIPLE_CHOICE`; `generatedTypes()` excludes the authored shape.
- Repository interfaces for continents, countries, passports, users, results, settings, authored questions/versions, atomic Question Bank writes, media metadata, and atomic assessment draft/publication writes; `PassportRepository` separates all registered Learning images from its strictly eligible quiz-candidate read.
- Concrete writable-database `SQLiteQuestionRepository`, `SQLiteQuestionVersionRepository`, `SQLiteQuestionBankRepository`, `SQLiteMediaRepository`, and `SQLiteAssessmentRepository` implementations with deterministic reads, restrictive foreign keys, typed error mapping, durable archive state, and atomic Question Bank plus assessment draft/publication writes.
- Authorization-aware `AdminQuestionService`, `AdminAssessmentService`, and `AdminMediaService` boundaries; every public operation requires the current persisted-active `ADMIN`. Question creation and updates validate content and lifecycle rules, derive author IDs from that principal, and append rather than mutate versions. Assessment publication preflights exact active QuestionVersion references and managed media, then atomically records an immutable ordered snapshot. Managed PNG/JPEG imports validate decoded content, stage under generated relative paths, compensate file/DB failures, and retain immutable files after metadata archive.
- Localized ADMIN-only JavaFX Question Bank and Assessment Builder flows reached from START. Question Bank supports lifecycle filtering, immutable-version editing, valid activate/archive actions, normal-list access to archived read-only history, and optional managed-image import/link/preview/unlink. Assessment Builder supports lifecycle filtering, editable drafts, active-question selection/reordering, versioned policies, preview, confirmed publication, immutable published-version views, next-draft editing, and archive.
- Service-layer classes using constructor injection, including catalogue browsing by canonical continent membership.
- `DatabaseConnectionProvider` and `SQLiteConnectionProvider` with per-connection foreign-key enforcement and explicit read-only catalogue mode.
- A separate writable per-user application SQLite database, created from checksummed application migrations independently of the strictly read-only passport catalogue; application V2 adds users/result ownership, V3–V6 add authored content/media, V7 adds assessment drafts/immutable publications/ordered mappings, V8 adds generated-component snapshots, and V9 adds geographic publication scope and immutable question applicability.
- Separate quiz-session lifecycle and examination-result boundaries: `QuizSessionLifecycleService` owns in-memory correctness and normal/typed-timeout completion, while `ExamResultService` is the sole descriptor-driven summary writer through `ResultRepository`; `SQLiteResultRepository` provides transactional idempotent persistence and shared `StatisticsService` reads.
- Local accounts with database-generated user IDs, canonical Unicode usernames, mutable display names, `USER`/`ADMIN` roles, soft deactivation, transactional `SQLiteUserRepository`, Argon2id password hashing, generic authentication failure, transparent rehash-on-login, password-free principals, in-memory `CurrentUserSession`, and persisted-active account/admin authorization boundaries.
- Localized first-run creation of exactly one initial `ADMIN`, ordinary `USER` registration, login or anonymous continuation, compact current-user presentation, and logout/switch-user navigation; active quiz exit reuses the existing abandonment confirmation and never transfers a session.
- A localized **My Results** flow from START for the current active account, with newest-first completed-Examination history, presentation-safe date/source/count/percentage/duration fields, explicit authenticated-empty and anonymous-guest states, and derived total/average/best/answered/correct statistics without aggregate persistence.
- `QuizGenerationService`, which filters canonical verified eligible candidates, applies canonical continent/entity/document-type scopes, builds all four supported question types, selects semantic distractors, shuffles through one injectable seeded random source, prevents repeated correct documents/images, and exposes the same generation algorithm to full-session callers and `GeneratedQuestionSetProvider` without creating a temporary second session.
- An application-scoped, JavaFX-independent `QuizSessionCoordinator` that captures the injected owner once at session start, retains immutable configuration/execution policies/publication details, owns progression and one authoritative Examination deadline through the lifecycle service's injected `Clock`, and serializes normal/timeout completion without replacing `QuizSession`.
- A minimal `QuizModePolicy` that exposes immediate correctness and active score only for Training; Examination receives accepted-answer progress only and exposes score after completion.
- A complete non-scored Learning Mode UI: map-selected WORLD/continent → searchable issuer list → searchable virtualized image gallery → large ratio-preserving presentation/inspection, variant selection, Previous/Next, effective review/copy/history/geography disclosures, recoverable image retry, and contextual Back navigation.
- A complete non-persistent Training Mode UI: WORLD/continent outer scope with bounded country refinement for generated questions, plus exact published untimed AUTHORED form selection. Both sources reuse safe image gating, authoritative immediate feedback, in-place progression, completion/result summary, restart, new configuration, contextual map return, and confirmed abandonment.
- A complete generated Examination Mode UI with the existing fixed 10-question/4-option policy inside WORLD or the selected continent, no active correctness/running score, confirmed abandonment, completion-only result disclosure, transactional result persistence, explicit localized save retry, new Examination, and contextual map return.
- Published authored Examination selection in the same confirmation screen and shared question/result flow: exact latest publication, explicit stale/archive/media/repository recovery, anonymous/USER/ADMIN execution, presentation-only countdown, timeout summaries, and optional inclusive pass-threshold judgment.
- Separate advanced authored profiles: Training-20 without an overall deadline and Examination-30 with an exact 1800-second deadline; each requires four options and one correct answer per pinned QuestionVersion. The existing Builder publishes explicit reviewed membership/policies; profile compatibility is checked at listing and actual start, not inferred from a title or saved as a new mode/schema field.
- Authored Training projects the exact pinned version's explanation only into authorized post-answer feedback. Examination omits explanations from runtime prompts and retains accepted-answer-only disclosure until completion. A newer question version does not replace the publication's explanation.
- Advanced forms use the same providers/coordinator/grading/results as standard modes. Preflight rejects stale/archived publications, mismatched scope/count/duration/options and unavailable media; empty lists stay unavailable without generated/WORLD fallback. Map Training availability also includes fully preflighted untimed authored forms.
- No approved advanced question bank or live advanced forms are supplied by this runtime stage. Content review/publication is a separate gate; isolated fixtures are not installed into user profiles. Standard generated Training-5 / Examination-10, V009, source eligibility and existing published histories remain unchanged. SEEDED_RANDOM changes ordering/options, never form membership; different forms require separate publications.
- A JavaFX-independent `LearningService` with full image-level `findImages` / `findEntities` / `findDocuments` reads through `PassportRepository.findLearningImages()`. Separate `findEligible*` queries retain the existing `QuizCandidate.usable()`/canonical-document semantics for quiz-only summaries and Training refinement; passive browsing creates no `QuizSession` and never activates records.
- A JUnit suite covering isolated catalogue/application SQLite integration and V1–V9 migration/rollback; Admin authoring, immutable versions/media/components/geography; authentication/results; generated regression; authored/hybrid snapshot queries, published/draft coexistence, deterministic composition/origins/media preflight; and shared JavaFX vertical behavior.
- A versioned TSV metadata layer for continent mappings, entity corrections, document-type aliases, exact source overrides, and service-file exclusions.
- A JDK-only read-only scanner, deterministic manifest generator, strict validator, and command-line entry point in `ua.passporttrainer.manifest`.
- A generated canonical TSV catalogue with 7 continents, 139 entities, 521 provisional document records, 521 source-image records, and 166 normalization aliases.
- The verified source passport dataset audit and Stage 5 manifest decisions in `docs/database-analysis.md`.
- Both checksummed passport-catalogue migrations and application migrations V001–V008 remain unchanged in Stage 14H. V009 adds only geographic fields/constraints/immutability guards; generated questions remain transient and the result schema is unchanged.
- A deterministic transactional importer that consumes the independently validated Stage 5 manifest plus the validated Stage 10 review source, fails before mutation on stale review data, and produces a post-import validated logical catalogue fingerprint.
- Working `SQLiteContinentRepository`, `SQLiteCountryRepository`, and `SQLitePassportRepository` implementations behind repository boundaries, with canonical `String` IDs, alternate geography, review status, aggregate entity document counts, image counts, and a prepared quiz-candidate query restricted to fully verified, known-type, quiz-eligible, non-duplicate records.
- A non-JavaFX `CatalogueApplicationContext` that validates a read-only catalogue and wires all three SQLite repositories into `ContinentService`, `CountryService`, `PassportService`, and `QuizGenerationService`.
- A deterministic generated schema-version-2 development catalogue at `data/passport-catalogue/passport-catalogue.sqlite`; its current ordered logical SHA-256 is `ff43f6b7d0d0fd01668d5d1465c8ef6beec5d95767b518202c949c85fe585eb3`.
- A canonical version-controlled `data/passport-review/review-decisions.tsv` source with stable entity/document/image IDs, separate review and activation records, per-target schema-version-1 SHA-256 fingerprints and strict drift validation. Stage 14K.2B-2 preserves all 83 prior decisions and adds only fifteen decisions for the four exact user-approved records, producing 27 eligible canonical documents across fifteen issuers.
- A non-JavaFX editorial `PassportReviewTool` supporting pending/reviewed listing, complete target inspection, single-target review decisions, explicit activation/deactivation, validation, reporting, and atomic compare-and-replace mutation without bulk approval commands.
- Portable runtime location configuration through `passporttrainer.catalogue.path`, `passporttrainer.assets.root`, `passporttrainer.application.database.path`, and `passporttrainer.application.media.root`; writable defaults use `%LOCALAPPDATA%\PassportTrainer` on Windows and the XDG user-data location on Linux, with managed media in a separate `media` directory.

### Partially implemented

- The catalogue UI browses every current record and displays effective review state; human review editing and quiz activation are intentionally confined to developer/editorial CLI tooling rather than the student-facing JavaFX application.
- Versioned SQLite schema creation and deterministic manifest ingestion are implemented; Windows packaging of the read-only catalogue and passport assets remains a later release concern.
- Learning remains passive and non-scored; Training and active quiz sessions remain in-memory and non-persistent; only completed Examination summaries are persisted.
- Training immediate disclosure and Examination non-disclosure are enforced through `QuizModePolicy` and the shared coordinator/question controller.
- Stage 13 accounts/results and Stage 14C–14F Question Bank/media, Assessment Builder, integrated Admin UX, and generated/authored/hybrid Examination are complete. Permissions matrix, analytics, settings, and active-session persistence remain future work.
- Localization covers the implemented account, personal-results/statistics, catalogue/map, Learning/Training, generated/authored/hybrid Examination, ADMIN Question Bank/media, and Assessment Builder workflows in the default resource bundle; additional locales are not present.

### Not implemented

- Persistent settings, active quiz-session persistence, and global/Admin analytics.
- Windows runtime image, installer, and Windows execution verification.

### Current architecture

The intended dependency direction is:

```text
JavaFX View (FXML/CSS)
    -> Controller
    -> Service
    -> Repository interface
    -> Persistence implementation
```

- `model` uses only JDK types and does not depend on JavaFX or JDBC.
- Controllers are scoped to individual FXML views.
- Services coordinate use cases and receive dependencies through constructors.
- Repository interfaces isolate services from persistence technology.
- `database` contains JDBC connection infrastructure and the lightweight migration runner.
- `catalogue` contains canonical import, validation, logical fingerprinting, CLI tooling, and the non-UI catalogue composition root.
- `navigation` is UI infrastructure; `NavigationService` is the centralized FXML loader, typed controller initializer, back-stack owner, history-preserving root replacer, and history-reset boundary.
- The read-only catalogue context supplies Learning and generation services. The JavaFX root routes explicit generated/authored definitions through one coordinator and injects read-only publication queries, shared question/result/navigation dependencies, and independent Admin authoring services through `ApplicationControllerFactory`; Examination selection does not decide result provenance.

### Build and runtime

JDK 25 or newer must be the active Java used by Maven Wrapper.

Tests:

```bash
./mvnw clean test
```

Package:

```bash
./mvnw package
```

Development run:

```bash
./mvnw compile exec:exec
```

Stage 4A verification established that:

- Maven Wrapper can bootstrap Maven 3.9.11 without a global Maven installation;
- Java below 25 fails during `validate` with an explicit required/actual version message;
- `./mvnw clean test` passes all six tests;
- `./mvnw package` succeeds;
- the documented development command starts the JavaFX process;
- application code and passport assets were not changed during Stage 4A.

Stage 4C verification established that:

- the code and relevant documentation use one canonical `DocumentType` contract;
- quiz questions, sessions, answers, and examination results enforce the documented invariants;
- duplicate answers and operations after completion are rejected;
- all original tests and eighteen new behavioral tests pass;
- no persistence, importer, UI, map, or passport-asset functionality was added.

Stage 5 verification established that:

- the read-only scanner reproduces the verified 521-image dataset audit without changing source assets;
- metadata plus source assets generate a validated, deterministically ordered TSV catalogue;
- 90 additional exact-copy records reference deterministic representatives instead of being removed;
- 59 unresolved documents are marked `NEEDS_REVIEW`, and all 521 documents remain quiz-ineligible until explicit verification;
- fifteen new manifest tests cover normalization, aliases, stable IDs, duplicate handling, validation, eligibility, source traceability, and deterministic output.

Stage 6 verification established that:

- schema version 1 is reproducible from a checksummed plain SQL migration;
- every provided SQLite connection enables foreign keys, and runtime catalogue composition uses read-only mode;
- the canonical manifest imports as 7 continents, 139 entities, 521 documents, 521 images, and 166 aliases;
- primary and alternate continent relations, review status, zero quiz-eligible documents, exact source-relative paths, and 90 duplicate relationships survive import;
- invalid manifests fail before mutation, transactional failures roll back, and independent rebuilds produce the same ordered logical SHA-256 fingerprint;
- SQLite repositories and both application services read the real imported catalogue from isolated temporary databases.

Stage 7 verification established that:

- the generated development catalogue retains the Stage 6 logical fingerprint and opens in explicit read-only mode;
- the UI presents 7 canonical continents, all continent memberships, 139 entities, every document record, review status, entity type, and image count without applying quiz-eligibility filtering;
- case-insensitive Unicode-normalized filtering, missing records, unavailable catalogue data, missing images, real image decoding, multi-image paging, FXML loading, and complete back navigation are covered;
- the actual JavaFX surface rendered canonical catalogue data and a source passport image with preserved aspect ratio;
- all 73 tests pass and the application development command reaches a live JavaFX window.

Stage 8 verification established that:

- the checked-in Natural Earth asset reproduces from the pinned Ukraine-POV source and `mapshaper@0.7.61` to the expected SHA-256; generation validates staged output before atomic replacement, and a controlled failure leaves an existing destination unchanged;
- strict XML security, asset integrity, SVG/metadata identity equality, exact canonical coverage, list-only exclusions, and high-risk mappings fail closed;
- the native JavaFX surface builds 249 canonical paths, supports bounded viewport and interaction state, and retains list access for unlinked or geometry-less catalogue entities;
- Australia/Oceania focus presents the map cyclically across the dateline so Australia, New Zealand, Tonga, Samoa, and representative Pacific islands remain visible through resize, zoom, pan, selection synchronization, document navigation, back navigation, and reset;
- START → world map → map/list entity selection → existing passport documents → back navigation is exercised on a graphical JavaFX toolkit, including keyboard activation, Unicode-normalized search, and accessible review-status labeling;
- the early performance gate measured 109 ms resource loading, 271 ms path construction, 44 ms first layout, and a 12 MiB heap delta on the development workstation;
- all 95 tests pass, `./mvnw package` succeeds, and the standard development command reaches a live JavaFX process.

Stage 9 verification established that:

- the pre-implementation domain audit identified the old numeric/string question representation as incompatible with canonical text IDs and all four required strategies; the approved clean cutover replaced it with typed subjects/options and stable answer IDs;
- generation supports passport-to-country, country-to-passport, document-type, and ordinary-passport identification without JavaFX or localized text in the domain;
- the repository query and service defense checks require `quiz_eligible=1`, `VERIFIED` entity/document/image status, a known document type, canonical document/image records, and deduplication by exact image SHA-256;
- one seeded injectable `RandomGenerator` controls blueprint and option shuffling; equal seeds are reproducible after canonical sorting, while different seeds vary output and correct-answer positions;
- requests apply canonical continent membership, entity, and document-type scopes and fail with structured reasons instead of returning partial or fabricated sessions when candidates or distractors are insufficient;
- the production catalogue remains intentionally at zero eligible records and cleanly returns `INSUFFICIENT_ELIGIBLE_DATA`; positive behavior is covered only by explicit controlled fixtures;
- all 118 tests pass, including 128-seed invariant coverage, SQLite eligibility filtering, existing quiz lifecycle invariants, and the production zero-pool path.

Stage 10 verification established that:

- the Stage 5 manifest and metadata remain canonical classification sources, while the canonical Stage 10 review TSV is the sole authoritative human-decision source;
- entity, document, and image verification are independent, document quiz activation is a separate explicit decision, and an enabled record becomes effective only when all Stage 9 predicates hold;
- target fingerprints use versioned length-prefixed canonical serialization and reject changes to identity, association, document type, image path/content/technical metadata, manifest state, or duplicate representative;
- review mutations revalidate the current source, compare its checksum, write and force a same-directory temporary file, and require atomic replacement; an enabled dependency cannot be revoked until activation is explicitly disabled;
- V2 preserves manifest/base status and eligibility separately from effective values, stores decisions and review-source provenance, and migrates V1 without creating implicit approvals;
- the Stage 10 reviewed production rebuild had logical SHA-256 `577043d6202c3666eed15ed986173a1df9e28fa566d57e5594b406ccd8a4f936`; the current Stage 14J.2B rebuild is recorded above;
- the Stage 10A pilot contains 40 explicit decisions: 4 verified entities, 12 verified documents, 12 verified images, and 12 enabled document activations, producing 12 eligible records across 4 countries;
- the pilot pool contains 4 ordinary, 3 diplomatic, 3 service-passport, and 2 national-ID records; all remaining catalogue records retain their manifest/base provenance and are not implied to be human verified;
- the Stage 10B real-production smoke passed all four Stage 9 strategies, same-seed determinism, valid different-seed variation, answer validation, and the structured impossible-request failure path;
- all 145 tests pass without adding a JavaFX review UI or changing the Stage 9 repository/service API.

Stage 14J.2B reviewed only four previously canonical records:

- Germany SERVICE: `SERVICE_PASSPORT` is supported by [PassV §15](https://www.gesetze-im-internet.de/passv_2007/__15.html) and §24. The stored cover is byte-identical (SHA-256) to [PRADO DEU-AS-04004 image 371309](https://www.consilium.europa.eu/prado/en/DEU-AS-04004/image-371309.html), from the model first issued 2024-05-02; document/image VERIFIED and explicitly enabled.
- Ireland DIPLOMATIC: the stored cover is byte-identical to [PRADO IRL-AD-05001 image 264968](https://www.consilium.europa.eu/prado/en/IRL-AD-05001/image-264968.html), compiled by Irish document experts and classified as a diplomatic passport, first issued 2013-10-03; document/image VERIFIED and explicitly enabled.
- France NATIONAL_ID: the [Interior Ministry's 2021 CNI explanation](https://www.interieur.gouv.fr/actualites/actualites-du-ministere/nouvelle-carte-nationale-didentite/puce-de-nouvelle-carte) establishes the category. The stored recto is byte-identical to [PRADO FRA-BO-03001 image 337683](https://www.consilium.europa.eu/prado/en/FRA-BO-03001/image-337683.html), first-issued model 2021-03-15; document/image VERIFIED and explicitly enabled.
- Ireland NATIONAL_ID: the stored recto is byte-identical to [PRADO IRL-TO-01003 image 355934](https://www.consilium.europa.eu/prado/en/IRL-TO-01003/image-355934.html), but the [issuing authority](https://www.ireland.ie/en/dfa/passports/passport-card/) identifies a Passport Card/travel document, not a national identity card. Both target reviews remain NEEDS_REVIEW with the conflict recorded, and no activation is present. A separate authorized classification/metadata decision and new fingerprints are required; this pass does not relabel it.
- These approvals identify public specimen images/categories, not physical-document authenticity, holder identity or unseen security/chip features. Source image bytes, manifest identities/types, duplicate relationships, geography and migrations remain unchanged.
- The eligible pool is Ireland 3, France 4, Germany 4, Ukraine 4. The map now labels its count “Доступних для навчання документів”; it is not the total catalogue inventory. Review CLI tooling still upserts keys: existing decision preservation is explicit, not an append-only-ledger claim.

Stage 14J.2C-C activates only the three exact canonical images manually confirmed and approved by the user on 2026-10-14:

- Brunei DIPLOMATIC: document/image suffix `3a878f38014475eeb719de45ac17e4148d3999e4fe95fcf0bc7a5d95f8d35ea6`; [Brunei Immigration](https://www.immigration.gov.bn/dokumen-perjalanan-pasport/) and [PRADO BRN-AD-02001](https://www.consilium.europa.eu/prado/en/BRN-AD-02001/index.html) support the biometric diplomatic cover model, distinguishable from the older BRN-AD-01001.
- Bhutan DIPLOMATIC: suffix `c4f74f9c50e5f466ce1f1cfef13756784df784040132c6b99f7cc87ea7410888`; [MFA cover description](https://www.mfa.gov.bt/passport/features-of-the-new-passport/) and [PRADO BTN-AD-01001](https://www.consilium.europa.eu/prado/en/BTN-AD-01001/index.html) support the detailed royal-crest diplomatic cover model.
- Bahrain: suffix `7335bb493bead9be0c3d2e8d5a8d17e3e167d9a4367b8b42db1bd35c08a651a1`; the [NPRA 2023 ePassport Guide, PDF page 3](https://www.npra.gov.bh/content/files/bahrain-epassport-guide.pdf#page=3) identifies the matching red passport type B, distinct from diplomatic/special/travel-document covers. Existing internal `ORDINARY_PASSPORT` remains unchanged; the older BHR-AO-01001 is not this image's comparison edition.
- Reviews identify the represented public cover model/category, not individual issuance dates, physical authenticity, holder identity or hidden/chip features. External byte equality is not claimed. Notes distinguish the user's dated human approval from the established `codex-gpt-6.1` recording-assistant attribution; actual UTC execution timestamps come from the existing review tool.
- The validated canonical rebuild changes only these three entity/document/image effective states, twelve new review/activation rows and review-source metadata. Source hashes, all prior decisions, manifest identities/types, duplicate mappings, the pinned ASIA crosswalk and migrations remain unchanged. Equal-hash noncanonical copies are not enabled.
- WORLD exposes 18 documents / 7 issuers; EUROPE retains 15 / 4 with identical same-seed Training/Examination output; ASIA exposes exactly the three approved documents / three issuers in Learning. Default ASIA Training (5 questions) and Generated Examination (10) fail normal preflight with `INSUFFICIENT_ELIGIBLE_DATA`; four-option issuer recognition also fails without sufficient distinct distractors. No WORLD fallback, count reduction or generator weakening.
- Real native FXML/factory smoke renders all three decoded Asian images, shows localized unavailable generated-mode explanations and restores ASIA map context without creating a quiz session. Azerbaijan, Botswana, Burundi, Angola and Algeria remain disabled pending edition evidence; the Irish Passport Card classification conflict remains disabled. No runtime, UI, terminology or schema redesign is included.

Stage 14J.2D-B applies the user's 2026-10-16 approval to five of the six exact dossier identities:

- Cyprus `CYP-AO-04001`, Morocco `MAR-AO-02001`, Namibia diplomatic `NAM-AD-02001`, Belize `BLZ-AO-05001`, and Brazil's 2023 Polícia Federal cover design receive independent entity/document/image verification and explicit activation. Review notes retain authoritative specimen references, distinguish the dated human approval from `codex-gpt-6.1` recorder attribution, and use actual tool execution timestamps.
- South Africa `ZAF-AO-01001` (1996), suffix `7c41b42d164fa51900f94a1c912e474cc530311a3ca2bf800f43092cab83af7e`, remains held with no new review/activation decisions. At Stage 14J.2D-B its legacy variant/notes and learner/generated presentation could not disclose model history safely. Stage 14K now provides separate source-backed historical disclosure without changing that record, but specimen approval still does not establish individual current validity or authorize automatic activation.
- The canonical rebuild exposes WORLD 23 documents / 12 issuers, EUROPE 15 / 4, ASIA 4 / 4, AFRICA 2 / 2, NORTH_AMERICA 1 / 1, SOUTH_AMERICA 1 / 1 and OCEANIA 0 / 0. Cyprus follows the existing pinned M49 ASIA mapping, not its source folder.
- Learning includes only the newly approved canonical catalogue records and prior eligible records; canonical duplicates, the held historical specimen, all incomplete-evidence candidates and the Irish Passport Card conflict remain unavailable. No source images are copied or altered by this activation workflow.
- Real default Training (5 questions) and Generated Examination (10) preflight succeeds for WORLD/EUROPE and fails typed for every sparse continent. Four Asian issuers allow individual four-option issuer questions, not five/ten-question default sessions; type-specific distractor requirements remain intact. EUROPE same-seed output is unchanged; WORLD legitimately uses the expanded candidate pool.
- Only the twenty new review rows, their five entity/document/image effective states and catalogue review-source provenance change. Every prior decision remains identical; manifest identities/classifications, duplicate mappings, source bytes, GeographyRegistry, V001–V009 and runtime architecture remain unchanged.

Stage 14K delivers normative document terminology without catalogue/schema or eligibility changes:

- `TerminologyRegistry`, revision `TERMINOLOGY_UK_2026_10_16_V1`, loads immutable exact-document entries from checksum-pinned classpath resources. Original names, official/controlled Ukrainian naming, categories, authorities, HTTPS citations, terminology-check dates and supported edition/history evidence work offline. Missing or unconfirmed naming evidence produces a neutral document label rather than an enum-derived legal name.
- Ukrainian names follow Law №5492-VI; foreign designations preserve the published original and explicitly identify controlled Ukrainian translations. Terminology-source confirmation is separate from catalogue review/activation and individual physical-document authentication.
- One injected `DocumentTerminologyPresentation` serves Learning, Catalogue/list/details, Admin catalogue-media selection and generated presentation. The picker keeps compact choices plus a separate readable metadata block; Learning metadata uses the existing readable theme and responsive sizing.
- All four generated strategies retain their serialized codes, candidate pools, IDs, ordering and grading. Functional classification explicitly distinguishes international-travel passports without diplomatic/service status from national identity documents: an identity document's official name may itself contain “паспорт”.
- Question images/captions/accessibility remain neutral before permitted feedback. Source-backed names/history appear only with coordinator-authorized Training feedback; Examination disclosure is unchanged. An unconditional specimen notice distinguishes possible historical models from individual validity. Authored text and opaque managed-media identities are not reinterpreted or rewritten.
- Historical South Africa now has model/first-issuance context and an explicit unknown-individual-validity disclosure in passive views and permitted feedback. This presentation capability permits a separately approved activation review; it does not activate the specimen or infer expiry/current model validity.
- The Irish Passport Card has a source-backed naming/category recommendation with an explicit conflict against its unchanged legacy `NATIONAL_ID`. It remains disabled. A separately authorized additive classifier/metadata/fingerprint plan is documented in `architecture.md`; no such correction or migration is performed here.
- Native FXML/factory checks cover scoped Learning, held catalogue details, Admin prompt/option media, generated Training/Examination and authored mixed media. Real rendered views confirm readable original/translated names, historical context and answer-safe/gated disclosure; a contrast regression protects newly populated metadata.

Stage 14K.2B-2 adds only the four exact image/model approvals dated 2026-10-29:

- Botswana diplomatic `BWA-AD-02001`, Vietnam passport `VNM-AO-03001`, Morocco service `MAR-AS-02001` and Argentina diplomatic `ARG-AD-02001` pass canonicality, source SHA-256, review fingerprints and pinned M49 checks. The review tool records truthful `codex-gpt-6.1` assistant attribution and actual execution timestamps; it does not invent a human reviewer's identity. Morocco's prior issuer verification is retained unchanged.
- Eligible WORLD is 27 documents / 15 issuers; EUROPE 15 / 4, ASIA 5 / 5, AFRICA 4 / 3, NORTH_AMERICA 1 / 1, SOUTH_AMERICA 2 / 2, OCEANIA 0 / 0. Passive Learning remains 521 images, with no source acquisition or asset changes. No other review, held classification or eligibility is approved.
- Real standard preflight permits WORLD/EUROPE Training-5 and Examination-10, and ASIA Training-5 only. ASIA Examination-10 and the remaining continental defaults fail typed without fallback or count reduction; ASIA still lacks the type-specific distractors for its legacy passport-identification strategy. EUROPE seeded questions remain unchanged; WORLD may legitimately use newly eligible sources.
- Offline terminology revision `TERMINOLOGY_UK_2026_10_29_V2` adds source-confirmed original names and controlled Ukrainian translations for those four identities. Exact-ID educational wording “Внутрішній паспорт (ID-картка)” is limited to the Ukrainian card's generated choices; the formal registry/feedback designation remains “Паспорт громадянина України”. Foreign identity cards retain their own sourced designations.
- Concise issuer/document-kind stems replace conversational or overlapping descriptions. The retained legacy passport family uses positive external PRADO A/O classification rather than negative diplomatic/service exclusions; this is a classification, not a universal statutory name or Bahrain's national type-B designation. The before/after matrix and legal-source scope are in `architecture.md`.
- Serialized enums, runtime question/answer identities, seeded generation, grading, deadlines, ownership/provenance, immutable authored content and V009 are unchanged. Only approved review decisions, their validated catalogue materialization, terminology/presentation resources and focused tests/documentation change.

Stage 14K.2B-2.1 corrects the remaining PRADO shorthand without further activation: national designation questions use verified issuer-specific registry names; classification questions explicitly name PRADO/type O. Passive passport categories no longer masquerade as A/O codes. Learning explains A/O before document selection, and the authoritative glossary remains metadata/permitted feedback. The Ukrainian card alias/formal name, foreign names, registry V2 data, approved catalogue/review bytes and runtime/history contracts remain unchanged.




Stage 11B verification established that:

- session lifecycle no longer depends on result persistence, and examination result persistence remains a separate boundary without a production repository implementation;
- normal completion requires exactly one answer for every generated question, while duplicate, early and repeated completion attempts fail deterministically;
- the application-scoped coordinator preserves typed generation failures, never retains partial generation, derives progress/score, gates correctness by mode policy, restarts with injected new IDs/seeds and abandons without persistence;
- `NavigationService.replace` preserves existing history without pushing the replaced root, while `resetTo` clears history; existing `show`/`goBack` behavior remains intact;
- `ApplicationControllerFactory` remains the only FXML controller factory, and no Learning, Training or Examination UI entry was added;
- all 163 tests pass and `./mvnw package` succeeds.

Stage 11C verification established that:

- Learning lists only canonical reviewed quiz-eligible documents returned by the existing bounded repository query and never falls back to the 509 ineligible catalogue records;
- the checked-in production catalogue exposes 12 Learning documents across Україна (4), Франція (3), Німеччина (3), and Ірландія (2);
- passive Learning creates no `QuizSession`, answer, score, progress persistence, or result record;
- Training and Examination remain visibly unavailable on Mode Selection and have no dead navigation routes;
- the dedicated eligible-country list avoids duplicating or weakening the Stage 8 map architecture, while the general catalogue continues to display all canonical records;
- Learning reuses `PassportImageLocator`, keeps paging available after missing-image failures, and exposes localized document types rather than raw enum names;
- the real application was launched and visually exercised through START, Mode Selection, Learning entity selection, Learning Browser, Next, Previous, Back, existing Catalogue/details, and existing World Map;
- all 169 tests pass and `./mvnw package` succeeds.

Stage 11D verification established that:

- Training starts only through the application-scoped `QuizSessionCoordinator` from an immutable accepted configuration and never duplicates generation or lifecycle logic in controllers;
- global and exact-country scopes use the authoritative reviewed 12-document production pool, keep the fixed option count of 4, and surface typed capacity/distractor failures without widening scope;
- all four question types render through JavaFX-independent presentation models, keep correctness private until coordinator feedback, and disable submission when a required image cannot be safely decoded;
- final completion requires every generated question to have exactly one accepted answer, then shows only in-memory correct/incorrect/total/percentage results;
- Repeat creates a fresh session identity/seed, New Training returns to retained configuration, Main Menu resets history, and confirmed abandonment discards the active session without persistence;
- Learning hands its existing canonical entity ID to Training, preselects that country, clamps the count to its eligible document capacity, and leaves the scope editable;
- the real application was visually exercised through global Training configuration, both question layouts, all four question presentations, correct/incorrect feedback, completion/result, Repeat, New Training, abandonment cancel/confirm, Learning-to-Training handoff, existing Catalogue, and existing World Map;
- all 186 tests pass, `./mvnw package` succeeds, and the source passport assets, review source, generated manifest/metadata, migrations, and checked-in SQLite catalogue remain unchanged.

Stage 11E verification established that:

- active Examination submissions return only the mode-safe accepted-answer/count contract, expose neither correctness nor the correct option, and keep score hidden until valid completion; Training immediate feedback remains unchanged;
- the shared lifecycle rejects duplicate answers, post-completion answers and early completion for Examination, while `completedAt` is assigned only after every question has exactly one accepted answer;
- the shared JavaFX-independent presentation contract remains answer-key-free for all four question types, and image-card options retain neutral pre-submit labels;
- a deterministic global Examination request for 10 questions, 4 options and all four allowed question types succeeds against the unchanged 12-document/4-entity production pool, replays identically with the same seed and completes normally;
- `ExamResultService` rejects Training and incomplete Examination sessions, derives final score and duration only from a completed Examination, and remains the sole `ResultRepository.save` caller; `StatisticsService` also depends on the repository for reads, so Stage 12/13 must explicitly retain that shared read/write contract or split query and command boundaries;
- Examination UI remains disabled, and no production result repository implementation or writable persistence wiring was added.

Stage 12B verification established that:

- `QuestionSetProvider` supplies validated ordered questions plus optional assessment provenance; `GeneratedQuestionSetProvider` delegates the unchanged generation algorithm without constructing a second `QuizSession`;
- the coordinator, not the source provider, owns session identity, anonymous identity, timestamps, answers, progression and completion;
- Mode Selection enables generated Examination only with its complete confirmation/question/result flow, using a fixed global policy of 10 questions, 4 options and all four existing question types;
- shared `QuestionController` preserves Training feedback while Examination shows neither correctness styling, correct option nor running score, and uses `replace` after lifecycle completion;
- Examination abandonment cancel preserves exact state, confirmation clears it, New Examination returns to confirmation, and Main Menu clears state/history;
- result counts, rounded percentage and duration derive from the completed in-memory session; no `ResultRepository`, writable database, user, authored question or pass threshold was added;
- deterministic production generation and JavaFX vertical Examination smoke pass against the unchanged read-only catalogue/assets; all 199 tests pass.

Stage 12C verification established that:

- `ApplicationDatabaseContext` creates a separate writable per-user SQLite database and applies only checksummed application migrations; the passport catalogue remains opened through `CatalogueApplicationContext.openReadOnly`;
- application V1 stores canonical result/session IDs, nullable user ID, source/provenance, start/completion timestamps and correct/total counts, while incorrect count, percentage and duration remain derived;
- runtime anonymous identity `0L` maps to SQL `NULL`; generated results retain explicit `GENERATED` source identity and optional authored-test ID/version columns support future providers without storing questions or images;
- `SQLiteResultRepository` performs transactional writes, deterministic reads and one-row-per-session idempotency; same-fact retries return the existing row and conflicting facts fail;
- `ExamResultService` remains the only writer, `StatisticsService` retains the shared read contract, and Training/Learning/active Examination state never writes results;
- save failure leaves the completed session and answers intact, disables destructive navigation and exposes localized retry; an ambiguous post-commit retry remains idempotent;
- deterministic production Examination generation completes, persists to a temporary application database, reads back canonical facts and leaves the production catalogue byte-for-byte unchanged.

Stage 13B verification established that:

- application V2 creates strict local users and transactionally rebuilds `examination_results` with nullable `users(id)` ownership while preserving every V1 result fact, index and anonymous `NULL`;
- an unexpected non-null V1 owner without a corresponding user fails the migration and rolls back all V2 schema changes rather than inventing an account;
- `SQLiteUserRepository` uses database-generated positive IDs, immutable canonical usernames, mutable display names, `USER`/`ADMIN`, timestamps and soft deactivation with no physical-delete API;
- `UsernameNormalizer` applies Unicode NFKC, trimming and `Locale.ROOT` lowercase in account/authentication services; canonical duplicates are rejected;
- Argon2id uses random 16-byte salts and encoded parameters/hash, verifies without plaintext persistence and supports rehash-on-login;
- `AuthenticatedUser` contains no password hash; `CurrentUserSession` is application-scoped/in-memory, and `AuthorizationService` revalidates an active persisted `ADMIN`;
- `QuizSessionCoordinator` captures the injected current user once at start; anonymous ownership remains runtime `0L`/persisted `NULL`, while authenticated results retain a real user foreign key after logout or deactivation;
- no user UI, Admin/Question Bank, settings UI, or active-session persistence was added.

Stage 13C verification established that:

- startup detects an empty application user store and routes to localized first-run setup; an atomic repository insert permits exactly one initial `ADMIN`;
- ordinary account creation always assigns `USER`; both account forms reuse canonical usernames, service validation and password confirmation without exposing hashes or role selection;
- `AccountSessionService` coordinates existing account/authentication/current-session boundaries for generic login failure, anonymous continuation, logout and switch-user; inactive users still cannot create a current session;
- START presents only display name plus localized role or anonymous state; controllers receive password-free principals/services and never query `UserRepository`;
- logout/switch from an active Training or Examination question reuses abandonment confirmation: cancel preserves session/identity, while confirm abandons before clearing identity and resets navigation to login; Learning remains passive and owns no `QuizSession`;
- anonymous Examination still captures runtime `0L` and persists `NULL`; authenticated Examination captures the real user once, and logout after completion does not alter historical ownership;
- authored Question Bank/Admin UI, persistent settings, active-session persistence and result-history/statistics UI were intentionally left for later stages at the Stage 13C checkpoint.

Stage 13D verification established that:

- `StatisticsService` loads one user's newest-first history through `ResultRepository.findByUserId` and derives completed count, average and best percentages, total answered, and total correct in memory without aggregate tables or migrations;
- `CurrentUserResultsService` uses the application-scoped `CurrentUserSession`, revalidates the persisted-active account through `AuthorizationService`, never converts anonymous state into user ID `0`, and rejects an inactive current account before querying results;
- the localized **My Results** screen is reachable from START only through `NavigationService` and receives services/presentation mapping only through `ApplicationControllerFactory`; controllers do not access `ResultRepository` or `UserRepository`;
- result rows expose only date/time, localized Examination source, total, correct, percentage, and duration; database IDs, session IDs, provenance IDs/versions, and raw enums remain hidden;
- ADMIN and USER login smokes show their own empty state, anonymous access shows a guest state, and a completed USER Examination appears only in that user's history with matching summary statistics;
- global/Admin analytics, rankings/comparisons, authored Question Bank/Admin work, settings, active-session persistence, password recovery, and network services remain outside Stage 13D.

Stage 13E finalization established that:

- fresh application databases apply checksummed V001/V002 exactly once; V1 anonymous results retain `NULL` ownership, unknown non-null owners fail without partial V2 state, and current foreign keys reject orphan result ownership;
- first-run ADMIN creation, USER/ADMIN login, anonymous entry, logout, switch-user, inactive-account denial, active-session abandonment confirmation, START identity, and My Results guest/empty/owned states pass through the production JavaFX navigation/controller factory;
- anonymous Examination remains runtime `0L` and persisted `NULL`; authenticated ownership is captured once at session start, survives logout after completion, and is isolated to the owning account's history;
- Learning remains passive and user-independent, Training retains immediate feedback and in-memory-only results, and Examination retains active-score nondisclosure, completion-only disclosure, persistence, and history presentation;
- controllers have no `UserRepository`/`ResultRepository` dependency, principals remain password-free, password arrays/fields are cleared, `AuthorizationService` retains active-user and ADMIN boundaries, `NavigationService` remains the only FXML loader/navigation owner, and `ApplicationControllerFactory` remains the only controller-construction boundary;
- Stage 13 closes with the 234-test suite and existing Maven package green, no schema redesign, no new feature scope, and no passport/catalogue/review/manifest/metadata changes.

Stage 14B.1–14B.2 established that:

- checksummed application migration V003 creates strict `questions`, `question_versions`, `question_options`, `media_metadata`, and `assessments` tables with user/content foreign keys, deterministic uniqueness, constrained lifecycle/source values, and transactional V002→V003 rollback;
- immutable JDK-only `Question`, `QuestionVersion`, `QuestionOption`, `MediaMetadata`, and minimal `AssessmentDefinition` models validate stable IDs, author IDs, timestamps, optional metadata, ordered options, and exactly one correct option;
- concrete SQLite repositories implement all four persistence-only contracts with deterministic mapping and `RepositoryAccessException` boundaries; question-version and option insertion commits or rolls back as one transaction;
- `AdminQuestionService`, `AdminAssessmentService`, and metadata-only `AdminMediaService` call `AuthorizationService.requireAdmin()` before every protected read or mutation and derive creator IDs from the returned password-free principal;
- `ApplicationDatabaseContext` composes the Admin repositories/services without exposing them to JavaFX controllers or adding an Admin UI;
- `QuizQuestion`, `QuizContent`, `QuizSession`, `QuestionSetProvider`, `QuizSessionCoordinator`, results, users, and the read-only passport catalogue remain unchanged.

Stage 14C.1 established that:

- `QuestionValidationService` validates supported authored type, non-blank prompt and optional metadata, at least two uniquely identified and contiguously ordered options, exactly one correct option, contiguous version history, and allowed lifecycle transitions without JavaFX dependencies;
- ADMIN-only creation persists a `DRAFT` question, version 1, and all ordered options in one transaction; failed version or option persistence leaves no partial question;
- DRAFT and ACTIVE edits append the next immutable version while preserving history; `DRAFT → ACTIVE`, `DRAFT → ARCHIVED`, and `ACTIVE → ARCHIVED` are the only state changes, and ARCHIVED questions cannot be modified or restored;
- question versions and individual options may reference existing non-archived media metadata through application migrations V004/V005; new links are checked by both the service and atomic SQLite write boundary, while no filesystem copy, upload, or deletion behavior exists;
- authored models and repositories remain a future runtime mapping boundary only: no authored provider, JavaFX Admin UI, Assessment Builder, or generated-runtime integration was added.

Stage 14C.2A established that:

- `ManagedMediaStorage` owns a configurable per-user media root that must not overlap passport assets, accepts only decoded PNG/JPEG images up to 10 MiB, bounds dimensions/pixel count, calculates SHA-256, and persists only generated portable relative object paths;
- `AdminMediaService.importImage` requires the current persisted-active `ADMIN`, creates archived pending metadata, atomically finalizes a staged file, activates metadata only after finalization, and compensates database or filesystem failures without silently discarding cleanup errors;
- successful files and their technical metadata are immutable; replacement is a new import, identical content creates distinct records/files with equal hashes, archive retains historical files and references, and no permanent-delete workflow exists;
- `ManagedMediaResolver` rechecks lexical and real-path containment, reports typed missing/invalid/checksum failures, and makes trusted-immutable versus explicit SHA-256 verification a caller choice;
- managed media works through the existing `QuestionVersion.mediaId` and `QuestionOption.mediaId` validation without changing JavaFX controllers, authored/runtime providers, quiz/results, the read-only catalogue, or passport source assets.

Stage 14C.2B established that:

- START exposes Question Bank only when `AdminQuestionService.requireAdminAccess()` confirms the current persisted-active ADMIN; controller construction and every Admin service operation recheck the same authorization boundary, so USER, anonymous, and inactive ADMIN principals cannot enter or act;
- the Question Bank screen localizes DRAFT/ACTIVE/ARCHIVED filtering and useful latest-version fields, presents empty/load-failure states, offers only valid lifecycle actions, and confirms terminal archive without physical deletion;
- the editor creates an atomic draft/version 1 or appends a new immutable version for DRAFT/ACTIVE questions, keeps archived questions read-only, preserves deterministic option order and explicit single-correct selection, and leaves domain validation authoritative in `AdminQuestionService`;
- JavaFX `FileChooser` supplies only a source `Path`; `AdminMediaService` performs managed import and trusted-immutable resolution, while the editor links or unlinks returned media identities and safely presents missing previews without deleting managed files;
- Question Bank controllers use only Navigation/Admin service/presentation boundaries. Assessment Builder, authored/hybrid runtime providers, `QuestionSetProvider`, quiz execution, results, catalogue data, and passport assets remain unchanged.

Stage 14D established that:

- checksummed application migration V007 adds one retained editable draft per assessment, immutable published assessment-version headers, and ordered restrictive QuestionVersion mappings without changing V001–V006;
- `AdminAssessmentService` requires the current persisted-active ADMIN for every operation and supports draft creation/metadata/policy/question-order editing, publication preflight, atomic immutable publication, next-draft creation, history reads, and terminal archive with principal-derived authorship;
- new publication accepts unique exact versions of ACTIVE authored questions only, validates persisted policies and optional duration/threshold, and resolves all referenced managed media; historical published snapshots retain exact QuestionVersion identities after later question or assessment archive;
- the localized START entry, assessment list, and builder use only `AdminAssessmentService` plus navigation/presentation boundaries; they support DRAFT/PUBLISHED/ARCHIVED filtering, question selection/reordering, policy preview, publish/archive confirmation, immutable published views, read-only archived views, and edit-after-publication through a new draft;
- assessment definitions are persisted only. `QuestionSetProvider`, quiz/session/result contracts, passport catalogue data, and runtime execution remain unchanged for a later authored/hybrid integration stage.

Stage 14E established that:

- one production-factory JavaFX flow covers START → Question Bank authoring/activation → Assessment Builder selection/publication → immutable snapshot inspection, with Back navigation returning through the expected list and START roots;
- newly activated questions appear in fresh builder state, archived questions disappear from new selection, and already published exact QuestionVersion snapshots remain readable; a next draft containing a subsequently archived question receives the localized publication-preflight failure without corrupting history;
- archived Question Bank rows now open through the normal list action as localized read-only history, with view-specific action/title/status presentation; archived retained assessment drafts likewise use an explicit archived-draft heading;
- active ADMIN, USER, anonymous, and inactive-ADMIN entry boundaries remain enforced by Admin services and controller construction. Runtime provider/session/result contracts, application schema V001–V007, catalogue data, and passport assets remain unchanged.

Stage 14F.2 established that:

- `QuestionSetRequest` supplies coordinator-owned identity/mode/seed plus an explicit generated or published-assessment definition; the generated adapter preserves the existing `QuizGenerationRequest` algorithm and four-strategy selection.
- Every `QuestionSet` carries source, exact publication provenance, immutable policies, and runtime-question-to-QuestionVersion origins. Coordinator retains the descriptor, and `ExamResultService` derives summary provenance from it rather than controller-supplied source.
- `PublishedAssessmentQueryService` reads the latest published version of every non-archived assessment, including while a later draft exists. Draft-only and archived new launches fail; historical exact versions remain readable. Old publications are not substituted for a stale new-launch selection.
- `AuthoredQuestionSetProvider` projects exact retained QuestionVersions without current Question lifecycle filtering or Admin dependencies. Managed media verifies SHA-256 once per provision-local media identity; catalogue media uses `PassportImageLocator` without copying. Missing/unsafe/tampered references fail typed preflight before session creation.
- FIXED preserves stored order; SEEDED_RANDOM and option shuffling use Fisher–Yates with fixed namespace salts, UTF-8 FNV-1a identity hashing, and SplitMix64 finalization. Runtime numeric IDs and visible option identities do not reuse persistence IDs.
- The shared answer-safe presentation renders authored text with independently optional prompt/option images. Authored content alone gains scrolling; generated layouts and session/feedback semantics are unchanged.
- Application schema remains V007; V001–V007, published rows, passport assets/catalogue/review data, `QuizSession`, and result persistence schema are unchanged. 14F.3 owns authored Examination entry/results/time policies; 14F.4 owns HYBRID and V008.

Stage 14F.3 established that:

- Anonymous, USER, and ADMIN may select and execute an exact published assessment through the existing Examination confirmation, shared Question screen, and result screen. Anonymous ownership remains SQL NULL; authenticated ownership is captured once. New drafts do not hide a retained publication; stale selections fail rather than substitute a newer version.
- The coordinator snapshots one deadline as `startedAt + duration`. Answers are valid strictly before the deadline; at or after it, an incomplete attempt becomes `TIMED_OUT`, retaining submitted answers and counting every unanswered question as incorrect. Completion time is the deadline, not a delayed UI poll.
- A final answer accepted before expiry wins a delayed Finish/timeout poll. Serialized completion and idempotent persistence prevent double results. Expiry during an abandonment confirmation preserves the pending result instead of discarding it; view replacement does not reset the deadline.
- Countdown polling only presents coordinator state. The immutable selected publication supplies title/version/policies, and `ExamResultService` consumes retained typed completion plus descriptor provenance, including after persistence retry.
- Optional pass judgment uses the exact inclusive rule `correct * 100 >= threshold * total`, without rounded-score comparison. Thresholds 0 and 100 are valid; absent threshold means no judgment. Authored results display percentage to two decimal places, publication details, threshold/outcome, and timeout indication; no derived outcome or per-question mapping is persisted.
- Focused fake-clock/runtime/ownership/error tests and real FXML/factory vertical flows cover authored execution and generated regression. A separate native-window smoke completed authored text/media, timed-out authored, and generated Examinations against temporary application/catalogue databases.
- Application schema remains V007. Prior migrations, immutable published records, passport assets/catalogue/review data, `QuizSession`, and result repository/schema remain unchanged. HYBRID and V008 remain Stage 14F.4.

Stage 14F.4 established that:

- V008 adds validated paired generated count/policy snapshots to drafts and publications, with positive counts, `GLOBAL_V1` only, transactional checksummed upgrade/rollback, preserved old AUTHORED rows, and SQL guards against changing/removing published generated components.
- ADMIN Builder can enable HYBRID, configure its generated count, preview/publish, and edit a next draft without changing previous versions. Publication requires at least one authored version and an actual successful generation against the current read-only pool; data-only contexts cannot certify a generated component.
- `GLOBAL_V1` fixes global scope, the original four generated strategies, four options, and the existing generator algorithm. Authored option randomization follows the version checkbox; generated option randomization follows this generator policy.
- `HybridAssessmentExecutionDefinition` identifies only the exact publication. Hybrid provider reuses authored media/content projection and the unchanged generated provider, then composes authored-first/generated-second for FIXED or deterministically shuffles the combined copy for SEEDED_RANDOM. Three namespace-derived child seeds isolate authored, generated, and final composition randomness.
- Final IDs are sequential; HYBRID descriptor maps only authored final IDs to exact QuestionVersions, while known unmapped questions have generated origin. QuestionSet validates this partition. Generated content is never saved into Question Bank.
- The existing published Examination entry labels AUTHORED/HYBRID and shows total count. One shared session/deadline/threshold/result path preserves guest NULL ownership and captured USER/ADMIN identity; any component/preflight failure blocks the whole start, with no fallback or count reduction.
- Focused migration/runtime/fake-clock/ownership tests and a real FXML/factory authoring-to-execution flow pass. An independent native-window smoke used the real publication confirmation, retained-publication next draft, text/managed media Hybrid completion and timeout, and AUTHORED/GENERATED regression against temporary databases.
- Stage 14F is functionally complete; Stage 14G owns final integration/hardening. Passport assets/catalogue/review/manifests, prior migrations, immutable existing history, QuizSession, and ResultRepository/schema remain unchanged.

Stage 14H established that:

- Application V009 adds paired scope/continent/policy fields to drafts and published versions and paired applicability/continent fields to QuestionVersions. Existing assessments default to WORLD + `LEGACY_WORLD_V1`; existing QuestionVersions default to UNCLASSIFIED without content inference. SQL guards prevent changing published geography or existing version applicability.
- JavaFX-independent `GeographicScope` distinguishes WORLD from CONTINENT with six supported codes. `QuestionApplicability` implements UNCLASSIFIED, GLOBAL_NEUTRAL, WORLD_ONLY, and CONTINENT: WORLD accepts all; a continent accepts only GLOBAL_NEUTRAL or its exact matching continent.
- The packaged read-only `GeographyRegistry` pins reviewed UN M49 data to `UN_M49_2026_10_10_V1`, with source URL/date and SHA-256 resource integrity. Explicit stable entity-ID crosswalks replace neither catalogue data nor legacy alternate memberships. Transcontinental states use one M49 assignment; territories use their own assignment; Antarctica is geographic data, not a selectable scope.
- All 139 catalogue entities have explicit review outcomes: 132 MAPPED, one WORLD_ONLY organization, six UNRESOLVED. All four currently eligible issuers are mapped to Europe. Somaliland, Taiwan, Northern Cyprus, unspecified Korea, New Guinea, and the historical Macedonia source remain unresolved and non-eligible; making an unresolved/unreviewed issuer eligible blocks continent provisioning rather than guessing.
- `GLOBAL_V1` remains the existing generation recipe. Continental execution applies the separate `M49_SCOPE_V1` outer boundary, bound to the pinned registry revision, before correct-candidate/distractor selection and before existing requested filters. Empty/insufficient pools fail without WORLD fallback or count reduction. Independent comparison with the committed generator preserved exact WORLD output for 100 Training/Examination seed cases.
- Question Bank requires an explicit applicability value for creation, displays legacy values, and saves edits as new immutable versions. Builder scope changes retain selected versions, visibly report incompatible prompts, and filter the ACTIVE picker; authoritative publication validates the complete compatibility matrix and, for Hybrid, actual generation inside the same scope.
- Scope is snapshotted into publications and retained execution descriptors; next drafts inherit it without changing old publications. Authored and Hybrid runtime validate exact immutable question applicability; the Hybrid generated component receives that same scope. WORLD query context lists all launchable publications; a continental context lists exact matching publication scopes, never dynamically filters their question membership.
- `LearningService` accepts scope; scoped `TrainingConfigurationFactory` preserves continent as the outer boundary and rejects outside-country refinement. `ScopeAvailabilityService` exposes issuer/document counts and real-provisioning mode availability without starting sessions or owning navigation. Result schema and shared QuizSession lifecycle are unchanged.
- Focused migration, registry, applicability, publication, scoped runtime, and shared UI regression pass. Native FXML/factory smoke covers explicit applicability, immutable next versions, retained incompatible selections, blocked publication, regional Hybrid publication, and inherited next-draft scope.
- Stage 14I owns the map-centric interface; responsive presentation and normative terminology remain Stage 14J/14K. Serialized legacy document/strategy codes and protected passport assets/catalogue/review/manifests are unchanged.

Stage 14I established that:

- START is now the primary map surface after authenticated, anonymous, and first-admin entry. WORLD is explicitly selected initially; six localized native toggle selectors and map mouse/keyboard activation invoke the same scope-selection action. Hover/focus only previews, and Antarctica cannot select a training scope.
- `WorldMapPane` reuses existing issuer-linked geometry and caches canonical registry-derived scope associations, without coordinate-based membership or new map data. The separate secondary country/catalogue map retains its original country interaction.
- `ScopeAvailabilityService` is composed through the existing scoped `LearningService` boundary, so reviewed/deduplicated counts match learner content. Real generated provisioning and published queries determine mode availability. Failed availability queries are logged and localized as unknown rather than zero content, with an explicit refresh action.
- Learning, Training, and Examination controllers receive immutable scope values through navigation initializers. Training country refinement stays inside its outer scope; the publication picker applies exact query compatibility and displays publication scope. Runtime question/result scope comes from the execution descriptor, separately from the map return context.
- Secondary Catalogue, My Results, account actions, Question Bank, and Assessment Builder remain accessible. Existing Admin service/factory authorization, abandonment confirmation, owner/provenance capture, timeout deadline, and result persistence behavior are preserved; no global mutable selected-continent state is introduced.
- Missing/invalid map resources leave START usable with a localized warning and the native selector. Native FXML/factory coverage exercises mouse/keyboard selection, scoped Learning/Training/Examination, publication filtering, contextual returns, Admin navigation, failure fallback, and timed-view restoration. Real native map rendering was inspected at 1366×768 and 1920×1080.
- No migration, registry crosswalk, protected data, shared session lifecycle, or result-schema change is introduced. Responsive quiz/document presentation and normative terminology remain Stage 14J/14K.

Stage 14J established that:

- Learning and the shared generated/authored/hybrid question screen use root-owned, bounded typography roles and container-sized, ratio-preserving document viewports. Primary documents can grow to 1100×850 logical units without cropping or stretching; interpolation does not create additional source detail.
- Image prompts and text answers use side-by-side layout when space permits, otherwise vertical stacking. Image and mixed-media options share selectable cards: two columns on wide containers, one column on narrow containers, with scrolling rather than thumbnail-sized images. Long headings wrap/scroll while footer actions remain reachable.
- Neutral owned image inspection reuses the loaded image, dismisses with Escape, and closes when its source view detaches. It neither changes selection nor owns/pause-resets the Examination deadline.
- The desktop application starts maximized, not fullscreen; normal resize/restore remains available. The map and secondary screens retain their existing navigation and styling.
- Real FXML/factory and native-window checks exercise primary images, image cards, authored mixed content, Learning, keyboard selection, maximization/restoration, and 1366×768 / 1920×1080 / 2560×1440 container layouts. Fake-clock coverage retains the deadline and descriptor through resizing/inspection and verifies one timeout result.
- Runtime models, session lifecycle, grading, source/provenance, migrations, geography, and protected catalogue/passport/review data are unchanged. Normative terminology is still Stage 14K; Windows-native/DPI execution verification remains Stage 15.

Stage 14J.1 established that:

- Question Bank prompt and option images offer explicit catalogue selection or the existing PC file chooser. The bounded picker uses canonical geographic scope, issuer/document/image metadata, virtual asynchronous thumbnails, ratio-preserving preview, safe localized labels and explicit source-review status.
- Catalogue passport images selected by ADMIN are imported into managed media rather than referenced through source filesystem paths. `AdminCatalogueMediaService` resolves exact document/image identities through the read-only catalogue and `PassportImageLocator`; the existing `AdminMediaService` pipeline validates and stages a copy, checks its SHA-256 against the catalogue fingerprint, and compensates failures before leaving usable metadata.
- Preview/cancel create no managed record. Successful selection returns normal `media_id` links; replacement creates a new immutable QuestionVersion, and historical authored media remains readable independently of subsequent source-catalogue availability. No migration, protected-data rewrite, runtime-provider change or terminology-registry implementation is introduced.

Stage 14K.1 established that:

- **Learning provides full registered catalogue image access independently of scored quiz eligibility.** WORLD exposes all 521 stable image identities from 139 issuers, including 90 exact noncanonical copies associated with their canonical image/document IDs, not 90 additional verified models.
- Pinned M49 Learning counts are EUROPE 152, ASIA 172, AFRICA 95, NORTH_AMERICA 25, SOUTH_AMERICA 21 and OCEANIA 26. WORLD additionally retains 29 unresolved-geography images and 1 WORLD_ONLY image; no continent is invented and Cyprus remains ASIA.
- START computes separate Learning-image, quiz-eligible-document/issuer and published-authored-assessment counts. Quiz eligibility remains 23 documents / 12 issuers; sparse generated scopes still fail normal preflight.
- Learning uses the existing offline terminology registry, neutral unknown names, source-derived variant disclaimers, effective review/activation/copy status, and source-backed historical/conflict disclosure. Missing images remain counted/selectable and can be retried without metadata mutation.
- View-owned decoding uses at most two thumbnail workers plus one selected-image worker, bounded queues, 144×108 and 1600×1200 decode bounds, visible-cell-only previews and cancellation/release on selection, filtering, scene departure and window close. Navigation history retains metadata/filter context, not decoded images.
- Real Maven `compile exec:exec` with an isolated temporary profile exercises anonymous WORLD → pending/copy/historical → inspection/Next/Previous → WORLD → ASIA/AFRICA. Real FXML/factory regression also exercises anonymous/USER/ADMIN across all seven scopes and 1366×768/1920×1080 logical layouts. Native full-HD/Windows DPI certification is not claimed.
- Source assets, manifest, 83 review decisions, catalogue bytes/canonical mappings, geography/terminology source records, V001–V009, existing user data and assessment publication rules are unchanged. Codebase Memory reindexing is deferred until the user-controlled commit.

Stage 14L established that:

- Isolated real-application and production-FXML/factory flows cover first-admin/USER/anonymous accounts, all scope counts/availability, scoped Learning, generated Training/Examination, owned account history/statistics, immutable Admin authoring/publications, managed-media failures and retained navigation/deadlines/provenance. The real application reopens its temporary profile with the USER result retained and inaccessible to another account or guest.
- Reproduced fixes reject writable application-DB paths within passport assets or aliasing the read-only catalogue; validate existing managed destination components before creating descendants through a symlink; render localized fail-closed startup for bad locations/database/geography/terminology without reinitializing a failed registry; and give publication/archive/abandonment confirmations their primary-window owner.
- Focused regressions cover protected-path aliases, no outside-directory side effects or pending/staged media after rejected import, isolated broken-resource/data-directory startup, repaired-resource restart and owned/cancelled dialog cleanup. An actual permission-denied temporary profile fails closed without creating an application DB; a production read-only JDBC connection rejects writes against an unchanged isolated catalogue copy.
- Query-outage diagnostics retain a WARNING with safe scope/type information, not raw repository exception messages or nested private causes; the native outage regression checks both retained diagnostics and no private-data leakage.
- The exact Maven launcher previously could not resolve Argon2/JNA despite passing classpath-based UI tests. Its complete runtime classpath and explicit native-access configuration now support real first-admin hashing/persistence, logout and login; a bounded regression launches the actual Maven child with an isolated profile instead of pinning POM text.
- Native windowed and maximized behavior is checked on Fedora. All three target logical layouts and two-column/narrow image cards are rendered and inspected, but the available desktop caps larger native client windows; physical full-HD/1440p, Windows DPI, screen-reader and installer checks are not claimed.
- No migration, eligibility, immutable publication, session/scoring/provenance or protected-data changes are introduced. `docs/INTEGRATION.md` defines the repeatable isolated integration and native Windows release checklist, installation-anchored resource paths, user-data separation and remaining distribution decisions. Existing architectural policies are preserved; no transient MegaMemory update is required.



### Known technical debt

- Domain records outside the Stage 4C quiz scope still provide limited validation of identifiers, nullability, and value ranges.
- Eligibility remains bounded to explicitly reviewed canonical records: 23 of the 521 document records are enabled. Historical South Africa and incomplete/conflicting candidates remain unavailable; the remainder must not be described as verified merely because an image exists.
- Duplicate suppression uses explicit canonical links and exact SHA-256 equality; visually equivalent re-encodings require a future reviewed data decision.
- The current read-only catalogue and source assets use configurable filesystem locations; their final Windows installation layout is intentionally deferred to the Windows-release stage.
- JavaFX smoke tests require a graphical display and validate behavior rather than pixel-perfect screenshots.
- The produced JAR is not a complete Windows distribution; native packaging remains absent.
- Maven 3.9.11 emits a non-fatal Guice `sun.misc.Unsafe` deprecation warning on Java 25.

### Passport dataset state

`Зразки паспортних документів/` remains the unchanged source dataset. Stage 5 tooling scans it, Stage 6/10 imports the canonical manifest and separate review overlay without reading or classifying source assets, Stages 7–8 only resolve catalogue-provided relative image paths below a configured read-only root, and Stage 9 reads only materialized effective catalogue state and retained relative paths.

The repeated audit and generated manifest record:

- 521 readable passport-document images and 4 excluded `.DS_Store` service files;
- 173 physical second-level country/entity directories and 141 normalized source entity names;
- 139 canonical entity records after explicit alias mergers;
- 431 unique binary images and 87 exact-duplicate groups, represented by 90 duplicate relationships;
- Stage 5 manifest/base state remains 462 `AUTO_CLASSIFIED` and 59 `NEEDS_REVIEW` document records; the effective review overlay enables the original 12-document pilot, three Stage 14J.2B records, three Stage 14J.2C-C records and five Stage 14J.2D-B records;
- 133 ordinary, 162 diplomatic, 79 service, 146 national-ID, and 1 `UNKNOWN` document-type classifications;
- inconsistent geography, naming, case, and Unicode retained as source traceability plus versioned correction metadata.

Source files must remain unchanged. SQLite catalogue ingestion consumes the canonical manifest and never infers records from directory or filename conventions.

### Current Git/development workflow

- Inspect the working tree and relevant documentation before changes.
- Use Maven Wrapper commands rather than relying on global Maven.
- Keep JDK 25 active for Maven Wrapper.
- For significant work: inspect, plan, identify affected files, implement, test, package, self-review, inspect the diff, and update project documentation.
- Do not create Git commits unless directly requested by the user.
- Stages 4A–13E established the catalogue, quiz modes, results, and local-user baseline; Stage 14A fixed the Admin architecture, Stage 14B added isolated schema/domain/repository/service foundations, Stage 14C delivered Question Bank and managed media workflows, Stage 14D delivered immutable assessment publication and its ADMIN builder, and Stage 14E completed the integrated Admin authoring UX gate without runtime integration.

### Immediate next step

Stage 14L integration/hardening is implemented; Stage 15 owns native Windows app-image/installer, installation/upgrade, offline and DPI verification using `docs/INTEGRATION.md`. The Maven JAR is not a Windows distribution. South African activation and Irish Passport Card classification correction still require separate bounded approval/review; incomplete-evidence candidates remain disabled. No catalogue expansion is implied by this integration gate.
