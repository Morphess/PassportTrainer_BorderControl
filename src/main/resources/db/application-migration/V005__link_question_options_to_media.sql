ALTER TABLE question_options
    ADD COLUMN media_id TEXT REFERENCES media_metadata(media_id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT;

CREATE INDEX question_options_media_id_idx
    ON question_options(media_id);
