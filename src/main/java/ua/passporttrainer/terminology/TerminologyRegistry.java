package ua.passporttrainer.terminology;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

import ua.passporttrainer.model.DocumentType;

/** Source-backed terminology, not catalogue review, eligibility or physical-document authentication. */
public final class TerminologyRegistry {
    public enum NameKind { OFFICIAL_UK, CONTROLLED_TRANSLATION }
    public enum Category { PASSPORT, DIPLOMATIC_PASSPORT, SERVICE_PASSPORT, NATIONAL_ID,
                           PASSPORT_CARD, OTHER_TRAVEL_DOCUMENT }
    public enum HistoricalStatus { HISTORICAL_MODEL, NOT_ESTABLISHED }
    public enum VerificationStatus { SOURCE_CONFIRMED, UNCONFIRMED }

    public record Entry(String documentId, String entityId, DocumentType legacyType,
                        String originalName, String ukrainianName, NameKind nameKind, Category category,
                        String sourceAuthority, List<URI> sources, LocalDate verifiedDate,
                        String edition, String firstIssued, HistoricalStatus historicalStatus,
                        VerificationStatus verificationStatus) {
        public Entry {
            requireIdentity(documentId, "document:");
            requireIdentity(entityId, "entity:");
            Objects.requireNonNull(legacyType, "legacyType");
            originalName = requireText(originalName, "originalName");
            ukrainianName = requireText(ukrainianName, "ukrainianName");
            Objects.requireNonNull(nameKind, "nameKind");
            Objects.requireNonNull(category, "category");
            sourceAuthority = requireText(sourceAuthority, "sourceAuthority");
            sources = List.copyOf(sources);
            if (sources.isEmpty() || sources.stream().anyMatch(uri ->
                    !"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null)) {
                throw new IllegalArgumentException("Terminology requires public HTTPS source references");
            }
            Objects.requireNonNull(verifiedDate, "verifiedDate");
            edition = Objects.requireNonNull(edition, "edition").strip();
            firstIssued = Objects.requireNonNull(firstIssued, "firstIssued").strip();
            Objects.requireNonNull(historicalStatus, "historicalStatus");
            Objects.requireNonNull(verificationStatus, "verificationStatus");
            if (historicalStatus == HistoricalStatus.HISTORICAL_MODEL && edition.isEmpty()) {
                throw new IllegalArgumentException("Historical status requires documented model evidence");
            }
        }

        /** A source designation may contradict a legacy code; this never changes that code. */
        public boolean classificationConflict() {
            return switch (category) {
                case PASSPORT -> legacyType != DocumentType.ORDINARY_PASSPORT;
                case DIPLOMATIC_PASSPORT -> legacyType != DocumentType.DIPLOMATIC_PASSPORT;
                case SERVICE_PASSPORT -> legacyType != DocumentType.SERVICE_PASSPORT;
                case NATIONAL_ID -> legacyType != DocumentType.NATIONAL_ID;
                case PASSPORT_CARD, OTHER_TRAVEL_DOCUMENT -> legacyType != DocumentType.UNKNOWN;
            };
        }
    }

    private static final String HEADER = "documentId\tentityId\tlegacyType\toriginalName\tukrainianName"
            + "\tnameKind\tcategory\tsourceAuthority\tsources\tverifiedDate\tedition\tfirstIssued"
            + "\thistoricalStatus\tverificationStatus";
    private static final class DefaultHolder {
        private static final TerminologyRegistry REGISTRY = loadDefault();
    }
    private final String revision;
    private final Map<String, Entry> entries;

    /** Explicit immutable fixture/injection boundary; no network or mutable catalogue dependency. */
    public TerminologyRegistry(String revision, Collection<Entry> values) {
        this.revision = requireText(revision, "revision");
        Map<String, Entry> byDocument = new HashMap<>();
        for (Entry entry : Objects.requireNonNull(values, "entries")) {
            if (byDocument.putIfAbsent(entry.documentId(), entry) != null) {
                throw new IllegalArgumentException("Duplicate terminology identity: " + entry.documentId());
            }
        }
        entries = Map.copyOf(byDocument);
    }

    public static TerminologyRegistry defaultRegistry() { return DefaultHolder.REGISTRY; }
    public String revision() { return revision; }
    public Map<String, Entry> entries() { return entries; }
    public Optional<Entry> entry(String documentId) {
        return Optional.ofNullable(entries.get(Objects.requireNonNull(documentId, "documentId")));
    }

    private static TerminologyRegistry loadDefault() {
        try (InputStream metadata = resource("registry.properties"); InputStream source = resource("documents-v1.tsv")) {
            Properties properties = new Properties();
            properties.load(metadata);
            byte[] bytes = source.readAllBytes();
            String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if (!checksum.equals(properties.getProperty("documentsSha256"))) {
                throw new IllegalStateException("Terminology resource checksum mismatch");
            }
            List<String> lines = new String(bytes, StandardCharsets.UTF_8).lines().toList();
            if (lines.isEmpty() || !HEADER.equals(lines.getFirst())) {
                throw new IllegalStateException("Invalid terminology resource header");
            }
            List<Entry> values = lines.stream().skip(1).map(TerminologyRegistry::parse).toList();
            return new TerminologyRegistry(properties.getProperty("revision"), values);
        } catch (IOException | NoSuchAlgorithmException | IllegalArgumentException failure) {
            throw new IllegalStateException("Cannot load the pinned terminology resource", failure);
        }
    }

    private static Entry parse(String line) {
        String[] fields = line.split("\t", -1);
        if (fields.length != 14) throw new IllegalArgumentException("Invalid terminology row");
        return new Entry(fields[0], fields[1], DocumentType.valueOf(fields[2]), fields[3], fields[4],
                NameKind.valueOf(fields[5]), Category.valueOf(fields[6]), fields[7],
                java.util.Arrays.stream(fields[8].split("\\|", -1)).map(URI::create).toList(),
                LocalDate.parse(fields[9]), fields[10], fields[11], HistoricalStatus.valueOf(fields[12]),
                VerificationStatus.valueOf(fields[13]));
    }

    private static InputStream resource(String name) {
        InputStream input = TerminologyRegistry.class.getResourceAsStream("/terminology/" + name);
        if (input == null) throw new IllegalStateException("Missing terminology resource: " + name);
        return input;
    }

    private static String requireText(String text, String field) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return text.strip();
    }

    private static void requireIdentity(String identity, String prefix) {
        if (identity == null || !identity.startsWith(prefix) || identity.length() != prefix.length() + 64
                || !identity.substring(prefix.length()).matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid canonical terminology identity");
        }
    }
}
