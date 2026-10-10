package ua.passporttrainer.geography;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.QuizCandidate;

/** Read-only, pinned M49 source and explicitly reviewed stable catalogue-entity crosswalk. */
public final class GeographyRegistry {
    public enum Review { MAPPED, WORLD_ONLY, UNRESOLVED }

    public record Area(String code, String region, String subregion, String intermediateRegion,
                       Optional<ContinentCode> continent, String name) {
        public Area {
            requireCode(code);
            Objects.requireNonNull(region, "region");
            Objects.requireNonNull(subregion, "subregion");
            Objects.requireNonNull(intermediateRegion, "intermediateRegion");
            Objects.requireNonNull(continent, "continent");
            requireText(name, "name");
        }
    }

    public record Entry(String entityId, Review review, Optional<String> m49Area,
                        Optional<String> subregion, Optional<ContinentCode> continent, String reason) {
        public Entry {
            requireText(entityId, "entityId");
            Objects.requireNonNull(review, "review");
            Objects.requireNonNull(m49Area, "m49Area");
            Objects.requireNonNull(subregion, "subregion");
            Objects.requireNonNull(continent, "continent");
            requireText(reason, "reason");
            boolean mapped = review == Review.MAPPED;
            if (mapped != m49Area.isPresent() || mapped != subregion.isPresent()
                    || mapped != continent.isPresent()) {
                throw new IllegalArgumentException("Only MAPPED entries have a complete M49 assignment");
            }
            m49Area.ifPresent(GeographyRegistry::requireCode);
            subregion.ifPresent(GeographyRegistry::requireCode);
        }
    }

    private record Snapshot(String revision, String source, LocalDate verifiedDate,
                            Map<String, Area> areas, String crosswalk) { }
    private static final class SourceHolder {
        private static final Snapshot SOURCE = loadSnapshot();
    }
    private static final class DefaultHolder {
        private static final GeographyRegistry REGISTRY = loadDefault();
    }

    private final String revision;
    private final Snapshot source;
    private final Map<String, Entry> entries;
    private final Map<ContinentCode, Set<String>> continentEntities;

    /** Fixture/injection boundary; assignments still must agree with the pinned authoritative source. */
    public GeographyRegistry(String revision, Collection<Entry> entries) {
        this(revision, entries, SourceHolder.SOURCE);
    }

    private GeographyRegistry(String revision, Collection<Entry> values, Snapshot source) {
        this.revision = requireText(revision, "revision");
        this.source = source;
        Map<String, Entry> byEntity = new HashMap<>();
        Map<ContinentCode, TreeSet<String>> byContinent = new EnumMap<>(ContinentCode.class);
        for (ContinentCode code : ContinentCode.values()) byContinent.put(code, new TreeSet<>());
        for (Entry entry : Objects.requireNonNull(values, "entries")) {
            if (byEntity.putIfAbsent(entry.entityId(), entry) != null) {
                throw new IllegalArgumentException("Duplicate crosswalk entity: " + entry.entityId());
            }
            if (entry.review() == Review.MAPPED) {
                Area area = source.areas().get(entry.m49Area().orElseThrow());
                if (area == null || !area.continent().equals(entry.continent())
                        || !area.subregion().equals(entry.subregion().orElseThrow())) {
                    throw new IllegalArgumentException("Crosswalk contradicts pinned M49: " + entry.entityId());
                }
                byContinent.get(entry.continent().orElseThrow()).add(entry.entityId());
            }
        }
        this.entries = Map.copyOf(byEntity);
        Map<ContinentCode, Set<String>> immutableSets = new EnumMap<>(ContinentCode.class);
        byContinent.forEach((code, ids) -> immutableSets.put(code, Set.copyOf(ids)));
        continentEntities = Map.copyOf(immutableSets);
    }

    public static GeographyRegistry defaultRegistry() { return DefaultHolder.REGISTRY; }
    public String revision() { return revision; }
    public String sourceUrl() { return source.source(); }
    public LocalDate verifiedDate() { return source.verifiedDate(); }
    public Map<String, Entry> entries() { return entries; }
    public Optional<Entry> entry(String entityId) { return Optional.ofNullable(entries.get(entityId)); }
    public Optional<Area> area(String code) { return Optional.ofNullable(source.areas().get(code)); }
    public Set<String> entityIds(ContinentCode code) {
        return continentEntities.get(Objects.requireNonNull(code, "code"));
    }

    public void requirePolicy(GeographicScope scope, GeographicScopePolicy policy) {
        Objects.requireNonNull(policy, "policy").validate(scope);
        if (policy.registryRevision().isPresent()
                && !policy.registryRevision().orElseThrow().equals(revision)) {
            throw new GeographyException(GeographyException.Reason.REGISTRY_REVISION_MISMATCH,
                    "Geographic policy requires another immutable registry revision");
        }
    }

    /** Audit before regional filtering: an unresolved eligible issuer cannot be guessed out of a pool. */
    public void requireReviewedEligible(List<QuizCandidate> candidates) {
        for (QuizCandidate candidate : Objects.requireNonNull(candidates, "candidates")) {
            if (candidate.usable()) requireReviewedIssuer(candidate.entityId());
        }
    }

    /** WORLD preserves the original pool and order; regional filtering never produces a global sentinel. */
    public List<QuizCandidate> filterEligibleCandidates(List<QuizCandidate> candidates, GeographicScope scope) {
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(scope, "scope");
        if (scope instanceof GeographicScope.World) return candidates;
        Set<String> allowedEntities = entityIds(scope.continentCode().orElseThrow());
        List<QuizCandidate> scoped = new ArrayList<>();
        for (QuizCandidate candidate : candidates) {
            if (!candidate.usable()) continue;
            requireReviewedIssuer(candidate.entityId());
            if (allowedEntities.contains(candidate.entityId())) scoped.add(candidate);
        }
        return List.copyOf(scoped);
    }

    private void requireReviewedIssuer(String entityId) {
        Entry entry = entries.get(entityId);
        if (entry == null) {
            throw new GeographyException(GeographyException.Reason.UNREVIEWED_ENTITY,
                    "Eligible issuer has no reviewed crosswalk: " + entityId);
        }
        if (entry.review() == Review.UNRESOLVED) {
            throw new GeographyException(GeographyException.Reason.UNRESOLVED_ENTITY,
                    "Eligible issuer geography is unresolved: " + entityId);
        }
    }

    private static GeographyRegistry loadDefault() {
        Snapshot source = SourceHolder.SOURCE;
        List<Entry> entries = new ArrayList<>();
        String[] lines = source.crosswalk().split("\\R");
        if (!lines[0].equals("entityId\treview\tm49Area\tsubregion\tcontinent\treason\tcatalogueCanonicalKey")) {
            throw new IllegalStateException("Invalid crosswalk header");
        }
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split("\t", -1);
            if (fields.length != 7 || !fields[0].matches("entity:[0-9a-f]{64}")) {
                throw new IllegalStateException("Invalid crosswalk row " + (i + 1));
            }
            entries.add(new Entry(fields[0], Review.valueOf(fields[1]), optional(fields[2]), optional(fields[3]),
                    optional(fields[4]).map(ContinentCode::valueOf), fields[5]));
        }
        return new GeographyRegistry(source.revision(), entries, source);
    }

    private static Snapshot loadSnapshot() {
        byte[] metadata = resource("registry.properties");
        byte[] areasBytes = resource("m49-2026-10-10.tsv");
        byte[] crosswalkBytes = resource("entity-crosswalk-v1.tsv");
        Properties properties = new Properties();
        try {
            properties.load(new ByteArrayInputStream(metadata));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load geography registry metadata", exception);
        }
        String revision = properties.getProperty("revision");
        if (!GeographicScopePolicy.M49_REGISTRY_REVISION.equals(revision)
                || !sha256(areasBytes).equals(properties.getProperty("areasSha256"))
                || !sha256(crosswalkBytes).equals(properties.getProperty("crosswalkSha256"))) {
            throw new IllegalStateException("Geography registry revision or source checksum mismatch");
        }
        Map<String, Area> areas = new HashMap<>();
        String[] lines = new String(areasBytes, StandardCharsets.UTF_8).split("\\R");
        if (!lines[0].equals("m49Area\tregion\tsubregion\tintermediateRegion\tcontinent\tname")) {
            throw new IllegalStateException("Invalid M49 source header");
        }
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split("\t", -1);
            if (fields.length != 6) throw new IllegalStateException("Invalid M49 row " + (i + 1));
            Area area = new Area(fields[0], fields[1], fields[2], fields[3],
                    optional(fields[4]).map(ContinentCode::valueOf), fields[5]);
            if (!area.continent().equals(aggregateContinent(area))) {
                throw new IllegalStateException("Invalid application aggregation for M49 " + area.code());
            }
            if (areas.putIfAbsent(area.code(), area) != null) throw new IllegalStateException("Duplicate M49 area");
        }
        return new Snapshot(revision, requireText(properties.getProperty("source"), "source"),
                LocalDate.parse(properties.getProperty("verifiedDate")), Map.copyOf(areas),
                new String(crosswalkBytes, StandardCharsets.UTF_8));
    }

    private static Optional<ContinentCode> aggregateContinent(Area area) {
        return switch (area.region()) {
            case "150" -> Optional.of(ContinentCode.EUROPE);
            case "142" -> Optional.of(ContinentCode.ASIA);
            case "002" -> Optional.of(ContinentCode.AFRICA);
            case "009" -> Optional.of(ContinentCode.OCEANIA);
            case "019" -> {
                if (area.subregion().equals("021") || area.intermediateRegion().equals("013")
                        || area.intermediateRegion().equals("029")) yield Optional.of(ContinentCode.NORTH_AMERICA);
                if (area.intermediateRegion().equals("005")) yield Optional.of(ContinentCode.SOUTH_AMERICA);
                throw new IllegalStateException("Unsupported Americas subdivision");
            }
            case "" -> {
                if (!area.code().equals("010")) throw new IllegalStateException("Unclassified M49 region");
                yield Optional.empty();
            }
            default -> throw new IllegalStateException("Unsupported M49 region");
        };
    }

    private static byte[] resource(String name) {
        try (InputStream stream = GeographyRegistry.class.getResourceAsStream("/geography/" + name)) {
            if (stream == null) throw new IllegalStateException("Missing packaged geography source: " + name);
            return stream.readAllBytes();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read packaged geography source: " + name, exception);
        }
    }
    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
    private static Optional<String> optional(String text) { return text.isEmpty() ? Optional.empty() : Optional.of(text); }
    private static void requireCode(String value) {
        if (!Objects.requireNonNull(value, "code").matches("[0-9]{3}")) {
            throw new IllegalArgumentException("M49 code must contain three digits");
        }
    }
    private static String requireText(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) throw new IllegalArgumentException(name + " is blank");
        return value;
    }
}
