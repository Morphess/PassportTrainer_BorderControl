package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** Explicit ADMIN attestation attached to an immutable question version, never inferred from content. */
public record QuestionApplicability(Kind kind, Optional<ContinentCode> continentCode) {
    public enum Kind { UNCLASSIFIED, GLOBAL_NEUTRAL, WORLD_ONLY, CONTINENT }

    public QuestionApplicability {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(continentCode, "continentCode");
        if ((kind == Kind.CONTINENT) != continentCode.isPresent()) {
            throw new IllegalArgumentException("Only CONTINENT applicability requires a continent");
        }
    }

    public static QuestionApplicability unclassified() {
        return new QuestionApplicability(Kind.UNCLASSIFIED, Optional.empty());
    }
    public static QuestionApplicability globalNeutral() {
        return new QuestionApplicability(Kind.GLOBAL_NEUTRAL, Optional.empty());
    }
    public static QuestionApplicability worldOnly() {
        return new QuestionApplicability(Kind.WORLD_ONLY, Optional.empty());
    }
    public static QuestionApplicability continent(ContinentCode code) {
        return new QuestionApplicability(Kind.CONTINENT, Optional.of(code));
    }

    public boolean compatibleWith(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        return scope instanceof GeographicScope.World || kind == Kind.GLOBAL_NEUTRAL
                || (kind == Kind.CONTINENT && continentCode.equals(scope.continentCode()));
    }

    public static QuestionApplicability fromStorage(String kind, String code) {
        return new QuestionApplicability(Kind.valueOf(Objects.requireNonNull(kind, "kind")),
                Optional.ofNullable(code).map(ContinentCode::valueOf));
    }
}
