package ua.passporttrainer.database;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.repository.sqlite.SQLiteAssessmentRepository;
import ua.passporttrainer.repository.sqlite.SQLiteMediaRepository;
import ua.passporttrainer.repository.sqlite.SQLiteQuestionBankRepository;
import ua.passporttrainer.repository.sqlite.SQLiteQuestionRepository;
import ua.passporttrainer.repository.sqlite.SQLiteQuestionVersionRepository;
import ua.passporttrainer.repository.sqlite.SQLiteUserRepository;
import ua.passporttrainer.security.AuthenticatedUser;
import ua.passporttrainer.security.CurrentUserSession;
import ua.passporttrainer.service.AdminQuestionService;
import ua.passporttrainer.service.AuthorizationService;
import ua.passporttrainer.service.QuestionValidationService;
import ua.passporttrainer.service.QuestionVersionInput;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationDatabaseV8MigrationTest {
    private static final Instant NOW = Instant.parse("2026-10-09T10:00:00Z");
    @TempDir Path directory;

    @Test
    void freshV8EnforcesPairedSupportedComponentsAndImmutablePublishedFields() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("fresh.sqlite"));
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        seedAuthoredPublication(provider);
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(8, scalar(sql, "SELECT MAX(version) FROM application_schema_migrations"));
            sql.executeUpdate("INSERT INTO assessment_versions SELECT 'hybrid', assessment_id, 2, title, description, "
                    + "question_count, ordering_policy, randomize_options, duration_seconds, pass_threshold_percent, "
                    + "created_by, created_at, published_by, published_at, 3, 'GLOBAL_V1' "
                    + "FROM assessment_versions WHERE version_id='original'");
            sql.executeUpdate("INSERT INTO assessment_version_questions SELECT 'hybrid', display_order, question_version_id "
                    + "FROM assessment_version_questions WHERE version_id='original'");
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "UPDATE assessment_versions SET generated_question_count=4 WHERE version_id='hybrid'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "UPDATE assessment_versions SET generated_question_count=NULL, generation_policy_id=NULL WHERE version_id='hybrid'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "UPDATE assessment_versions SET generated_question_count=1, generation_policy_id='GLOBAL_V1' WHERE version_id='original'"));
            sql.executeUpdate("DELETE FROM assessment_version_questions WHERE version_id='hybrid'");
            assertThrows(SQLException.class, () -> sql.executeUpdate(
                    "DELETE FROM assessment_versions WHERE version_id='hybrid'"));
            assertEquals(3, scalar(sql, "SELECT generated_question_count FROM assessment_versions WHERE version_id='hybrid'"));
            sql.executeUpdate("INSERT INTO assessment_drafts SELECT assessment_id, 3, ordering_policy, randomize_options, "
                    + "duration_seconds, pass_threshold_percent, created_by, created_at, published_by, published_at, NULL, NULL "
                    + "FROM assessment_versions WHERE version_id='original'");
            for (String invalid : List.of(
                    "generated_question_count=0, generation_policy_id='GLOBAL_V1'",
                    "generated_question_count=-1, generation_policy_id='GLOBAL_V1'",
                    "generated_question_count=1, generation_policy_id=NULL",
                    "generated_question_count=NULL, generation_policy_id='GLOBAL_V1'",
                    "generated_question_count=1, generation_policy_id='FUTURE_V2'")) {
                assertThrows(SQLException.class, () -> sql.executeUpdate("UPDATE assessment_drafts SET " + invalid));
            }
            sql.executeUpdate("UPDATE assessment_drafts SET generated_question_count=2, generation_policy_id='GLOBAL_V1'");
            assertEquals(2, scalar(sql, "SELECT generated_question_count FROM assessment_drafts"));
        }
    }

    @Test
    void upgradesV7WithoutChangingAuthoredHistoryOrQuestionReferences() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("upgrade.sqlite"));
        createV7(provider);
        seedAuthoredPublication(provider);
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        new ApplicationDatabaseMigrationRunner().migrate(provider);
        var version = new SQLiteAssessmentRepository(provider).findVersionById("original").orElseThrow();
        assertEquals(AssessmentSource.AUTHORED, version.source());
        assertEquals("Original publication", version.title());
        assertEquals(1, version.versionNumber());
        assertEquals(1, version.totalQuestionCount());
        assertEquals(java.time.Duration.ofSeconds(60), version.duration().orElseThrow());
        assertEquals(50, version.passThresholdPercent().orElseThrow());
        assertEquals(NOW, version.publishedAt());
        assertEquals(1, version.questionVersionIds().size());
        assertEquals("Historical prompt", new SQLiteQuestionVersionRepository(provider)
                .findById(version.questionVersionIds().getFirst()).orElseThrow().prompt());
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(8, scalar(sql, "SELECT MAX(version) FROM application_schema_migrations"));
            assertEquals(1, scalar(sql, "SELECT COUNT(*) FROM assessment_versions WHERE generated_question_count IS NULL AND generation_policy_id IS NULL"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("DELETE FROM question_versions"));
        }
    }

    @Test
    void conflictAfterColumnAdditionsRollsBackAllV8ChangesAndRetainsV7History() throws Exception {
        var provider = new SQLiteConnectionProvider(directory.resolve("rollback.sqlite"));
        createV7(provider);
        seedAuthoredPublication(provider);
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TRIGGER assessment_version_generated_component_immutable "
                    + "BEFORE UPDATE ON assessment_versions BEGIN SELECT 1; END;");
        }
        assertThrows(SQLException.class, () -> new ApplicationDatabaseMigrationRunner().migrate(provider));
        try (var connection = provider.getConnection(); var sql = connection.createStatement()) {
            assertEquals(7, scalar(sql, "SELECT MAX(version) FROM application_schema_migrations"));
            for (String table : List.of("assessment_drafts", "assessment_versions")) {
                assertEquals(0, scalar(sql, "SELECT COUNT(*) FROM pragma_table_info('" + table
                        + "') WHERE name IN ('generated_question_count','generation_policy_id')"));
            }
            assertEquals(0, scalar(sql, "SELECT COUNT(*) FROM sqlite_schema WHERE name='assessment_hybrid_version_no_delete'"));
            assertEquals(1, scalar(sql, "SELECT COUNT(*) FROM assessment_versions WHERE title='Original publication' AND question_count=1 AND duration_seconds=60"));
            assertEquals(1, scalar(sql, "SELECT COUNT(*) FROM assessment_version_questions WHERE version_id='original'"));
        }
    }

    private static void createV7(SQLiteConnectionProvider provider) throws Exception {
        String[] names = {"create_examination_results", "create_users_and_result_ownership",
                "create_admin_content_foundation", "link_question_versions_to_media",
                "link_question_options_to_media", "add_media_dimensions", "create_assessment_versions"};
        try (var connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            try (var sql = connection.createStatement()) {
                for (int index = 0; index < names.length; index++) {
                    String resource = "/db/application-migration/V%03d__%s.sql".formatted(index + 1, names[index]);
                    byte[] bytes;
                    try (var input = ApplicationDatabaseV8MigrationTest.class.getResourceAsStream(resource)) {
                        if (input == null) throw new IllegalStateException("Missing migration " + resource);
                        bytes = input.readAllBytes();
                    }
                    sql.executeUpdate(new String(bytes, StandardCharsets.UTF_8));
                    try (var row = connection.prepareStatement("INSERT INTO application_schema_migrations(version,name,checksum_sha256) VALUES(?,?,?)")) {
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

    private static void seedAuthoredPublication(SQLiteConnectionProvider provider) throws Exception {
        var users = new SQLiteUserRepository(provider);
        var administrator = users.create(new NewUser("migration-admin", "Administrator", "fixture-hash", UserRole.ADMIN, NOW));
        var session = new CurrentUserSession();
        session.login(AuthenticatedUser.from(administrator));
        var questions = new AdminQuestionService(new AuthorizationService(session, users),
                new SQLiteQuestionRepository(provider), new SQLiteQuestionVersionRepository(provider),
                new SQLiteQuestionBankRepository(provider), new SQLiteMediaRepository(provider),
                new QuestionValidationService(), Clock.fixed(NOW, ZoneOffset.UTC), () -> UUID.randomUUID().toString());
        var question = questions.createDraftQuestion(new QuestionVersionInput(AuthoredQuestionType.THEORETICAL,
                "Historical prompt", Optional.empty(), Optional.empty(), Optional.empty(),
                List.of(new QuestionOption("a", 0, "Alpha", true, Optional.empty()),
                        new QuestionOption("b", 1, "Beta", false, Optional.empty())), Optional.empty()));
        questions.activateQuestion(question.questionId());
        var version = questions.listQuestionVersions(question.questionId()).getFirst();
        try (var connection = provider.getConnection()) {
            try (var row = connection.prepareStatement("INSERT INTO assessments VALUES('assessment','PUBLISHED','Original publication',NULL,?,?,?)")) {
                row.setLong(1, administrator.id()); row.setString(2, NOW.toString()); row.setString(3, NOW.toString()); row.executeUpdate();
            }
            try (var row = connection.prepareStatement("INSERT INTO assessment_versions(version_id,assessment_id,version_number,title,question_count,ordering_policy,randomize_options,duration_seconds,pass_threshold_percent,created_by,created_at,published_by,published_at) "
                    + "VALUES('original','assessment',1,'Original publication',1,'FIXED',0,60,50,?,?,?,?)")) {
                row.setLong(1, administrator.id()); row.setString(2, NOW.toString());
                row.setLong(3, administrator.id()); row.setString(4, NOW.toString()); row.executeUpdate();
            }
            try (var row = connection.prepareStatement("INSERT INTO assessment_version_questions VALUES('original',0,?)")) {
                row.setString(1, version.versionId()); row.executeUpdate();
            }
        }
    }

    private static int scalar(Statement statement, String sql) throws SQLException {
        try (var rows = statement.executeQuery(sql)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }
}
