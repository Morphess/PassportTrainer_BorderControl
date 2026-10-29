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
    @org.junit.jupiter.params.provider.CsvSource(value = {
            "9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065|Внутрішній паспорт (ID-картка)|Паспорт громадянина України",
            "129a7e243d616c9e4618e86c742c5f2ba2a3d0dbe41c20f2f68dc183c7e9eb87|Посвідчення особи Німеччини|Personalausweis",
            "ac503401df0b323e5564b4df1b2c145424ceafe66f3467d28bbea3b60f572181|Національна картка посвідчення особи Франції|Carte nationale d’identité"
    }, delimiter = '|')
    void identityCardNamesDoNotBecomeUniversalUkrainianInternalPassports(
            String suffix, String expectedChoice, String formalDisclosure) {
        var entry = entry(suffix);
        var question = typeQuestion(new QuizContent.Document(entry.documentId(), entry.entityId(),
                entry.legacyType(), "HIDDEN LEGACY METADATA", "image:" + suffix, "fixtures/card.png"));
        var presentation = MAPPER.map(question);
        String correct = presentation.options().stream()
                .filter(option -> option.optionId().equals(question.correctAnswerId()))
                .findFirst().orElseThrow().label();
        assertEquals(expectedChoice, correct);
        assertEquals(4, presentation.options().stream().map(QuestionOptionPresentation::label).distinct().count());
        assertTrue(presentation.subject().text().isEmpty());
        assertFalse(presentation.options().stream().anyMatch(option -> option.label().contains("HIDDEN")));
        assertTrue(MAPPER.disclosureForFeedback(question).contains(formalDisclosure));
        if (!suffix.startsWith("9ee889")) {
            assertFalse(presentation.options().stream()
                    .anyMatch(option -> option.label().contains("Внутрішній паспорт")));
        }
    }

    @org.junit.jupiter.api.Test
    void ukrainianChoicesKeepFourDistinctStatutoryDocumentKindsAndAnExplicitEducationalShortName() {
        var document = entry("9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065");
        var question = typeQuestion(new QuizContent.Document(document.documentId(), document.entityId(),
                document.legacyType(), "HIDDEN LEGACY METADATA", "image:ukrainian-card", "fixtures/card.png"));
        var labels = MAPPER.map(question).options().stream().map(QuestionOptionPresentation::label)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.Set.of("Паспорт громадянина України для виїзду за кордон",
                "Дипломатичний паспорт України", "Службовий паспорт України",
                "Внутрішній паспорт (ID-картка)"), labels);
        assertEquals("Паспорт громадянина України", document.ukrainianName(),
                "The educational alias must not replace the formal registry designation");
    }

    @org.junit.jupiter.api.Test
    void unknownIdentityCardsDoNotInheritASpecificStatesLegalName() {
        var unknown = new QuizContent.Document("unknown-document", "unknown-issuer", DocumentType.NATIONAL_ID,
                "HIDDEN LEGACY METADATA", "unknown-image", "fixtures/unknown.png");
        var question = typeQuestion(unknown);
        var presentation = MAPPER.map(question);
        assertEquals("Ідентифікаційна картка", presentation.options().stream()
                .filter(option -> option.optionId().equals(question.correctAnswerId())).findFirst().orElseThrow().label());
        assertFalse(presentation.options().stream().anyMatch(option -> option.label().contains("України")
                || option.label().contains("Внутрішній паспорт")));
    }

    @org.junit.jupiter.api.Test
    void unconfirmedCardEvidenceCannotActivateTheEducationalAliasOrFormalDisclosure() {
        var known = entry("9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065");
        var unconfirmed = new TerminologyRegistry.Entry(known.documentId(), known.entityId(), known.legacyType(),
                known.originalName(), known.ukrainianName(), known.nameKind(), known.category(),
                known.sourceAuthority(), known.sources(), known.verifiedDate(), known.edition(), known.firstIssued(),
                known.historicalStatus(), TerminologyRegistry.VerificationStatus.UNCONFIRMED);
        var mapper = new QuestionPresentationMapper(RESOURCES, new DocumentTerminologyPresentation(
                new TerminologyRegistry("UNCONFIRMED_CARD_FIXTURE", List.of(unconfirmed)), RESOURCES));
        var question = typeQuestion(new QuizContent.Document(known.documentId(), known.entityId(),
                known.legacyType(), "HIDDEN LEGACY METADATA", "image:unconfirmed", "fixtures/card.png"));
        var presentation = mapper.map(question);
        assertEquals("Ідентифікаційна картка", presentation.options().stream()
                .filter(option -> option.optionId().equals(question.correctAnswerId())).findFirst().orElseThrow().label());
        assertFalse(mapper.disclosureForFeedback(question).contains("Паспорт громадянина України"));
        assertFalse(presentation.options().stream().anyMatch(option -> option.label().contains("Внутрішній паспорт")));
    }

    @org.junit.jupiter.api.Test
    void realGeneratedFamiliesKeepUnambiguousFourChoicesAndStableAnswerIdentities() {
        var repository = new ua.passporttrainer.repository.sqlite.SQLitePassportRepository(
                ua.passporttrainer.database.SQLiteConnectionProvider.readOnly(
                        java.nio.file.Path.of("data/passport-catalogue/passport-catalogue.sqlite")));
        var generator = new ua.passporttrainer.service.QuizGenerationService(repository, java.time.Clock.systemUTC());
        for (var type : QuizQuestionType.generatedTypes()) {
            for (long seed = 0; seed < 16; seed++) {
                var scope = ua.passporttrainer.model.GeographicScope.world();
                var request = new ua.passporttrainer.model.QuizGenerationRequest(1, 0,
                        ua.passporttrainer.model.QuizMode.TRAINING, 1, 4, java.util.Set.of(type),
                        java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), seed,
                        scope, ua.passporttrainer.model.GeographicScopePolicy.forScope(scope));
                var question = generator.generate(request).questions().getFirst();
                var presentation = MAPPER.map(question);
                assertEquals(4, presentation.options().stream()
                        .map(QuestionOptionPresentation::label).distinct().count());
                assertEquals(question.options().stream().map(QuizContent::id).toList(),
                        presentation.options().stream().map(QuestionOptionPresentation::optionId).toList());
                assertEquals(1, presentation.options().stream()
                        .filter(option -> option.optionId().equals(question.correctAnswerId())).count());
                String visible = presentation.prompt() + presentation.subject().text()
                        + presentation.options().stream().map(QuestionOptionPresentation::label).toList();
                assertFalse(visible.contains("не дипломатичний") || visible.contains("не службовий"));
                for (var code : DocumentType.values()) assertFalse(visible.contains(code.name()));
                if (type == QuizQuestionType.FIND_ORDINARY_PASSPORT) {
                    assertEquals(1, question.options().stream().map(QuizContent.Document.class::cast)
                            .filter(option -> option.documentType() == DocumentType.ORDINARY_PASSPORT).count());
                }
            }
        }
    }

    @org.junit.jupiter.api.Test
    void nationalDesignationQuestionsDoNotReplaceVerifiedForeignNamesWithPradoCodes() {
        var subject = (QuizContent.Document) question(QuizQuestionType.DOCUMENT_TYPE).subject();
        var presentation = MAPPER.map(typeQuestion(subject));
        assertFalse(presentation.prompt().contains("PRADO"));
        assertEquals(java.util.Set.of("Паспорт Німеччини", "Дипломатичний паспорт Німеччини",
                        "Службовий паспорт Німеччини", "Посвідчення особи Німеччини"),
                presentation.options().stream().map(QuestionOptionPresentation::label)
                        .collect(java.util.stream.Collectors.toSet()));
        assertEquals(DocumentType.ORDINARY_PASSPORT.name(), presentation.options().stream()
                .filter(option -> option.label().equals("Паспорт Німеччини")).findFirst().orElseThrow().optionId());
        assertTrue(presentation.subject().text().isEmpty(), "Names are answer alternatives, never an image caption");
    }

    @org.junit.jupiter.api.Test
    void absentPassportDesignationUsesExplicitPradoClassificationWithoutInventingNationalNames() {
        var entry = entry("20843a7d4529b269e0d2843ae3d7f0d9d3d29cece62b42b95a1722beaf569090");
        var question = typeQuestion(new QuizContent.Document(entry.documentId(), entry.entityId(), entry.legacyType(),
                "HIDDEN LEGACY METADATA", "image:botswana", "fixtures/botswana.png"));
        var presentation = MAPPER.map(question);
        assertTrue(presentation.prompt().contains("PRADO"), "A classification answer requires an explicit scheme");
        assertTrue(presentation.options().stream().filter(option -> option.optionId().equals("ORDINARY_PASSPORT"))
                .findFirst().orElseThrow().label().matches(".*типу\\s+O\\b.*PRADO.*"));
        assertFalse(presentation.options().stream().anyMatch(option -> option.label().contains("Ботсван")));
        assertEquals("DIPLOMATIC_PASSPORT", question.correctAnswerId());
        assertEquals(4, presentation.options().stream().map(QuestionOptionPresentation::label).distinct().count());
        assertTrue(MAPPER.disclosureForFeedback(question).contains("Дипломатичний паспорт Ботсвани"));
    }

    @org.junit.jupiter.api.Test
    void pradoImageSelectionNamesTheSchemeAndTargetTypeWithoutExposingTheImageKey() {
        var question = question(QuizQuestionType.FIND_ORDINARY_PASSPORT);
        var presentation = MAPPER.map(question);
        String instruction = presentation.subject().text();
        assertTrue(instruction.contains("PRADO"));
        assertTrue(instruction.matches(".*типу\\s+O\\b.*"), "Type O must be understandable, not unexplained A/O shorthand");
        assertFalse(instruction.contains("A/O"));
        assertEquals(1, question.options().stream().map(QuizContent.Document.class::cast)
                .filter(document -> document.documentType() == DocumentType.ORDINARY_PASSPORT).count());
        assertTrue(presentation.options().stream().allMatch(option -> option.imageOption()
                && !option.label().contains("Німеччини") && !option.label().contains("Reisepass")));
    }

    private static QuizQuestion typeQuestion(QuizContent.Document subject) {
        return new QuizQuestion(1, QuizQuestionType.DOCUMENT_TYPE, subject,
                Arrays.stream(DocumentType.values()).filter(type -> type != DocumentType.UNKNOWN)
                        .map(type -> (QuizContent) new QuizContent.DocumentTypeValue(type)).toList(),
                subject.documentType().name());
    }

    @ParameterizedTest
    @EnumSource(value = QuizQuestionType.class, names = "AUTHORED_MULTIPLE_CHOICE", mode = EnumSource.Mode.EXCLUDE)
    void imageMetadataAndFeedbackStayGatedWhileTypeChoicesMayUseVerifiedNames(QuizQuestionType type) {
        QuizQuestion question = question(type);
        var presentation = MAPPER.map(question);
        String beforeAnswer = presentation.prompt() + "\n" + presentation.subject().text() + "\n"
                + String.join("\n", presentation.options().stream().map(QuestionOptionPresentation::label).toList());
        String undisclosedMetadata = type == QuizQuestionType.DOCUMENT_TYPE
                ? presentation.prompt() + "\n" + presentation.subject().text() : beforeAnswer;
        assertFalse(beforeAnswer.contains("HIDDEN LEGACY METADATA"));
        assertFalse(beforeAnswer.toLowerCase(java.util.Locale.ROOT).contains("звичайний паспорт"));
        for (var entry : DOCUMENTS) {
            assertFalse(undisclosedMetadata.contains(entry.ukrainianName()));
            assertFalse(undisclosedMetadata.contains(entry.originalName()));
            assertFalse(beforeAnswer.contains(entry.documentId()));
        }
        for (var legacy : DocumentType.values()) assertFalse(beforeAnswer.contains(legacy.name()));
        assertEquals(question.options().stream().map(QuizContent::id).toList(),
                presentation.options().stream().map(QuestionOptionPresentation::optionId).toList());
        if (type == QuizQuestionType.DOCUMENT_TYPE) {
            assertEquals(4, presentation.options().stream().map(QuestionOptionPresentation::label).distinct().count(),
                    "Distinct classification answers must not collapse into one universal passport name");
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
