package ua.passporttrainer.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionSetTest {

    @Test
    void preservesOrderDefensivelyAndCarriesExactQuestionOrigins() {
        List<QuizQuestion> source = new ArrayList<>(List.of(question(1), question(2)));
        AssessmentProvenance provenance = new AssessmentProvenance("test:alpha", "version:1");

        QuestionSetExecutionDescriptor descriptor = new QuestionSetExecutionDescriptor(AssessmentSource.AUTHORED, Optional.of(provenance), AssessmentExecutionPolicies.generated(), java.util.Map.of(1L, "qv:a", 2L, "qv:b"), java.util.Optional.of(new ua.passporttrainer.model.PublishedAssessmentDetails("Authored assessment", 1)), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
        QuestionSet questionSet = new QuestionSet(source, descriptor);
        source.clear();

        assertEquals(List.of(1L, 2L), questionSet.questions().stream().map(QuizQuestion::id).toList());
        assertEquals(Optional.of(provenance), questionSet.executionDescriptor().assessmentProvenance());
        assertEquals(java.util.Map.of(1L, "qv:a", 2L, "qv:b"),
                questionSet.executionDescriptor().questionVersionMapping());
        assertThrows(UnsupportedOperationException.class, () -> questionSet.questions().clear());
    }

    @Test
    void rejectsEmptyOrDuplicateQuestionIds() {
        assertThrows(
                IllegalArgumentException.class,
                () -> QuestionSet.generated(List.of())
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> QuestionSet.generated(List.of(question(1), question(1)))
        );
    }

    @Test
    void generatedSetHasNoAuthoredAssessmentProvenance() {
        assertTrue(QuestionSet.generated(List.of(question(1))).executionDescriptor()
                .assessmentProvenance().isEmpty());
    }

    @Test
    void rejectsContradictorySourceProvenanceAndIncompleteOrForeignOrigins() {
        var provenance = Optional.of(new AssessmentProvenance("assessment:a", "publication:a"));
        assertThrows(IllegalArgumentException.class, () -> new QuestionSetExecutionDescriptor(AssessmentSource.GENERATED, provenance, AssessmentExecutionPolicies.generated(), java.util.Map.of(), java.util.Optional.of(new ua.passporttrainer.model.PublishedAssessmentDetails("Authored assessment", 1)), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1));
        assertThrows(IllegalArgumentException.class, () -> new QuestionSetExecutionDescriptor(AssessmentSource.AUTHORED, Optional.empty(), AssessmentExecutionPolicies.generated(), java.util.Map.of(1L, "qv:a"), java.util.Optional.of(new ua.passporttrainer.model.PublishedAssessmentDetails("Authored assessment", 1)), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1));
        var incomplete = new QuestionSetExecutionDescriptor(AssessmentSource.AUTHORED, provenance, AssessmentExecutionPolicies.generated(), java.util.Map.of(1L, "qv:a"), java.util.Optional.of(new ua.passporttrainer.model.PublishedAssessmentDetails("Authored assessment", 1)), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionSet(List.of(question(1), question(2)), incomplete));
        var foreign = new QuestionSetExecutionDescriptor(AssessmentSource.AUTHORED, provenance, AssessmentExecutionPolicies.generated(), java.util.Map.of(3L, "qv:a"), java.util.Optional.of(new ua.passporttrainer.model.PublishedAssessmentDetails("Authored assessment", 1)), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionSet(List.of(question(1)), foreign));
    }

    @Test
    void authoredContentCannotMasqueradeAsGeneratedAndRequiresAuthoredOptions() {
        var prompt = new QuizContent.AuthoredPrompt("prompt:1", "Prompt", Optional.empty(), Optional.empty());
        var options = List.<QuizContent>of(
                new QuizContent.AuthoredOption("option:1", "One", Optional.empty()),
                new QuizContent.AuthoredOption("option:2", "Two", Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new QuizQuestion(
                1, QuizQuestionType.DOCUMENT_TYPE, prompt, options, "option:1"));
        assertThrows(IllegalArgumentException.class, () -> new QuizQuestion(
                1, QuizQuestionType.AUTHORED_MULTIPLE_CHOICE, question(1).subject(), options, "option:1"));
        assertThrows(IllegalArgumentException.class, () -> new QuizQuestion(
                1, QuizQuestionType.AUTHORED_MULTIPLE_CHOICE, prompt, question(1).options(),
                DocumentType.ORDINARY_PASSPORT.name()));
        assertThrows(IllegalArgumentException.class, () -> new QuizQuestion(
                1, QuizQuestionType.AUTHORED_MULTIPLE_CHOICE, prompt, options, "absent-answer"));
    }

    private static QuizQuestion question(long id) {
        return new QuizQuestion(
                id,
                QuizQuestionType.DOCUMENT_TYPE,
                new QuizContent.Document(
                        "document:" + id,
                        "entity:" + id,
                        DocumentType.ORDINARY_PASSPORT,
                        "Document " + id,
                        "image:" + id,
                        "fixtures/" + id + ".jpg"
                ),
                List.of(
                        new QuizContent.DocumentTypeValue(DocumentType.ORDINARY_PASSPORT),
                        new QuizContent.DocumentTypeValue(DocumentType.DIPLOMATIC_PASSPORT)
                ),
                DocumentType.ORDINARY_PASSPORT.name()
        );
    }
}
