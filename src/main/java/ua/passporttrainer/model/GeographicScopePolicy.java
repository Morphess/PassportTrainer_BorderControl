package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** Separate geographic wrapper; does not redefine the GLOBAL_V1 generation recipe. */
public enum GeographicScopePolicy {
    LEGACY_WORLD_V1,
    M49_SCOPE_V1;

    public static final String M49_REGISTRY_REVISION = "UN_M49_2026_10_10_V1";

    public static GeographicScopePolicy forScope(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        return scope instanceof GeographicScope.World ? LEGACY_WORLD_V1 : M49_SCOPE_V1;
    }

    public void validate(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        if (this == LEGACY_WORLD_V1 && !(scope instanceof GeographicScope.World)) {
            throw new IllegalArgumentException("LEGACY_WORLD_V1 requires WORLD scope");
        }
    }

    public Optional<String> registryRevision() {
        return this == M49_SCOPE_V1 ? Optional.of(M49_REGISTRY_REVISION) : Optional.empty();
    }
}
