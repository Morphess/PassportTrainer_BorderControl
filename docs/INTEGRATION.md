# Integration gate and Windows release checklist

## Safe integration profiles

Run destructive, first-run, migration, import-failure and authentication checks only with temporary application databases/media or isolated copies. Never reset the user's profile or write to the source catalogue. Use Maven Wrapper with Java 25 or newer:

```text
./mvnw clean test
./mvnw package
```

Native JavaFX tests require a working graphical display. The Windows equivalents are `mvnw.cmd clean test` and `mvnw.cmd package`. Filesystem-alias fixtures require a filesystem and test-account permissions that support symbolic/hard links; record unsupported test infrastructure rather than claiming those checks ran. Run the delivered application separately as a standard, non-administrator user.

Before launching an isolated desktop profile, configure the actual application JVM with:

| System property | Integration value |
| --- | --- |
| `passporttrainer.catalogue.path` | Existing read-only catalogue, or an isolated copy for failure tests |
| `passporttrainer.assets.root` | Unchanged passport source root; synthetic fixture root for destructive failure tests |
| `passporttrainer.application.database.path` | New database below the temporary integration profile |
| `passporttrainer.application.media.root` | New managed-media directory below that temporary profile, outside source assets |

Passing properties only to Maven does not guarantee propagation to the `exec:exec` child JVM. Check the child launch configuration before starting it. Do not put passwords or hashes into commands, documentation, screenshots or logs.

## Integration contracts

- First-run ADMIN creation, subsequent ADMIN/USER login, anonymous entry, generic invalid-credential errors, logout/switch and persisted-active service authorization remain separate from learner scope.
- WORLD is explicit. Map and keyboard selector share selection; context survives Learning, Training, Examination, results and secondary navigation. Sparse scopes must retain real preflight failures, not WORLD fallback.
- Learning is non-scored; Training feedback is immediate; Examination disclosure is deferred. Authored/Hybrid launches use exact immutable publications. Resize, inspection and cancelled abandonment preserve the attempt/deadline; one completed Examination persists one owned, descriptor-provenanced result.
- ADMIN authoring retains immutable question/publication histories. Catalogue/PC image imports use the same validated managed-copy pipeline; cancel/failure must not leave active broken media or partial files. Authored runtime is independent of source-catalogue lifetime.
- Terminology resolves offline from the checksum-pinned registry. Foreign controlled translations remain distinguished from official originals. Historical model information is not a claim about a physical document's validity. Irish Passport Card and the historical South African specimen remain disabled; this gate authorizes neither correction nor activation.
- Catalogue reads use `SQLiteConnectionProvider.readOnly`. Integration verification rejects writes against an isolated catalogue copy and checks its bytes afterward. Application V001–V009 upgrade/rollback fixtures must retain users, exact publications, results and derived statistics.

### Reproduced hardening fixes

1. Application location validation rejects a writable database inside passport assets or aliasing the read-only catalogue, including existing symbolic/hard-link aliases, before database composition can write.
2. Managed-media destination creation validates each existing directory component before creating a descendant. A rejected outside-root symlink must not create outside directories; normal pending-metadata/staging compensation still applies.
3. Startup configuration, database and mandatory geography/terminology initialization failures enter a localized, fail-closed unavailable surface. That factory does not initialize failed registries again. Correct the underlying resource/location/permissions and restart; no reset, fabricated registry or automatic repair occurs. Base JavaFX/FXML/i18n resources must themselves be intact to render this surface.
4. Publication/archive and active-session abandonment confirmations receive the primary window as owner. Cancel does not approve, replace the attempt or leave detached dialogs. Image inspection keeps its existing owned/nonblocking lifecycle.
5. Scope-availability outages retain a WARNING with the public scope and exception class, but do not dump exception messages/causes that can contain storage paths or assessment identities. A real FXML query-outage regression checks that warnings remain present while private top-level/nested details stay out of diagnostics.
6. The standard Maven launcher supplies the complete runtime classpath alongside the existing JavaFX module path, so Argon2/JNA are reachable rather than stranded as unresolved automatic modules. Native access is explicit for JavaFX graphics, the resolved SQLite module and the unnamed-classpath native libraries. A real `exec:exec` first-admin/logout/login regression exercises this dependency closure, not a copied test classpath.

These are checks for ordinary configuration errors and existing filesystem aliases, not a claim of protection against hostile concurrent filesystem mutation by the same OS user.

## Responsive verification boundary

Real GTK/JavaFX FXML/factory checks cover 1366×768, 1920×1080 and 2560×1440 logical layouts, wrapped text, large uncropped ratio-preserving images, two-column image cards, narrow single-column/scroll fallback, focus/selection, and fake-clock deadline preservation. The real application also exercises first-run/login, scoped Learning, image inspection/Escape, generated attempts, owned cancellation, account-isolated history and reopening a saved profile.

The available Fedora desktop caps native client sizes. A 1366×768 client and maximized desktop are exercised directly; larger target sizes are JavaFX root-layout snapshots, not physical full-HD/1440p or Windows DPI certification. Native Windows, screen-reader, high-DPI/multi-monitor and installer behavior remain Stage 15 gates.

One shared-desktop package run reported 9/10 instead of 10/10 in the legacy model-driven Examination smoke. The original input/transition trace was not captured, and instrumented repeated/full-UI runs did not reproduce it; a production grading defect or exact cause is not established. The fixture now isolates unrelated native input, checks each selected-to-accepted answer/grade, and cleans remaining native windows/scenes between tests; the strict 10/10 expectation remains. Dedicated mouse/keyboard flows stay input-driven. Repeat this attempt on an isolated native Windows desktop before release; passing reruns alone are not proof of the historical cause.


## Stage 15 — native Windows 10/11 x86_64

Use a native Windows build/test machine. Do not attempt a Windows-native installer build on Fedora.

### Build and distribution prerequisites

- [ ] Record target JDK 25+, pinned Maven Wrapper 3.9.11 and JavaFX 25.0.4; run the Windows wrapper checks above. Resolve actual Windows x86_64 JavaFX/native dependencies, never copy Fedora JavaFX native JARs into a Windows bundle.
- [ ] Audit the runtime closure, including SQLite JDBC and Argon2/JNA native libraries, image codecs, FXML reflection and required JDK/JavaFX modules. Exercise native hashing and SQLite writes from the bundled runtime, not the developer JDK. Configure native-access permissions for the actual dependency/module layout, without hiding unrelated warnings.
- [ ] Build a `jpackage` app-image first and launch its real `ua.passporttrainer.Launcher` entry. Only after that passes, choose installer format/toolchain, upgrade identity and signing/distribution policy explicitly. The Maven JAR alone is not an installer or a self-contained distribution.
- [ ] Verify packaged FXML/CSS/i18n/map resources, V001–V009 migration SQL and checksums, GeographyRegistry/crosswalk, and TerminologyRegistry/data/checksums. Launch with network access unavailable; runtime naming/navigation must not fetch terminology or map data from the web.
- [ ] Define an installation layout for the read-only catalogue and unchanged passport source tree. Current development defaults are working-directory-relative: the installed launcher must provide installation-anchored catalogue/asset locations through the supported JVM properties. Launch from an unrelated working directory, Explorer shortcut and paths containing spaces/Ukrainian characters.
- [ ] Confirm permission to redistribute each bundled asset and required dependency notices. Public specimen evidence is not by itself permission to redistribute downloaded comparison images; do not bundle temporary review dossiers.
- [ ] Keep installation resources read-only. Store application DB/media under the standard user's `%LOCALAPPDATA%\PassportTrainer` defaults, or explicitly configured separate writable locations. No developer DB, managed media, credentials or user results may enter the distribution.

### App-image smoke, then installer smoke

- [ ] On fresh Windows 10 and Windows 11 x86_64 standard-user profiles, complete first-admin setup, USER creation/login, anonymous entry, invalid credentials, logout/switch and service-level ADMIN restrictions. Existing profiles must reopen without first-run setup or data loss.
- [ ] Verify all seven scopes and counts against the reviewed catalogue; Antarctica is unavailable. Check native keyboard selection, map failure fallback, sparse-mode explanations and contextual Back/result returns.
- [ ] Complete WORLD/continent Learning, generated Training and ten-question Examination; exercise authored/Hybrid publication and USER execution, exact versions, geographic compatibility, threshold, timeout, ownership/history/statistics and exactly-once persistence.
- [ ] Exercise prompt/option catalogue and PC image import, preview/cancel, missing/corrupt media, invalid import, failed finalization and retained history. Confirm source independence, containment and no active broken media/orphaned files.
- [ ] Inspect text/image/mixed authored presentation at 1366×768, 1920×1080 and 2560×1440, maximized/restored/smaller windows and Windows scaling 100/125/150/200%, including moving between monitors. Check Ukrainian wrapping, reachable scrolling/actions, two-column cards, ratio preservation and readable focus/selection.
- [ ] Open/close inspection with keyboard/Escape during a timed attempt; verify unchanged deadline/selection/provenance. Cancel and confirm owned abandonment/publication/archive dialogs; verify cleanup and no unintended navigation/session replacement.
- [ ] Check official/original/translated terminology, neutral pre-answer captions/accessibility text, historical disclosure, disabled held records, and no raw internal enum/path/credential leakage. Manually assess native keyboard and screen-reader behavior; do not claim formal accessibility certification from layout tests.
- [ ] Run an offline session and isolated failures: missing image, corrupt managed image, missing/invalid registry, insufficient pool, unwritable profile and rejected ADMIN action. Required failures must be localized, recoverable by correcting the cause/restarting, and fail closed without silent loss or crash loops.
- [ ] Upgrade isolated copies of earlier application DBs through V009 and reopen existing users, immutable authoring history and results. Preserve a backup before installer upgrade/repair/uninstall tests; verify the chosen user-data retention policy rather than deleting real profiles.
- [ ] Repeat the app-image gates through the installed shortcut under read-only installation permissions, with no development JDK/Maven on PATH. Check dependency extraction/temp permissions, uninstall/repair/upgrade and user-data isolation before release approval.

The Fedora integration gate supports proceeding to this Windows work; it does not certify an unbuilt installer or settle asset redistribution/signing decisions.
