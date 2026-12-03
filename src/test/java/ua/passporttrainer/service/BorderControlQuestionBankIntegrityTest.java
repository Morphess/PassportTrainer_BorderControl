package ua.passporttrainer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.BorderControlTopic;
import ua.passporttrainer.repository.resource.ClasspathBorderControlQuestionRepository;

/**
 * Verifies the bundled border-control bank against the canonical passport manifest and the
 * immutable source images, so that a moved, replaced, or unreviewed image fails the build.
 */
class BorderControlQuestionBankIntegrityTest {

    private static final Path MANIFEST = Path.of("data", "passport-manifest");
    private static final Path SOURCE_ASSETS = Path.of("Зразки паспортних документів");
    private static final int MINIMUM_QUESTIONS_PER_CONTINENT = 3;

    private static List<BorderControlQuestion> bank;
    private static Map<String, Map<String, String>> imagesByPath;
    private static Map<String, Map<String, String>> documentsById;
    private static Map<String, Map<String, String>> entitiesById;
    private static List<String> continentIds;

    @BeforeAll
    static void load() throws IOException {
        bank = ClasspathBorderControlQuestionRepository.loadDefault().findAll();
        imagesByPath = index(readTsv(MANIFEST.resolve("images.tsv")), "sourcePath");
        documentsById = index(readTsv(MANIFEST.resolve("documents.tsv")), "id");
        entitiesById = index(readTsv(MANIFEST.resolve("entities.tsv")), "id");
        continentIds = readTsv(MANIFEST.resolve("continents.tsv")).stream()
                .map(row -> row.get("id"))
                .toList();
    }

    @Test
    void everyCanonicalContinentHasSeveralImageBasedQuestions() {
        Map<String, Integer> counts = new HashMap<>();
        bank.forEach(question -> counts.merge(question.continentId(), 1, Integer::sum));
        assertEquals(7, continentIds.size());
        for (String continentId : continentIds) {
            int count = counts.getOrDefault(continentId, 0);
            assertTrue(
                    count >= MINIMUM_QUESTIONS_PER_CONTINENT,
                    continentId + " has only " + count + " border-control questions"
            );
        }
        assertTrue(continentIds.containsAll(counts.keySet()), "Bank uses a non-canonical continent");
    }

    @Test
    void everyQuestionReferencesAnExistingUnchangedCatalogueImage() throws Exception {
        for (BorderControlQuestion question : bank) {
            Map<String, String> image = imagesByPath.get(question.imageRelativePath());
            assertNotNull(image, question.id() + " references an image missing from the manifest");
            assertEquals(image.get("sha256"), question.imageSha256(), question.id() + " image SHA-256 drift");

            Path file = SOURCE_ASSETS.resolve(question.imageRelativePath());
            assertTrue(Files.isRegularFile(file), question.id() + " image file is missing: " + file);
            assertEquals(question.imageSha256(), sha256(file), question.id() + " image content changed");
        }
    }

    @Test
    void questionContinentMatchesTheCanonicalEntityAndExcludesUnresolvedRecords() {
        for (BorderControlQuestion question : bank) {
            Map<String, String> image = imagesByPath.get(question.imageRelativePath());
            Map<String, String> document = documentsById.get(image.get("documentId"));
            Map<String, String> entity = entitiesById.get(document.get("entityId"));
            assertEquals(
                    entity.get("primaryContinentId"),
                    question.continentId(),
                    question.id() + " continent differs from the canonical entity continent"
            );
            assertFalse(
                    "NEEDS_REVIEW".equals(document.get("reviewStatus"))
                            || "NEEDS_REVIEW".equals(image.get("reviewStatus"))
                            || "NEEDS_REVIEW".equals(entity.get("reviewStatus")),
                    question.id() + " uses a record that still needs review"
            );
        }
    }

    @Test
    void everyQuestionHasFourDistinctOptionsAndACitedLegalBasis() {
        Set<String> prompts = new HashSet<>();
        for (BorderControlQuestion question : bank) {
            assertEquals(4, question.options().size(), question.id());
            assertTrue(
                    prompts.add(question.imageRelativePath() + "|" + question.prompt()),
                    question.id() + " duplicates another question about the same image"
            );
            String basis = question.legalBasis();
            assertTrue(
                    basis.startsWith("Закон України")
                            || basis.startsWith("Правила")
                            || basis.startsWith("ICAO Doc 9303"),
                    question.id() + " legal basis must cite a law, regulation or ICAO Doc 9303"
            );
            assertTrue(question.id().matches("bc-[a-z]{2}-\\d{3}"), question.id());
        }
    }

    @Test
    void bankCoversSeveralBorderControlTopics() {
        EnumSet<BorderControlTopic> topics = EnumSet.noneOf(BorderControlTopic.class);
        bank.forEach(question -> topics.add(question.topic()));
        assertEquals(EnumSet.allOf(BorderControlTopic.class), topics);
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static List<Map<String, String>> readTsv(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        String[] header = lines.getFirst().split("\t", -1);
        List<Map<String, String>> rows = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isEmpty()) {
                continue;
            }
            String[] fields = line.split("\t", -1);
            Map<String, String> row = new HashMap<>();
            for (int index = 0; index < header.length; index++) {
                row.put(header[index], index < fields.length ? fields[index] : "");
            }
            rows.add(row);
        }
        return rows;
    }

    private static Map<String, Map<String, String>> index(List<Map<String, String>> rows, String key) {
        Map<String, Map<String, String>> indexed = new HashMap<>();
        rows.forEach(row -> indexed.put(row.get(key), row));
        return indexed;
    }
}
