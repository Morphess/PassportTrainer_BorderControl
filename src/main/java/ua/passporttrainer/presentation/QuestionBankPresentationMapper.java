package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionVersion;

/** Maps authored-question facts to localized Question Bank table values. */
public final class QuestionBankPresentationMapper {

    private static final Locale DEFAULT_BUNDLE_LOCALE = Locale.forLanguageTag("uk");

    private final ResourceBundle resources;
    private final ZoneId zoneId;
    private final Locale locale;
    private final DateTimeFormatter dateTimeFormatter;

    public QuestionBankPresentationMapper(ResourceBundle resources) {
        this(resources, ZoneId.systemDefault());
    }

    public QuestionBankPresentationMapper(ResourceBundle resources, ZoneId zoneId) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.zoneId = Objects.requireNonNull(zoneId, "zoneId");
        Locale bundleLocale = resources.getLocale();
        locale = bundleLocale == null || bundleLocale.equals(Locale.ROOT)
                ? DEFAULT_BUNDLE_LOCALE
                : bundleLocale;
        dateTimeFormatter = DateTimeFormatter.ofPattern(
                resources.getString("questionBank.dateTimePattern"), locale
        );
    }

    public QuestionBankItemPresentation map(
            Question question,
            QuestionVersion latestVersion,
            int versionCount
    ) {
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(latestVersion, "latestVersion");
        if (!question.questionId().equals(latestVersion.questionId()) || versionCount <= 0) {
            throw new IllegalArgumentException("Latest version must belong to the mapped question");
        }
        return new QuestionBankItemPresentation(
                question.questionId(),
                question.lifecycleState(),
                resources.getString("questionBank.lifecycle." + question.lifecycleState().name()),
                latestVersion.prompt(),
                resources.getString("questionBank.type." + latestVersion.questionType().name()),
                new MessageFormat(
                        resources.getString("questionBank.versionValue"), locale
                ).format(new Object[]{latestVersion.versionNumber(), versionCount}),
                dateTimeFormatter.format(question.updatedAt().atZone(zoneId))
        );
    }
}
