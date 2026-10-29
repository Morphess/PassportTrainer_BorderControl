package ua.passporttrainer.service;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.imageio.ImageIO;

import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.security.AuthenticatedUser;

/** Temporary, real repository fixtures shared by runtime and JavaFX behavioral tests. */
public final class AuthoredRuntimeTestSupport {
    private AuthoredRuntimeTestSupport() { }

    public static ApplicationDatabaseContext open(Path directory) throws Exception {
        return open(directory, GeneratedComponentPreflight.unavailable());
    }

    public static ApplicationDatabaseContext open(Path directory, GeneratedComponentPreflight preflight) throws Exception {
        ApplicationDatabaseContext context = ApplicationDatabaseContext.open(
                directory.resolve("application.sqlite"), directory.resolve("media"), preflight);
        var admin = context.userRepository().create(new NewUser(
                "runtime-admin", "Runtime administrator", "fixture-password-hash",
                UserRole.ADMIN, Instant.parse("2026-10-09T10:00:00Z")
        ));
        context.currentUserSession().login(AuthenticatedUser.from(admin));
        return context;
    }

    public static QuestionVersion question(
            ApplicationDatabaseContext context, String prompt,
            AuthoredQuestionType type, Optional<String> promptMedia, Optional<String> optionMedia
    ) {
        var question = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(type, prompt, Optional.of("Choose one answer"), Optional.of("Hidden explanation"), Optional.empty(), List.of(
                new QuestionOption("persistent-a", 0, "Alpha", false, optionMedia),
                new QuestionOption("persistent-b", 1, "Beta", true, Optional.empty()),
                new QuestionOption("persistent-c", 2, "Gamma", false, Optional.empty()),
                new QuestionOption("persistent-d", 3, "Delta", false, optionMedia)
        ), promptMedia, ua.passporttrainer.model.QuestionApplicability.unclassified()));
        context.adminQuestionService().activateQuestion(question.questionId());
        return context.adminQuestionService().listQuestionVersions(question.questionId()).getLast();
    }

    public static AssessmentVersion publish(
            ApplicationDatabaseContext context, List<QuestionVersion> questions
    ) {
        String id = context.adminAssessmentService().createDraftAssessment(
                "Authored runtime assessment", Optional.empty()
        ).assessment().assessmentId();
        for (QuestionVersion question : questions) {
            context.adminAssessmentService().selectQuestion(id, question.versionId());
        }
        return context.adminAssessmentService().publish(id);
    }

    public static List<QuestionVersion> questions(ApplicationDatabaseContext context, int count) {
        List<QuestionVersion> questions = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            questions.add(question(context, "Prompt " + index, AuthoredQuestionType.THEORETICAL,
                    Optional.empty(), Optional.empty()));
        }
        return List.copyOf(questions);
    }

    public static List<QuestionVersion> advancedQuestions(
            ApplicationDatabaseContext context, int count, Optional<String> mediaId
    ) {
        List<QuestionVersion> questions = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            var question = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                    mediaId.isPresent() ? AuthoredQuestionType.IMAGE_BASED : AuthoredQuestionType.THEORETICAL,
                    "Навчальне запитання " + (index + 1), Optional.empty(),
                    Optional.of("Пояснення за незмінною версією " + (index + 1)), Optional.empty(),
                    List.of(new QuestionOption("a", 0, "Варіант А", false, mediaId),
                            new QuestionOption("b", 1, "Варіант Б", true, mediaId),
                            new QuestionOption("c", 2, "Варіант В", false, mediaId),
                            new QuestionOption("d", 3, "Варіант Г", false, mediaId)),
                    mediaId, ua.passporttrainer.model.QuestionApplicability.globalNeutral()));
            context.adminQuestionService().activateQuestion(question.questionId());
            questions.add(context.adminQuestionService().listQuestionVersions(question.questionId()).getLast());
        }
        return List.copyOf(questions);
    }

    public static AssessmentVersion publishAdvanced(
            ApplicationDatabaseContext context, List<QuestionVersion> questions,
            ua.passporttrainer.model.AdvancedAssessmentProfile profile,
            ua.passporttrainer.model.GeographicScope scope, String title
    ) {
        var admin = context.adminAssessmentService();
        String id = admin.createDraftAssessment(title, Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, scope);
        for (var question : questions) admin.selectQuestion(id, question.versionId());
        admin.configurePolicies(id, ua.passporttrainer.model.AssessmentOrderingPolicy.SEEDED_RANDOM,
                true, profile.duration(), java.util.OptionalInt.empty());
        return admin.publish(id);
    }

    public static Path image(Path path) throws Exception {
        BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x2468ac);
        if (!ImageIO.write(image, "png", path.toFile())) {
            throw new IllegalStateException("PNG encoder unavailable");
        }
        return path;
    }
}
