package ua.passporttrainer.database;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.repository.sqlite.SQLiteAssessmentRepository;
import ua.passporttrainer.repository.sqlite.SQLiteQuestionVersionRepository;
import ua.passporttrainer.repository.sqlite.SQLiteUserRepository;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationDatabaseV9MigrationTest {
    private static final Instant NOW = Instant.parse("2026-10-09T10:00:00Z");
    private static final List<String> CONTINENTS = List.of(
            "EUROPE", "ASIA", "AFRICA", "NORTH_AMERICA", "SOUTH_AMERICA", "OCEANIA");
    @TempDir Path directory;

    @Test
    void freshDatabaseEnforcesScopeAndApplicabilityPairsOnNewSnapshots() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("fresh.sqlite"));
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        seed(provider);
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9"),
                    rows(sql, "SELECT version FROM application_schema_migrations ORDER BY version")
                            .stream().map(row -> row.getFirst()).toList());
            assertDefaults(sql);
            int number = 10;
            for (String pair : List.of(
                    "'WORLD', 'EUROPE', 'M49_SCOPE_V1'",
                    "'CONTINENT', NULL, 'M49_SCOPE_V1'",
                    "'CONTINENT', 'ANTARCTICA', 'M49_SCOPE_V1'",
                    "'CONTINENT', 'EUROPE', 'LEGACY_WORLD_V1'",
                    "'OTHER', NULL, 'M49_SCOPE_V1'",
                    "NULL, NULL, 'M49_SCOPE_V1'",
                    "'WORLD', NULL, 'UNKNOWN'",
                    "'WORLD', NULL, NULL")) {
                String insert = copyAssessment(sql, "invalid-" + number, number++, pair);
                assertThrows(SQLException.class, () -> sql.executeUpdate(insert), pair);
                String[] values = pair.split(", ");
                String update = "UPDATE assessment_drafts SET geographic_scope_kind=" + values[0]
                        + ", continent_code=" + values[1] + ", scope_policy=" + values[2];
                assertThrows(SQLException.class, () -> sql.executeUpdate(update), pair);
            }
            assertDefaults(sql);
            for (String continent : CONTINENTS) {
                String pair = "'CONTINENT', '" + continent + "', 'M49_SCOPE_V1'";
                sql.executeUpdate(copyAssessment(sql, "regional-" + continent, number++, pair));
                sql.executeUpdate("UPDATE assessment_drafts SET geographic_scope_kind='CONTINENT', "
                        + "continent_code='" + continent + "', scope_policy='M49_SCOPE_V1'");
                assertEquals(List.of(List.of("CONTINENT", continent, "M49_SCOPE_V1")),
                        rows(sql, "SELECT geographic_scope_kind, continent_code, scope_policy FROM assessment_drafts"));
            }
            sql.executeUpdate("UPDATE assessment_drafts SET geographic_scope_kind='WORLD', "
                    + "continent_code=NULL, scope_policy='LEGACY_WORLD_V1'");
            sql.executeUpdate(copyAssessment(sql, "modern-world", number++, "'WORLD', NULL, 'M49_SCOPE_V1'"));

            int questionNumber = 10;
            for (String pair : List.of(
                    "'UNCLASSIFIED', 'EUROPE'", "'GLOBAL_NEUTRAL', 'ASIA'",
                    "'WORLD_ONLY', 'AFRICA'", "'CONTINENT', NULL",
                    "'CONTINENT', 'ANTARCTICA'", "'OTHER', NULL", "NULL, NULL")) {
                String insert = copyQuestion(sql, "invalid-question-" + questionNumber, questionNumber++, pair);
                assertThrows(SQLException.class, () -> sql.executeUpdate(insert), pair);
            }
            for (String kind : List.of("UNCLASSIFIED", "GLOBAL_NEUTRAL", "WORLD_ONLY")) {
                String id = "question-" + kind;
                sql.executeUpdate(copyQuestion(sql, id, questionNumber++, "'" + kind + "', NULL"));
                assertEquals(List.of(List.of(kind, "<NULL>")), rows(sql,
                        "SELECT applicability_kind, continent_code FROM question_versions WHERE version_id=" + literal(id)));
            }
            for (String continent : CONTINENTS) {
                String id = "question-" + continent;
                sql.executeUpdate(copyQuestion(sql, id, questionNumber++, "'CONTINENT', '" + continent + "'"));
                assertEquals(List.of(List.of("CONTINENT", continent)), rows(sql,
                        "SELECT applicability_kind, continent_code FROM question_versions WHERE version_id=" + literal(id)));
            }
            assertEquals(0, integer(sql, "SELECT COUNT(*) FROM assessment_versions WHERE version_id LIKE 'invalid-%'"));
            assertEquals(0, integer(sql, "SELECT COUNT(*) FROM question_versions WHERE version_id LIKE 'invalid-question-%'"));
        }
    }

    @Test
    void upgradePreservesExistingHistoryAndMakesNewSnapshotFieldsImmutable() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("upgrade.sqlite"));
        createV8(provider);
        seed(provider);
        Map<String, List<String>> oldColumns;
        Map<String, List<List<String>>> before;
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            oldColumns = historicalColumns(sql);
            before = history(sql, oldColumns);
        }
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(before, history(sql, oldColumns));
            assertDefaults(sql);
            assertEquals(9, integer(sql, "SELECT COUNT(*) FROM application_schema_migrations"));
            for (String id : List.of("original", "hybrid")) {
                for (String change : List.of(
                        "geographic_scope_kind='CONTINENT', continent_code='EUROPE', scope_policy='M49_SCOPE_V1'",
                        "scope_policy='M49_SCOPE_V1'")) {
                    assertThrows(SQLException.class, () -> sql.executeUpdate(
                            "UPDATE assessment_versions SET " + change + " WHERE version_id=" + literal(id)));
                }
            }
            for (String change : List.of("applicability_kind='GLOBAL_NEUTRAL'",
                    "applicability_kind='CONTINENT', continent_code='EUROPE'")) {
                assertThrows(SQLException.class, () -> sql.executeUpdate(
                        "UPDATE question_versions SET " + change + " WHERE version_id='question-original'"));
            }
            sql.executeUpdate(copyAssessment(sql, "regional", 3, "'CONTINENT', 'EUROPE', 'M49_SCOPE_V1'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "UPDATE assessment_versions SET continent_code='ASIA' WHERE version_id='regional'"));
            sql.executeUpdate(copyQuestion(sql, "regional-question", 2, "'CONTINENT', 'EUROPE'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "UPDATE question_versions SET continent_code='ASIA' WHERE version_id='regional-question'"));
            assertEquals(List.of(List.of("EUROPE")), rows(sql,
                    "SELECT continent_code FROM assessment_versions WHERE version_id='regional'"));
            assertEquals(List.of(List.of("EUROPE")), rows(sql,
                    "SELECT continent_code FROM question_versions WHERE version_id='regional-question'"));
        }
        var repository = new SQLiteAssessmentRepository(provider);
        var authored = repository.findVersionById("original").orElseThrow();
        var hybrid = repository.findVersionById("hybrid").orElseThrow();
        assertEquals(AssessmentSource.AUTHORED, authored.source());
        assertEquals(AssessmentSource.HYBRID, hybrid.source());
        assertEquals(1, authored.totalQuestionCount());
        assertEquals(4, hybrid.totalQuestionCount());
        assertEquals(List.of("question-original"), authored.questionVersionIds());
        assertEquals(authored.questionVersionIds(), hybrid.questionVersionIds());
        assertEquals(java.time.Duration.ofSeconds(60), authored.duration().orElseThrow());
        assertEquals(java.time.Duration.ofSeconds(90), hybrid.duration().orElseThrow());
        assertEquals(50, authored.passThresholdPercent().orElseThrow());
        assertEquals(75, hybrid.passThresholdPercent().orElseThrow());
        assertEquals(NOW, authored.publishedAt());
        assertEquals(NOW, hybrid.publishedAt());
        var question = new SQLiteQuestionVersionRepository(provider).findById("question-original").orElseThrow();
        assertEquals("Historical prompt", question.prompt());
        assertEquals(2, question.options().size());
        assertEquals(1, question.options().stream().filter(option -> option.correct()).count());
    }

    @Test
    void lateTriggerConflictRollsBackEveryV9ChangeAndAllowsRetry() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("rollback.sqlite"));
        createV8(provider);
        seed(provider);
        Map<String, List<String>> oldColumns;
        Map<String, List<List<String>>> before;
        List<List<String>> schemaBefore;
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TRIGGER question_version_applicability_immutable "
                    + "BEFORE UPDATE ON question_versions BEGIN SELECT 1; END;");
            oldColumns = historicalColumns(sql);
            before = history(sql, oldColumns);
            schemaBefore = rows(sql, "SELECT type, name, tbl_name, sql FROM sqlite_schema ORDER BY type, name");
        }
        assertThrows(SQLException.class,
                () -> new ApplicationDatabaseMigrationRunner().migrate(provider));
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertTrue(connection.getAutoCommit());
            assertEquals(before, history(sql, oldColumns));
            assertEquals(schemaBefore, rows(sql, "SELECT type, name, tbl_name, sql FROM sqlite_schema ORDER BY type, name"));
            assertEquals(8, integer(sql, "SELECT MAX(version) FROM application_schema_migrations"));
            for (String table : List.of("assessment_drafts", "assessment_versions", "question_versions")) {
                assertEquals(0, integer(sql, "SELECT COUNT(*) FROM pragma_table_info(" + literal(table)
                        + ") WHERE name IN ('geographic_scope_kind','continent_code','scope_policy','applicability_kind')"));
            }
            assertEquals(0, integer(sql, "SELECT COUNT(*) FROM sqlite_schema WHERE name='assessment_version_geography_immutable'"));
            sql.executeUpdate("DROP TRIGGER question_version_applicability_immutable");
        }
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(before, history(sql, oldColumns));
            assertDefaults(sql);
            assertEquals(9, integer(sql, "SELECT MAX(version) FROM application_schema_migrations"));
        }
    }

    private static void assertDefaults(Statement sql) throws SQLException {
        assertEquals(List.of(List.of("WORLD", "<NULL>", "LEGACY_WORLD_V1")), rows(sql,
                "SELECT geographic_scope_kind, continent_code, scope_policy FROM assessment_drafts"));
        assertEquals(List.of(List.of("hybrid", "WORLD", "<NULL>", "LEGACY_WORLD_V1"),
                        List.of("original", "WORLD", "<NULL>", "LEGACY_WORLD_V1")), rows(sql,
                "SELECT version_id, geographic_scope_kind, continent_code, scope_policy FROM assessment_versions ORDER BY version_id"));
        assertEquals(List.of(List.of("UNCLASSIFIED", "<NULL>")), rows(sql,
                "SELECT applicability_kind, continent_code FROM question_versions"));
    }

    private static String copyAssessment(Statement sql, String id, int number, String pair) throws SQLException {
        return copy(sql, "assessment_versions", "original", id, number,
                List.of("geographic_scope_kind", "continent_code", "scope_policy"), pair);
    }

    private static String copyQuestion(Statement sql, String id, int number, String pair) throws SQLException {
        return copy(sql, "question_versions", "question-original", id, number,
                List.of("applicability_kind", "continent_code"), pair);
    }

    private static String copy(Statement sql, String table, String source, String id, int number,
                               List<String> extra, String values) throws SQLException {
        List<String> base = columns(sql, table).stream()
                .filter(column -> !extra.contains(column)).toList();
        List<String> target = new ArrayList<>(base);
        target.addAll(extra);
        String select = base.stream().map(column -> switch (column) {
            case "version_id" -> literal(id);
            case "version_number" -> Integer.toString(number);
            default -> quote(column);
        }).collect(Collectors.joining(","));
        return "INSERT INTO " + quote(table) + "(" + identifiers(target) + ") SELECT "
                + select + "," + values + " FROM " + quote(table) + " WHERE version_id=" + literal(source);
    }

    private static void createV8(SQLiteConnectionProvider provider) throws Exception {
        String[] names = {"create_examination_results", "create_users_and_result_ownership",
                "create_admin_content_foundation", "link_question_versions_to_media",
                "link_question_options_to_media", "add_media_dimensions", "create_assessment_versions",
                "add_generated_assessment_components"};
        try (var connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            try (var sql = connection.createStatement()) {
                for (int index = 0; index < names.length; index++) {
                    String resource = "/db/application-migration/V%03d__%s.sql".formatted(index + 1, names[index]);
                    byte[] bytes;
                    try (var input = ApplicationDatabaseV9MigrationTest.class.getResourceAsStream(resource)) {
                        if (input == null) throw new IllegalStateException("Missing migration " + resource);
                        bytes = input.readAllBytes();
                    }
                    sql.executeUpdate(new String(bytes, StandardCharsets.UTF_8));
                    try (var row = connection.prepareStatement(
                            "INSERT INTO application_schema_migrations(version,name,checksum_sha256) VALUES(?,?,?)")) {
                        row.setInt(1, index + 1);
                        row.setString(2, names[index]);
                        row.setString(3, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
                        row.executeUpdate();
                    }
                }
                connection.commit();
            } catch (Exception failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static void seed(SQLiteConnectionProvider provider) throws Exception {
        long admin = new SQLiteUserRepository(provider).create(new NewUser(
                "migration-admin", "Administrator", "fixture-hash", UserRole.ADMIN, NOW)).id();
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            String owner = admin + "," + literal(NOW.toString());
            sql.executeUpdate("INSERT INTO questions(question_id,lifecycle_state,created_by,created_at,updated_at) "
                    + "VALUES('question','ACTIVE'," + owner + "," + literal(NOW.toString()) + ")");
            sql.executeUpdate("INSERT INTO question_versions(version_id,question_id,version_number,question_type,prompt,"
                    + "instructions,explanation,created_by,created_at) VALUES('question-original','question',1,"
                    + "'THEORETICAL','Historical prompt','Choose one answer','Historical explanation'," + owner + ")");
            sql.executeUpdate("INSERT INTO question_options(option_id,version_id,display_order,option_text,correct) "
                    + "VALUES('a','question-original',0,'Alpha',1),('b','question-original',1,'Beta',0)");
            sql.executeUpdate("INSERT INTO assessments(assessment_id,state,title,description,created_by,created_at,updated_at) "
                    + "VALUES('assessment','PUBLISHED','Original publication','History'," + owner + "," + literal(NOW.toString()) + ")");
            sql.executeUpdate("INSERT INTO assessment_versions(version_id,assessment_id,version_number,title,description,"
                    + "question_count,ordering_policy,randomize_options,duration_seconds,pass_threshold_percent,"
                    + "created_by,created_at,published_by,published_at,generated_question_count,generation_policy_id) "
                    + "VALUES('original','assessment',1,'Original publication','Authored history',1,'FIXED',0,60,50,"
                    + owner + "," + owner + ",NULL,NULL)");
            sql.executeUpdate("INSERT INTO assessment_versions(version_id,assessment_id,version_number,title,description,"
                    + "question_count,ordering_policy,randomize_options,duration_seconds,pass_threshold_percent,"
                    + "created_by,created_at,published_by,published_at,generated_question_count,generation_policy_id) "
                    + "VALUES('hybrid','assessment',2,'Hybrid publication','Hybrid history',1,'FIXED',1,90,75,"
                    + owner + "," + owner + ",3,'GLOBAL_V1')");
            for (String id : List.of("original", "hybrid")) {
                sql.executeUpdate("INSERT INTO assessment_version_questions(version_id,display_order,question_version_id) "
                        + "VALUES(" + literal(id) + ",0,'question-original')");
            }
            sql.executeUpdate("INSERT INTO assessment_drafts(assessment_id,version_number,ordering_policy,randomize_options,"
                    + "duration_seconds,pass_threshold_percent,created_by,created_at,updated_by,updated_at,"
                    + "generated_question_count,generation_policy_id) "
                    + "VALUES('assessment',1,'FIXED',1,120,80," + owner + "," + owner + ",2,'GLOBAL_V1')");
        }
    }


    private static Map<String, List<String>> historicalColumns(Statement sql) throws SQLException {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (var row : rows(sql, "SELECT name FROM sqlite_schema WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")) {
            result.put(row.getFirst(), columns(sql, row.getFirst()));
        }
        return result;
    }

    private static Map<String, List<List<String>>> history(Statement sql,
            Map<String, List<String>> columns) throws SQLException {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        for (var entry : columns.entrySet()) {
            String projection = identifiers(entry.getValue());
            result.put(entry.getKey(), rows(sql, "SELECT " + projection + " FROM "
                    + quote(entry.getKey()) + " ORDER BY " + projection));
        }
        // V009 appends exactly one migration record; compare the pre-existing ledger separately.
        result.put("application_schema_migrations", rows(sql,
                "SELECT " + identifiers(columns.get("application_schema_migrations"))
                        + " FROM application_schema_migrations WHERE version<=8 ORDER BY version"));
        return result;
    }

    private static List<String> columns(Statement sql, String table) throws SQLException {
        List<String> result = new ArrayList<>();
        try (ResultSet rows = sql.executeQuery("PRAGMA table_info(" + literal(table) + ")")) {
            while (rows.next()) result.add(rows.getString("name"));
        }
        return result;
    }

    private static List<List<String>> rows(Statement sql, String query) throws SQLException {
        List<List<String>> result = new ArrayList<>();
        try (ResultSet rows = sql.executeQuery(query)) {
            int count = rows.getMetaData().getColumnCount();
            while (rows.next()) {
                List<String> row = new ArrayList<>();
                for (int index = 1; index <= count; index++) {
                    String value = rows.getString(index);
                    row.add(value == null ? "<NULL>" : value);
                }
                result.add(List.copyOf(row));
            }
        }
        return List.copyOf(result);
    }

    private static int integer(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            assertTrue(rows.next());
            int value = rows.getInt(1);
            assertFalse(rows.next());
            return value;
        }
    }

    private static String identifiers(List<String> names) {
        return names.stream().map(ApplicationDatabaseV9MigrationTest::quote).collect(Collectors.joining(","));
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private static String literal(String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
