package ua.passporttrainer.geography;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.repository.sqlite.SQLitePassportRepository;

import static org.junit.jupiter.api.Assertions.*;

class GeographyRegistryTest {
    private static final String UKRAINE = "entity:e5df33a6ff5428d861f6692b7451d534939580c1b0cfd7a2f012fa4f1360f3fb";
    private static final String CYPRUS = "entity:45d33ccbc85c541298629b32854de2f927055cea5d0116f0c7167ea81d507f5c";
    private static final String ORGANIZATION = "entity:90b4deb547bbf4ed3d9716dc1b3522e84eb470c7a5b1ad9e57b96f14cda79246";
    private static final String UNRESOLVED = "entity:fe8541a616c6583dedebd9570edde3a13c79d3ec8c20552a6d679e5e534537b4";
    private final GeographyRegistry registry = GeographyRegistry.defaultRegistry();

    @Test
    void m49AggregationIncludesTerritoriesAndExactlyOneTranscontinentalAssignment() {
        for (String code : List.of("276", "804", "643")) assertEquals(ContinentCode.EUROPE, registry.area(code).orElseThrow().continent().orElseThrow());
        for (String code : List.of("196", "792", "031", "051", "398", "446")) assertEquals(ContinentCode.ASIA, registry.area(code).orElseThrow().continent().orElseThrow());
        assertEquals(ContinentCode.AFRICA, registry.area("818").orElseThrow().continent().orElseThrow());
        for (String code : List.of("840", "484", "052", "060")) assertEquals(ContinentCode.NORTH_AMERICA, registry.area(code).orElseThrow().continent().orElseThrow());
        for (String code : List.of("076", "254")) assertEquals(ContinentCode.SOUTH_AMERICA, registry.area(code).orElseThrow().continent().orElseThrow());
        for (String code : List.of("036", "548", "583", "882")) assertEquals(ContinentCode.OCEANIA, registry.area(code).orElseThrow().continent().orElseThrow());
        assertEquals(ContinentCode.ASIA, registry.entry(CYPRUS).orElseThrow().continent().orElseThrow());
        assertFalse(registry.entityIds(ContinentCode.EUROPE).contains(CYPRUS));
        assertTrue(registry.area("010").orElseThrow().continent().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> ContinentCode.valueOf("ANTARCTICA"));
    }

    @Test
    void regionalFilteringIgnoresLegacyAlternateContinentsAndNeverWidensWorldOnlyIssuers() {
        var ukraine = candidate(UKRAINE, Set.of("continent:asia"));
        var cyprus = candidate(CYPRUS, Set.of("continent:europe", "continent:asia"));
        var organization = candidate(ORGANIZATION, Set.of("continent:africa"));
        var pool = List.of(ukraine, cyprus, organization);
        assertSame(pool, registry.filterEligibleCandidates(pool, GeographicScope.world()));
        assertEquals(List.of(ukraine), registry.filterEligibleCandidates(pool, GeographicScope.continent(ContinentCode.EUROPE)));
        assertEquals(List.of(cyprus), registry.filterEligibleCandidates(pool, GeographicScope.continent(ContinentCode.ASIA)));
        assertEquals(List.of(), registry.filterEligibleCandidates(pool, GeographicScope.continent(ContinentCode.AFRICA)));
        assertEquals(GeographyRegistry.Review.WORLD_ONLY, registry.entry(ORGANIZATION).orElseThrow().review());
    }

    @Test
    void unresolvedAndUnreviewedEligibleIssuersFailRatherThanDisappear() {
        var unknown = candidate("entity:new-issuer", Set.of("continent:europe"));
        var unresolved = candidate(UNRESOLVED, Set.of("continent:asia"));
        var scope = GeographicScope.continent(ContinentCode.EUROPE);
        assertEquals(GeographyException.Reason.UNREVIEWED_ENTITY,
                assertThrows(GeographyException.class, () -> registry.filterEligibleCandidates(List.of(unknown), scope)).reason());
        assertEquals(GeographyException.Reason.UNRESOLVED_ENTITY,
                assertThrows(GeographyException.class, () -> registry.filterEligibleCandidates(List.of(unresolved), scope)).reason());
        assertEquals(List.of(unresolved), registry.filterEligibleCandidates(List.of(unresolved), GeographicScope.world()));
    }

    @Test
    void registryRevisionAndContradictoryAssignmentsAreRejected() {
        var fixture = new GeographyRegistry("different-revision", registry.entries().values());
        assertEquals(GeographyException.Reason.REGISTRY_REVISION_MISMATCH,
                assertThrows(GeographyException.class, () -> fixture.requirePolicy(
                        GeographicScope.continent(ContinentCode.EUROPE), GeographicScopePolicy.M49_SCOPE_V1)).reason());
        var wrong = new GeographyRegistry.Entry("entity:wrong", GeographyRegistry.Review.MAPPED,
                java.util.Optional.of("196"), java.util.Optional.of("145"), java.util.Optional.of(ContinentCode.EUROPE), "Fixture contradiction");
        assertThrows(IllegalArgumentException.class, () -> new GeographyRegistry(registry.revision(), List.of(wrong)));
    }

    @Test
    void everyCatalogueEntityHasReviewAndEveryCurrentlyEligibleIssuerIsResolved() throws Exception {
        var provider = SQLiteConnectionProvider.readOnly(Path.of("data/passport-catalogue/passport-catalogue.sqlite"));
        try (var connection = provider.getConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT id FROM entities ORDER BY id")) {
            while (rows.next()) assertTrue(registry.entry(rows.getString(1)).isPresent(), rows.getString(1));
        }
        var candidates = new SQLitePassportRepository(provider).findQuizEligibleCandidates();
        registry.requireReviewedEligible(candidates);
        for (var candidate : candidates) {
            assertEquals(GeographyRegistry.Review.MAPPED, registry.entry(candidate.entityId()).orElseThrow().review());
            assertEquals(ContinentCode.EUROPE, registry.entry(candidate.entityId()).orElseThrow().continent().orElseThrow());
        }
    }

    private static QuizCandidate candidate(String entity, Set<String> legacyContinents) {
        String document = "document:" + entity;
        String image = "image:" + entity;
        return new QuizCandidate(document, entity, "Issuer", legacyContinents, DocumentType.NATIONAL_ID,
                "Document", image, "fixture.png", "a".repeat(64), ReviewStatus.VERIFIED,
                ReviewStatus.VERIFIED, ReviewStatus.VERIFIED, true, document, image);
    }
}
