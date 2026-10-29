package ua.passporttrainer.model;

/** Explicit immutable source selection; no controller or global source inference. */
public sealed interface AssessmentExecutionDefinition permits
        GeneratedExecutionDefinition, PublishedAssessmentExecutionDefinition,
        HybridAssessmentExecutionDefinition, ScopedPublishedAssessmentExecutionDefinition {

    AssessmentSource source();
}
