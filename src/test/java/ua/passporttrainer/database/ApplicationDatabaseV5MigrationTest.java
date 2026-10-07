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
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationDatabaseV5MigrationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void upgradesV4AndPreservesExistingVersionMediaAndTextOnlyOptions() throws Exception {
        Path database = temporaryDirectory.resolve("upgrade-v4.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV4(provider);
        insertV4Question(provider);

        ApplicationDatabaseMigrationRunner runner = new ApplicationDatabaseMigrationRunner();
        runner.migrate(provider);
        runner.migrate(provider);

        QuestionVersion version = ApplicationDatabaseContext.open(database)
                .questionVersionRepository()
                .findById("version:existing")
                .orElseThrow();
        assertEquals(Optional.of("media:existing"), version.mediaId());
        assertTrue(version.options().stream().allMatch(option -> option.mediaId().isEmpty()));
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    ApplicationDatabaseMigrationRunner.CURRENT_VERSION,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('question_options') WHERE name = 'media_id'")
            );
        }
    }

    @Test
    void createsFreshV5SchemaWithNullableOptionMediaReference() throws Exception {
        Path database = temporaryDirectory.resolve("fresh-v5.sqlite");
        ApplicationDatabaseContext.open(database);
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    ApplicationDatabaseMigrationRunner.CURRENT_VERSION,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('question_options') "
                            + "WHERE name = 'media_id' AND [notnull] = 0")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_foreign_key_list('question_options') "
                            + "WHERE [from] = 'media_id' AND [table] = 'media_metadata'")
            );
        }
    }

    @Test
    void rollsBackV5WhenOptionMediaIndexConflicts() throws Exception {
        Path database = temporaryDirectory.resolve("rollback-v5.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV4(provider);
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE INDEX question_options_media_id_idx "
                    + "ON question_options(option_id)");
        }

        assertThrows(
                SQLException.class,
                () -> new ApplicationDatabaseMigrationRunner().migrate(provider)
        );

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    4,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    0,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('question_options') WHERE name = 'media_id'")
            );
        }
    }

    private static void createV4(SQLiteConnectionProvider provider) throws Exception {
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
        applyMigration(
                provider,
                4,
                "link_question_versions_to_media",
                "/db/application-migration/V004__link_question_versions_to_media.sql"
        );
    }

    private static void applyMigration(
            SQLiteConnectionProvider provider,
            int version,
            String name,
            String resource
    ) throws Exception {
        byte[] migrationBytes;
        try (InputStream input = ApplicationDatabaseV5MigrationTest.class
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

    private static void insertV4Question(SQLiteConnectionProvider provider) throws SQLException {
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users ("
                    + "id, username, display_name, password_hash, role, active, created_at, updated_at"
                    + ") VALUES (7, 'admin', 'Administrator', 'hash', 'ADMIN', 1, "
                    + "'2026-09-29T10:00:00Z', '2026-09-29T10:00:00Z')");
            statement.executeUpdate("INSERT INTO media_metadata ("
                    + "media_id, reference_type, reference_value, mime_type, size_bytes, sha256, "
                    + "created_by, created_at, updated_at, archived) VALUES ("
                    + "'media:existing', 'UPLOADED_FILE', 'existing.png', 'image/png', NULL, NULL, "
                    + "7, '2026-09-29T10:00:00Z', '2026-09-29T10:00:00Z', 0)");
            statement.executeUpdate("INSERT INTO questions VALUES ("
                    + "'question:existing', 'DRAFT', 7, "
                    + "'2026-09-29T10:00:00Z', '2026-09-29T10:00:00Z')");
            statement.executeUpdate("INSERT INTO question_versions ("
                    + "version_id, question_id, version_number, question_type, prompt, "
                    + "created_by, created_at, media_id) VALUES ("
                    + "'version:existing', 'question:existing', 1, 'THEORETICAL', "
                    + "'Existing prompt', 7, '2026-09-29T10:00:00Z', 'media:existing')");
            statement.executeUpdate("INSERT INTO question_options ("
                    + "option_id, version_id, display_order, option_text, correct) VALUES ("
                    + "'correct', 'version:existing', 0, 'Correct', 1)");
            statement.executeUpdate("INSERT INTO question_options ("
                    + "option_id, version_id, display_order, option_text, correct) VALUES ("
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
