ALTER TABLE assessments RENAME TO assessments_v006;

CREATE TABLE assessments (
    assessment_id TEXT NOT NULL PRIMARY KEY CHECK (assessment_id <> ''),
    state TEXT NOT NULL CHECK (
        state IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')
    ),
    title TEXT NOT NULL CHECK (title <> ''),
    description TEXT CHECK (description IS NULL OR description <> ''),
    created_by INTEGER NOT NULL CHECK (created_by > 0),
    created_at TEXT NOT NULL CHECK (created_at <> ''),
    updated_at TEXT NOT NULL CHECK (updated_at <> ''),
    FOREIGN KEY (created_by) REFERENCES users(id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
) STRICT;

INSERT INTO assessments (
    assessment_id,
    state,
    title,
    description,
    created_by,
    created_at,
    updated_at
)
SELECT
    assessment_id,
    CASE WHEN state IN ('PUBLISHED', 'UNPUBLISHED') THEN 'DRAFT' ELSE state END,
    title,
    description,
    created_by,
    created_at,
    updated_at
FROM assessments_v006;

DROP TABLE assessments_v006;

CREATE TABLE assessment_drafts (
    assessment_id TEXT NOT NULL PRIMARY KEY CHECK (assessment_id <> ''),
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    ordering_policy TEXT NOT NULL CHECK (
        ordering_policy IN ('FIXED', 'SEEDED_RANDOM')
    ),
    randomize_options INTEGER NOT NULL CHECK (randomize_options IN (0, 1)),
    duration_seconds INTEGER CHECK (
        duration_seconds IS NULL OR duration_seconds > 0
    ),
    pass_threshold_percent INTEGER CHECK (
        pass_threshold_percent IS NULL
        OR pass_threshold_percent BETWEEN 0 AND 100
    ),
    created_by INTEGER NOT NULL CHECK (created_by > 0),
    created_at TEXT NOT NULL CHECK (created_at <> ''),
    updated_by INTEGER NOT NULL CHECK (updated_by > 0),
    updated_at TEXT NOT NULL CHECK (updated_at <> ''),
    FOREIGN KEY (assessment_id) REFERENCES assessments(assessment_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (created_by) REFERENCES users(id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (updated_by) REFERENCES users(id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
) STRICT;

INSERT INTO assessment_drafts (
    assessment_id,
    version_number,
    ordering_policy,
    randomize_options,
    duration_seconds,
    pass_threshold_percent,
    created_by,
    created_at,
    updated_by,
    updated_at
)
SELECT
    assessment_id,
    1,
    'FIXED',
    0,
    NULL,
    NULL,
    created_by,
    created_at,
    created_by,
    updated_at
FROM assessments
WHERE state = 'DRAFT';

CREATE TABLE assessment_draft_questions (
    assessment_id TEXT NOT NULL CHECK (assessment_id <> ''),
    display_order INTEGER NOT NULL CHECK (display_order >= 0),
    question_version_id TEXT NOT NULL CHECK (question_version_id <> ''),
    PRIMARY KEY (assessment_id, display_order),
    UNIQUE (assessment_id, question_version_id),
    FOREIGN KEY (assessment_id) REFERENCES assessment_drafts(assessment_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (question_version_id) REFERENCES question_versions(version_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
) STRICT;

CREATE TABLE assessment_versions (
    version_id TEXT NOT NULL PRIMARY KEY CHECK (version_id <> ''),
    assessment_id TEXT NOT NULL CHECK (assessment_id <> ''),
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    title TEXT NOT NULL CHECK (title <> ''),
    description TEXT CHECK (description IS NULL OR description <> ''),
    question_count INTEGER NOT NULL CHECK (question_count > 0),
    ordering_policy TEXT NOT NULL CHECK (
        ordering_policy IN ('FIXED', 'SEEDED_RANDOM')
    ),
    randomize_options INTEGER NOT NULL CHECK (randomize_options IN (0, 1)),
    duration_seconds INTEGER CHECK (
        duration_seconds IS NULL OR duration_seconds > 0
    ),
    pass_threshold_percent INTEGER CHECK (
        pass_threshold_percent IS NULL
        OR pass_threshold_percent BETWEEN 0 AND 100
    ),
    created_by INTEGER NOT NULL CHECK (created_by > 0),
    created_at TEXT NOT NULL CHECK (created_at <> ''),
    published_by INTEGER NOT NULL CHECK (published_by > 0),
    published_at TEXT NOT NULL CHECK (published_at <> ''),
    UNIQUE (assessment_id, version_number),
    FOREIGN KEY (assessment_id) REFERENCES assessments(assessment_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (created_by) REFERENCES users(id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (published_by) REFERENCES users(id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
) STRICT;

CREATE TABLE assessment_version_questions (
    version_id TEXT NOT NULL CHECK (version_id <> ''),
    display_order INTEGER NOT NULL CHECK (display_order >= 0),
    question_version_id TEXT NOT NULL CHECK (question_version_id <> ''),
    PRIMARY KEY (version_id, display_order),
    UNIQUE (version_id, question_version_id),
    FOREIGN KEY (version_id) REFERENCES assessment_versions(version_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    FOREIGN KEY (question_version_id) REFERENCES question_versions(version_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
) STRICT;

CREATE INDEX assessment_versions_assessment_idx
    ON assessment_versions(assessment_id, version_number);
