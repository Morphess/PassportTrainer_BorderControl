# Архітектура Passport Trainer

## Мета

Passport Trainer є локальним JavaFX desktop-застосунком із розділеними UI, application logic і SQLite boundaries. Catalogue/review tooling залишається read-only; catalogue/map/Learning/Training, generated/authored/hybrid Examination/results, local users, Question Bank/media та Assessment Builder реалізовані. Stage 14H додає geographic foundations/V009; Stage 14I робить World Map основним START із scope-aware navigation; Stage 14J реалізує responsive shared learner presentation. Terminology — Stage 14K, final integration — Stage 14L. Active-session persistence та Windows packaging залишаються майбутніми етапами.

## Шари та дозволені залежності

```text
JavaFX View (FXML/CSS)
          │
          ▼
Controller ───────► NavigationService
    │
    ▼
Service ──────────► security contracts
    │
    ▼
Repository interfaces
    ▲
    │ implemented by
SQLite repositories ─────► DatabaseConnectionProvider
                              │
                              ▼
                          SQLite JDBC

Model ◄── Controller / Service / Repository
Model ──► only Java/JDK types (never JavaFX)
```

Правила залежностей:

1. Контролер обробляє UI-події, викликає сервіси та просить `NavigationService` змінити екран. Він не виконує SQL і не завантажує FXML самостійно.
2. Сервіс координує сценарій використання та залежить від repository-контрактів через constructor injection.
3. Repository приховує спосіб зберігання. Інтерфейси не знають про JavaFX або конкретний SQLite JDBC URL.
4. SQLite-реалізації repository використовують тільки `DatabaseConnectionProvider` із шару `database`.
5. Модель не залежить від JavaFX, FXML, JDBC або конкретної БД.
6. Верхній шар може залежати від нижнього, але нижній не залежить від верхнього.

`navigation` є UI-інфраструктурою поруч із контролерами, а не бізнес-шаром. Він може використовувати JavaFX, але не повинен містити навчальну, екзаменаційну чи авторизаційну логіку.

## Компоненти запуску й UI

### `Launcher`

Звичайна Java-точка входу для Maven і майбутнього native packaging. Делегує запуск `PassportTrainerApplication`.

### `PassportTrainerApplication`

JavaFX composition root визначає runtime locations, відкриває read-only `CatalogueApplicationContext` і writable `ApplicationDatabaseContext`, створює `PassportImageLocator`, generated/authored providers із `RoutingQuestionSetProvider`, один application-scoped coordinator, explicit controller factory та navigation. Application context owns read-only `PublishedAssessmentQueryService` окремо від authorization-aware Admin services. Training entry пропонує generated або published untimed AUTHORED forms; Examination — generated або exact published AUTHORED/HYBRID. `AuthoredAssessmentSelectionService` повторно перевіряє сумісність вибраної форми/профілю; providers не створюють session.

### `NavigationService`

Єдина точка завантаження FXML і зміни екранів:

- приймає логічний екран із реєстру `View`;
- знаходить FXML та shared CSS у classpath;
- створює `FXMLLoader` із ресурсами локалізації;
- делегує створення controller до `NavigationControllerFactory`;
- дозволяє typed one-shot initialization controller після FXML injection і до показу root;
- встановлює кореневий вузол однієї сцени;
- веде instance-local back stack із попередніх roots;
- підтримує `replace` без додавання поточного root до history та `resetTo` з очищенням history;
- перетворює відсутні ресурси й помилки FXML на `NavigationException` із контекстом.

Контролери не створюють `FXMLLoader`, `Scene` або `Stage`. Усі переходи й повернення виконуються через injected `NavigationService`; глобального navigation state немає.

### Контролери

Кожен FXML-екран має власний вузький controller:

- `StartController` показує незалежну availability catalogue/map, ADMIN-only Question Bank entry, вимикає mode entry разом із недоступним catalogue і відкриває відповідний flow;
- `QuestionBankController` показує localized latest-version projection, lifecycle filter, empty/load-failure state та лише допустимі create/edit/activate/archive actions; archive підтверджується окремим injected UI adapter;
- `QuestionEditorController` створює draft/version 1 або append-ить наступну immutable version через `AdminQuestionService`, керує deterministic option rows і single-correct UI selection та делегує source `Path` import/resolution до `AdminMediaService`; archived content read-only, missing preview не руйнує екран;
- `CatalogueController` відображає canonical continents/entities, membership counts, review/type labels і Unicode-normalized search;
- `WorldMapController` адаптує validated map definition і `WorldMapCatalogue` до native JavaFX map, continent shortcuts, fallback list та наявного переходу до паспортів;
- `PassportListController` відображає всі документи одного entity;
- `PassportDetailsController` показує metadata, image loading/error state та керування послідовністю зображень.
- `ModeSelectionController` відкриває реалізовані Learning, Training і generated Examination flows;
- `LearningEntitySelectionController` показує searchable deterministic список усіх емітентів registered images у pinned geographic scope;
- `LearningBrowserController` керує image gallery/filter/selection, Previous/Next, recoverable loading та contextual return; pure presentation helpers формують review/copy/geography/terminology disclosures, а quiz session/answers/score не створюються;
- `TrainingConfigurationController` збирає generated controls для `TrainingConfigurationFactory` або вибір exact published untimed AUTHORED form для `AuthoredAssessmentSelectionService`; запускає один coordinator-owned session і показує localized typed failures;
- `ExaminationConfirmationController` залишає standard generated 10-question/4-option policy та published AUTHORED/HYBRID selection, додаючи окремий advanced AUTHORED profile filter без зміни shared runtime;
- shared `QuestionController` відображає JavaFX-independent answer-key-free presentation, безпечно завантажує images, надсилає stable option ID coordinator-у, показує `Feedback` лише для Training і не розкриває correctness для Examination;
- `TrainingResultController` відображає completed in-memory Training summary і делегує restart, new-configuration та main-menu actions;
- `ExaminationResultController` вимагає completed Examination, показує in-memory correct/incorrect/total/percentage/duration і делегує New Examination/Main Menu без persistence.

`ApplicationControllerFactory` явно створює лише підтримувані controller types і передає `NavigationService`, вузькі сервіси, image locator, validated map definition та `ResourceBundle` через constructors. Це єдиний FXML controller factory; DI framework, service locator, controller SQL/TSV/filesystem scanning і загальний `MainController` не використовуються.

### Межа інтерактивної карти

`tools/map/generate-world-map.sh` відтворює checked-in `world-map.svg` із pinned Natural Earth 5.1.1 Ukraine-POV dataset через `mapshaper@0.7.61`, Robinson projection і topology-preserving 15% simplification. Source/output SHA-256, 249 unique `ADM0_A3` IDs, provenance та public-domain notice зафіксовані в `src/main/resources/map/`.

Map metadata використовує окремий stable `mapRegionId` namespace і explicit `mapRegionId -> canonical entityId` links. Runtime не виконує fuzzy/name/ISO matching. `WorldMapResourceLoader` блокує DTD/external entities, перевіряє asset hash і вимагає точної рівності SVG/TSV region sets. `WorldMapValidator` вимагає 249 regions = 135 linked + 114 intentionally unlinked та повне покриття 139 canonical entities через 135 links + 4 explicit list-only exclusions.

Шість presentation groups не змінюють сім canonical continent records; `AUSTRALIA_OCEANIA` об'єднує `continent:australia` і `continent:oceania` лише у presentation model. `WorldMapCatalogue` будує deduplicated fallback lists через `CountryService`. `MapViewportState` і `MapInteractionState` є pure JDK state models; `WorldMapPane` є native JavaFX renderer/input surface. Map controller не читає SVG/TSV, не зіставляє names і не виконує catalogue rules.

## Domain model

Усі класи розташовані в `ua.passporttrainer.model` і використовують лише типи JDK.

| Модель | Призначення |
|---|---|
| `Continent` | Канонічний континент, його source name і порядок відображення. |
| `Country` | Країна або інша сутність-емітент із primary continent, `EntityType`, `ReviewStatus` та aggregate document count. |
| `PassportDocument` | Логічний документ або окремий його варіант із `DocumentType`, `ReviewStatus` та image count. |
| `PassportImage` | Шлях, формат, розмір і SHA-256 конкретного зображення. |
| `DocumentType` | Канонічний тип документа. |
| `EntityType` | `COUNTRY`, `TERRITORY`, `ORGANIZATION`, `DISPUTED_ENTITY` або `AMBIGUOUS_ENTITY`. |
| `ReviewStatus` | `VERIFIED`, `AUTO_CLASSIFIED`, `NEEDS_REVIEW` або `EXCLUDED`. |
| `User` | Persisted local account із DB-generated positive ID, canonical username, mutable display name, encoded password hash, `USER`/`ADMIN`, active flag і UTC timestamps; physical delete API відсутній. |
| `UserRole` | Роль `USER` або `ADMIN`. |
| `NewUser` | Валідовані account facts без ID до database-generated insert. |
| `Question` / `QuestionLifecycleState` | Stable authored aggregate identity, `DRAFT`/`ACTIVE`/`ARCHIVED`, ADMIN author reference та UTC timestamps; це не runtime `QuizQuestion`. |
| `QuestionVersion` / `QuestionOption` | Immutable authored version із typed content shape, prompt/optional metadata, optional version-level and option-level `MediaMetadata` IDs, deterministic ordered options і рівно одним correct option. |
| `MediaMetadata` / `MediaReferenceType` | Metadata для immutable application-managed PNG/JPEG або окремого read-only passport-catalogue reference; managed rows мають size/SHA-256/paired decoded dimensions, а historical version/option links і file зберігаються після archive metadata. |
| `AssessmentDefinition` / `AssessmentDraftDefinition` / `AssessmentVersion` / `AssessmentState` | Stable assessment aggregate in `DRAFT`/`PUBLISHED`/`ARCHIVED`, one retained editable draft, immutable numbered publication snapshots with exact ordered QuestionVersion references, and versioned ordering/randomization/duration/pass-threshold policies; these are definitions, not runtime sessions. |
| `QuizQuestionType` | Чотири generated strategies та additive `AUTHORED_MULTIPLE_CHOICE`; generated selection використовує лише `generatedTypes()`. |
| `QuizContent` | Sealed catalogue variants і authored prompt/option variants із text та optional `ResolvedRuntimeMedia`; generated validation не послаблена. |
| `QuizCandidate` | Повна canonical eligibility projection документа, image, entity, continent memberships, review state, duplicate identity та SHA-256. |
| `QuizGenerationRequest` | Immutable mode/count/options/type/scope/seed configuration однієї генерації. |
| `QuizSessionConfiguration` | Immutable accepted mode/count/options/type/scope configuration до додавання technical session identity та seed. |
| `QuestionSetRequest` / `QuizExecutionConfiguration` | Generic source definition плюс coordinator-owned runtime identity/mode/seed; generated configuration залишається окремим component. |
| `QuestionSetExecutionDescriptor` | Required source/provenance/policy/title/version snapshot та numeric runtime-question → persistent QuestionVersion mapping; display details і per-question mapping не persist-яться. |
| `QuizSessionLifecycle` | Explicit application state `CREATED`, `ACTIVE` або `COMPLETED`. |
| `QuizGenerationFailureReason` | Машинно-читані причини invalid request, недостатнього pool або distractors. |
| `QuizQuestion` | Typed subject, typed options, stable correct-answer ID і семантичні invariants конкретного question type. |
| `QuizSession` | Стан навчальної, тренувальної або екзаменаційної сесії. |
| `QuizAnswer` | Stable selected-answer ID, час відповіді та результат її оцінювання. |
| `QuizSessionCompletion` / `QuizCompletionReason` | Immutable completed session плюс authoritative `ANSWERED`/`TIMED_OUT` reason та optional deadline; normal completion не дозволяє missing answers. |
| `AssessmentPassResult` | Pure optional post-completion inclusive threshold evaluation без DB state. |
| `ExamResult` | Підсумок завершеного екзамену. |

Допоміжний `QuizMode` відображає три режими: `LEARNING`, `TRAINING`, `EXAMINATION`.

`DocumentType` має один serialized internal compatibility contract із рівно такими значеннями:

```text
ORDINARY_PASSPORT
DIPLOMATIC_PASSPORT
SERVICE_PASSPORT
NATIONAL_ID
UNKNOWN
```

Це legacy software-класи, а не універсальні офіційні назви або юридична еквівалентність документів різних держав. Початкові назви й псевдоніми на кшталт `ззп`, `ДП`, `СП`, `id` не є enum-значеннями. Окремі `TEMPORARY` або `OTHER` не вводяться без підтверджених продуктових чи dataset-вимог; неоднозначний запис залишається `UNKNOWN` до ручної перевірки.

Catalogue records використовують stable Stage 5 `String` IDs end-to-end. Це усуває окремий synthetic numeric identity space; `Continent`, `Country`, `PassportDocument`, `PassportImage` та catalogue repository/service lookup methods узгоджені з SQLite `TEXT` keys.

## Normative document terminology — Stage 14K

`ua.passporttrainer.terminology.TerminologyRegistry` — immutable JDK-only read-only registry, revision `TERMINOLOGY_UK_2026_10_29_V2`. `src/main/resources/terminology/registry.properties` pins SHA-256 of `documents-v1.tsv`; runtime loads only packaged UTF-8 data and never fetches cited URLs. Exact canonical document ID resolves issuer identity, unchanged expected legacy type, published original name, Ukrainian name with `OFFICIAL_UK` / `CONTROLLED_TRANSLATION`, source-backed category, authority/references, terminology-check date and optional documented edition/first-issuance/history context. No join by filename, raw enum display name, image resemblance or managed media ID is permitted.

`SOURCE_CONFIRMED` means terminology evidence, not a new catalogue `VERIFIED` decision, activation, physical-document authenticity or current validity. Absent/unconfirmed entries resolve to neutral unconfirmed-name/category wording. Edition is left empty when only the name/category is established; a similar cover is not evidence of an exact series. Registry data is not duplicated into immutable QuestionVersions, AssessmentVersions or stored results.

Source priority: Ukrainian legislation/competent authorities for Ukrainian names; the foreign issuing authority/official legislation for exact foreign designations; public PRADO and applicable ICAO material where appropriate. Ukrainian names follow [Law №5492-VI, articles 13 and 21–24](https://zakon.rada.gov.ua/laws/show/5492-17). [Law №3773-VI](https://zakon.rada.gov.ua/laws/show/3773-17) and the [official DMS compilation](https://dmsu.gov.ua/assets/files/doc/urist_2.pdf) distinguish a foreign passport document from identity documentation generally; [ICAO Doc 9303](https://www.icao.int/publications/doc-series/doc-9303) covers passports and other machine-readable travel documents, not one universal legal identity category. Per-document foreign authority/PRADO references remain in the registry. Controlled Ukrainian translations are explicitly identified, never represented as officially published Ukrainian national names.

`DocumentTerminologyPresentation`, constructor-injected by the sole application controller factory, is the common naming boundary for Learning, Catalogue/list/details, Admin catalogue media and `QuestionPresentationMapper`. Original names, translation status and sourced model context are readable metadata; authorities/citations/check dates are passive-view tooltips. Admin picker choices remain compact; detailed terminology has a separate wrapped metadata block, with scrolling rather than thumbnail-sized preview fallback.

Generated classification answers use source-bound national designations where established and controlled classification labels otherwise; these are not equivalent border-crossing rights. Ukrainian questions share the four distinct statutory document kinds for their issuer. Only the exact Ukrainian card ID opts into the educational short label “Внутрішній паспорт (ID-картка)”; its formal registry/disclosure name remains “Паспорт громадянина України”. Foreign identity-card choices use their verified controlled translations, never the Ukrainian educational alias. Unconfirmed identity-card terminology stays neutral.

### Professional generated-question terminology — Stage 14K.2B-2

The retained `FIND_ORDINARY_PASSPORT` strategy explicitly tests **PRADO type O**: “Оберіть паспорт типу O за класифікацією PRADO.” The shorthand A/O is explanatory metadata, never a substitute for a national document name. In the [official PRADO glossary](https://www.consilium.europa.eu/prado/en/prado-glossary/prado-glossary.pdf), A is the passport category and O is the ordinary-document type; these are not a universal legal designation, an ICAO code or Bahrain's national type B. Diplomatic/service passports do not satisfy this narrower target. Generator inputs, candidate/option selection, IDs and seeded random behavior are unchanged.

Stage 14K.2B-2.1 separates identification from classification. Where confirmed registry entries establish the issuer's distinct passport designation, `DOCUMENT_TYPE` asks for the document's name and displays that issuer's verified official names/controlled translations, with the exact Ukrainian educational alias retained. The correct subject's own designation is selected by exact identity; missing alternative national names are not invented. Where the passport designation needed to avoid an overlapping generic “паспорт” answer is absent, the question explicitly names PRADO and all four answers use classification labels instead. Passive category text is simply “Паспорт”; original names and national legal designations remain separate.

Learning explains A/O at its entry, before document selection, with an offline citation to the authoritative glossary. The explanation also remains in passport metadata tooltips, not the document-image viewport or a fabricated national name. This is not a new tracked prerequisite or a forced Learning visit: direct mode entry remains available, and classification questions themselves explicitly identify PRADO/type O rather than silently assuming a national legal name.

Legal review on 2026-10-29 used the effective texts of [Law №5492-VI](https://zakon.rada.gov.ua/laws/show/5492-17), articles 13 and 21–24, and [Law №1710-VI “Про прикордонний контроль”](https://zakon.rada.gov.ua/laws/show/1710-17), article 1 (both effective editions dated 2026-06-27). The [DMS public explanation](https://dmsu.gov.ua/faq/perevirka-stanu-oformlennya-dokumentiv/yak-pereviriti-zakordonnij-pasport-dlya-doroslogo.html) supports distinguishing the internal card/booklet from a foreign-travel passport; the user-approved card short label is educational, not a verbatim statutory title. [Cabinet Resolution №57 of 27 January 1995](https://zakon.rada.gov.ua/laws/show/57-95-%D0%BF), effective edition 2026-07-16, regulates Ukrainian citizens' border crossing: it is **not an order** and does not define foreign documents' official names.

Terminology QA matrix (question/answer identities and grading remain unchanged):

| Family / label | Before | After | Evidence / ambiguity / fixture impact |
| --- | --- | --- | --- |
| Image → issuer | Визначте державу або організацію, що видала зображений документ. | Визначте емітента документа. | Law №1710-VI art. 1 preserves state/authorized-organization semantics; same four issuer choices; neutral-rendering tests, no stem snapshot. |
| Issuer → image | Оберіть документ, виданий зазначеною державою або організацією. | Оберіть документ зазначеного емітента. | Same issuer identity and exactly one matching document; image-card native flow checks neutral accessibility markers. |
| Document kind / designation | Визначте категорію документа за його основним призначенням. | Визначте назву зображеного документа. / Визначте вид зображеного документа за класифікацією PRADO. | Evidence-backed issuer names where the distinction is established; explicit classification fallback otherwise. Same four answer IDs, unique key and neutral image metadata. |
| Ukrainian ID-card choice | Національний документ, що посвідчує особу | Внутрішній паспорт (ID-картка) | Approved educational alias (B); exact legal designation (A) remains in registry/feedback; exact-ID and real Ukrainian four-question feedback regression. |
| Foreign ID-card choices | Національний документ, що посвідчує особу | Посвідчення особи Німеччини / Національна картка посвідчення особи Франції | Issuer-specific controlled translations (C) of Personalausweis / Carte nationale d’identité, with registry authority links; legal-name/foreign-non-alias regressions. |
| Missing ID evidence | Національний документ, що посвідчує особу | Ідентифікаційна картка | Neutral classification, not a Ukrainian legal title, passport, or travel-right claim; unknown-issuer regression. |
| PRADO passport classification | Паспорт (A/O за PRADO) | Паспорт типу O (класифікація PRADO) | Used only as a classification choice/filter, not a national name or passive document category; D/S/identity alternatives remain distinct. |
| PRADO image-selection instruction | Оберіть паспорт A/O за PRADO. | Оберіть паспорт типу O за класифікацією PRADO. | Same one ordinary-type key and three non-ordinary distractors; source-neutral native image-card feedback regression. |
| Family UI labels | Категорія документа / Вибір паспорта за статусом | Вид документа / Паспорт за класифікацією PRADO | Does not claim individual validity/status; existing configuration/Examination native flows retain source and grading semantics. |

Exact statutory names (A), approved educational abbreviations (B), controlled translations (C), and unresolved classification conflicts (D) are separate. Irish Passport Card remains D/disabled; Australia quality hold, historical South Africa, Netherlands LAISSEZ-PASSER and other unapproved candidates remain disabled. Newly sourced BWA/VNM/MAR-service/ARG-diplomatic names are controlled translations, with original designations and PRADO specimen references preserved offline. Source/model matching is backed by the user's exact approval; no new authenticity, hidden-feature, issuance-period or individual-validity claim is inferred.

Admin-authored prompts/options remain literal. The built-in editor has no auto-generated legal-name templates; future question examples must follow this matrix and cite evidence, not reuse superseded negative/broad wording. Historical external evidence dossiers are not published question templates. Existing immutable/user-created content and managed-media references are never rewritten to apply these presentation labels.


Pre-answer image captions, inspection titles and accessibility metadata stay neutral. Classification answer choices may name verified document kinds without marking the key; additional per-document name/model disclosure is limited to coordinator-authorized Training feedback. Examination keeps no-feedback semantics. An unconditional source-independent question notice explains that educational images may depict historical models and do not prove individual validity, so it cannot identify a historical/correct option. Authored prompt/option text and managed-media references remain literal/opaque; names are not inferred from imported image bytes or retrofitted into published authoring history.

Historical status is orthogonal to document category: a documented model/first-issuance date is neither an expiry date nor proof that an individual document is valid/invalid today. The held [South African PRADO ZAF-AO-01001 model](https://www.consilium.europa.eu/prado/en/ZAF-AO-01001/index.html) has explicit historical context and unknown-individual-validity wording. Passive views and permitted feedback can now disclose that context safely. Activation still requires separate approval and all normal review/fingerprint/canonicality/runtime gates; this capability does not enable it.

The held Irish record is named [Passport Card by DFA](https://www.ireland.ie/en/dfa/passports/passport-card/). Its registry category/recommendation is `PASSPORT_CARD`, while its actual persisted `DocumentType.NATIONAL_ID` remains unchanged; an explicit localized conflict identifies the existing classification instead of silently reinterpreting it. It stays disabled. A separate correction proposal must first authorize an additive `DocumentType.PASSPORT_CARD` contract and specific metadata correction, audit exact identity/fingerprint/SQLite-check/consumer impact, and define preservation of previous review history before any newly fingerprinted review or later activation. Any required schema adjustment must be separately designed/approved; Stage 14K creates no migration and rewrites no manifest/review identities.


## Canonical manifest tooling

`ua.passporttrainer.manifest` є JDK-only tooling boundary між immutable source assets і майбутнім SQLite catalogue. `PassportManifestGenerator` читає source collection та versioned TSV corrections, створює deterministic normalized TSV catalogue і не записує нічого в source directory. `PassportManifestValidator` перевіряє stable IDs, source paths, enum/status contracts, references, duplicate relationships, ordering та quiz eligibility.

Generated catalogue нормалізовано за рівнями continent, entity, document та image. Exact duplicate files залишаються окремими records і посилаються на deterministic representative. `VERIFIED`, `AUTO_CLASSIFIED`, `NEEDS_REVIEW`, `EXCLUDED` є повним review-status contract; `quizEligible=true` дозволено лише для `VERIFIED` document/entity з відомим `DocumentType`.

Manifest і SQLite schema зберігають primary та alternate continent IDs через `entity_continents`. `Country` повертає primary `continentId`, а `CountryRepository.findByContinentId` шукає через усі membership rows, тому transcontinental entities з'являються в кожному відповідному canonical continent без дублювання domain identity.

## Human review and quiz activation

`data/passport-review/review-decisions.tsv` є єдиним authoritative джерелом human verification та quiz activation. Stage 5 manifest/metadata залишаються canonical classification sources і не переписуються review tooling. Runtime не читає review TSV: build-time importer валідує його проти exact manifest і materialize-ить effective state у read-only SQLite.

Review TSV має strict UTF-8/LF canonical representation, exact header і deterministic ordering за `(recordType, targetType, targetId)`. `REVIEW` підтримує лише `VERIFIED`, `NEEDS_REVIEW`, `EXCLUDED` для `ENTITY`, `DOCUMENT`, `IMAGE`; `QUIZ_ACTIVATION` підтримує лише `ENABLED`, `DISABLED` для `DOCUMENT`. Відсутній row завжди означає відсутність human approval/activation.

Entity, document та image review є незалежними. Document отримує effective `quiz_eligible=1` лише за explicit `ENABLED`, effective `VERIFIED` для entity/document/image, known `DocumentType` і canonical document/image duplicate identity. Enabled dependency не можна перевести з `VERIFIED` без попередньої explicit `DISABLED` mutation.

Per-target fingerprint schema version 1 використовує namespace `passport-trainer-review-target`, big-endian length-prefixed UTF-8 text, list counts, fixed-width integer/long та boolean encodings перед SHA-256. Entity fingerprint включає ID, canonical key, entity type, semantic display name, primary continent, sorted alternate memberships, sorted source names і manifest status. Document fingerprint включає ID, entity association, document type, title, variant, manifest status/eligibility та duplicate relationship. Image fingerprint включає ID, document ID, validated source path/filename, MIME/format, dimensions, size, content SHA-256, manifest status і duplicate relationship. Free-form notes виключено навмисно: їх редагування не змінює перевірену identity/content.

`PassportReviewTool` є editorial CLI, не JavaFX admin UI. Він list/inspect-ить canonical context, записує лише одну stable-ID mutation за операцію, повторно валідовує current source, перевіряє expected checksum, force-ить same-directory temporary file і вимагає atomic replacement. Bulk approval commands відсутні.

## Repository contracts

| Repository | Відповідальність |
|---|---|
| `ContinentRepository` | Упорядковане читання canonical continents. |
| `CountryRepository` | Читання entities, continent memberships і пошук за ID/ISO-кодом. |
| `PassportRepository` | Читання всіх документів entity, пов'язаних зображень і bounded projection канонічних quiz candidates. |
| `UserRepository` | Перевірка наявності users, пошук за ID/canonical username, DB-generated create, atomic create-if-empty для initial administrator та update локальних користувачів; delete відсутній. |
| `ResultRepository` | Збереження та читання екзаменаційних результатів. |
| `SettingsRepository` | Читання й збереження локальних налаштувань. |
| `QuestionRepository` | Create/update/read authored question aggregate identity й lifecycle; authorization не виконує. |
| `QuestionVersionRepository` | Append/read immutable authored question versions. |
| `QuestionBankRepository` | Atomic create question/version-1/options і atomic touch-question/append-next-version/options; authorization та lifecycle policy не виконує. |
| `MediaRepository` | Create/read immutable media facts, archive-state update і narrow pending-import compensation без filesystem або catalogue mutation. |
| `AssessmentRepository` | Atomic assessment aggregate/draft writes, ordered draft-question mutation, immutable publication, next-draft creation, archive, and deterministic definition/version history reads; authorization and publication policy remain in the service. |

Контракти повертають domain-моделі. SQL, назви таблиць, `ResultSet` і JDBC-винятки не просочуються в services або controllers.

`SQLiteContinentRepository`, `SQLiteCountryRepository` і `SQLitePassportRepository` розташовані в `repository.sqlite`, залежать від `DatabaseConnectionProvider`, використовують prepared statements і перетворюють `SQLException` на `RepositoryAccessException`. Вони не знають про TSV, source filesystem або JavaFX. Quiz-candidate statement виконує один bounded read із join лише потрібних entity/document/image/geography rows та вимагає `quiz_eligible=1`, три `VERIFIED` statuses, відомий `DocumentType` і відсутність document/image duplicate links.

`SQLiteResultRepository` працює лише з writable application DB, transactionally inserts canonical completed-result facts і deterministic reads за result/user ID. `UNIQUE(session_id)` плюс conflict comparison гарантують at-most-one result per session: identical retry повертає existing row, а different facts fail. Repository не залежить від passport catalogue.

`SQLiteUserRepository` працює лише з writable application DB. `UserAccountService` один раз canonicalize-ить login identity через Unicode NFKC, trim і `Locale.ROOT` lowercase, atomically створює лише одного initial `ADMIN`, створює ordinary accounts лише як `USER`, хешує password через Argon2id та виконує profile update/soft deactivation. Canonical username immutable і має database `UNIQUE`; display name non-unique/mutable.

`SQLiteQuestionRepository`, `SQLiteQuestionVersionRepository`, `SQLiteQuestionBankRepository`, `SQLiteMediaRepository` і `SQLiteAssessmentRepository` працюють лише з writable application DB та не виконують authorization. `SQLiteQuestionBankRepository` створює question, version 1 і весь ordered option set в одній transaction та так само atomically оновлює question timestamp і додає наступну immutable version; будь-яка помилка відкочує всі rows команди. Перед version insert atomic boundary повторно перевіряє, що optional media metadata існує й не archived, закриваючи race після service validation. `SQLiteMediaRepository` не змінює immutable reference/type/MIME/size/hash/dimensions/creator facts під час update; pending-import delete обмежено archived `UPLOADED_FILE` compensation. `SQLiteAssessmentRepository` atomically зберігає aggregate+draft, ordered draft mappings, publication snapshot+exact ordered mappings+aggregate transition, next draft і archive; published version/mapping rows не мають update/delete path. Усі reads reconstruct-ять validated domain values у deterministic order, nullable metadata зберігається без sentinel values, archive state є durable, а JDBC failures перетворюються на `RepositoryAccessException`.

## Database layer

`DatabaseConnectionProvider` є мінімальною межею отримання JDBC-з'єднання. `SQLiteConnectionProvider` формує `jdbc:sqlite:` URL із нормалізованого абсолютного `Path`, вмикає foreign keys для кожного connection і підтримує explicit read-only mode для runtime catalogue. Закривати connection зобов'язаний caller через try-with-resources.

`SQLiteMigrationRunner` застосовує ordered SQL resources, перевіряє name і SHA-256 уже застосованої migration та відмовляється від unknown/newer schema. V1 створює normalized canonical tables. V2 додає manifest/base provenance columns, strict `review_decisions`, review-source metadata та materialized effective state; V1 не змінено. Stable manifest IDs залишаються `TEXT PRIMARY KEY`; duplicate references — self foreign keys; exact source path — portable POSIX relative text.

`ApplicationDatabaseMigrationRunner` незалежно застосовує checksummed resources із `db/application-migration`, створює application schema при першому запуску та відмовляється від unknown/newer version або checksum mismatch без destructive migration. Application V1 створює `application_schema_migrations` і `examination_results`; V2 додає strict users та nullable result ownership; V3 додає strict `questions`, `question_versions`, `question_options`, `media_metadata` і `assessments` foundation tables; V4 додає nullable restrictive `question_versions.media_id` foreign key та index; V5 додає equivalent nullable restrictive `question_options.media_id` foreign key та index; V6 додає paired nullable positive `media_metadata.width_pixels`/`height_pixels`; V7 додає one-draft assessment authoring, immutable published-version headers і ordered restrictive QuestionVersion mappings. V003–V006 не змінено; migration transactions preserve existing data and roll back conflicting upgrades. Catalogue migrations і application migrations не змішуються.

`PassportCatalogueImporter` окремо валідовує `ManifestCatalogue`, читає canonical review source, перевіряє stable targets/fingerprints/activation до будь-якої database mutation, застосовує migrations і перебудовує catalogue у transaction. Manifest status/eligibility записуються в `manifest_review_status`/`manifest_quiz_eligible`; existing `review_status`/`quiz_eligible` містять effective materialized values. Decisions, review schema/count/checksum також копіюються у SQLite. Importer не сканує assets, не класифікує filenames і не змінює manifest/review source.

`PassportCatalogueValidator` reconstruct-ить base review inputs із SQLite, повторно обчислює fingerprints/materialization, звіряє effective statuses/eligibility та review-source checksum і лише після цього допускає runtime. `PassportCatalogueFingerprint` включає V2 provenance, decisions і effective data, тому determinism не залежить від SQLite page layout.

Reference catalogue генерується під час build/release та встановлюється як strictly read-only application data. Versioned development artifact знаходиться в `data/passport-catalogue/passport-catalogue.sqlite`; його можна перевизначити через `passporttrainer.catalogue.path`. Окрема writable application DB створюється `ApplicationDatabaseContext` за `passporttrainer.application.database.path`; default — `%LOCALAPPDATA%\PassportTrainer\passport-trainer.sqlite` на Windows і XDG user-data `passport-trainer/passport-trainer.sqlite` на Linux. Managed media root окремо конфігурується через `passporttrainer.application.media.root`, default-ить у sibling `media`, і не може overlap-ити `passporttrainer.assets.root`.

Catalogue CLI після compilation:

```bash
java -cp <runtime-classpath> ua.passporttrainer.catalogue.PassportCatalogueTool \
  rebuild data/passport-manifest data/passport-review/review-decisions.tsv \
  <output>/passport-catalogue.sqlite
java -cp <runtime-classpath> ua.passporttrainer.catalogue.PassportCatalogueTool \
  validate <output>/passport-catalogue.sqlite
```

Review CLI:

```bash
java -cp <runtime-classpath> ua.passporttrainer.catalogue.PassportReviewTool \
  validate data/passport-manifest data/passport-review/review-decisions.tsv
```

## Passport image location

SQLite зберігає тільки canonical POSIX-style `source_relative_path`. `PassportImageLocator` є межею між presentation і deployment layout; `FileSystemPassportImageLocator`:

- отримує один configured read-only root (`passporttrainer.assets.root`; development default — `Зразки паспортних документів`);
- відхиляє absolute, Windows-drive, backslash, empty-component і traversal paths;
- resolve-ить real paths і забороняє symlink escape за межі root;
- перевіряє regular/readable file та повертає `URI`.

Controller не будує filesystem paths і не сканує source collection. Stage 7 не копіює та не змінює passport assets. Майбутній Windows package мусить розмістити read-only catalogue й image tree зі збереженою relative-path structure та передати їх locations через deployment configuration; конкретний installer layout у Stage 7 не визначений.

### ADMIN catalogue-media selection — Stage 14J.1

`AdminCatalogueMediaService` поєднує existing read-only `CountryService`/`PassportService`, canonical `GeographyRegistry` та `PassportImageLocator` із authoritative `AdminMediaService` access/import boundary. Picker приймає тільки exact catalogue document/image identities; paths, filenames, hashes та enum names не є UI labels. Catalogue presentation mapper використовує shared source-backed terminology registry та neutral unconfirmed fallback; unreviewed status і naming/classification conflicts показуються явно, eligibility джерела не змінюється.

Preview і cancel нічого не persist-ять. Confirm resolve-ить canonical source та запускає той самий staged decoded PNG/JPEG/size/dimension/SHA pipeline, із перевіркою registered catalogue fingerprint до metadata persistence. Результат — immutable managed copy та normal `UPLOADED_FILE` media identity; QuestionVersion/QuestionOption не зберігають source absolute paths. Runtime authored media залежить від retained managed copy, не від lifetime catalogue assets. PC import, compensation, duplicates, archive/history та immutable next-version semantics збережено; schema лишається V009.

`CatalogueMediaPickerController` використовує тільки services/presentation та existing `NavigationService`/sole controller factory. Native filters і virtual cells завантажують bounded background thumbnails; лише selected image має великий preview. Recycle/detach скасовують pending loads і від’єднують listeners. Confirm повертає imported metadata до збереженого editor context; cancel зберігає unsaved editor state без link mutation.

## Services

| Сервіс | Залежності | Межа відповідальності |
|---|---|---|
| `ContinentService` | `ContinentRepository` | Канонічний список континентів. |
| `CountryService` | `CountryRepository` | Каталог entities, continent membership і lookup. |
| `PassportService` | `PassportRepository` | Усі документи entity та їх зображення. |
| `LearningService` | `PassportRepository` | Full registered image projections через `findLearningImages()`, без deduplication чи eligibility filtering; окремі quiz-only `findEligible*` summaries зберігають `QuizCandidate.usable()` і canonical-document semantics для Training/availability. |
| `TrainingConfigurationFactory` | немає infrastructure dependencies | Перетворення прийнятих Training controls на immutable `QuizSessionConfiguration` з fixed option count 4 без дублювання generation rules. |
| `ExaminationConfigurationFactory` | немає infrastructure dependencies | Створює fixed generated Examination configuration: 10 questions, 4 options, all four types, global scope. |
| `QuestionSetProvider` / generated/authored/hybrid/routing implementations | Existing generator або read-only publication/media boundaries | Explicit source request → validated ordered questions and descriptor; Hybrid reuses component providers, never owns lifecycle or falls back. |
| `QuizSessionLifecycleService` | `Clock` | Stable answer identity/correctness, duplicate/post-completion guards, full-answer normal completion та окремий typed Examination timeout без зміни `QuizSession`. |
| `QuizSessionCoordinator` | Provider, lifecycle/Clock, identity/seed suppliers | Immutable request/descriptor/owner snapshot; одна deadline; synchronized answer/expiry/completion; CREATED → ACTIVE → COMPLETED, feedback, restart and abandonment. |
| `ExamResultService` | `ResultRepository` | Sole typed normal/timeout Examination summary writer; source/provenance лише з retained descriptor; unanswered questions входять у total як incorrect; anonymous `0L` → SQL NULL, schema unchanged. |
| `QuizGenerationService` | `PassportRepository`, `Clock`, injectable seeded `RandomGenerator` factory | Незмінні eligibility/scope/question/distractor/randomization/uniqueness rules; один algorithm path повертає questions для generated provider або full session для direct Stage 9 callers. |
| `AuthenticationService` | `UserRepository`, `PasswordHasher`, `Clock` | Canonical username lookup, generic failure for unknown/wrong/inactive credentials, Argon2id verification та transparent rehash-on-login; повертає password-free principal. |
| `UserAccountService` | `UserRepository`, `PasswordHasher`, `Clock` | First-run detection, atomic initial `ADMIN`, ordinary `USER`, password-confirmation/account validation, canonical username ownership, DB-generated create, mutable display name та soft deactivation. |
| `AccountSessionService` | `UserAccountService`, `AuthenticationService`, `CurrentUserSession` | UI-safe orchestration first-run/registration/login/anonymous/logout/switch; повертає або зберігає лише password-free principals. |
| `AuthorizationService` | `CurrentUserSession`, `UserRepository` | Повторно вимагає authenticated persisted-active account для personal-data reads і додатково роль `ADMIN` для privileged commands; controller/repository authorization відсутня. |
| `AdminQuestionService` | `AuthorizationService`, question/version/atomic Question Bank/media repositories, `QuestionValidationService`, `Clock`, ID supplier | Require-ить persisted-active `ADMIN` перед кожним read/mutation; atomically створює `DRAFT` з version 1/options, activate/archive-ить, append-ить immutable next versions для DRAFT/ACTIVE, перевіряє media availability і читає/list-ить authored data; actor ID надходить лише з principal. |
| `AdminAssessmentService` | `AuthorizationService`, assessment/question/version/media repositories, `ManagedMediaResolver`, `Clock`, ID supplier | Require-ить persisted-active `ADMIN` перед кожним operation; створює й редагує drafts, керує exact ordered QuestionVersion selection/policies, preflight-ить ACTIVE questions і managed media, atomically publish-ить immutable snapshots, створює next draft, читає history та terminal archive-ить aggregate; actor ID надходить лише з principal. |
| `AdminMediaService` | `AuthorizationService`, `MediaRepository`, `ManagedMediaStorage`, `ManagedMediaResolver`, `Clock`, ID supplier | Require-ить persisted-active `ADMIN`; імпортує validated managed images під generated ID/path, координує staged file/archived-pending metadata/finalization/activation compensation, read/list/archive-ить metadata та resolve-ить existing managed image з explicit `TRUST_IMMUTABLE_STORAGE` policy для normal Admin preview; controller не визначає final path, media ID або checksum policy. |
| `StatisticsService` | `ResultRepository` | Виконує один bounded `findByUserId` read, повертає newest-first history і в пам'яті обчислює count/average/best/answered/correct без aggregate persistence. |
| `CurrentUserResultsService` | `CurrentUserSession`, `AuthorizationService`, `StatisticsService` | Current-account facade: anonymous повертає explicit empty optional без user-ID query, active account отримує лише власний snapshot, inactive account відхиляється до result read. |
| `PublishedAssessmentQueryService` | Assessment and QuestionVersion repository contracts | Latest launchable publication, exact historical lookup and ordered immutable question references; no authoring/role checks or mutations. |
| `SettingsService` | `SettingsRepository` | Читання/збереження параметрів без знання способу зберігання. |

`Clock` передається в lifecycle/generation/account/authentication/Admin services, щоб час детерміновано контролювався в тестах. `ApplicationDatabaseContext` owns one JavaFX-independent in-memory `CurrentUserSession`, concrete writable Admin repositories, managed-media storage/resolver і authorization-aware Admin services. Stage 14C.2B передає `AdminQuestionService`/`AdminMediaService` через explicit optional `AdminQuestionBankUiDependencies`; Stage 14D окремо передає лише `AdminAssessmentService` і confirmation boundary через `AdminAssessmentUiDependencies`. Controllers не отримують repositories, JDBC, `ManagedMediaStorage` або `ManagedMediaResolver`. `AuthenticatedUser` містить лише ID/username/display name/role, без password hash. `AccountSessionService` координує existing account/authentication/session boundaries, а `CurrentUserResultsService` — authorized current-account history/statistics без repository access із JavaFX controllers.

Stage 14C.1 реалізує Question Bank business workflows: кожна public privileged operation викликає `AuthorizationService.requireAdmin()` до validation або protected repository read/mutation і бере creator ID з поверненого password-free principal. Repositories залишаються role-agnostic. `QuestionValidationService` є pure JavaFX-independent межею для supported type, prompt/optional text, unique ordered options, exactly-one-correct, initial/contiguous version consistency та lifecycle transitions.

Lifecycle є explicit і не має hard delete: новий question завжди `DRAFT`; `DRAFT` може отримувати versions, перейти в `ACTIVE` або `ARCHIVED`; `ACTIVE` може отримувати нові immutable versions або перейти в `ARCHIVED`; `ARCHIVED` terminal, не versionable і не restorable. Жодний update не змінює existing `QuestionVersion` або її options.

Assessment lifecycle також не має hard delete: aggregate починає у `DRAFT`; publication atomically зберігає immutable numbered snapshot та переводить aggregate у `PUBLISHED`; edit-after-publication створює новий retained draft для наступного version number, не змінюючи history; `DRAFT` або `PUBLISHED` може перейти в terminal `ARCHIVED`. Нова publication дозволяє лише unique exact versions ACTIVE questions і перевіряє referenced managed media, тоді як historical snapshots залишаються readable після подальшого question/media/assessment archive.

`QuestionVersion.mediaId` і `QuestionOption.mediaId` є optional provider-neutral links. Нова version та її options можуть посилатися лише на existing non-archived `MediaMetadata`; archive metadata не переписує й не invalidates historical references.

Stage 14C.2A додає JavaFX-independent `ManagedMediaStorage` для decoded PNG/JPEG (maximum 10 MiB, width/height ≤8192, total pixels ≤16,000,000), MIME із decoder format, positive dimensions і SHA-256 exact staged bytes. Source extension не є trust boundary. Generated portable references мають `objects/<prefix>/<SHA-256(mediaId)>.<ext>` і ніколи не містять external source path; finalization використовує same-filesystem atomic move без overwrite. Import спочатку створює archived pending metadata, після file finalization активує row, а DB/file failures компенсують staged/final files і pending row; cleanup failure додається до surfaced failure. Successful metadata/file facts immutable; identical uploads навмисно створюють distinct IDs/files з однаковим content hash; archive не видаляє file, permanent delete workflow відсутній.

`ManagedMediaResolver` приймає лише `UPLOADED_FILE`, повторно перевіряє portable relative path, normalized і real-path containment, regular/readable existence та повертає typed `INVALID_METADATA`/`INVALID_REFERENCE`/`MISSING_FILE`/`CHECKSUM_MISMATCH`. Caller явно обирає `TRUST_IMMUTABLE_STORAGE` для normal presentation або `VERIFY_SHA256` для integrity boundary; UI render не rehash-ить автоматично. `PassportImageLocator` і read-only catalogue media залишаються окремими contracts.

Stage 14F.2 `AuthoredQuestionSetProvider` читає exact immutable publication через `PublishedAssessmentQueryService`, preflight-ить усі QuestionVersions/media і створює transient authored `QuizQuestion`. Aggregate ARCHIVED блокує new launch; non-ARCHIVED aggregate із publication лишається launchable навіть під час editing next draft. New launch використовує latest publication; historical exact lookup допускає older/archived snapshots. Подальший archive source Question або media не invalidates published references. Admin publication лишається ACTIVE/non-archived-media boundary.

Managed runtime media resolve-иться з `VERIFY_SHA256` один раз на media identity у provision-local cache; catalogue references проходять лише `PassportImageLocator`, без copying. Presentation отримує resolved local URI без rehash на render. Typed failures розрізняють missing metadata/file, containment, checksum, invalid metadata/catalogue reference і unsupported source. Existing Admin publication поки відхиляє catalogue media без catalogue selection boundary; runtime resolution не додає такого authoring workflow.

Authored FIXED зберігає persisted question order. SEEDED_RANDOM shuffle копії використовує `AuthoredOrdering.QUESTIONS = 0x415554485F515354`; option shuffle — `OPTIONS = 0x415554485F4F5054` та persistent QuestionVersion identity. Seed derivation: UTF-8 FNV-1a (`0xcbf29ce484222325`, prime `0x100000001b3`) XOR root/namespace, потім SplitMix64 finalizer (`0xbf58476d1ce4e5b9`, `0x94d049bb133111eb`, shifts 30/27/31). Fisher–Yates використовує `SplittableRandom`. Final numeric question IDs — 1..N; descriptor maps them to persistent versions. Generated seed/algorithm path не змінюється.


V008 додає paired nullable `generated_question_count` / `generation_policy_id` до draft/version headers. Обидва NULL означають AUTHORED; додатний count і підтримуваний `GLOBAL_V1` разом з ≥1 authored reference означають HYBRID. Старий `question_count` залишається authored count; `totalQuestionCount()` включає component. SQL trigger забороняє update published component (також retroactive enable на старій publication) і delete Hybrid publication; repository publication atomically snapshots component разом з references/policies. Migration runner виконує full SQL script через pinned SQLite JDBC всередині наявної transaction, не розділяючи trigger body за semicolon.

`GLOBAL_V1` фіксує global scopes, чотири original generated types і чотири options. `GeneratedComponentPreflight` у production отримує справжній generated provider з read-only catalogue context; data-only application contexts відхиляють Hybrid publication, а не пропускають перевірку. Count/policy/domain або insufficient pool failure не створює publication. Authored-only та standalone generated execution не отримують зайвих component rows.

`HybridAssessmentExecutionDefinition(assessmentId, versionId)` не містить controller-supplied generator internals. Hybrid provider resolves exact launchable publication, projects authored component у persisted order через existing authored provider та генерує component через existing generated provider. Authored checkbox керує authored option shuffle; generated options зберігають existing `GLOBAL_V1` generator behavior.

Child seed = SplitMix64(root XOR UTF-8 FNV-1a(published version ID) XOR namespace), з namespace `AUTHORED=0x4859425F41555448`, `GENERATED=0x4859425F47454E45`, `COMPOSITION=0x4859425F434F4D50`. FIXED canonical order — authored, потім generated; SEEDED_RANDOM shuffle combined copy використовує composition child seed. Final IDs обчислюються як 1..N після ordering. HYBRID descriptor maps тільки authored final IDs → QuestionVersion; відсутність mapping для відомого generated runtime question означає generated origin, і QuestionSet перевіряє повний type/origin partition.

Reproducibility вимагає тієї самої publication/root seed/read-only candidate pool; policy version не freeze-ить catalogue records. Current pool перевіряється при publication і кожному runtime start. Missing authored snapshot/media, checksum, archived/stale assessment, invalid component/policy або insufficient generated pool блокують увесь start до створення session, без fallback чи reduced count. Generated questions/mapping не persist-яться. HYBRID використовує існуючі coordinator-owned deadline, timeout, inclusive threshold, ownership і descriptor-driven result writer без source-specific scoring.

### Advanced authored profiles — Stage 14K.2C-A

`AdvancedAssessmentProfile` — runtime compatibility policy, не новий `QuizMode`, `AssessmentSource` або persisted difficulty tag. TRAINING_20 вимагає exact 20-question AUTHORED publication без duration; EXAMINATION_30 — exact 30 questions і 1800 seconds. Кожна pinned QuestionVersion має рівно чотири options та один correct key. Профіль не сертифікує складність, джерела чи педагогічну незалежність: це окремий ADMIN content-review/publication gate. Живі advanced forms не створюються цим етапом.

`AuthoredAssessmentSelectionService` використовує existing publication query і read-only `QuizSessionCoordinator.preflight`, що provision-ить через ті самі providers без session/lifecycle/deadline mutation та без споживання owner/session-ID/seed suppliers. Список Training містить лише runnable untimed AUTHORED forms; advanced lists додатково перевіряють count/duration/options. Existing standard Examination selection зберігає AUTHORED/HYBRID semantics. Actual start знову resolves exact latest publication та всі required versions/media; missing/stale/archived/incompatible content не замінюється іншим джерелом або WORLD.

`ScopedPublishedAssessmentExecutionDefinition` зв'язує exact assessment/version, selected geographic context і optional advanced profile. Континент вимагає exact immutable publication scope; WORLD context може обрати continental publication, descriptor зберігає її actual scope, а navigation — originating return scope. Builder публікує explicit reviewed membership та existing policies; SEEDED_RANDOM переставляє лише questions/options, не обирає інший subset. Різні форми публікуються окремо.

Transient `QuizContent.AuthoredPrompt.explanation` береться лише з pinned QuestionVersion і лише для TRAINING. Звичайний answer-safe presentation її не містить; mapper віддає текст тільки через authorized post-answer feedback path. EXAMINATION prompt має empty explanation навіть до presentation. Text, prompt-image та option-image content проходять ті самі shared components. Training лишається in-memory/non-persistent; Examination використовує existing deadline, idempotent summary writer, ownership/provenance та result schema. Standard generated 5/10, V009 і protected catalogue/terminology data не змінюються.

### Geographic foundations — Stage 14H

`GeographicScope` — sealed WORLD singleton або immutable CONTINENT(`ContinentCode`), без nullable continent усередині WORLD. Codes: EUROPE, ASIA, AFRICA, NORTH_AMERICA, SOUTH_AMERICA, OCEANIA. Antarctic M49 area зберігається у registry, але не має selectable continent code.

`GeographyRegistry` — packaged read-only [UN M49](https://unstats.un.org/unsd/methodology/m49/overview/) snapshot `UN_M49_2026_10_10_V1`, source/verification metadata та SHA-256-checked resources. Explicit stable catalogue entity-ID crosswalk має review status MAPPED/WORLD_ONLY/UNRESOLVED; automatic ISO join, folder/image inference та protected catalogue writes відсутні. North America об'єднує Northern America, Central America і Caribbean; South America — M49 South America; Oceania — усі чотири M49 subregions. Transcontinental states мають одну M49 assignment (Russia — Europe; Cyprus/Türkiye/Kazakhstan — Asia); territories — власну. Organizational issuers без M49 membership є WORLD-only. Unresolved eligible issuer блокує continental provisioning, а не silently excludes uncertain geography.

V009 додає `geographic_scope_kind`, `continent_code`, `scope_policy` до assessment drafts/versions та `applicability_kind`, `continent_code` до QuestionVersions. Restrictive paired checks вимагають NULL continent для WORLD/non-continental applicability і valid non-NULL code для CONTINENT. Старі assessments отримують WORLD + `LEGACY_WORLD_V1`, старі versions — UNCLASSIFIED; жодної semantic backfill/inference. Published scope та version applicability захищені immutable SQL triggers. V001–V008/result schema не змінюються.

`QuestionApplicability` compatibility: WORLD accepts UNCLASSIFIED, GLOBAL_NEUTRAL, WORLD_ONLY та будь-який CONTINENT; CONTINENT(X) accepts лише GLOBAL_NEUTRAL або CONTINENT(X). ADMIN явно задає applicability; зміна створює нову QuestionVersion. Builder scope edit зберігає membership, показує incompatible prompts і re-filters ACTIVE picker; publication повторно перевіряє exact references через Admin service. Next draft inherits publication scope; history не переписується.

`GLOBAL_V1` не перевизначено: recipe/global configuration лишається existing generator input. Окремий outer wrapper `M49_SCOPE_V1` однозначно зв'язаний із pinned registry revision у `GeographicScopePolicy`. Generated request carries scope/policy; registry filtering передує existing filter intersection, sorting/deduplication, correct selection і distractors. WORLD повертає original pool/order без додаткового geography filtering. Потрібні count/option semantics не послаблюються; insufficient/unresolved pools дають typed failure без fallback. Revision/pool/seed визначають continental reproducibility.

AUTHORED/HYBRID descriptor retains immutable publication scope; generated descriptor retains requested scope. Authored runtime повторно перевіряє exact version applicability, Hybrid delegates generated component з тим самим scope/policy, і failure будь-якого component блокує весь start. `PublishedAssessmentQueryService` WORLD context повертає всі launchable versions зі scope metadata; CONTINENT context — лише exact matching publication scope. Membership не reinterpret-иться й не фільтрується динамічно.

`LearningService` має scoped read entries; `TrainingConfigurationFactory` має scoped execution configuration з country refinement тільки всередині outer continent. JavaFX-independent `ScopeAvailabilityService` надає eligible issuer/document counts та generated availability через справжнє provisioning для стандартної конфігурації; counts не є capacity promise, actual start завжди preflight-иться. Service не створює sessions/JavaFX nodes/navigation. Stage 14I підключить ці boundaries до map; scope persistence у Results, terminology registry і serialized enum rename не входять до Stage 14H.

### Map-centric application entry — Stage 14I

`START` після login/bootstrap/anonymous entry показує existing `WorldMapPane` як primary surface. Initial scope — explicit WORLD. Native localized toggle selector і map activation викликають один `StartController.selectScope`; hover/focus не змінює scope. Region→scope associations кешуються з canonical linked entity IDs через `GeographyRegistry`, а не SVG position чи legacy map group. Antarctica/unlinked regions не створюють training scope. Secondary country/catalogue map зберігає незалежну country interaction.

`ScopeAvailabilityService` constructor-injects `LearningService`, registry, generated provider, publication query, Training factory та `AuthoredAssessmentSelectionService`. `learningImageCount` рахує всі registered images у scope, окремо від eligible issuer/document counts і launchable publication counts. Learning availability залежить тільки від image inventory; Training available, якщо працює standard generated preflight або існує fully preflighted untimed AUTHORED publication. Counts не є capacity promise. START оновлює availability при scene attachment/return та explicit refresh. Query failure — localized unknown state плюс diagnostic logging, без invented zero counts; map loading/render failure — non-fatal localized warning зі збереженим native selector.

Selected/return scope — controller-owned immutable values, передані existing `NavigationService` initializers до Learning/Training/Examination/question/result controllers. History Back зберігає original root/context; result map return робить scoped `resetTo(START)`. Current execution scope показується з retained descriptor, а не з return context: WORLD entry може запустити EUROPE publication і повернутися до WORLD без reinterpretation snapshot. Таймер, abandonment, ownership/provenance і shared QuizSession lifecycle залишаються authoritative runtime boundaries.

Compact secondary navigation містить Catalogue, My Results, account/session actions та Admin tools; Admin visibility не заміняє service/factory authorization. Primary map і scope side panels використовують resizable layout/scroll containers; shared responsive learner presentation реалізовано у Stage 14J, Stage 14K володіє terminology. Schema лишається V009.

### Responsive learner presentation — Stage 14J

`ResponsivePresentation` є JavaFX presentation helper, не domain/runtime policy. Root-owned bounded font roles централізують min/preferred/max typography; quantized container scale і shared per-role Font bindings не створюють font object на кожен pixel resize. CSS визначає semantic appearance, focus/selection та logical touch targets, а не business state.

`QuestionController` вибирає layout за content shape, не GENERATED/AUTHORED/HYBRID source: image prompt + text answers переходить між двома колонками і vertical stack; image/mixed options використовують один selectable GridPane із двома колонками на wide viewport та однією на narrow viewport. Card/header budgets, wrapping і ScrollPane fallback зберігають документи readable та footer actions reachable. Learning використовує ті самі typography/document bindings.

Primary та option ImageViews мають `preserveRatio=true`, width/height bindings до padded viewport і upper bounds 1100×850 logical units; важливий вміст не crop-иться. `ImageInspection` відкриває neutral owned nonblocking window із тим самим loaded image, keyboard Escape/Close та cleanup при source detach/replacement. Viewer не знає correct answer, coordinator, session або clock; deadline продовжує діяти і timeout navigation закриває detached inspection.

Application Stage стартує maximized, resizable, не forced fullscreen. Layout/font/grid updates не створюють session чи нові answer identities, не скидають selection/deadline і не пишуть results. Disclosure, completion, ownership/provenance і timeout залишаються existing service/coordinator boundaries; migrations та protected data незмінні.

### Runtime question/session invariants
`QuizQuestion` вимагає щонайменше два options з унікальними stable IDs, рівно одну correct option та type-specific shape. `QuizSession` зберігає незмінні question/answer invariants. Normal lifecycle completion вимагає всіх відповідей; лише typed `QuizSessionCompletion` із reason `TIMED_OUT` дозволяє incomplete Examination summary. `ExamResult` зберігає canonical IDs, nullable user, descriptor-derived source/provenance, timestamps і correct/total counts; incorrect count, percentage та duration обчислюються. `AUTHORED`/`HYBRID` results вимагають immutable assessment ID/version.

Для `EXAMINATION` coordinator повертає `QuizAnswerSubmissionResult.Accepted` без correctness/correct option і не показує score до `COMPLETED`; для `TRAINING` повертається authoritative `Feedback` і доступний active score. Duplicate/post-completion answers та early normal completion відхиляються; timeout не послаблює normal completion rules.

Stage 14F.3 використовує deadline `startedAt + immutable duration` лише для timed Examination та той самий lifecycle `Clock`. Boundary — `now < deadline`: на deadline відповідь уже не приймається. Synchronized coordinator завершує incomplete attempt один раз із `completedAt = deadline`, зберігає submitted answers та рахує unanswered як incorrect. Якщо останню відповідь прийнято до deadline, normal completion перемагає delayed poll/Finish і має timestamp цієї відповіді. `pollCompletion()`/`complete()` повертають retained completion; SQLite writer зберігає idempotency. Expired abandonment не викидає pending result.

Published duration/title/version/threshold походять із retained descriptor, а не повторного читання mutable authoring state. JavaFX Timeline тільки викликає coordinator polling та показує non-negative remaining time; view replacement не змінює deadline, detached view зупиняє polling. Timeout reason і pass/fail — transient presentation state, не нові DB columns.

Pass rule — exact inclusive `correct * 100 >= threshold * total` без rounded percentage. Threshold 0–100 включно; absent threshold не дає judgment. Authored result показує title/version, percentage до двох знаків, threshold/outcome і timeout indication; generated result зберігає попередній display та untimed policy.

Existing Examination confirmation пропонує generated або published source через `PublishedAssessmentQueryService`. Selection утримує exact assessment/version; stale/archive/missing/checksum/query failures локалізовані без fallback/substitution. New draft не приховує retained publication; після start immutable questions/policies/owner не залежать від наступних authoring changes. Anonymous, USER та ADMIN виконують однаково; anonymous owner — SQL NULL. Result controller утримує completion/descriptor для save retry й не формує `AssessmentSource`.

## Quiz generation

Generation не використовує JavaFX, FXML, localized prompts або concrete SQLite API. `QuizGenerationService` один раз читає `QuizCandidate` records через `PassportRepository`, повторно перевіряє eligibility/status/type/canonical identity, застосовує canonical continent-membership, entity та document-type scopes, сортує candidates за stable IDs і прибирає повтори за canonical document та exact image SHA-256.

Підтримуються рівно чотири `QuizQuestionType`:

- `PASSPORT_TO_COUNTRY`: document subject, country options; distinct entities того самого canonical continent мають пріоритет, а global pool є fallback;
- `COUNTRY_TO_PASSPORT`: country subject, document options від distinct entities; документи того самого type мають пріоритет;
- `DOCUMENT_TYPE`: document subject і options лише з чотирьох відомих `DocumentType`, без `UNKNOWN`;
- `FIND_ORDINARY_PASSPORT`: ordinary-type subject marker та document options із рівно одним `ORDINARY_PASSPORT`.

Один Fisher–Yates path перемішує blueprint order, distractor pools і final options через той самий seeded random source. У сесії не повторюються semantic question key, canonical correct document або correct image SHA-256. Distractor IDs у межах питання унікальні; document options походять із уже deduplicated candidate pool.

Generation є all-or-nothing. Некоректний request повертає `INVALID_REQUEST`; недостатній eligible pool — `INSUFFICIENT_ELIGIBLE_DATA`; неможливий semantic distractor set — `INSUFFICIENT_DISTRACTORS` із question type, requested count і observed pool size. Partial session, fallback на unverified records і synthetic production content заборонені. Історично Stage 9 production catalogue мав нуль eligible records і чисто повертав structured insufficiency failure. Після explicit Stage 10 review/activation поточний production pool містить 12 eligible documents для 4 verified entities; усі чотири strategies пройшли Stage 10B production smoke.

**Learning provides full registered catalogue image access independently of scored quiz eligibility.** Stage 14K.1 replaces the original eligible-only passive selection with `PassportRepository.findLearningImages()` → immutable JDK-only `LearningImage` → `LearningService.findImages(scope)` / `findEntities(scope)` / `findDocuments(entityId, scope)`. The all-image SQL joins images/documents/entities once without eligibility, geography or canonicality filters. WORLD retains every registered image ID, including disabled/unreviewed records and exact copies; copies carry canonical image/document IDs and are not independently verified models. Continental Learning intersects issuer IDs with pinned `GeographyRegistry.entityIds(code)`; absent/unresolved/WORLD_ONLY geography remains explicitly WORLD-only, without guessed membership. Quiz SQL, `QuizCandidate.usable()`, generation, publication and stored classifications are unchanged.

`LearningCataloguePresentation` derives localized effective review/activation/copy indicators, preliminary source-variant wording and neutral geography labels. It reuses `DocumentTerminologyPresentation` with canonical equivalent identity for exact copies; only registry evidence supplies names/history/classification-conflict facts. Unknown categories/names stay neutral. Missing/unreadable images remain selectable and counted, with explicit retry.

The existing issuer/browser FXML flow adds issuer/image filters, total/filtered image counts, a virtualized gallery, variant selection, large ratio-preserving presentation and inspection, Previous/Next and retained scope return. View-owned `LearningImageLoader` performs locator/file/decode work off the FX thread: two thumbnail workers (queue 24, decode at most 144×108), one selected-image worker (queue 1, at most 1600×1200), no shared full-resolution cache. Measurement/offscreen cells do not start previews. Selection/filter changes cancel stale work; scene/window lifecycle releases decoded images and cancels queued/running work before retained navigation metadata is restored. The separate quiz-only `findEligible*` paths continue serving Training refinement/eligible counts; they never consume full Learning inventory.

Generated Training presentation відокремлена від JavaFX через `QuestionPresentationMapper`, `QuestionPresentation`, typed subject/option projections і `QuestionLayoutKind`. Stable option IDs залишаються internal control identity; `correctAnswerId` не входить до presentation contract. Image-card options мають лише нейтральні labels, а localized document-type names створюються mapper-ом. Generated image loading проходить тільки через `PassportImageLocator`; помилка блокує submission.

Shared presentation не містить `correctAnswerId` або explanation до submission. `AUTHORED_FLEXIBLE` підтримує text prompt та independently optional prompt/option image URIs, не показує persistence IDs/paths і scroll-иться лише для authored content. Generated layouts лишаються незмінними. Stage 14F.3 виконує duration/pass policies у coordinator та pure result model, не в controllers.

## Типовий потік виклику

Приклад відкриття паспортів entity:

```text
Catalogue View ── selected continentId/entityId ──► CatalogueController
       │                                                   │
       │                                                   ├──► ContinentService
       │                                                   └──► CountryService
       │
World Map View ── explicit mapRegionId/entityId ──► WorldMapController
       │                                                   │
       │                                                   └──► WorldMapCatalogue
       │                                                           │
       │                                                           └──► CountryService
       ▼
NavigationService ──► Passport List View
                           │ selected documentId
                           ▼
                    PassportListController ──► PassportService ──► PassportRepository
                           │
                           └──► NavigationService ──► PassportDetailsController
                                                              │
                                                              ├──► PassportService
                                                              └──► PassportImageLocator
```

Після отримання даних controllers лише перетворюють результат на view state. Вони не кешують глобальний стан програми, не застосовують quiz eligibility і не беруть на себе відповідальність інших screens.

## Створення залежностей

Runtime composition:

1. `ApplicationLocations` нормалізує configured catalogue/image/application-DB/managed-media locations, derives platform per-user writable defaults і відхиляє overlap managed media з passport assets, application DB усередині assets або alias application DB на read-only catalogue (включно з existing symbolic/hard links);
2. `CatalogueApplicationContext.openReadOnly` перевіряє read-only catalogue version/integrity та створює catalogue/Learning/generation services;
3. `ApplicationDatabaseContext.open` створює writable application DB/media root, застосовує migrations through V009 та composes services/repositories із явно injected real generated-pool preflight;
4. `PassportTrainerApplication` повторно використовує ті самі generated/authored providers у Hybrid provider і explicit routing;
5. `PassportTrainerApplication` створює image locator, lifecycle service, application-scoped coordinator, `AdminQuestionBankUiDependencies`, `AdminAssessmentUiDependencies` і controller factory, потім обирає first-run setup для empty user store або login;
6. composition root routes explicit source definitions to generated/authored/hybrid providers and injects coordinator-owned identity/seed; component providers reuse existing construction, while coordinator alone creates one session;
7. factory окремо валідовує map resources, constructor-injects account/session/result/Admin services та presentation mappers у supported controllers, а `NavigationService` передає factory кожному `FXMLLoader`;
8. first-run, login, registration, START, My Results, Question Bank/editor, Assessment Builder/version view, logout/switch та всі mode transitions використовують лише `NavigationService`; controllers не створюють concrete persistence.

Configuration/location validation, application DB open/migration, catalogue validation або mandatory geography/terminology initialization failure creates a fail-closed unavailable factory: START remains loadable and disables catalogue, map, mode, account-dependent, Question Bank та Assessment Builder actions. Unavailable composition does not initialize failed registry-dependent services/mappers again; it shows a localized generic data/resource/permission message without internal paths, and restart after repairing the cause restores normal first-run/login. Base JavaFX/FXML/i18n resources remain mandatory. Failure of only map resources preserves the native selector and catalogue/Admin/learner flows. Service locator і global mutable singleton-об'єкти відсутні.

Stage 14L keeps the existing boundaries: managed directory creation validates each existing real-path component before creating descendants; staged/metadata compensation remains authoritative. Publication/archive/abandonment confirmations receive the primary `Window` explicitly and retain cancellation semantics; image inspection retains its owned nonblocking lifecycle. These checks do not claim protection against hostile concurrent same-user filesystem replacement. `docs/INTEGRATION.md` separates isolated integration evidence, logical layout checks and native Windows/DPI/installation gates.

## Тестові межі

- model, service і pure presentation тести не запускають JavaFX toolkit;
- repository integration-тести використовують лише temporary SQLite DB;
- map loader/validator тести перевіряють XML hardening, asset integrity, exact region/entity coverage, explicit list-only records і high-risk mappings;
- JavaFX smoke завантажує real FXML через production navigation/controller factory і перевіряє first-run `ADMIN`, ordinary `USER`, login/anonymous/current identity, logout/switch, active-session exit, authenticated-empty та anonymous My Results states, persisted own-result presentation/statistics, ADMIN Question Bank entry/list/filter/create/immutable edit/activate/archive/read-only history, question/option managed-image import/reopen/missing preview, integrated Question Bank → Assessment Builder activation/selection/publication/navigation flow, archived-question exclusion with readable published snapshot, Assessment Builder draft/question-order/policy/publication/version/archive flow, USER/anonymous/inactive Admin denial, Learning, Training, complete user-owned Examination, disclosure, persistence failure/retry та navigation behavior;
- UI тести не порівнюють pixel-perfect screenshots;
- `ArchitectureTest` захищає model від JavaFX imports і перевіряє, що Question Bank та Assessment Builder controllers не мають repository/database/JDBC/storage dependencies у fields або constructors;
- manifest тести використовують synthetic temporary datasets, а checked-in manifest test перевіряє immutable source paths;
- application SQLite integration перевіряє fresh creation, version rejection, transactional V1→V2, V2→V3, V3→V4, V4→V5, V5→V6 і V6→V7 upgrades, V3/V4/V5/V6/V7 conflict rollback, Admin repository round trips, Question Bank validation/lifecycle/version immutability/version-and-option media links, managed image validation/import/resolution/compensation/archive, assessment draft editing/ordering/policy validation/publication preflight/atomicity/immutable history/next-draft/archive, ADMIN JavaFX authorization and presentation, restrictive foreign keys, typed JDBC/filesystem errors, unchanged passport-catalogue bytes, user/result preservation, ownership, idempotency and statistics; production Examination integration записує лише temporary application DB.

Stage 13E integration повторно підтвердила цю композицію на clean V001/V002 DB, V1→V2 upgrade, USER/ADMIN/anonymous account flows, exactly-once Examination ownership, own-user history/statistics isolation та production JavaFX navigation. Learning не отримав user dependency; Training не отримав persistence; Examination не розкриває correctness/score до completion. Full suite і existing Maven package залишаються release baseline без нової migration або architecture path.

Stage 14C/14D/14E зберігають ізоляцію editable/versioned Admin content від runtime: Question Bank і Assessment Builder persist authoring definitions та immutable snapshots, а integration gate перевіряє їхній production-factory JavaFX flow без залежності `QuizQuestion`, `QuizContent`, `QuizSession`, `QuestionSetProvider`, `QuizSessionCoordinator`, `ExamResult` або `ResultRepository` від Admin workflow, filesystem storage чи repository implementations.

Stage 14E підтверджує `NavigationService`-owned START/list/editor/builder Back flow і fresh controller construction при повторному вході. ACTIVE question version стає selectable у Builder; після archive вона зникає з new selection, але exact version у published assessment лишається readable. Archived Question Bank row відкривається через normal list action у read-only editor, а нова publication stale draft отримує localized `QUESTION_NOT_ACTIVE` failure без зміни immutable history.

## Що навмисно не реалізовано

- persistent settings та active quiz-session persistence;
- explicit permissions matrix, global/Admin analytics dashboard та rankings/comparisons.

Ці компоненти додаються окремими етапами без порушення зафіксованого напрямку залежностей.
