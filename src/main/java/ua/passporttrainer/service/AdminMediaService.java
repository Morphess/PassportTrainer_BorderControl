package ua.passporttrainer.service;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Supplier;

import ua.passporttrainer.media.ManagedMediaResolver;
import ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy;
import ua.passporttrainer.media.ManagedMediaStorage;
import ua.passporttrainer.media.ManagedMediaStorage.StagedImage;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.MediaReferenceType;
import ua.passporttrainer.repository.MediaRepository;
import ua.passporttrainer.security.AuthenticatedUser;

/** Authorization-aware import and metadata boundary for ADMIN-authored media. */
public final class AdminMediaService {

    private final AuthorizationService authorizationService;
    private final MediaRepository mediaRepository;
    private final ManagedMediaStorage mediaStorage;
    private final ManagedMediaResolver mediaResolver;
    private final Clock clock;
    private final Supplier<String> idSupplier;

    public AdminMediaService(
            AuthorizationService authorizationService,
            MediaRepository mediaRepository,
            ManagedMediaStorage mediaStorage,
            ManagedMediaResolver mediaResolver,
            Clock clock,
            Supplier<String> idSupplier
    ) {
        this.authorizationService = Objects.requireNonNull(
                authorizationService, "authorizationService"
        );
        this.mediaRepository = Objects.requireNonNull(mediaRepository, "mediaRepository");
        this.mediaStorage = Objects.requireNonNull(mediaStorage, "mediaStorage");
        this.mediaResolver = Objects.requireNonNull(mediaResolver, "mediaResolver");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.idSupplier = Objects.requireNonNull(idSupplier, "idSupplier");
    }

    public MediaMetadata importImage(Path source) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        String mediaId = nextId();
        StagedImage staged = mediaStorage.stageImage(source, mediaId);
        Instant now = clock.instant();
        MediaMetadata pending = new MediaMetadata(
                mediaId,
                MediaReferenceType.UPLOADED_FILE,
                staged.reference(),
                staged.mimeType(),
                OptionalLong.of(staged.sizeBytes()),
                Optional.of(staged.sha256()),
                OptionalInt.of(staged.widthPixels()),
                OptionalInt.of(staged.heightPixels()),
                administrator.id(),
                now,
                now,
                true
        );
        boolean persisted = false;
        boolean finalized = false;
        try {
            mediaRepository.create(pending);
            persisted = true;
            mediaStorage.finalizeImport(staged);
            finalized = true;
            return mediaRepository.update(withArchived(pending, false));
        } catch (RuntimeException failure) {
            if (finalized) {
                compensate(failure, () -> mediaStorage.deleteFinal(staged));
            } else {
                compensate(failure, () -> mediaStorage.discardStaged(staged));
            }
            if (persisted) {
                compensate(
                        failure,
                        () -> mediaRepository.deletePendingImport(pending.mediaId())
                );
            }
            throw failure;
        }
    }

    public MediaMetadata createMetadata(
            MediaReferenceType referenceType,
            String reference,
            String mimeType,
            OptionalLong sizeBytes,
            Optional<String> sha256
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        if (Objects.requireNonNull(referenceType, "referenceType")
                == MediaReferenceType.UPLOADED_FILE) {
            throw new IllegalArgumentException(
                    "Application-managed uploads must use importImage"
            );
        }
        Instant now = clock.instant();
        return mediaRepository.create(new MediaMetadata(
                nextId(),
                referenceType,
                reference,
                mimeType,
                sizeBytes,
                sha256,
                OptionalInt.empty(),
                OptionalInt.empty(),
                administrator.id(),
                now,
                now,
                false
        ));
    }

    public Optional<MediaMetadata> findMetadata(String mediaId) {
        authorizationService.requireAdmin();
        return mediaRepository.findById(mediaId);
    }

    public List<MediaMetadata> listMetadata() {
        authorizationService.requireAdmin();
        return mediaRepository.findAll();
    }

    /**
     * Resolves an existing managed image for normal presentation without rehashing immutable
     * storage on every render.
     */
    public Path resolveImage(String mediaId) {
        authorizationService.requireAdmin();
        MediaMetadata media = mediaRepository.findById(mediaId).orElseThrow(() ->
                new IllegalArgumentException("Unknown media metadata ID: " + mediaId)
        );
        return mediaResolver.resolve(media, ChecksumPolicy.TRUST_IMMUTABLE_STORAGE);
    }

    public MediaMetadata archiveMetadata(String mediaId) {
        authorizationService.requireAdmin();
        MediaMetadata media = mediaRepository.findById(mediaId).orElseThrow(() ->
                new IllegalArgumentException("Unknown media metadata ID: " + mediaId)
        );
        if (media.archived()) {
            return media;
        }
        return mediaRepository.update(withArchived(media, true));
    }

    private MediaMetadata withArchived(MediaMetadata media, boolean archived) {
        return new MediaMetadata(
                media.mediaId(),
                media.referenceType(),
                media.reference(),
                media.mimeType(),
                media.sizeBytes(),
                media.sha256(),
                media.widthPixels(),
                media.heightPixels(),
                media.createdBy(),
                media.createdAt(),
                timestampNotBefore(media.updatedAt()),
                archived
        );
    }

    private Instant timestampNotBefore(Instant previous) {
        Instant now = clock.instant();
        return now.isBefore(previous) ? previous : now;
    }

    private String nextId() {
        String token = Objects.requireNonNull(idSupplier.get(), "generated ID");
        if (token.isBlank()) {
            throw new IllegalStateException("Generated ID must not be blank");
        }
        return "media:" + token;
    }

    private static void compensate(RuntimeException failure, Runnable cleanup) {
        try {
            cleanup.run();
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
