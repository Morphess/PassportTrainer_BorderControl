package ua.passporttrainer.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.MediaReferenceType;

import static ua.passporttrainer.media.ManagedMediaResolutionException.Reason.CHECKSUM_MISMATCH;
import static ua.passporttrainer.media.ManagedMediaResolutionException.Reason.INVALID_METADATA;
import static ua.passporttrainer.media.ManagedMediaResolutionException.Reason.INVALID_REFERENCE;
import static ua.passporttrainer.media.ManagedMediaResolutionException.Reason.MISSING_FILE;

/** Resolves only application-managed media below one canonical storage root. */
public final class ManagedMediaResolver {

    public enum ChecksumPolicy {
        TRUST_IMMUTABLE_STORAGE,
        VERIFY_SHA256
    }

    private final Path mediaRoot;

    public ManagedMediaResolver(Path mediaRoot) {
        Path configuredRoot = Objects.requireNonNull(mediaRoot, "mediaRoot")
                .toAbsolutePath()
                .normalize();
        try {
            this.mediaRoot = configuredRoot.toRealPath();
        } catch (IOException exception) {
            throw new ManagedMediaStorageException(
                    "Managed media root is unavailable: " + configuredRoot,
                    exception
            );
        }
    }

    public Path resolve(MediaMetadata media, ChecksumPolicy checksumPolicy) {
        Objects.requireNonNull(media, "media");
        Objects.requireNonNull(checksumPolicy, "checksumPolicy");
        if (media.referenceType() != MediaReferenceType.UPLOADED_FILE) {
            throw new ManagedMediaResolutionException(
                    INVALID_METADATA,
                    "Media is not an application-managed upload: " + media.mediaId()
            );
        }

        Path resolved = resolvePortableReference(media.reference());
        Path realPath;
        try {
            realPath = resolved.toRealPath();
        } catch (IOException exception) {
            throw new ManagedMediaResolutionException(
                    MISSING_FILE,
                    "Managed media file is unavailable: " + media.mediaId(),
                    exception
            );
        }
        if (!realPath.startsWith(mediaRoot)) {
            throw invalidReference(media.reference());
        }
        if (!Files.isRegularFile(realPath) || !Files.isReadable(realPath)) {
            throw new ManagedMediaResolutionException(
                    MISSING_FILE,
                    "Managed media file is unavailable: " + media.mediaId()
            );
        }
        if (checksumPolicy == ChecksumPolicy.VERIFY_SHA256) {
            verifyChecksum(media, realPath);
        }
        return realPath;
    }

    public Path mediaRoot() {
        return mediaRoot;
    }

    Path resolvePortableReference(String reference) {
        Objects.requireNonNull(reference, "reference");
        if (reference.isBlank() || reference.startsWith("/")
                || isWindowsAbsolutePath(reference) || reference.contains("\\")) {
            throw invalidReference(reference);
        }

        Path resolved = mediaRoot;
        for (String component : reference.split("/", -1)) {
            if (component.isEmpty() || component.equals(".") || component.equals("..")) {
                throw invalidReference(reference);
            }
            resolved = resolved.resolve(component);
        }
        resolved = resolved.toAbsolutePath().normalize();
        if (!resolved.startsWith(mediaRoot)) {
            throw invalidReference(reference);
        }
        return resolved;
    }

    private static void verifyChecksum(MediaMetadata media, Path path) {
        String expected = media.sha256().orElseThrow(() ->
                new ManagedMediaResolutionException(
                        INVALID_METADATA,
                        "Managed media has no persisted SHA-256: " + media.mediaId()
                )
        );
        String actual;
        try {
            actual = sha256(path);
        } catch (IOException exception) {
            throw new ManagedMediaResolutionException(
                    MISSING_FILE,
                    "Managed media file is unavailable: " + media.mediaId(),
                    exception
            );
        }
        if (!expected.equals(actual)) {
            throw new ManagedMediaResolutionException(
                    CHECKSUM_MISMATCH,
                    "Managed media SHA-256 does not match metadata: " + media.mediaId()
            );
        }
    }

    private static String sha256(Path path) throws IOException {
        MessageDigest digest = newSha256Digest();
        try (InputStream input = new DigestInputStream(Files.newInputStream(path), digest)) {
            input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest newSha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("JDK does not provide SHA-256", exception);
        }
    }

    private static boolean isWindowsAbsolutePath(String path) {
        return path.length() >= 3
                && Character.isLetter(path.charAt(0))
                && path.charAt(1) == ':'
                && path.charAt(2) == '/';
    }

    private static ManagedMediaResolutionException invalidReference(String reference) {
        return new ManagedMediaResolutionException(
                INVALID_REFERENCE,
                "Invalid managed media reference: " + reference
        );
    }
}
