package ua.passporttrainer.service;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.MediaMetadata;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssessmentBuilderWorkflowTest {

    private static final Instant NOW = Instant.parse("2026-10-07T12:00:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void authorsOrdersPublishesAndCreatesAnImmutableNextVersionPath() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("versioning.sqlite");
        QuestionVersion firstQuestion = createActiveQuestion(context, "First active question");
        QuestionVersion secondQuestion = createActiveQuestion(context, "Second active question");

        AssessmentDraftDefinition created = context.adminAssessmentService()
                .createDraftAssessment("Border test", Optional.empty());
        String assessmentId = created.assessment().assessmentId();
        context.adminAssessmentService().updateDraftMetadata(
                assessmentId, "Border test updated", Optional.of("Assessment description")
        );
        context.adminAssessmentService().selectQuestion(
                assessmentId, firstQuestion.versionId()
        );
        context.adminAssessmentService().selectQuestion(
                assessmentId, secondQuestion.versionId()
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> context.adminAssessmentService().selectQuestion(
                        assessmentId, firstQuestion.versionId()
                )
        );
        context.adminAssessmentService().reorderQuestions(
                assessmentId,
                List.of(secondQuestion.versionId(), firstQuestion.versionId())
        );
        AssessmentDraftDefinition configured = context.adminAssessmentService()
                .configurePolicies(
                        assessmentId,
                        AssessmentOrderingPolicy.SEEDED_RANDOM,
                        true,
                        Optional.of(Duration.ofMinutes(45)),
                        OptionalInt.of(75)
                );

        assertAll(
                () -> assertEquals("Border test updated", configured.assessment().title()),
                () -> assertEquals(
                        List.of(secondQuestion.versionId(), firstQuestion.versionId()),
                        configured.draft().questionVersionIds()
                ),
                () -> assertEquals(
                        AssessmentOrderingPolicy.SEEDED_RANDOM,
                        configured.draft().orderingPolicy()
                ),
                () -> assertTrue(configured.draft().randomizeOptions()),
                () -> assertEquals(
                        Optional.of(Duration.ofMinutes(45)), configured.draft().duration()
                ),
                () -> assertEquals(
                        OptionalInt.of(75), configured.draft().passThresholdPercent()
                )
        );

        AssessmentVersion firstPublished = context.adminAssessmentService().publish(assessmentId);
        AssessmentDefinition publishedAssessment = context.adminAssessmentService()
                .findAssessment(assessmentId).orElseThrow();
        assertAll(
                () -> assertEquals(AssessmentState.PUBLISHED, publishedAssessment.state()),
                () -> assertEquals(1, firstPublished.versionNumber()),
                () -> assertEquals(2, firstPublished.questionCount()),
                () -> assertEquals(
                        configured.draft().questionVersionIds(),
                        firstPublished.questionVersionIds()
                ),
                () -> assertEquals(
                        List.of(firstPublished),
                        context.adminAssessmentService().listVersions(assessmentId)
                ),
                () -> assertEquals(
                        firstPublished,
                        context.adminAssessmentService()
                                .findVersion(firstPublished.versionId()).orElseThrow()
                ),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminAssessmentService()
                                .previewDraftDefinition(assessmentId)
                )
        );

        context.adminQuestionService().archiveQuestion(firstQuestion.questionId());
        assertEquals(
                firstQuestion,
                context.adminQuestionService()
                        .findQuestionVersion(firstQuestion.versionId()).orElseThrow()
        );

        AssessmentDraftDefinition nextDraft = context.adminAssessmentService()
                .createNextDraft(assessmentId);
        assertAll(
                () -> assertEquals(AssessmentState.DRAFT, nextDraft.assessment().state()),
                () -> assertEquals(2, nextDraft.draft().versionNumber()),
                () -> assertEquals(
                        firstPublished.questionVersionIds(),
                        nextDraft.draft().questionVersionIds()
                ),
                () -> assertEquals(
                        AssessmentOrderingPolicy.SEEDED_RANDOM,
                        nextDraft.draft().orderingPolicy()
                )
        );
        AssessmentPublicationException inactiveFailure = assertThrows(
                AssessmentPublicationException.class,
                () -> context.adminAssessmentService().publish(assessmentId)
        );
        assertEquals(
                AssessmentPublicationException.Reason.QUESTION_NOT_ACTIVE,
                inactiveFailure.reason()
        );

        context.adminAssessmentService().removeQuestion(
                assessmentId, firstQuestion.versionId()
        );
        context.adminAssessmentService().updateDraftMetadata(
                assessmentId, "Border test version 2", Optional.empty()
        );
        context.adminAssessmentService().configurePolicies(
                assessmentId,
                AssessmentOrderingPolicy.FIXED,
                false,
                Optional.empty(),
                OptionalInt.empty()
        );
        AssessmentVersion secondPublished = context.adminAssessmentService().publish(assessmentId);

        assertAll(
                () -> assertEquals(2, secondPublished.versionNumber()),
                () -> assertEquals(List.of(secondQuestion.versionId()),
                        secondPublished.questionVersionIds()),
                () -> assertEquals("Border test updated", firstPublished.title()),
                () -> assertEquals(2, firstPublished.questionCount()),
                () -> assertEquals(
                        List.of(firstPublished, secondPublished),
                        context.adminAssessmentService().listVersions(assessmentId)
                )
        );

        AssessmentDefinition archived = context.adminAssessmentService()
                .archiveAssessment(assessmentId);
        assertAll(
                () -> assertEquals(AssessmentState.ARCHIVED, archived.state()),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminAssessmentService().createNextDraft(assessmentId)
                ),
                () -> assertEquals(
                        List.of(firstPublished, secondPublished),
                        context.adminAssessmentService().listVersions(assessmentId)
                )
        );
    }

    @Test
    void validatesPoliciesAndLeavesTheDraftUnchangedAfterFailedPublication() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("validation.sqlite");
        AssessmentDraftDefinition created = context.adminAssessmentService()
                .createDraftAssessment("Validation", Optional.empty());
        String assessmentId = created.assessment().assessmentId();

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminAssessmentService().configurePolicies(
                                assessmentId,
                                AssessmentOrderingPolicy.FIXED,
                                false,
                                Optional.of(Duration.ZERO),
                                OptionalInt.empty()
                        )
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminAssessmentService().configurePolicies(
                                assessmentId,
                                AssessmentOrderingPolicy.FIXED,
                                false,
                                Optional.empty(),
                                OptionalInt.of(101)
                        )
                )
        );
        AssessmentPublicationException emptyFailure = assertThrows(
                AssessmentPublicationException.class,
                () -> context.adminAssessmentService().publish(assessmentId)
        );

        assertAll(
                () -> assertEquals(
                        AssessmentPublicationException.Reason.EMPTY_ASSESSMENT,
                        emptyFailure.reason()
                ),
                () -> assertEquals(created, context.adminAssessmentService()
                        .previewDraftDefinition(assessmentId)),
                () -> assertTrue(context.adminAssessmentService()
                        .listVersions(assessmentId).isEmpty()),
                () -> assertEquals(
                        AssessmentState.DRAFT,
                        context.adminAssessmentService().findAssessment(assessmentId)
                                .orElseThrow().state()
                )
        );
    }

    @Test
    void publicationRejectsArchivedAndMissingManagedMedia() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("media-preflight.sqlite");
        MediaMetadata archivedMedia = context.adminMediaService().importImage(
                createPng("archived.png")
        );
        QuestionVersion archivedMediaQuestion = createActiveQuestion(
                context, "Archived media question", Optional.of(archivedMedia.mediaId())
        );
        AssessmentDraftDefinition archivedDraft = context.adminAssessmentService()
                .createDraftAssessment("Archived media", Optional.empty());
        context.adminAssessmentService().selectQuestion(
                archivedDraft.assessment().assessmentId(), archivedMediaQuestion.versionId()
        );
        context.adminMediaService().archiveMetadata(archivedMedia.mediaId());

        AssessmentPublicationException archivedFailure = assertThrows(
                AssessmentPublicationException.class,
                () -> context.adminAssessmentService().publish(
                        archivedDraft.assessment().assessmentId()
                )
        );
        assertEquals(
                AssessmentPublicationException.Reason.ARCHIVED_MEDIA,
                archivedFailure.reason()
        );

        MediaMetadata missingMedia = context.adminMediaService().importImage(
                createPng("missing.png")
        );
        QuestionVersion missingMediaQuestion = createActiveQuestion(
                context, "Missing media question", Optional.of(missingMedia.mediaId())
        );
        AssessmentDraftDefinition missingDraft = context.adminAssessmentService()
                .createDraftAssessment("Missing media", Optional.empty());
        context.adminAssessmentService().selectQuestion(
                missingDraft.assessment().assessmentId(), missingMediaQuestion.versionId()
        );
        Files.delete(context.adminMediaService().resolveImage(missingMedia.mediaId()));

        AssessmentPublicationException missingFailure = assertThrows(
                AssessmentPublicationException.class,
                () -> context.adminAssessmentService().publish(
                        missingDraft.assessment().assessmentId()
                )
        );
        assertAll(
                () -> assertEquals(
                        AssessmentPublicationException.Reason.UNRESOLVABLE_MEDIA,
                        missingFailure.reason()
                ),
                () -> assertTrue(context.adminAssessmentService()
                        .listVersions(missingDraft.assessment().assessmentId()).isEmpty()),
                () -> assertEquals(
                        AssessmentState.DRAFT,
                        context.adminAssessmentService()
                                .findAssessment(missingDraft.assessment().assessmentId())
                                .orElseThrow().state()
                )
        );
    }

    @Test
    void invalidPersistedQuestionReferenceBlocksPublication() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("invalid-reference.sqlite");
        QuestionVersion question = createActiveQuestion(context, "Initially valid");
        AssessmentDraftDefinition draft = context.adminAssessmentService()
                .createDraftAssessment("Invalid reference", Optional.empty());
        String assessmentId = draft.assessment().assessmentId();
        context.adminAssessmentService().selectQuestion(assessmentId, question.versionId());

        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(
                temporaryDirectory.resolve("invalid-reference.sqlite")
        );
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = OFF");
            statement.executeUpdate("UPDATE assessment_draft_questions "
                    + "SET question_version_id = 'question-version:missing' "
                    + "WHERE assessment_id = '" + assessmentId + "'");
        }

        AssessmentPublicationException failure = assertThrows(
                AssessmentPublicationException.class,
                () -> context.adminAssessmentService().publish(assessmentId)
        );
        assertEquals(
                AssessmentPublicationException.Reason.MISSING_QUESTION_VERSION,
                failure.reason()
        );
        assertTrue(context.adminAssessmentService().listVersions(assessmentId).isEmpty());
    }

    @Test
    void mappingFailureRollsBackVersionStateAndDraftDeletion() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("atomic-publication.sqlite");
        QuestionVersion question = createActiveQuestion(context, "Atomic publication");
        AssessmentDraftDefinition draft = context.adminAssessmentService()
                .createDraftAssessment("Atomic", Optional.empty());
        String assessmentId = draft.assessment().assessmentId();
        context.adminAssessmentService().selectQuestion(assessmentId, question.versionId());
        AssessmentDraftDefinition beforePublish = context.adminAssessmentService()
                .previewDraftDefinition(assessmentId);

        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(
                temporaryDirectory.resolve("atomic-publication.sqlite")
        );
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER fail_assessment_version_question_insert
                    BEFORE INSERT ON assessment_version_questions
                    BEGIN
                        SELECT RAISE(ABORT, 'forced assessment mapping failure');
                    END
                    """);
        }

        assertThrows(
                RepositoryAccessException.class,
                () -> context.adminAssessmentService().publish(assessmentId)
        );
        assertAll(
                () -> assertEquals(beforePublish, context.adminAssessmentService()
                        .previewDraftDefinition(assessmentId)),
                () -> assertEquals(
                        AssessmentState.DRAFT,
                        context.adminAssessmentService().findAssessment(assessmentId)
                                .orElseThrow().state()
                ),
                () -> assertTrue(context.adminAssessmentService()
                        .listVersions(assessmentId).isEmpty()),
                () -> assertEquals(0, rowCount(provider, "assessment_versions")),
                () -> assertEquals(0, rowCount(provider, "assessment_version_questions"))
        );
    }

    @Test
    void onlyLatestVersionsOfActiveQuestionsAreSelectable() throws Exception {
        ApplicationDatabaseContext context = openAsAdministrator("selectable.sqlite");
        QuestionVersion activeVersionOne = createActiveQuestion(context, "Active version 1");
        QuestionVersion activeVersionTwo = context.adminQuestionService().createNextVersion(
                activeVersionOne.questionId(), input("Active version 2", Optional.empty())
        );
        QuestionVersion draft = context.adminQuestionService()
                .listQuestionVersions(
                        context.adminQuestionService().createDraftQuestion(
                                input("Draft", Optional.empty())
                        ).questionId()
                ).getFirst();
        Question archivedQuestion = context.adminQuestionService().createDraftQuestion(
                input("Archived", Optional.empty())
        );
        context.adminQuestionService().activateQuestion(archivedQuestion.questionId());
        QuestionVersion archived = context.adminQuestionService()
                .listQuestionVersions(archivedQuestion.questionId()).getFirst();
        context.adminQuestionService().archiveQuestion(archivedQuestion.questionId());

        List<QuestionVersion> selectable = context.adminAssessmentService()
                .listSelectableQuestionVersions();

        assertAll(
                () -> assertEquals(List.of(activeVersionTwo), selectable),
                () -> assertFalse(selectable.contains(activeVersionOne)),
                () -> assertFalse(selectable.contains(draft)),
                () -> assertFalse(selectable.contains(archived)),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> {
                            AssessmentDraftDefinition assessment = context.adminAssessmentService()
                                    .createDraftAssessment("Reject draft", Optional.empty());
                            context.adminAssessmentService().selectQuestion(
                                    assessment.assessment().assessmentId(), draft.versionId()
                            );
                        }
                )
        );
    }

    private ApplicationDatabaseContext openAsAdministrator(String filename) throws Exception {
        ApplicationDatabaseContext context = ApplicationDatabaseContext.open(
                temporaryDirectory.resolve(filename),
                temporaryDirectory.resolve(filename + "-media")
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

    private QuestionVersion createActiveQuestion(
            ApplicationDatabaseContext context,
            String prompt
    ) {
        return createActiveQuestion(context, prompt, Optional.empty());
    }

    private QuestionVersion createActiveQuestion(
            ApplicationDatabaseContext context,
            String prompt,
            Optional<String> mediaId
    ) {
        Question question = context.adminQuestionService().createDraftQuestion(
                input(prompt, mediaId)
        );
        context.adminQuestionService().activateQuestion(question.questionId());
        assertEquals(
                QuestionLifecycleState.ACTIVE,
                context.adminQuestionService().findQuestion(question.questionId())
                        .orElseThrow().lifecycleState()
        );
        return context.adminQuestionService()
                .listQuestionVersions(question.questionId()).getLast();
    }

    private Path createPng(String filename) throws Exception {
        Path path = temporaryDirectory.resolve(filename);
        BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x224466);
        assertTrue(ImageIO.write(image, "png", path.toFile()));
        return path;
    }

    private static QuestionVersionInput input(
            String prompt,
            Optional<String> mediaId
    ) {
        return new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL,
                prompt,
                Optional.empty(),
                Optional.of("Explanation"),
                Optional.of("basic"),
                List.of(
                        new QuestionOption("correct", 0, "Correct", true, Optional.empty()),
                        new QuestionOption("wrong", 1, "Wrong", false, Optional.empty())
                ),
                mediaId
        );
    }

    private static int rowCount(SQLiteConnectionProvider provider, String table)
            throws Exception {
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
