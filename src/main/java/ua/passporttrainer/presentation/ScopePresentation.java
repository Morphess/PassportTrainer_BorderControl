package ua.passporttrainer.presentation;

import java.util.Objects;
import java.util.ResourceBundle;
import ua.passporttrainer.model.GeographicScope;

/** Shared localized geographic-scope names for map and learner-mode presentation. */
public final class ScopePresentation {
    private final ResourceBundle resources;

    public ScopePresentation(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public String label(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        return resources.getString(scope.continentCode()
                .map(code -> "geography.continent." + code.name())
                .orElse("geography.scope.WORLD"));
    }
}
