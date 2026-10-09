package ua.passporttrainer.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Runtime content shapes; authored content is not a catalogue generation strategy. */
public enum QuizQuestionType {
    PASSPORT_TO_COUNTRY,
    COUNTRY_TO_PASSPORT,
    DOCUMENT_TYPE,
    FIND_ORDINARY_PASSPORT,
    AUTHORED_MULTIPLE_CHOICE;

    private static final Set<QuizQuestionType> GENERATED_TYPES = Collections.unmodifiableSet(
            EnumSet.of(PASSPORT_TO_COUNTRY, COUNTRY_TO_PASSPORT, DOCUMENT_TYPE, FIND_ORDINARY_PASSPORT)
    );

    public static Set<QuizQuestionType> generatedTypes() {
        return GENERATED_TYPES;
    }
}
