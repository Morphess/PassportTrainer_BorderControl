package ua.passporttrainer.repository;

import java.util.List;
import java.util.Optional;

import ua.passporttrainer.model.MediaMetadata;

/** Metadata persistence boundary; file and catalogue resolution remain service concerns. */
public interface MediaRepository {

    MediaMetadata create(MediaMetadata media);

    MediaMetadata update(MediaMetadata media);

    /** Removes only an archived uploaded row created during an import that did not complete. */
    void deletePendingImport(String mediaId);

    Optional<MediaMetadata> findById(String mediaId);

    List<MediaMetadata> findAll();
}
