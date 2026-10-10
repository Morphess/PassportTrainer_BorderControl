ALTER TABLE assessment_drafts ADD COLUMN generated_question_count INTEGER
    CHECK (generated_question_count IS NULL OR generated_question_count BETWEEN 1 AND 2147483647);
ALTER TABLE assessment_drafts ADD COLUMN generation_policy_id TEXT
    CHECK (
        (generated_question_count IS NULL AND generation_policy_id IS NULL)
        OR (generated_question_count IS NOT NULL AND generation_policy_id IS NOT NULL
            AND generation_policy_id = 'GLOBAL_V1')
    );

ALTER TABLE assessment_versions ADD COLUMN generated_question_count INTEGER
    CHECK (generated_question_count IS NULL OR generated_question_count BETWEEN 1 AND 2147483647);
ALTER TABLE assessment_versions ADD COLUMN generation_policy_id TEXT
    CHECK (
        (generated_question_count IS NULL AND generation_policy_id IS NULL)
        OR (generated_question_count IS NOT NULL AND generation_policy_id IS NOT NULL
            AND generation_policy_id = 'GLOBAL_V1'
            AND question_count + generated_question_count <= 2147483647)
    );

CREATE TRIGGER assessment_version_generated_component_immutable
BEFORE UPDATE OF generated_question_count, generation_policy_id ON assessment_versions
WHEN OLD.generated_question_count IS NOT NEW.generated_question_count
    OR OLD.generation_policy_id IS NOT NEW.generation_policy_id
BEGIN
    SELECT RAISE(ABORT, 'Published generated components are immutable');
END;

CREATE TRIGGER assessment_hybrid_version_no_delete
BEFORE DELETE ON assessment_versions
WHEN OLD.generated_question_count IS NOT NULL
BEGIN
    SELECT RAISE(ABORT, 'Published hybrid versions must be retained');
END;
