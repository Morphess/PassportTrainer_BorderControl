package ua.passporttrainer.service;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.MediaReferenceType;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.User;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.security.AuthenticatedUser;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionBankWorkflowTest {

    private static final Instant NOW = Instant.parse("2026-09-29T12:00:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void createsDraftQuestionWithItsInitialVersionAndOrderedOptions() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("create.sqlite");

        Question question = context.adminQuestionService().createDraftQuestion(
                input("Which document is required?", validOptions(), Optional.empty())
        );
        QuestionVersion version = context.questionVersionRepository()
                .findByQuestionId(question.questionId())
                .getFirst();

        assertAll(
                () -> assertEquals(QuestionLifecycleState.DRAFT, question.lifecycleState()),
                () -> assertEquals(1, version.versionNumber()),
                () -> assertEquals("Which document is required?", version.prompt()),
                () -> assertEquals(validOptions(), version.options()),
                () -> assertEquals(Optional.empty(), version.mediaId()),
                () -> assertTrue(version.options().stream()
                        .allMatch(option -> option.mediaId().isEmpty())),
                () -> assertEquals(question.createdBy(), version.createdBy())
        );
    }

    @Test
    void rejectsInvalidQuestionWithoutPersistingAnyPart() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("invalid-question.sqlite");

        assertThrows(
                IllegalArgumentException.class,
                () -> context.adminQuestionService().createDraftQuestion(
                        input("  ", validOptions(), Optional.empty())
                )
        );

        assertAll(
                () -> assertTrue(context.questionRepository().findAll().isEmpty()),
                () -> assertEquals(0, rowCount("invalid-question.sqlite", "question_versions")),
                () -> assertEquals(0, rowCount("invalid-question.sqlite", "question_options"))
        );
    }

    @Test
    void requiresExactlyOneCorrectOption() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("correct-option.sqlite");
        List<QuestionOption> noneCorrect = List.of(
                new QuestionOption("first", 0, "First", false, Optional.empty()),
                new QuestionOption("second", 1, "Second", false, Optional.empty())
        );
        List<QuestionOption> twoCorrect = List.of(
                new QuestionOption("first", 0, "First", true, Optional.empty()),
                new QuestionOption("second", 1, "Second", true, Optional.empty())
        );

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input("Prompt", noneCorrect, Optional.empty())
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input("Prompt", twoCorrect, Optional.empty())
                        )
                ),
                () -> assertTrue(context.questionRepository().findAll().isEmpty())
        );
    }

    @Test
    void requiresContiguousOptionOrderMatchingListOrder() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("option-order.sqlite");
        List<QuestionOption> unordered = List.of(
                new QuestionOption("first", 1, "First", true, Optional.empty()),
                new QuestionOption("second", 0, "Second", false, Optional.empty())
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> context.adminQuestionService().createDraftQuestion(
                        input("Prompt", unordered, Optional.empty())
                )
        );
        assertTrue(context.questionRepository().findAll().isEmpty());
    }

    @Test
    void appendsNextVersionAndPreservesHistoricalContent() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("versions.sqlite");
        Question question = context.adminQuestionService().createDraftQuestion(
                input("Original prompt", validOptions(), Optional.empty())
        );
        QuestionVersion original = context.questionVersionRepository()
                .findByQuestionId(question.questionId())
                .getFirst();

        QuestionVersion updated = context.adminQuestionService().createNextVersion(
                question.questionId(), input("Revised prompt", revisedOptions(), Optional.empty())
        );
        List<QuestionVersion> versions = context.questionVersionRepository()
                .findByQuestionId(question.questionId());

        assertAll(
                () -> assertEquals(2, updated.versionNumber()),
                () -> assertEquals(List.of(original, updated), versions),
                () -> assertEquals("Original prompt", versions.getFirst().prompt()),
                () -> assertEquals(validOptions(), versions.getFirst().options()),
                () -> assertEquals("Revised prompt", versions.getLast().prompt()),
                () -> assertEquals(revisedOptions(), versions.getLast().options())
        );
    }

    @Test
    void activeQuestionUpdateCreatesAnotherImmutableVersion() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("active-update.sqlite");
        Question question = context.adminQuestionService().createDraftQuestion(
                input("Original", validOptions(), Optional.empty())
        );
        Question active = context.adminQuestionService().activateQuestion(question.questionId());

        QuestionVersion updated = context.adminQuestionService().createNextVersion(
                question.questionId(), input("Active revision", revisedOptions(), Optional.empty())
        );

        assertAll(
                () -> assertEquals(QuestionLifecycleState.ACTIVE, active.lifecycleState()),
                () -> assertEquals(2, updated.versionNumber()),
                () -> assertEquals(
                        QuestionLifecycleState.ACTIVE,
                        context.questionRepository().findById(question.questionId())
                                .orElseThrow()
                                .lifecycleState()
                ),
                () -> assertEquals(
                        List.of("Original", "Active revision"),
                        context.questionVersionRepository().findByQuestionId(question.questionId())
                                .stream()
                                .map(QuestionVersion::prompt)
                                .toList()
                )
        );
    }

    @Test
    void archivedQuestionCannotBeModifiedOrRestored() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("archive.sqlite");
        Question question = context.adminQuestionService().createDraftQuestion(
                input("Prompt", validOptions(), Optional.empty())
        );
        Question archived = context.adminQuestionService().archiveQuestion(question.questionId());

        assertAll(
                () -> assertEquals(QuestionLifecycleState.ARCHIVED, archived.lifecycleState()),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminQuestionService().createNextVersion(
                                question.questionId(),
                                input("Forbidden revision", revisedOptions(), Optional.empty())
                        )
                ),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminQuestionService().activateQuestion(question.questionId())
                ),
                () -> assertEquals(
                        archived,
                        context.adminQuestionService().archiveQuestion(question.questionId())
                ),
                () -> assertEquals(
                        1,
                        context.questionVersionRepository()
                                .findByQuestionId(question.questionId())
                                .size()
                )
        );
    }

    @Test
    void linksOnlyExistingNonArchivedMediaMetadata() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("media.sqlite");
        MediaMetadata media = context.adminMediaService().createMetadata(
                MediaReferenceType.PASSPORT_CATALOGUE,
                "catalogue/example.png",
                "image/png",
                OptionalLong.of(128),
                Optional.of("a".repeat(64))
        );

        Question linked = context.adminQuestionService().createDraftQuestion(
                input("Image prompt", validOptions(), Optional.of(media.mediaId()))
        );
        QuestionVersion linkedVersion = context.questionVersionRepository()
                .findByQuestionId(linked.questionId())
                .getFirst();
        context.adminMediaService().archiveMetadata(media.mediaId());

        assertAll(
                () -> assertEquals(Optional.of(media.mediaId()), linkedVersion.mediaId()),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input("Archived media", validOptions(), Optional.of(media.mediaId()))
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input("Missing media", validOptions(), Optional.of("media:missing"))
                        )
                ),
                () -> assertEquals(1, context.questionRepository().findAll().size())
        );
    }

    @Test
    void linksOptionMediaAndRetainsHistoricalReferenceAfterArchive() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("option-media.sqlite");
        MediaMetadata media = context.adminMediaService().createMetadata(
                MediaReferenceType.PASSPORT_CATALOGUE,
                "catalogue/option.png",
                "image/png",
                OptionalLong.of(256),
                Optional.of("b".repeat(64))
        );

        Question question = context.adminQuestionService().createDraftQuestion(
                input(
                        "Image choice",
                        optionsWithMedia(media.mediaId()),
                        Optional.empty()
                )
        );
        context.adminMediaService().archiveMetadata(media.mediaId());
        QuestionVersion persisted = context.questionVersionRepository()
                .findByQuestionId(question.questionId())
                .getFirst();

        assertAll(
                () -> assertEquals(
                        Optional.of(media.mediaId()),
                        persisted.options().getFirst().mediaId()
                ),
                () -> assertEquals(Optional.empty(), persisted.options().getLast().mediaId())
        );
    }

    @Test
    void rejectsMissingOrArchivedOptionMediaForNewLinks() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("invalid-option-media.sqlite");
        MediaMetadata archived = context.adminMediaService().createMetadata(
                MediaReferenceType.PASSPORT_CATALOGUE,
                "catalogue/archived-option.png",
                "image/png",
                OptionalLong.empty(),
                Optional.empty()
        );
        context.adminMediaService().archiveMetadata(archived.mediaId());

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input(
                                        "Missing option media",
                                        optionsWithMedia("media:missing"),
                                        Optional.empty()
                                )
                        )
                ),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminQuestionService().createDraftQuestion(
                                input(
                                        "Archived option media",
                                        optionsWithMedia(archived.mediaId()),
                                        Optional.empty()
                                )
                        )
                ),
                () -> assertTrue(context.questionRepository().findAll().isEmpty())
        );
    }

    @Test
    void rollsBackAtomicCreationWhenOptionMediaIsUnavailable() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("option-media-rollback.sqlite");
        long administratorId = context.currentUserSession().current().orElseThrow().id();
        Question question = new Question(
                "question:option-media-rollback",
                QuestionLifecycleState.DRAFT,
                administratorId,
                NOW,
                NOW
        );
        QuestionVersion version = new QuestionVersion(
                "version:option-media-rollback",
                question.questionId(),
                1,
                AuthoredQuestionType.IMAGE_BASED,
                "Prompt",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                optionsWithMedia("media:missing"),
                administratorId,
                NOW
        );

        assertThrows(
                RepositoryAccessException.class,
                () -> context.questionBankRepository().create(question, version)
        );

        assertAll(
                () -> assertTrue(context.questionRepository().findAll().isEmpty()),
                () -> assertTrue(context.questionVersionRepository()
                        .findByQuestionId(question.questionId()).isEmpty()),
                () -> assertEquals(
                        0, rowCount("option-media-rollback.sqlite", "question_options")
                )
        );
    }

    @Test
    void rollsBackQuestionAndVersionWhenAnOptionInsertFails() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("atomic-rollback.sqlite");
        long administratorId = context.currentUserSession().current().orElseThrow().id();
        installOptionFailureTrigger("atomic-rollback.sqlite");
        Question question = new Question(
                "question:rollback",
                QuestionLifecycleState.DRAFT,
                administratorId,
                NOW,
                NOW
        );
        QuestionVersion version = new QuestionVersion(
                "version:rollback",
                question.questionId(),
                1,
                AuthoredQuestionType.THEORETICAL,
                "Prompt",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                validOptions(),
                administratorId,
                NOW
        );

        assertThrows(
                RepositoryAccessException.class,
                () -> context.questionBankRepository().create(question, version)
        );

        assertAll(
                () -> assertTrue(context.questionRepository().findAll().isEmpty()),
                () -> assertTrue(context.questionVersionRepository()
                        .findByQuestionId(question.questionId()).isEmpty()),
                () -> assertEquals(0, rowCount("atomic-rollback.sqlite", "question_options"))
        );
    }

    private ApplicationDatabaseContext openAsAdministrator(String filename) throws Exception {
        ApplicationDatabaseContext context = ApplicationDatabaseContext.open(
                temporaryDirectory.resolve(filename)
        );
        User administrator = context.userRepository().create(new NewUser(
                "admin-" + filename,
                "Administrator",
                "encoded-test-hash",
                UserRole.ADMIN,
                NOW
        ));
        context.currentUserSession().login(AuthenticatedUser.from(administrator));
        return context;
    }

    private void installOptionFailureTrigger(String filename) throws Exception {
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(
                temporaryDirectory.resolve(filename)
        );
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER fail_question_option_insert
                    BEFORE INSERT ON question_options
                    BEGIN
                        SELECT RAISE(ABORT, 'forced option insert failure');
                    END
                    """);
        }
    }

    private int rowCount(String filename, String table) throws Exception {
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(
                temporaryDirectory.resolve(filename)
        );
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private static QuestionVersionInput input(
            String prompt,
            List<QuestionOption> options,
            Optional<String> mediaId
    ) {
        return new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL,
                prompt,
                Optional.of("Choose one answer"),
                Optional.of("Explanation"),
                Optional.of("basic"),
                options,
                mediaId
        );
    }

    private static List<QuestionOption> validOptions() {
        return List.of(
                new QuestionOption("passport", 0, "Passport", true, Optional.empty()),
                new QuestionOption("receipt", 1, "Receipt", false, Optional.empty())
        );
    }

    private static List<QuestionOption> revisedOptions() {
        return List.of(
                new QuestionOption("visa", 0, "Visa", false, Optional.empty()),
                new QuestionOption("passport", 1, "Passport", true, Optional.empty())
        );
    }

    private static List<QuestionOption> optionsWithMedia(String mediaId) {
        return List.of(
                new QuestionOption(
                        "image", 0, "Image", true, Optional.of(mediaId)
                ),
                new QuestionOption(
                        "text", 1, "Text", false, Optional.empty()
                )
        );
    }
}
