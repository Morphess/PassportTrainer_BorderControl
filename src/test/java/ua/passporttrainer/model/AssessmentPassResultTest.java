package ua.passporttrainer.model;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentPassResultTest {
    @Test
    void absentThresholdDoesNotJudgeCompletedScore() {
        assertTrue(AssessmentPassResult.evaluate(0, 4, OptionalInt.empty()).isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "0, 4, 0, true",
            "0, 4, 100, false",
            "4, 4, 100, true",
            "1, 4, 50, false",
            "2, 4, 50, true",
            "3, 4, 50, true",
            "2, 3, 67, false",
            "1, 3, 33, true"
    })
    void evaluatesExactUnroundedPercentageInclusively(int correct, int total, int threshold, boolean passed) {
        var result = AssessmentPassResult.evaluate(correct, total, OptionalInt.of(threshold)).orElseThrow();
        assertEquals(threshold, result.thresholdPercent());
        assertEquals(passed, result.passed());
    }
}
