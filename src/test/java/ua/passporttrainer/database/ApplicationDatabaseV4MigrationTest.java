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
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.model.QuestionVersion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationDatabaseV4MigrationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void upgradesV3AndPreservesExistingQuestionVersionsWithoutMedia() throws Exception {
        Path database = temporaryDirectory.resolve("upgrade-v3.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV3(provider);
        insertExistingQuestion(provider);

        ApplicationDatabaseMigrationRunner runner = new ApplicationDatabaseMigrationRunner();
        runner.migrate(provider);
        runner.migrate(provider);

        QuestionVersion version = ApplicationDatabaseContext.open(database)
                .questionVersionRepository()
                .findById("version:existing")
                .orElseThrow();
        assertEquals(Optional.empty(), version.mediaId());
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    ApplicationDatabaseMigrationRunner.CURRENT_VERSION,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('question_versions') WHERE name = 'media_id'")
            );
        }
    }

    @Test
    void rollsBackV4WhenMediaIndexConflicts() throws Exception {
        Path database = temporaryDirectory.resolve("rollback-v4.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV3(provider);
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE INDEX question_versions_media_id_idx "
                    + "ON question_versions(question_id)");
        }

        assertThrows(
                SQLException.class,
                () -> new ApplicationDatabaseMigrationRunner().migrate(provider)
        );

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    3,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    0,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('question_versions') WHERE name = 'media_id'")
            );
        }
    }

    private static void createV3(SQLiteConnectionProvider provider) throws Exception {
        applyMigration(
                provider,
                1,
                "create_examination_results",
                "/db/application-migration/V001__create_examination_results.sql"
        );
        applyMigration(
                provider,
                2,
                "create_users_and_result_ownership",
                "/db/application-migration/V002__create_users_and_result_ownership.sql"
        );
        applyMigration(
                provider,
                3,
                "create_admin_content_foundation",
                "/db/application-migration/V003__create_admin_content_foundation.sql"
        );
    }

    private static void applyMigration(
            SQLiteConnectionProvider provider,
            int version,
            String name,
            String resource
    ) throws Exception {
        byte[] migrationBytes;
        try (InputStream input = ApplicationDatabaseV4MigrationTest.class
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

    private static void insertExistingQuestion(SQLiteConnectionProvider provider)
            throws SQLException {
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users ("
                    + "id, username, display_name, password_hash, role, active, created_at, updated_at"
                    + ") VALUES (7, 'admin', 'Administrator', 'hash', 'ADMIN', 1, "
                    + "'2026-09-29T10:00:00Z', '2026-09-29T10:00:00Z')");
            statement.executeUpdate("INSERT INTO questions VALUES ("
                    + "'question:existing', 'DRAFT', 7, "
                    + "'2026-09-29T10:00:00Z', '2026-09-29T10:00:00Z')");
            statement.executeUpdate("INSERT INTO question_versions ("
                    + "version_id, question_id, version_number, question_type, prompt, "
                    + "created_by, created_at) VALUES ("
                    + "'version:existing', 'question:existing', 1, 'THEORETICAL', "
                    + "'Existing prompt', 7, '2026-09-29T10:00:00Z')");
            statement.executeUpdate("INSERT INTO question_options VALUES ("
                    + "'correct', 'version:existing', 0, 'Correct', 1)");
            statement.executeUpdate("INSERT INTO question_options VALUES ("
                    + "'wrong', 'version:existing', 1, 'Wrong', 0)");
        }
    }

    private static int scalarInt(Statement statement, String sql) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
