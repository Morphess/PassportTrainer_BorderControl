package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** WORLD has no hidden nullable continent; a regional scope always contains exactly one code. */
public sealed interface GeographicScope permits GeographicScope.World, GeographicScope.Continent {
    enum World implements GeographicScope { INSTANCE }

    record Continent(ContinentCode code) implements GeographicScope {
        public Continent {
            Objects.requireNonNull(code, "code");
        }
    }

    static GeographicScope world() { return World.INSTANCE; }
    static GeographicScope continent(ContinentCode code) { return new Continent(code); }

    default String kind() { return this instanceof Continent ? "CONTINENT" : "WORLD"; }

    default Optional<ContinentCode> continentCode() {
        return this instanceof Continent continent ? Optional.of(continent.code()) : Optional.empty();
    }

    static GeographicScope fromStorage(String kind, String code) {
        Objects.requireNonNull(kind, "kind");
        return switch (kind) {
            case "WORLD" -> {
                if (code != null) throw new IllegalArgumentException("WORLD must not have a continent");
                yield world();
            }
            case "CONTINENT" -> continent(ContinentCode.valueOf(Objects.requireNonNull(code, "code")));
            default -> throw new IllegalArgumentException("Unsupported geographic scope: " + kind);
        };
    }
}
