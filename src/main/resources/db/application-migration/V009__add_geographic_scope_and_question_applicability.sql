ALTER TABLE assessment_drafts ADD COLUMN geographic_scope_kind TEXT NOT NULL DEFAULT 'WORLD'
    CHECK (geographic_scope_kind IN ('WORLD', 'CONTINENT'));
ALTER TABLE assessment_drafts ADD COLUMN continent_code TEXT
    CHECK (
        (geographic_scope_kind = 'WORLD' AND continent_code IS NULL)
        OR (geographic_scope_kind = 'CONTINENT' AND continent_code IS NOT NULL
            AND continent_code IN ('EUROPE', 'ASIA', 'AFRICA', 'NORTH_AMERICA', 'SOUTH_AMERICA', 'OCEANIA'))
    );
ALTER TABLE assessment_drafts ADD COLUMN scope_policy TEXT NOT NULL DEFAULT 'LEGACY_WORLD_V1'
    CHECK (scope_policy IN ('LEGACY_WORLD_V1', 'M49_SCOPE_V1'))
    CHECK (scope_policy <> 'LEGACY_WORLD_V1' OR geographic_scope_kind = 'WORLD');

ALTER TABLE assessment_versions ADD COLUMN geographic_scope_kind TEXT NOT NULL DEFAULT 'WORLD'
    CHECK (geographic_scope_kind IN ('WORLD', 'CONTINENT'));
ALTER TABLE assessment_versions ADD COLUMN continent_code TEXT
    CHECK (
        (geographic_scope_kind = 'WORLD' AND continent_code IS NULL)
        OR (geographic_scope_kind = 'CONTINENT' AND continent_code IS NOT NULL
            AND continent_code IN ('EUROPE', 'ASIA', 'AFRICA', 'NORTH_AMERICA', 'SOUTH_AMERICA', 'OCEANIA'))
    );
ALTER TABLE assessment_versions ADD COLUMN scope_policy TEXT NOT NULL DEFAULT 'LEGACY_WORLD_V1'
    CHECK (scope_policy IN ('LEGACY_WORLD_V1', 'M49_SCOPE_V1'))
    CHECK (scope_policy <> 'LEGACY_WORLD_V1' OR geographic_scope_kind = 'WORLD');

ALTER TABLE question_versions ADD COLUMN applicability_kind TEXT NOT NULL DEFAULT 'UNCLASSIFIED'
    CHECK (applicability_kind IN ('UNCLASSIFIED', 'GLOBAL_NEUTRAL', 'WORLD_ONLY', 'CONTINENT'));
ALTER TABLE question_versions ADD COLUMN continent_code TEXT
    CHECK (
        (applicability_kind IN ('UNCLASSIFIED', 'GLOBAL_NEUTRAL', 'WORLD_ONLY') AND continent_code IS NULL)
        OR (applicability_kind = 'CONTINENT' AND continent_code IS NOT NULL
            AND continent_code IN ('EUROPE', 'ASIA', 'AFRICA', 'NORTH_AMERICA', 'SOUTH_AMERICA', 'OCEANIA'))
    );

CREATE TRIGGER assessment_version_geography_immutable
BEFORE UPDATE OF geographic_scope_kind, continent_code, scope_policy ON assessment_versions
WHEN OLD.geographic_scope_kind IS NOT NEW.geographic_scope_kind
    OR OLD.continent_code IS NOT NEW.continent_code
    OR OLD.scope_policy IS NOT NEW.scope_policy
BEGIN
    SELECT RAISE(ABORT, 'Published geographic scope is immutable');
END;

CREATE TRIGGER question_version_applicability_immutable
BEFORE UPDATE OF applicability_kind, continent_code ON question_versions
WHEN OLD.applicability_kind IS NOT NEW.applicability_kind
    OR OLD.continent_code IS NOT NEW.continent_code
BEGIN
    SELECT RAISE(ABORT, 'Question version applicability is immutable');
END;
