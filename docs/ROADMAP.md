# Passport Trainer roadmap

The roadmap preserves the established architecture and product scope. Details remain intentionally limited where a later architectural or data decision is required.

## 1. Project context and agent rules — Stage 4B

- **Status:** Completed in Stage 4B.

- **Goal:** establish persistent technical context, hard project rules, current-state documentation, and a shared delivery sequence.
- **Primary result:** `.omp/AGENTS.md`, `.omp/RULES.md`, `docs/PROJECT_STATE.md`, and this roadmap are present and mutually consistent.
- **Dependencies:** completed repository audit and Stage 4A build/runtime stabilization.

## 2. Domain contracts and QuizService invariants — Stage 4C

- **Status:** Completed in Stage 4C.

- **Goal:** make existing domain and quiz lifecycle contracts internally consistent before data and UI layers depend on them.
- **Primary result:** explicitly decided domain contracts and enforced quiz-session invariants with focused behavioral verification.
- **Dependencies:** Stage 4B rules and the current architecture baseline.

## 3. Canonical passport manifest — Stage 5

- **Status:** Completed in Stage 5.

- **Goal:** create a reviewed, machine-readable mapping from immutable source paths to canonical countries/entities and document types.
- **Primary result:** a versioned manifest that preserves source traceability and separates accepted records from ambiguous data.
- **Dependencies:** stable domain terminology from Stage 2 and decisions based on `docs/database-analysis.md`.

## 4. SQLite catalogue and repository implementations

- **Status:** Completed in Stage 6.

- **Goal:** provide persistent catalogue access behind existing repository boundaries.
- **Primary result:** an approved SQLite catalogue, migrations, and working country/passport repository implementations populated from the canonical manifest.
- **Dependencies:** completed Stage 5 manifest and a separate accepted database-design decision.
- **Delivered:** stable Stage 5 text identities, normalized schema version 1, checksummed migration runner, transactional manifest-only importer, database integrity validation, read-only catalogue composition, and working `CountryRepository`/`PassportRepository` SQLite implementations.

## 5. Country/passport catalogue UI — Stage 7

- **Status:** Completed in Stage 7.

- **Goal:** let users browse canonical countries and passport documents through the existing JavaFX architecture.
- **Primary result:** START → continent/entity catalogue → document list → image details, backed by read-only services/repositories with localized status and error presentation.
- **Delivered:** explicit constructor-injected controller creation, instance-local back navigation, seven canonical continents with membership counts, Unicode search, entity/review classification, complete document listings, real image loading with portable path containment, loading/error states, and multi-image controls.
- **Dependencies:** completed Stage 6 catalogue access and established navigation conventions.

## 6. Interactive world map — Stage 8

- **Status:** Completed in Stage 8.

- **Goal:** support continent and country selection through an interactive map without replacing catalogue navigation.
- **Primary result:** START → interactive world map or fallback list → existing document list → image details, using the same canonical entity IDs and navigation stack as Stage 7.
- **Delivered:** reproducibly generated Natural Earth 5.1.1 Ukraine-POV Robinson SVG with validated atomic replacement; 249 stable `ADM0_A3` regions; explicit versioned mappings for 135 linked and 114 intentionally unlinked regions; explicit list-only coverage for the remaining 4 of 139 canonical entities; strict SVG/TSV integrity validation; six presentation groups over seven canonical continents, including cyclic dateline focus for Australia/Oceania; native JavaFX hover, selection, bounded zoom/pan/reset, keyboard access, Unicode fallback search, accessible review-status labels, document counts, and graceful map-unavailable fallback to the Stage 7 catalogue.
- **Dependencies:** completed Stage 7 catalogue navigation and the approved Stage 8 map asset and interaction design.

## 7. Quiz generation engine — Stage 9

- **Status:** Completed in Stage 9.

- **Goal:** generate valid country-identification and document-type questions with multiple answer options and controlled randomization.
- **Primary result:** a UI-independent typed question generator operating only on eligible canonical passport records.
- **Delivered:** an approved clean cutover from numeric/string questions to stable typed identities; four question strategies; a prepared canonical candidate query; verified/known-type/eligibility and duplicate defenses; canonical continent/entity/document-type scopes; semantic distractor selection; one injectable seeded random source; complete-session-or-structured-failure behavior; explicit positive fixtures; and clean refusal of the intentionally empty production pool.
- **Dependencies:** Stage 4C invariants, Stage 5 eligibility data, Stage 6 catalogue access, and the Stage 9 architecture audit.

## 8. Review, verification and quiz eligibility activation — Stage 10

- **Status:** Completed in Stage 10.

- **Goal:** preserve Stage 5 classification provenance while requiring explicit, auditable human verification and separate quiz activation.
- **Primary result:** a version-controlled stable-ID review overlay, strict per-target drift fingerprints, an editorial CLI, and deterministic materialization into the read-only schema-version-2 catalogue.
- **Delivered:** canonical UTF-8/LF review TSV with atomic replacement; independent entity/document/image decisions; explicit document activation/deactivation; fail-closed stale, duplicate, unresolved, excluded, and noncanonical validation; V1-to-V2 migration without inferred approvals; review provenance in SQLite; and unchanged Stage 9 repository/service APIs.
- **Stage 10A pilot:** 4 verified entities, 12 verified documents, 12 verified images, and 12 explicit activations produce a deliberately bounded 12-record pool across 4 countries. The remainder of the catalogue is not implied to be reviewed or eligible.
- **Stage 10B verification:** the real production pool contains 4 ordinary, 3 diplomatic, 3 service-passport, and 2 national-ID records; all four Stage 9 strategies, deterministic replay, valid randomized variation, answer validation, and structured failure behavior pass. Current logical catalogue SHA-256: `577043d6202c3666eed15ed986173a1df9e28fa566d57e5594b406ccd8a4f936`.
- **Dependencies:** Stage 5 stable identities and classification, Stage 6 deterministic catalogue rebuilds, and Stage 9 fail-closed eligibility.

## 9. Learning and training modes — Stage 11

- **Status:** Learning and Training completed in Stage 11D; Examination readiness hardened in Stage 11E.
- **Goal:** provide the required learning and training experiences using the shared quiz engine.
- **Primary result:** distinct learning and training flows with behavior appropriate to each existing product mode.
- **Delivered in Stage 11B:** JavaFX-independent accepted configuration and `CREATED → ACTIVE → COMPLETED` coordination; lifecycle/result-persistence separation; complete-answer completion invariant; injected anonymous identity/session ID/seed boundaries; mode-safe feedback policy; `NavigationService.replace`/`resetTo`; and the single renamed `ApplicationControllerFactory`. No mode UI or persistence was introduced.
- **Delivered in Stage 11C:** a non-scored Learning flow from mode selection through an eligible-country list into a safe passport browser; the JavaFX-independent `LearningService` reuses the authoritative quiz-candidate query and presents only canonical verified eligible material.
- **Delivered in Stage 11D:** a complete non-persistent Training flow with global/exact-country configuration, all four generated question types, safe image handling, coordinator-authoritative immediate feedback, in-place progression, in-memory results, repeat/new/main-menu actions, confirmed abandonment, and canonical Learning-to-Training country handoff. Examination remains Stage 12.
- **Delivered in Stage 11E:** focused Examination mode-safety, completion-invariant, shared-presentation, result-boundary and duration verification; the unchanged production pool deterministically supports a 10-question global Examination request with 4 options and all four allowed question types. Examination UI remains disabled and writable result persistence remains a Stage 12/13 policy decision.
- **Dependencies:** the completed Stage 9 quiz engine, Stage 10 reviewed-catalogue infrastructure, and Stage 7 catalogue UI foundations.

## 10. Examination mode — Stage 12

- **Status:** Generated Examination runtime/UI and completed-result persistence completed through Stage 12C.
- **Goal:** provide a controlled examination flow and reliable result calculation.
- **Primary result:** examination lifecycle, completion rules, scoring, and result persistence consistent with established contracts.
- **Delivered in Stage 12A:** fixed generated policy and flow, shared-controller reuse, `QuestionSetProvider` source boundary, separate writable application-data boundary, temporary anonymous identity, and retained shared `ResultRepository` write/read contract.
- **Delivered in Stage 12B:** enabled Examination entry and localized confirmation; fixed global 10-question/4-option generation across all four types; shared answer-key-free question UI with no immediate feedback/running score; confirmed abandonment; completion-only in-memory counts/percentage/duration; New Examination/Main Menu navigation; and generated provider wiring with coordinator-owned lifecycle.
- **Delivered in Stage 12C:** separate per-user writable SQLite application database and checksummed migration; transactional `SQLiteResultRepository`; nullable persisted anonymous user; generated/authored/hybrid source columns and optional immutable assessment provenance; one-result-per-session idempotency; completion-only save through `ExamResultService`; localized retry that retains completed state; and unchanged read-only passport catalogue.
- **Stage 12D:** not currently defined; future work continues in Stage 13 and later stages.
- **Dependencies:** the completed Stage 9 quiz engine, Stage 11 shared mode infrastructure, and Stage 10 reviewed read-only catalogue.

## 11. Users, ownership and statistics — Stage 13

- **Status:** Stage 13 completed through the Stage 13E integration, regression, migration, security-boundary, navigation, and release-baseline pass.
- **Goal:** complete local users, authentication/session state, Examination result ownership, personal result history, and derived statistics through service/repository boundaries.
- **Primary result:** persisted users and completed Examination results with isolated user-facing history/statistics; settings remain separately scoped future work.
- **Delivered in Stage 13A:** minimum local-user/authentication/session/role/statistics architecture preserving existing quiz and result boundaries while keeping future Admin/Question Bank compatible.
- **Delivered in Stage 13B:** checksummed application V2 users/result-ownership migration; database-generated local users and soft deactivation; canonical username handling; Argon2id hashing and rehash-on-login; generic active-account authentication; password-free current-user session; active-admin authorization boundary; and exactly-once quiz owner capture with anonymous compatibility.
- **Delivered in Stage 13C:** localized first-run creation of one initial `ADMIN`; ordinary `USER` registration; generic local login or anonymous continuation; compact current-user presentation; logout/switch-user with confirmed active-quiz abandonment; and unchanged exactly-once Examination ownership capture.
- **Delivered in Stage 13D:** current-active-user-only newest-first Examination history; anonymous guest and authenticated-empty states; persisted-active authorization; derived completed/average/best/answered/correct statistics without aggregate persistence; localized presentation-safe rows; START navigation; and JavaFX coverage for ADMIN/USER empty history plus a persisted owned USER result.
- **Delivered in Stage 13E:** clean V001/V002 and V1-upgrade verification; complete first-run/login/anonymous/logout/switch integration; authenticated/anonymous ownership and My Results isolation; Learning/Training/Examination regression; password/principal, inactive-account, repository, navigation, and controller-factory boundary checks; full-suite/package verification; and a clean baseline for separately scoped Admin UI/Question Bank work.
- **Dependencies:** Stage 4 persistence foundation and stable behavior from Stages 8–12.

## 12. Admin and Question Bank — Stage 14

- **Status:** Stage 14A–14F authoring/runtime, Stage 14H geographic foundations, Stage 14I map-centric navigation, Stage 14J responsive learner presentation, Stage 14K normative terminology and Stage 14L controlled integration/hardening completed on Fedora; native Windows release gates remain.
- **Goal:** add authored questions, media, assessments, and generated/authored/hybrid execution without coupling runtime quiz state to Admin persistence.
- **Delivered in Stage 14A:** Admin authorization/service/repository boundaries, authored content/versioning model, source-provider strategy, media ownership, result compatibility, and staged implementation decisions.
- **Delivered in Stage 14B.1:** checksummed application V3 foundation tables; immutable authored Question/Version/Option, media, and minimal assessment models; persistence-only repository contracts; transactional fresh/V2 upgrade and rollback coverage; unchanged generated quiz and passport-catalogue boundaries.
- **Delivered in Stage 14B.2:** concrete SQLite repositories for questions, immutable versions/options, media metadata, and minimal assessments; atomic version/option writes; deterministic reconstruction and archive persistence; authorization-aware Admin services with principal-derived creator IDs; application-database composition; and unchanged generated quiz/catalogue boundaries.
- **Delivered in Stage 14C.1:** ADMIN-only atomic draft creation with version 1 and ordered options; JavaFX-independent content/version/lifecycle validation; immutable next-version updates for DRAFT and ACTIVE questions; terminal ARCHIVED state with no delete/restore; optional existing non-archived media-metadata links for question versions and individual options through application V4/V5; upgrade/rollback and workflow/authorization/atomicity coverage; unchanged generated runtime and read-only catalogue.
- **Delivered in Stage 14C.2A:** configurable per-user managed media storage outside passport assets; ADMIN-only generated-name PNG/JPEG import with decoded-content, size, dimension, MIME, and SHA-256 validation; staged file/SQLite compensation; immutable archive-retained files; typed containment-checking resolution with explicit checksum policy; V6 dimension persistence; and unchanged Question Bank link/runtime/catalogue boundaries.
- **Delivered in Stage 14C.2B:** localized ADMIN-only START entry; Question Bank list/filter/empty/failure states; create and immutable-next-version editor; valid activate/archive transitions with confirmation and archived read-only behavior; question/option managed-image import, link, unlink, preview, and missing-file presentation through Admin services; factory/navigation wiring without global Admin state; and JavaFX authorization/version/media vertical coverage.
- **Delivered in Stage 14D:** application V7 draft/version/mapping schema; atomic ADMIN-only assessment authoring and publication preflight; immutable published snapshots with exact ordered QuestionVersion references and versioned ordering/randomization/duration/threshold policies; next-draft and terminal archive lifecycle; localized assessment list/builder/published-view JavaFX flow; and unchanged generated quiz/session/result/catalogue boundaries.
- **Delivered in Stage 14E:** one coherent production-factory ADMIN authoring flow across Question Bank and Assessment Builder; verified Back/fresh-controller behavior, authorization, immutable next-version paths, managed-media errors, active-to-selectable propagation, archived-question exclusion with readable published history, and localized stale-question publication failure; restored normal-list read-only access to archived questions and aligned archived headings/status styling without schema or runtime changes.
- **Delivered in Stage 14F.2:** generic source request and authoritative execution descriptor; unchanged generated adapter; read-only latest/historical publication queries with published/draft coexistence; exact authored runtime mapping, managed/catalogue media preflight and deterministic ordering/options; additive answer-safe shared presentation and descriptor-driven summary provenance without migrations or authored entry UI.
- **Delivered in Stage 14F.3:** generated/published source selection in the existing Examination entry; exact publication and localized stale/media/query failures; shared authored text/media execution for anonymous/USER/ADMIN; runtime-owned deadline and typed idempotent timeout with unanswered questions counted incorrect; descriptor-driven result provenance, immutable publication details, presentation-only countdown, and exact inclusive optional pass threshold; fake-clock, ownership, FXML/factory, native-window, and generated-regression verification without migrations or result-schema changes.
- **Delivered in Stage 14F.4:** V008 immutable generated-component snapshots; minimal Hybrid Builder controls and real-pool publication preflight; exact Hybrid execution definitions; reused authored/generated providers with isolated stable child seeds, canonical/final ordering and sequential origin-remapped IDs; shared Examination entry, deadline/threshold/ownership and HYBRID result provenance; migration/domain/provider/failure/GUI/native regression without prior migration or result-schema changes.
- **Delivered in Stage 14H:** V009 paired geographic scope/policy and immutable QuestionVersion applicability; pinned reviewed UN M49 registry and explicit 139-entity crosswalk; minimal Admin applicability/scope controls; exact authored publication compatibility; continent-filtered generated and Hybrid preflight/runtime; scoped Learning/Training, publication queries, retained descriptors, and JavaFX-independent availability boundary; preserved WORLD generation and protected data/history.
- **Delivered in Stage 14I:** primary post-login/anonymous vector World Map; explicit WORLD and canonical continent selection via shared map/native keyboard action; localized authoritative scope availability and map-failure fallback; scoped Learning/Training/Examination and exact publication filtering; scope-preserving Back/result navigation; compact secondary account/catalogue/results/Admin entries; native vertical/regression and 1366×768/1920×1080 rendering verification without schema or protected-data changes.
- **Delivered in Stage 14J:** shared container-sized learner typography, large uncropped ratio-preserving primary documents, responsive two-column/one-column image and mixed-media cards, stacked/side-by-side text answers, safe owned image inspection, enlarged Learning presentation, and maximized/resizable desktop startup; native/layout/fake-clock regression preserves selection, deadlines, disclosure, and single-result provenance without schema or protected-data changes.
- **Delivered in Stage 14J.1:** canonical-scope catalogue image picker for question/option media alongside PC import; lazy thumbnails, safe labels/review status and useful preview; exact-ID safe source resolution and catalogue-fingerprint validation through the existing immutable managed-copy/compensation pipeline. Authored content remains independent of source asset lifetime without migrations or protected-data changes.
- **Delivered in Stage 14J.2B:** bounded authoritative review of exactly four canonical records; SHA-256-identical PRADO specimen evidence supports German SERVICE, Irish DIPLOMATIC and French NATIONAL_ID activation, while the Irish Passport Card/NATIONAL_ID conflict remains disabled. Existing 40 review decisions and protected source/manifest/geography/schema data are preserved; the validated catalogue rebuild exposes 15 eligible documents and the map explicitly labels the learner-eligible count. Future expansion and Passport Card classification correction need separate authorization.
- **Delivered in Stage 14J.2C-C:** user-approved exact Brunei/Bhutan diplomatic and Bahrain type-B cover identities; twelve new independent review/activation decisions preserve all previous decisions and protected source/manifest/geography/schema data. The validated catalogue exposes WORLD 18 documents / 7 issuers, EUROPE 15 / 4 and ASIA 3 / 3. Asian Learning is available; default generated Training/Examination remain unavailable under normal preflight, without fallback or weaker distractor rules. Five incomplete-evidence candidates and the Irish Passport Card conflict remain disabled; further activation requires separate approval.
- **Delivered in Stage 14J.2D-B:** five exact user-approved Cyprus/Morocco/Namibia/Belize/Brazil records activated through twenty new decisions, preserving all 63 previous decisions and protected data. WORLD exposes 23 documents / 12 issuers; EUROPE 15 / 4, ASIA 4 / 4, AFRICA 2 / 2, NORTH_AMERICA 1 / 1, SOUTH_AMERICA 1 / 1 and OCEANIA 0 / 0. Learning expands across three more continents; sparse-continent generated modes remain unavailable under normal preflight, and EUROPE seeded output remains unchanged. At that stage the approved historical South African 1996 specimen was held because learner/generated presentation could not disclose its historical status safely; no schema or metadata workaround was introduced.
- **Delivered in Stage 14K:** versioned checksum-pinned offline terminology keyed by canonical document identity; exact Ukrainian statutory names, published foreign originals, explicitly controlled translations, safe unknown/unconfirmed fallback and separate historical-model/unknown-individual-validity disclosure. Shared Learning/Catalogue/Admin-media/generated presentation uses one naming boundary; functional quiz categories avoid confusing nationally named identity passports with international-travel passports. Serialized codes, generation, authored history, result provenance, eligibility and V009 remain unchanged. Irish Passport Card correction and historical South African activation require separate approval; neither is performed.
- **Delivered in Stage 14K.1:** full registered image-level Learning independently of scored quiz eligibility: WORLD 521 images (431 canonical + 90 exact copies), pinned continent filters plus explicit WORLD-only/unresolved access, issuer/image search, lazy virtualized previews, large inspection, variants/Previous/Next, recoverable image retry and scope-preserving return. Repository-derived Learning/quiz/publication counts remain separate; effective status and source-backed terminology disclose uncertainty/history without activating any of the 498 non-eligible images. Quiz pool remains 23 documents / 12 issuers; protected data and V009 remain unchanged.
- **Delivered in Stage 14L:** isolated real desktop/FXML integration across accounts, scoped learner modes, immutable Admin authoring, managed media and retained results; reproduced protected DB-location/alias and rejected-import directory side-effect fixes; fail-closed location/registry/database startup with repaired-resource restart; owned cancellable confirmations. V009, eligibility, histories, session semantics and protected data remain unchanged. Responsive logical layouts are verified separately from the available desktop's native client-size cap; Windows/DPI/installer claims are deferred.
- **Delivered in Stage 14K.2B-2:** four exact user-approved Botswana/Vietnam/Morocco-service/Argentina-diplomatic records, fifteen new review decisions and a validated rebuild produce WORLD 27 eligible documents / 15 issuers without changing source assets, manifest, geography or V009. ASIA now supports normal Training-5 but not Examination-10 or every individual strategy; other sparse continents remain preflight-gated. Offline terminology V2 adds their sourced names, exact-ID Ukrainian ID-card educational naming and concise positive PRADO-classification questions. Formal/foreign designations, immutable authored content, answer safety, EUROPE seeded output and session/result contracts are preserved; further advanced-question evidence/publication requires a separate bounded pass.
- **Delivered in Stage 14K.2C-A:** published untimed AUTHORED Training selection, version-pinned post-answer explanations, and separate advanced Training-20 / Examination-30 (1800-second) profile filters over existing immutable publications. Exact scope/version/membership, four single-correct options, media and duration are preflighted again at start without new modes, schemas, fallback or generated-count changes. The map admits executable authored Training even when generated preflight fails; standard generated 5/10 and existing authored/hybrid Examination remain intact. Isolated real-FXML flows cover completion, timeout, ownership/provenance, keyboard selection, image inspection and scope return. Runtime support does not approve content: evidence-backed advanced questions and independently reviewed published forms remain a separate gate.
- **Next:** Stage 15 Windows app-image, explicit packaging/distribution decisions and native install/upgrade/offline/DPI smoke; follow `docs/INTEGRATION.md`.
- **Dependencies:** Stage 13 users/authorization/results and the Stage 12 question-provider/result-provenance boundaries.

## 13. Windows release — Stage 15

- **Goal:** deliver and verify the application on its target Windows platform.
- **Primary result:** a self-contained Windows runtime/package with verified startup, writable user-data placement, resources, and upgrade/install behavior.
- **Dependencies:** completion of required application stages and an explicit release/packaging decision.
- **Readiness/checklist:** `docs/INTEGRATION.md` records Java 25/JavaFX/native dependency closure, install-anchored read-only resources, standard-user data placement, asset redistribution review, and concrete Windows 10/11 app-image/installer checks. Fedora results are not native Windows verification.
