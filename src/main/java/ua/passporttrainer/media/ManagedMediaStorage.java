package ua.passporttrainer.media;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;
import java.util.Objects;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** Owns validated immutable PNG/JPEG files below one application-data root. */
public final class ManagedMediaStorage {

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    public static final int MAX_WIDTH_PIXELS = 8_192;
    public static final int MAX_HEIGHT_PIXELS = 8_192;
    public static final long MAX_PIXEL_COUNT = 16_000_000L;

    private static final int COPY_BUFFER_SIZE = 8_192;

    private final Path mediaRoot;
    private final Path stagingRoot;
    private final ManagedMediaResolver resolver;

    public ManagedMediaStorage(Path mediaRoot) {
        Path configuredRoot = Objects.requireNonNull(mediaRoot, "mediaRoot")
                .toAbsolutePath()
                .normalize();
        try {
            Files.createDirectories(configuredRoot);
            this.mediaRoot = configuredRoot.toRealPath();
            stagingRoot = createContainedDirectory(this.mediaRoot.resolve(".staging"));
            resolver = new ManagedMediaResolver(this.mediaRoot);
        } catch (IOException exception) {
            throw new ManagedMediaStorageException(
                    "Cannot initialize managed media storage: " + configuredRoot,
                    exception
            );
        }
    }

    public StagedImage stageImage(Path source, String mediaId) {
        Path sourcePath = Objects.requireNonNull(source, "source").toAbsolutePath().normalize();
        requireText(mediaId, "mediaId");
        validateSourceFile(sourcePath);

        Path stagedPath;
        try {
            Path candidate = Files.createTempFile(stagingRoot, "import-", ".tmp");
            stagedPath = candidate.toRealPath();
            if (!stagedPath.startsWith(mediaRoot)) {
                Files.deleteIfExists(candidate);
                throw new ManagedMediaStorageException(
                        "Staged media file resolves outside the configured root"
                );
            }
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot create a staged media file", exception);
        }

        try {
            CopiedFile copied = copyAndHash(sourcePath, stagedPath);
            ImageDetails image = decodeAndValidate(stagedPath);
            String objectName = sha256(mediaId.getBytes(StandardCharsets.UTF_8));
            String reference = "objects/" + objectName.substring(0, 2) + "/"
                    + objectName + image.extension();
            Path finalPath = resolver.resolvePortableReference(reference);
            return new StagedImage(
                    this,
                    stagedPath,
                    finalPath,
                    reference,
                    image.mimeType(),
                    copied.sizeBytes(),
                    copied.sha256(),
                    image.widthPixels(),
                    image.heightPixels()
            );
        } catch (RuntimeException failure) {
            deleteOrSuppress(stagedPath, failure);
            throw failure;
        }
    }

    public void finalizeImport(StagedImage image) {
        StagedImage owned = requireOwned(image);
        Path parent = owned.finalPath.getParent();
        try {
            Path realParent = createContainedDirectory(parent);
            Path finalPath = realParent.resolve(owned.finalPath.getFileName());
            Files.move(owned.stagedPath, finalPath, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            throw new ManagedMediaStorageException(
                    "Managed media storage does not support atomic finalization",
                    exception
            );
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot finalize managed media file", exception);
        }
    }

    public void discardStaged(StagedImage image) {
        StagedImage owned = requireOwned(image);
        deleteContainedFile(owned.stagedPath, stagingRoot, "staged media file");
    }

    public void deleteFinal(StagedImage image) {
        StagedImage owned = requireOwned(image);
        Path finalPath = owned.finalPath;
        try {
            if (!Files.exists(finalPath, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            Path realPath = finalPath.toRealPath();
            if (!realPath.startsWith(mediaRoot)) {
                throw new ManagedMediaStorageException(
                        "Refusing to delete media outside the managed root"
                );
            }
            Files.delete(realPath);
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot remove finalized media file", exception);
        }
    }

    public ManagedMediaResolver resolver() {
        return resolver;
    }

    private Path createContainedDirectory(Path directory) throws IOException {
        Path normalized = directory.toAbsolutePath().normalize();
        if (!normalized.startsWith(mediaRoot)) {
            throw new ManagedMediaStorageException(
                    "Managed media directory escapes the configured root"
            );
        }
        Path current = mediaRoot;
        for (Path component : mediaRoot.relativize(normalized)) {
            Path candidate = current.resolve(component);
            try {
                Files.createDirectory(candidate);
            } catch (FileAlreadyExistsException existing) {
                // Validate an existing component before creating anything below it.
            }
            Path realDirectory = candidate.toRealPath();
            if (!realDirectory.startsWith(mediaRoot) || !Files.isDirectory(realDirectory)) {
                throw new ManagedMediaStorageException(
                        "Managed media directory resolves outside the configured root or is not a directory"
                );
            }
            current = realDirectory;
        }
        return current;
    }

    private static void validateSourceFile(Path source) {
        if (!Files.isRegularFile(source) || !Files.isReadable(source)) {
            throw new InvalidManagedMediaException("Media source is not a readable regular file");
        }
        try {
            long size = Files.size(source);
            if (size <= 0) {
                throw new InvalidManagedMediaException("Media source must not be empty");
            }
            if (size > MAX_FILE_SIZE_BYTES) {
                throw new InvalidManagedMediaException(
                        "Media source exceeds the " + MAX_FILE_SIZE_BYTES + " byte limit"
                );
            }
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot inspect media source", exception);
        }
    }

    private static CopiedFile copyAndHash(Path source, Path staged) {
        MessageDigest digest = newSha256Digest();
        long size = 0L;
        byte[] buffer = new byte[COPY_BUFFER_SIZE];
        try (InputStream input = Files.newInputStream(source);
             OutputStream output = Files.newOutputStream(
                     staged,
                     StandardOpenOption.WRITE,
                     StandardOpenOption.TRUNCATE_EXISTING
             )) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                size += read;
                if (size > MAX_FILE_SIZE_BYTES) {
                    throw new InvalidManagedMediaException(
                            "Media source exceeds the " + MAX_FILE_SIZE_BYTES + " byte limit"
                    );
                }
                digest.update(buffer, 0, read);
                output.write(buffer, 0, read);
            }
        } catch (InvalidManagedMediaException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot stage media source", exception);
        }
        if (size == 0L) {
            throw new InvalidManagedMediaException("Media source must not be empty");
        }
        return new CopiedFile(size, HexFormat.of().formatHex(digest.digest()));
    }

    private static ImageDetails decodeAndValidate(Path staged) {
        try (ImageInputStream input = ImageIO.createImageInputStream(staged.toFile())) {
            if (input == null) {
                throw new InvalidManagedMediaException("Cannot decode media source as an image");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidManagedMediaException("Unsupported image format");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = canonicalFormat(reader.getFormatName());
                String mimeType;
                String extension;
                if (format.equals("PNG")) {
                    mimeType = "image/png";
                    extension = ".png";
                } else if (format.equals("JPEG")) {
                    mimeType = "image/jpeg";
                    extension = ".jpg";
                } else {
                    throw new InvalidManagedMediaException(
                            "Unsupported image format: " + format
                    );
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                validateDimensions(width, height);
                BufferedImage decoded = reader.read(0);
                if (decoded == null || decoded.getWidth() != width
                        || decoded.getHeight() != height) {
                    throw new InvalidManagedMediaException("Image decoding returned invalid dimensions");
                }
                return new ImageDetails(mimeType, extension, width, height);
            } finally {
                reader.dispose();
            }
        } catch (InvalidManagedMediaException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new InvalidManagedMediaException("Image is corrupt or cannot be decoded", exception);
        }
    }

    private static String canonicalFormat(String format) {
        String canonical = format.toUpperCase(Locale.ROOT);
        return canonical.equals("JPG") ? "JPEG" : canonical;
    }

    private static void validateDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new InvalidManagedMediaException("Image dimensions must be positive");
        }
        if (width > MAX_WIDTH_PIXELS || height > MAX_HEIGHT_PIXELS
                || (long) width * height > MAX_PIXEL_COUNT) {
            throw new InvalidManagedMediaException(
                    "Image dimensions exceed the managed media limits"
            );
        }
    }

    private static String sha256(byte[] bytes) {
        return HexFormat.of().formatHex(newSha256Digest().digest(bytes));
    }

    private static MessageDigest newSha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("JDK does not provide SHA-256", exception);
        }
    }

    private static void deleteOrSuppress(Path path, RuntimeException failure) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(new ManagedMediaStorageException(
                    "Cannot remove failed staged media file",
                    cleanupFailure
            ));
        }
    }

    private static void deleteContainedFile(Path path, Path root, String description) {
        Path normalized = path.toAbsolutePath().normalize();
        if (!normalized.startsWith(root)) {
            throw new ManagedMediaStorageException(
                    "Refusing to remove " + description + " outside its managed directory"
            );
        }
        try {
            Files.deleteIfExists(normalized);
        } catch (IOException exception) {
            throw new ManagedMediaStorageException("Cannot remove " + description, exception);
        }
    }

    private StagedImage requireOwned(StagedImage image) {
        StagedImage value = Objects.requireNonNull(image, "image");
        if (value.owner != this) {
            throw new IllegalArgumentException("Staged media belongs to another storage root");
        }
        return value;
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    public static final class StagedImage {

        private final ManagedMediaStorage owner;
        private final Path stagedPath;
        private final Path finalPath;
        private final String reference;
        private final String mimeType;
        private final long sizeBytes;
        private final String sha256;
        private final int widthPixels;
        private final int heightPixels;

        private StagedImage(
                ManagedMediaStorage owner,
                Path stagedPath,
                Path finalPath,
                String reference,
                String mimeType,
                long sizeBytes,
                String sha256,
                int widthPixels,
                int heightPixels
        ) {
            this.owner = owner;
            this.stagedPath = stagedPath;
            this.finalPath = finalPath;
            this.reference = reference;
            this.mimeType = mimeType;
            this.sizeBytes = sizeBytes;
            this.sha256 = sha256;
            this.widthPixels = widthPixels;
            this.heightPixels = heightPixels;
        }

        public String reference() {
            return reference;
        }

        public String mimeType() {
            return mimeType;
        }

        public long sizeBytes() {
            return sizeBytes;
        }

        public String sha256() {
            return sha256;
        }

        public int widthPixels() {
            return widthPixels;
        }

        public int heightPixels() {
            return heightPixels;
        }
    }

    private record CopiedFile(long sizeBytes, String sha256) {
    }

    private record ImageDetails(
            String mimeType,
            String extension,
            int widthPixels,
            int heightPixels
    ) {
    }
}
