package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Optional;

import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentVersion;

/** Maps assessment facts to localized list presentation without exposing IDs. */
public final class AssessmentPresentationMapper {

    private final ResourceBundle resources;
    private final DateTimeFormatter dateTimeFormatter;

    public AssessmentPresentationMapper(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
        Locale bundleLocale = resources.getLocale();
        Locale locale = bundleLocale == null || bundleLocale.equals(Locale.ROOT)
                ? Locale.forLanguageTag("uk")
                : bundleLocale;
        dateTimeFormatter = DateTimeFormatter.ofPattern(
                resources.getString("assessmentBuilder.dateTimePattern"), locale
        ).withZone(ZoneId.systemDefault());
    }

    public AssessmentListItemPresentation map(
            AssessmentDefinition assessment,
            List<AssessmentVersion> publishedVersions,
            Optional<AssessmentDraftDefinition> draft
    ) {
        Objects.requireNonNull(assessment, "assessment");
        List<AssessmentVersion> versions = List.copyOf(Objects.requireNonNull(
                publishedVersions, "publishedVersions"
        ));
        Optional<AssessmentDraftDefinition> currentDraft = Objects.requireNonNull(
                draft, "draft"
        );
        String version;
        if (currentDraft.isPresent()) {
            version = MessageFormat.format(
                    resources.getString("assessmentBuilder.version.draft"),
                    currentDraft.orElseThrow().draft().versionNumber(),
                    versions.size()
            );
        } else if (!versions.isEmpty()) {
            version = MessageFormat.format(
                    resources.getString("assessmentBuilder.version.published"),
                    versions.getLast().versionNumber(),
                    versions.size()
            );
        } else {
            version = resources.getString("assessmentBuilder.version.none");
        }
        return new AssessmentListItemPresentation(
                assessment.assessmentId(),
                assessment.state(),
                currentDraft.isPresent(),
                resources.getString("assessmentBuilder.lifecycle." + assessment.state().name()),
                assessment.title(),
                version,
                dateTimeFormatter.format(assessment.updatedAt())
        );
    }
}
