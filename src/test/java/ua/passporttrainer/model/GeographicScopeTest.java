package ua.passporttrainer.model;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeographicScopeTest {
    @Test
    void worldAcceptsEveryAttestationWhileEachContinentRequiresNeutralOrExactMatch() {
        for (ContinentCode assessmentContinent : ContinentCode.values()) {
            var scope = GeographicScope.continent(assessmentContinent);
            assertTrue(QuestionApplicability.unclassified().compatibleWith(GeographicScope.world()));
            assertFalse(QuestionApplicability.unclassified().compatibleWith(scope));
            assertTrue(QuestionApplicability.worldOnly().compatibleWith(GeographicScope.world()));
            assertFalse(QuestionApplicability.worldOnly().compatibleWith(scope));
            assertTrue(QuestionApplicability.globalNeutral().compatibleWith(GeographicScope.world()));
            assertTrue(QuestionApplicability.globalNeutral().compatibleWith(scope));
            for (ContinentCode questionContinent : ContinentCode.values()) {
                var applicability = QuestionApplicability.continent(questionContinent);
                assertTrue(applicability.compatibleWith(GeographicScope.world()));
                assertEquals(assessmentContinent == questionContinent, applicability.compatibleWith(scope));
            }
        }
    }

    @Test
    void malformedScopeAndApplicabilityCannotBecomeUnrestrictedSentinels() {
        assertThrows(IllegalArgumentException.class, () -> GeographicScope.fromStorage("WORLD", "EUROPE"));
        assertThrows(NullPointerException.class, () -> GeographicScope.fromStorage("CONTINENT", null));
        assertThrows(IllegalArgumentException.class, () -> GeographicScope.fromStorage("CONTINENT", "ANTARCTICA"));
        assertThrows(IllegalArgumentException.class, () -> new QuestionApplicability(
                QuestionApplicability.Kind.WORLD_ONLY, Optional.of(ContinentCode.EUROPE)));
        assertThrows(IllegalArgumentException.class, () -> new QuestionApplicability(
                QuestionApplicability.Kind.CONTINENT, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> GeographicScopePolicy.LEGACY_WORLD_V1.validate(
                GeographicScope.continent(ContinentCode.EUROPE)));
        assertEquals(GeographicScope.continent(ContinentCode.EUROPE), GeographicScope.fromStorage("CONTINENT", "EUROPE"));
        assertEquals(QuestionApplicability.globalNeutral(), QuestionApplicability.fromStorage("GLOBAL_NEUTRAL", null));
    }
}
