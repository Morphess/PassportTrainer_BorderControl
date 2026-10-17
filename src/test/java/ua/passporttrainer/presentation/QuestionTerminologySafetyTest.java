package ua.passporttrainer.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.terminology.TerminologyRegistry;

import static org.junit.jupiter.api.Assertions.*;

class QuestionTerminologySafetyTest {
    private static final TerminologyRegistry REGISTRY = TerminologyRegistry.defaultRegistry();
    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle("i18n.messages");
    private static final QuestionPresentationMapper MAPPER = new QuestionPresentationMapper(RESOURCES,
            new DocumentTerminologyPresentation(REGISTRY, RESOURCES));
    private static final List<TerminologyRegistry.Entry> DOCUMENTS = List.of(
            entry("0230c4a05f412767edb489ec9ca3b9a2b62929868eaca536fbf13a042a147ed1"),
            entry("68491e4206ba99d34e64052a2444f29faa105afc84246067c5ad942b7be45e3c"),
            entry("f6f01072f636f0332fa3e961485878f4d51f11722e40cfc1f335b78cd77023e5"),
            entry("9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065"));

    @ParameterizedTest
    @EnumSource(value = QuizQuestionType.class, names = "AUTHORED_MULTIPLE_CHOICE", mode = EnumSource.Mode.EXCLUDE)
    void exactNamesAndHiddenMetadataAppearOnlyInExplicitPostAnswerDisclosure(QuizQuestionType type) {
        QuizQuestion question = question(type);
        var presentation = MAPPER.map(question);
        String beforeAnswer = presentation.prompt() + "\n" + presentation.subject().text() + "\n"
                + String.join("\n", presentation.options().stream().map(QuestionOptionPresentation::label).toList());
        assertFalse(beforeAnswer.contains("HIDDEN LEGACY METADATA"));
        assertFalse(beforeAnswer.toLowerCase(java.util.Locale.ROOT).contains("звичайний паспорт"));
        for (var entry : DOCUMENTS) {
            assertFalse(beforeAnswer.contains(entry.ukrainianName()));
            assertFalse(beforeAnswer.contains(entry.originalName()));
            assertFalse(beforeAnswer.contains(entry.documentId()));
        }
        for (var legacy : DocumentType.values()) assertFalse(beforeAnswer.contains(legacy.name()));
        assertEquals(question.options().stream().map(QuizContent::id).toList(),
                presentation.options().stream().map(QuestionOptionPresentation::optionId).toList());
        if (type == QuizQuestionType.DOCUMENT_TYPE) {
            assertEquals(4, presentation.options().stream().map(QuestionOptionPresentation::label).distinct().count(),
                    "Distinct classification answers must not collapse into one universal passport name");
        }
        if (type == QuizQuestionType.FIND_ORDINARY_PASSPORT) {
            assertTrue(presentation.subject().text().contains("міжнародних поїздок"),
                    "A national identity document may itself be officially named a passport; purpose must disambiguate the task");
        }
        String disclosure = MAPPER.disclosureForFeedback(question);
        assertTrue(disclosure.contains("Паспорт Німеччини"));
        assertTrue(disclosure.contains("Reisepass"));
        assertFalse(disclosure.contains("Службовий паспорт Франції"), "Disclosure must resolve the correct document, not the first option");
    }

    private static QuizQuestion question(QuizQuestionType type) {
        List<QuizContent> documents = DOCUMENTS.stream().map(entry -> (QuizContent) new QuizContent.Document(
                entry.documentId(), entry.entityId(), entry.legacyType(), "HIDDEN LEGACY METADATA",
                "image:" + entry.documentId().substring("document:".length()), "fixtures/" + entry.documentId() + ".png"))
                .toList();
        QuizContent.Document subject = (QuizContent.Document) documents.get(2);
        return switch (type) {
            case PASSPORT_TO_COUNTRY -> new QuizQuestion(1, type, subject, List.of(
                    new QuizContent.Country(DOCUMENTS.get(0).entityId(), "Франція"),
                    new QuizContent.Country(DOCUMENTS.get(1).entityId(), "Ірландія"),
                    new QuizContent.Country(subject.entityId(), "Німеччина"),
                    new QuizContent.Country(DOCUMENTS.get(3).entityId(), "Україна")), subject.entityId());
            case COUNTRY_TO_PASSPORT -> new QuizQuestion(1, type,
                    new QuizContent.Country(subject.entityId(), "Німеччина"), documents, subject.id());
            case DOCUMENT_TYPE -> new QuizQuestion(1, type, subject,
                    Arrays.stream(DocumentType.values()).filter(value -> value != DocumentType.UNKNOWN)
                            .map(value -> (QuizContent) new QuizContent.DocumentTypeValue(value)).toList(),
                    DocumentType.ORDINARY_PASSPORT.name());
            case FIND_ORDINARY_PASSPORT -> new QuizQuestion(1, type,
                    new QuizContent.DocumentTypeValue(DocumentType.ORDINARY_PASSPORT), documents, subject.id());
            case AUTHORED_MULTIPLE_CHOICE -> throw new IllegalArgumentException("Generated-only fixture");
        };
    }

    private static TerminologyRegistry.Entry entry(String suffix) {
        return REGISTRY.entry("document:" + suffix).orElseThrow();
    }
}
