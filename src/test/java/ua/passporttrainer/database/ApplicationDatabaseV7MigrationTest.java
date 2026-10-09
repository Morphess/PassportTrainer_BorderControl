package ua.passporttrainer.database;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationDatabaseV7MigrationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void upgradesV6AssessmentsIntoEditableDraftDefinitions() throws Exception {
        Path database = temporaryDirectory.resolve("upgrade-v6.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV6(provider);
        insertLegacyAssessments(provider);

        ApplicationDatabaseMigrationRunner runner = new ApplicationDatabaseMigrationRunner();
        runner.migrate(provider);
        runner.migrate(provider);

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    ApplicationDatabaseMigrationRunner.CURRENT_VERSION,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(3, scalarInt(statement, "SELECT COUNT(*) FROM assessments"));
            assertEquals(
                    2,
                    scalarInt(statement, "SELECT COUNT(*) FROM assessments WHERE state = 'DRAFT'")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM assessments WHERE state = 'ARCHIVED'")
            );
            assertEquals(2, scalarInt(statement, "SELECT COUNT(*) FROM assessment_drafts"));
            assertEquals(
                    2,
                    scalarInt(statement, "SELECT COUNT(*) FROM assessment_drafts "
                            + "WHERE version_number = 1 AND ordering_policy = 'FIXED' "
                            + "AND randomize_options = 0")
            );
            assertEquals(0, scalarInt(statement, "SELECT COUNT(*) FROM assessment_versions"));
            assertEquals(1, tableCount(statement, "assessment_version_questions"));
        }
    }

    @Test
    void rollsBackEveryV7ChangeWhenVersionTableConflicts() throws Exception {
        Path database = temporaryDirectory.resolve("rollback-v7.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV6(provider);
        insertLegacyAssessments(provider);
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE assessment_versions (conflict INTEGER) STRICT");
        }

        assertThrows(
                SQLException.class,
                () -> new ApplicationDatabaseMigrationRunner().migrate(provider)
        );

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    6,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(1, tableCount(statement, "assessments"));
            assertEquals(0, tableCount(statement, "assessments_v006"));
            assertEquals(0, tableCount(statement, "assessment_drafts"));
            assertEquals(1, tableCount(statement, "assessment_versions"));
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM assessments "
                            + "WHERE assessment_id = 'assessment:published' "
                            + "AND state = 'PUBLISHED'")
            );
        }
    }

    private static void createV6(SQLiteConnectionProvider provider) throws Exception {
        applyMigration(provider, 1, "create_examination_results",
                "/db/application-migration/V001__create_examination_results.sql");
        applyMigration(provider, 2, "create_users_and_result_ownership",
                "/db/application-migration/V002__create_users_and_result_ownership.sql");
        applyMigration(provider, 3, "create_admin_content_foundation",
                "/db/application-migration/V003__create_admin_content_foundation.sql");
        applyMigration(provider, 4, "link_question_versions_to_media",
                "/db/application-migration/V004__link_question_versions_to_media.sql");
        applyMigration(provider, 5, "link_question_options_to_media",
                "/db/application-migration/V005__link_question_options_to_media.sql");
        applyMigration(provider, 6, "add_media_dimensions",
                "/db/application-migration/V006__add_media_dimensions.sql");
    }

    private static void applyMigration(
            SQLiteConnectionProvider provider,
            int version,
            String name,
            String resource
    ) throws Exception {
        byte[] migrationBytes;
        try (InputStream input = ApplicationDatabaseV7MigrationTest.class
                .getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Missing application migration: " + resource);
            }
            migrationBytes = input.readAllBytes();
        }
        String migrationSql = new String(migrationBytes, StandardCharsets.UTF_8);
        String checksum = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(migrationBytes)
        );

        try (Connection connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    for (String sql : migrationSql.split(";", -1)) {
                        if (!sql.isBlank()) {
                            statement.execute(sql.strip());
                        }
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO application_schema_migrations"
                                + "(version, name, checksum_sha256) VALUES (?, ?, ?)"
                )) {
                    statement.setInt(1, version);
                    statement.setString(2, name);
                    statement.setString(3, checksum);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static void insertLegacyAssessments(SQLiteConnectionProvider provider)
            throws SQLException {
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users ("
                    + "id, username, display_name, password_hash, role, active, created_at, updated_at"
                    + ") VALUES (7, 'admin', 'Administrator', 'hash', 'ADMIN', 1, "
                    + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z')");
            statement.executeUpdate("INSERT INTO assessments VALUES "
                    + "('assessment:draft', 'DRAFT', 'Draft', NULL, 7, "
                    + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z'), "
                    + "('assessment:published', 'PUBLISHED', 'Legacy published', NULL, 7, "
                    + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z'), "
                    + "('assessment:archived', 'ARCHIVED', 'Archived', NULL, 7, "
                    + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z')");
        }
    }

    private static int tableCount(Statement statement, String table) throws SQLException {
        try (PreparedStatement query = statement.getConnection().prepareStatement(
                "SELECT COUNT(*) FROM sqlite_schema WHERE type = 'table' AND name = ?"
        )) {
            query.setString(1, table);
            try (ResultSet resultSet = query.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static int scalarInt(Statement statement, String sql) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
