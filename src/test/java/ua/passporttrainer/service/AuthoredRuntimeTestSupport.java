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
        var question = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                type, prompt, Optional.of("Choose one answer"), Optional.of("Hidden explanation"),
                Optional.empty(), List.of(
                        new QuestionOption("persistent-a", 0, "Alpha", false, optionMedia),
                        new QuestionOption("persistent-b", 1, "Beta", true, Optional.empty()),
                        new QuestionOption("persistent-c", 2, "Gamma", false, Optional.empty()),
                        new QuestionOption("persistent-d", 3, "Delta", false, optionMedia)
                ), promptMedia
        ));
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

    public static Path image(Path path) throws Exception {
        BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x2468ac);
        if (!ImageIO.write(image, "png", path.toFile())) {
            throw new IllegalStateException("PNG encoder unavailable");
        }
        return path;
    }
}
