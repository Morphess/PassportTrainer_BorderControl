ALTER TABLE question_versions
    ADD COLUMN media_id TEXT REFERENCES media_metadata(media_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT;

CREATE INDEX question_versions_media_id_idx
    ON question_versions(media_id);
