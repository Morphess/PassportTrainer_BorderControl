ALTER TABLE media_metadata
    ADD COLUMN width_pixels INTEGER
        CHECK (width_pixels IS NULL OR width_pixels > 0);

ALTER TABLE media_metadata
    ADD COLUMN height_pixels INTEGER
        CHECK (height_pixels IS NULL OR height_pixels > 0)
        CHECK (
            (width_pixels IS NULL AND height_pixels IS NULL)
            OR (width_pixels IS NOT NULL AND height_pixels IS NOT NULL)
        );
