package ua.passporttrainer.terminology;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.presentation.DocumentTerminologyPresentation;

import static org.junit.jupiter.api.Assertions.*;

class TerminologyRegistryTest {
    private static final TerminologyRegistry REGISTRY = TerminologyRegistry.defaultRegistry();
    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle("i18n.messages");
    private static final DocumentTerminologyPresentation LABELS = new DocumentTerminologyPresentation(REGISTRY, RESOURCES);
    private static final String UKRAINIAN_ID = "document:9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065";
    private static final String UKRAINIAN_TRAVEL = "document:7178c140891cb188ab5002329b92551b67bc00de14764b008f71a8f5d2c66dc5";
    private static final String GERMAN_SERVICE = "document:2a3b81c00ac88e6ae4c88de499ea4634df1d1d1f9b01f9d2bb8046fa4fa3e130";
    private static final String IRISH_CARD = "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee";
    private static final String SOUTH_AFRICA = "document:7c41b42d164fa51900f94a1c912e474cc530311a3ca2bf800f43092cab83af7e";

    @Test
    void statutoryUkrainianIdentityAndForeignTravelNamesRemainLegallyDistinct() {
        var identity = REGISTRY.entry(UKRAINIAN_ID).orElseThrow();
        var travel = REGISTRY.entry(UKRAINIAN_TRAVEL).orElseThrow();
        assertEquals("Паспорт громадянина України", identity.ukrainianName());
        assertEquals("Паспорт громадянина України для виїзду за кордон", travel.ukrainianName());
        assertEquals(TerminologyRegistry.Category.NATIONAL_ID, identity.category());
        assertEquals(TerminologyRegistry.Category.PASSPORT, travel.category());
        assertEquals(TerminologyRegistry.NameKind.OFFICIAL_UK, identity.nameKind());
        assertNotEquals(LABELS.document(identity.documentId()).category(), LABELS.document(travel.documentId()).category());
        var passportLabel = LABELS.document(travel.documentId());
        assertEquals("Паспорт", passportLabel.category(), "A document category is not a PRADO code or national name");
        assertFalse(passportLabel.name().contains("PRADO"));
        assertTrue((passportLabel.detail() + passportLabel.sourceReference()).contains("A/O"),
                "Classification codes remain explanatory metadata, not the document's name/category");
        assertTrue(passportLabel.sourceReference().contains("prado-glossary.pdf"));
    }

    @Test
    void foreignOriginalSurvivesAndUkrainianTranslationIsNotClaimedAsOfficial() {
        var entry = REGISTRY.entry(GERMAN_SERVICE).orElseThrow();
        assertEquals("Dienstpass", entry.originalName());
        assertEquals(TerminologyRegistry.NameKind.CONTROLLED_TRANSLATION, entry.nameKind());
        var label = LABELS.document(entry.documentId());
        assertTrue(label.detail().contains("Dienstpass"));
        assertTrue(label.detail().contains("Контрольований переклад"));
        assertTrue(label.sourceReference().contains("gesetze-im-internet.de/passv_2007/__15.html"));
        // A source-backed category/name does not establish an unreviewed cover's precise edition.
        assertTrue(REGISTRY.entry("document:2158b8458ae5b70d4a29def2f2c197f6b2a49b646deb2731f96e7c00eb3ca773")
                .orElseThrow().edition().isEmpty());
    }

    @Test
    void absentAndUnconfirmedEvidenceCannotDisplayAnUnverifiedLegalName() {
        var known = REGISTRY.entry(GERMAN_SERVICE).orElseThrow();
        var unconfirmed = copy(known, List.of(URI.create("https://offline.invalid/unverified")),
                TerminologyRegistry.VerificationStatus.UNCONFIRMED);
        var labels = new DocumentTerminologyPresentation(new TerminologyRegistry("UNCONFIRMED_FIXTURE", List.of(unconfirmed)), RESOURCES);
        var hidden = labels.document(known.documentId());
        assertEquals(labels.document("document:unknown"), hidden);
        assertFalse(hidden.name().contains(known.ukrainianName()));
        assertFalse(hidden.detail().contains("Dienstpass"));
        assertTrue(hidden.sourceReference().isEmpty());
    }

    @Test
    void passportCardRecommendationExplicitlyReportsRatherThanChangesLegacyClassification() {
        var entry = REGISTRY.entry(IRISH_CARD).orElseThrow();
        assertEquals("Passport Card", entry.originalName());
        assertEquals(DocumentType.NATIONAL_ID, entry.legacyType());
        assertEquals(TerminologyRegistry.Category.PASSPORT_CARD, entry.category());
        assertTrue(entry.classificationConflict());
        assertTrue(LABELS.document(IRISH_CARD).classificationConflict());
        assertTrue(LABELS.document(IRISH_CARD).detail().contains(LABELS.classificationLabel(DocumentType.NATIONAL_ID)));
        assertFalse(LABELS.document(IRISH_CARD).detail().contains("NATIONAL_ID"));
    }

    @Test
    void historicalEditionDoesNotAssertIndividualExpiryOrCurrentValidity() {
        var entry = REGISTRY.entry(SOUTH_AFRICA).orElseThrow();
        assertEquals(TerminologyRegistry.HistoricalStatus.HISTORICAL_MODEL, entry.historicalStatus());
        assertEquals("1996-05-22", entry.firstIssued());
        var label = LABELS.document(SOUTH_AFRICA);
        assertTrue(label.historical());
        assertTrue(label.detail().contains("1996"));
        assertTrue(label.detail().contains("чинність не встановлена"));
        assertFalse(label.detail().contains("недійсний"));
        assertFalse(label.detail().contains("прострочений"));
    }

    @Test
    void offlinePackagedResolutionDoesNotExposeLegacyCodesOrInventOneUniversalName() {
        for (var entry : REGISTRY.entries().values()) {
            var label = LABELS.document(entry.documentId());
            String display = label.name() + "\n" + label.detail() + "\n" + label.category();
            assertFalse(display.toLowerCase(Locale.ROOT).contains("звичайний паспорт"));
            assertFalse(display.contains(entry.documentId()));
            for (var type : DocumentType.values()) assertFalse(display.contains(type.name()));
        }
        // Even a confirmed source reference is an offline citation, not a runtime fetch.
        var entry = REGISTRY.entry(GERMAN_SERVICE).orElseThrow();
        var offline = new TerminologyRegistry("OFFLINE_FIXTURE", List.of(copy(entry,
                List.of(URI.create("https://offline.invalid/source")), TerminologyRegistry.VerificationStatus.SOURCE_CONFIRMED)));
        assertEquals("Службовий паспорт Німеччини", new DocumentTerminologyPresentation(offline, RESOURCES)
                .document(GERMAN_SERVICE).name());
    }

    @ParameterizedTest
    @ValueSource(strings = {"file:///private/source", "http://authority.example/source", "/relative/source", "https://user@authority.example/source"})
    void sourceReferencesCannotBePrivatePathsOrCredentialBearingUrls(String source) {
        assertThrows(IllegalArgumentException.class, () -> copy(REGISTRY.entry(GERMAN_SERVICE).orElseThrow(),
                List.of(URI.create(source)), TerminologyRegistry.VerificationStatus.SOURCE_CONFIRMED));
    }

    private static TerminologyRegistry.Entry copy(TerminologyRegistry.Entry entry, List<URI> sources,
                                                   TerminologyRegistry.VerificationStatus status) {
        return new TerminologyRegistry.Entry(entry.documentId(), entry.entityId(), entry.legacyType(),
                entry.originalName(), entry.ukrainianName(), entry.nameKind(), entry.category(),
                entry.sourceAuthority(), sources, entry.verifiedDate(), entry.edition(), entry.firstIssued(),
                entry.historicalStatus(), status);
    }
}
