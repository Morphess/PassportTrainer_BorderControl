package ua.passporttrainer.service;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.media.InvalidManagedMediaException;
import ua.passporttrainer.media.ManagedMediaResolutionException;
import ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy;
import ua.passporttrainer.media.ManagedMediaStorage;
import ua.passporttrainer.media.ManagedMediaStorageException;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.MediaReferenceType;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.User;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.security.AuthenticatedUser;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminMediaBackendTest {

    private static final Instant NOW = Instant.parse("2026-10-07T10:00:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void importsDecodedImageWithGeneratedMetadataAndResolvesIt() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("valid-media");
        ApplicationDatabaseContext context = openAsAdministrator("valid.sqlite", mediaRoot);
        Path source = writeImage(
                temporaryDirectory.resolve("source-with-untrusted-extension.data"),
                "png",
                3,
                2
        );

        MediaMetadata imported = context.adminMediaService().importImage(source);
        MediaMetadata reloaded = context.mediaRepository()
                .findById(imported.mediaId())
                .orElseThrow();
        Path resolved = context.managedMediaResolver().resolve(
                reloaded,
                ChecksumPolicy.VERIFY_SHA256
        );
        Path serviceResolved = context.adminMediaService().resolveImage(imported.mediaId());

        assertAll(
                () -> assertEquals(imported, reloaded),
                () -> assertEquals(MediaReferenceType.UPLOADED_FILE, imported.referenceType()),
                () -> assertEquals("image/png", imported.mimeType()),
                () -> assertEquals(OptionalLong.of(Files.size(source)), imported.sizeBytes()),
                () -> assertEquals(Optional.of(sha256(source)), imported.sha256()),
                () -> assertEquals(OptionalInt.of(3), imported.widthPixels()),
                () -> assertEquals(OptionalInt.of(2), imported.heightPixels()),
                () -> assertFalse(imported.archived()),
                () -> assertTrue(imported.reference().matches(
                        "objects/[0-9a-f]{2}/[0-9a-f]{64}\\.png"
                )),
                () -> assertFalse(Path.of(imported.reference()).isAbsolute()),
                () -> assertFalse(imported.reference().contains("..")),
                () -> assertNotEquals(source.toAbsolutePath().toString(), imported.reference()),
                () -> assertTrue(resolved.startsWith(mediaRoot.toRealPath())),
                () -> assertEquals(-1L, Files.mismatch(source, resolved)),
                () -> assertEquals(resolved, serviceResolved),
                () -> assertEquals(1L, managedFileCount(mediaRoot))
        );
    }

    @Test
    void identicalUploadsCreateDistinctImmutableRecordsAndFiles() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("duplicate-media");
        ApplicationDatabaseContext context = openAsAdministrator("duplicates.sqlite", mediaRoot);
        Path source = writeImage(temporaryDirectory.resolve("duplicate.png"), "png", 2, 2);

        MediaMetadata first = context.adminMediaService().importImage(source);
        MediaMetadata second = context.adminMediaService().importImage(source);

        assertAll(
                () -> assertNotEquals(first.mediaId(), second.mediaId()),
                () -> assertNotEquals(first.reference(), second.reference()),
                () -> assertEquals(first.sha256(), second.sha256()),
                () -> assertEquals(2L, managedFileCount(mediaRoot))
        );
    }

    @Test
    void rejectsCallerChosenManagedPathAndInvalidImageSources() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("invalid-media");
        ApplicationDatabaseContext context = openAsAdministrator("invalid.sqlite", mediaRoot);
        Path corrupt = temporaryDirectory.resolve("corrupt.png");
        Files.writeString(corrupt, "not an image");
        Path unsupported = writeImage(
                temporaryDirectory.resolve("unsupported.png"),
                "gif",
                2,
                2
        );
        Path oversized = temporaryDirectory.resolve("oversized.png");
        try (RandomAccessFile file = new RandomAccessFile(oversized.toFile(), "rw")) {
            file.setLength(ManagedMediaStorage.MAX_FILE_SIZE_BYTES + 1L);
        }

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> context.adminMediaService().createMetadata(
                                MediaReferenceType.UPLOADED_FILE,
                                sourceAbsoluteReference(corrupt),
                                "image/png",
                                OptionalLong.of(Files.size(corrupt)),
                                Optional.of("a".repeat(64))
                        )
                ),
                () -> assertThrows(
                        InvalidManagedMediaException.class,
                        () -> context.adminMediaService().importImage(corrupt)
                ),
                () -> assertThrows(
                        InvalidManagedMediaException.class,
                        () -> context.adminMediaService().importImage(unsupported)
                ),
                () -> assertThrows(
                        InvalidManagedMediaException.class,
                        () -> context.adminMediaService().importImage(oversized)
                )
        );
        assertTrue(context.mediaRepository().findAll().isEmpty());
        assertEquals(0L, managedFileCount(mediaRoot));
    }

    @Test
    void resolverRejectsTraversalAndReportsMissingOrChangedFiles() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("resolver-media");
        ApplicationDatabaseContext context = openAsAdministrator("resolver.sqlite", mediaRoot);
        Path source = writeImage(temporaryDirectory.resolve("resolver.png"), "png", 2, 3);
        MediaMetadata imported = context.adminMediaService().importImage(source);
        MediaMetadata traversal = new MediaMetadata(
                imported.mediaId(),
                imported.referenceType(),
                "../outside.png",
                imported.mimeType(),
                imported.sizeBytes(),
                imported.sha256(),
                imported.widthPixels(),
                imported.heightPixels(),
                imported.createdBy(),
                imported.createdAt(),
                imported.updatedAt(),
                imported.archived()
        );

        ManagedMediaResolutionException traversalFailure = assertThrows(
                ManagedMediaResolutionException.class,
                () -> context.managedMediaResolver().resolve(
                        traversal,
                        ChecksumPolicy.TRUST_IMMUTABLE_STORAGE
                )
        );
        Path resolved = context.managedMediaResolver().resolve(
                imported,
                ChecksumPolicy.TRUST_IMMUTABLE_STORAGE
        );
        Files.writeString(resolved, "tampered");
        assertEquals(
                resolved,
                context.managedMediaResolver().resolve(
                        imported,
                        ChecksumPolicy.TRUST_IMMUTABLE_STORAGE
                )
        );
        ManagedMediaResolutionException checksumFailure = assertThrows(
                ManagedMediaResolutionException.class,
                () -> context.managedMediaResolver().resolve(
                        imported,
                        ChecksumPolicy.VERIFY_SHA256
                )
        );
        Files.delete(resolved);
        ManagedMediaResolutionException missingFailure = assertThrows(
                ManagedMediaResolutionException.class,
                () -> context.managedMediaResolver().resolve(
                        imported,
                        ChecksumPolicy.TRUST_IMMUTABLE_STORAGE
                )
        );

        assertAll(
                () -> assertEquals(
                        ManagedMediaResolutionException.Reason.INVALID_REFERENCE,
                        traversalFailure.reason()
                ),
                () -> assertEquals(
                        ManagedMediaResolutionException.Reason.CHECKSUM_MISMATCH,
                        checksumFailure.reason()
                ),
                () -> assertEquals(
                        ManagedMediaResolutionException.Reason.MISSING_FILE,
                        missingFailure.reason()
                )
        );
    }

    @Test
    void databaseFailureRemovesStagedFile() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("database-failure-media");
        Path database = temporaryDirectory.resolve("database-failure.sqlite");
        ApplicationDatabaseContext context = openAsAdministrator(database, mediaRoot);
        Path source = writeImage(temporaryDirectory.resolve("database-failure.png"), "png", 2, 2);
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER fail_media_insert
                    BEFORE INSERT ON media_metadata
                    BEGIN
                        SELECT RAISE(ABORT, 'forced media insert failure');
                    END
                    """);
        }

        assertThrows(
                RepositoryAccessException.class,
                () -> context.adminMediaService().importImage(source)
        );

        assertTrue(context.mediaRepository().findAll().isEmpty());
        assertEquals(0L, managedFileCount(mediaRoot));
    }

    @Test
    void finalizationFailureRemovesPendingMetadataAndStagedFile() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("file-failure-media");
        ApplicationDatabaseContext context = openAsAdministrator("file-failure.sqlite", mediaRoot);
        Path source = writeImage(temporaryDirectory.resolve("file-failure.png"), "png", 2, 2);
        Files.writeString(mediaRoot.resolve("objects"), "blocks the object directory");

        assertThrows(
                ManagedMediaStorageException.class,
                () -> context.adminMediaService().importImage(source)
        );

        assertTrue(context.mediaRepository().findAll().isEmpty());
        try (var files = Files.list(mediaRoot.resolve(".staging"))) {
            assertEquals(0L, files.count());
        }
    }

    @Test
    void rejectedSymlinkDestinationDoesNotCreateOutsideDirectoriesOrLeaveMedia() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("symlink-destination-media");
        ApplicationDatabaseContext context = openAsAdministrator("symlink-destination.sqlite", mediaRoot);
        Path outside = Files.createDirectories(temporaryDirectory.resolve("outside-managed-root"));
        Files.createSymbolicLink(mediaRoot.resolve("objects"), outside);
        Path source = writeImage(temporaryDirectory.resolve("symlink-source.png"), "png", 8, 6);

        assertThrows(ManagedMediaStorageException.class, () -> context.adminMediaService().importImage(source));
        try (var externalEntries = Files.list(outside); var staging = Files.list(mediaRoot.resolve(".staging"))) {
            assertEquals(0, externalEntries.count(), "Rejected import must not mutate the outside destination");
            assertEquals(0, staging.count());
        }
        assertTrue(context.mediaRepository().findAll().isEmpty());
    }

    @Test
    void archivedImportedMediaKeepsHistoricalFileAndQuestionLinks() throws Exception {
        Path mediaRoot = temporaryDirectory.resolve("history-media");
        ApplicationDatabaseContext context = openAsAdministrator("history.sqlite", mediaRoot);
        Path source = writeImage(temporaryDirectory.resolve("history.jpg"), "jpeg", 4, 3);
        MediaMetadata imported = context.adminMediaService().importImage(source);
        QuestionVersionInput linkedInput = questionInput(imported.mediaId());

        Question question = context.adminQuestionService().createDraftQuestion(linkedInput);
        MediaMetadata archived = context.adminMediaService().archiveMetadata(imported.mediaId());
        QuestionVersion historical = context.questionVersionRepository()
                .findByQuestionId(question.questionId())
                .getFirst();
        Path resolved = context.managedMediaResolver().resolve(
                archived,
                ChecksumPolicy.VERIFY_SHA256
        );

        assertAll(
                () -> assertTrue(archived.archived()),
                () -> assertTrue(Files.isRegularFile(resolved)),
                () -> assertEquals(Optional.of(imported.mediaId()), historical.mediaId()),
                () -> assertEquals(
                        Optional.of(imported.mediaId()),
                        historical.options().getFirst().mediaId()
                ),
                () -> assertThrows(
                        IllegalStateException.class,
                        () -> context.adminQuestionService().createDraftQuestion(linkedInput)
                ),
                () -> assertEquals(1, context.questionRepository().findAll().size())
        );
    }

    private ApplicationDatabaseContext openAsAdministrator(String databaseName, Path mediaRoot)
            throws Exception {
        return openAsAdministrator(temporaryDirectory.resolve(databaseName), mediaRoot);
    }

    private static ApplicationDatabaseContext openAsAdministrator(
            Path database,
            Path mediaRoot
    ) throws Exception {
        ApplicationDatabaseContext context = ApplicationDatabaseContext.open(database, mediaRoot);
        User administrator = context.userRepository().create(new NewUser(
                "admin-" + database.getFileName(),
                "Administrator",
                "encoded-test-hash",
                UserRole.ADMIN,
                NOW
        ));
        context.currentUserSession().login(AuthenticatedUser.from(administrator));
        return context;
    }

    private static QuestionVersionInput questionInput(String mediaId) {
        return new QuestionVersionInput(AuthoredQuestionType.IMAGE_BASED, "Choose the matching image", Optional.empty(), Optional.of("Historical media remains resolvable"), Optional.of("basic"), List.of(
                new QuestionOption(
                        "image", 0, "Image", true, Optional.of(mediaId)
                ),
                new QuestionOption(
                        "text", 1, "Text", false, Optional.empty()
                )
        ), Optional.of(mediaId), ua.passporttrainer.model.QuestionApplicability.unclassified());
    }

    private static Path writeImage(Path path, String format, int width, int height)
            throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x336699);
        Files.createDirectories(path.toAbsolutePath().normalize().getParent());
        if (!ImageIO.write(image, format, path.toFile())) {
            throw new IllegalStateException("JDK image writer is unavailable: " + format);
        }
        return path;
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new DigestInputStream(Files.newInputStream(path), digest)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static long managedFileCount(Path mediaRoot) throws Exception {
        try (var files = Files.walk(mediaRoot)) {
            return files.filter(Files::isRegularFile).count();
        }
    }

    private static String sourceAbsoluteReference(Path source) {
        return source.toAbsolutePath().normalize().toString();
    }
}
