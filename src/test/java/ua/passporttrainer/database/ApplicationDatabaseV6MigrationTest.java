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
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.model.MediaMetadata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApplicationDatabaseV6MigrationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void upgradesV5AndPreservesExistingMediaWithoutDimensions() throws Exception {
        Path database = temporaryDirectory.resolve("upgrade-v5.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV5(provider);
        insertExistingMedia(provider);

        ApplicationDatabaseMigrationRunner runner = new ApplicationDatabaseMigrationRunner();
        runner.migrate(provider);
        runner.migrate(provider);

        MediaMetadata media = ApplicationDatabaseContext.open(database)
                .mediaRepository()
                .findById("media:existing")
                .orElseThrow();
        assertEquals(OptionalInt.empty(), media.widthPixels());
        assertEquals(OptionalInt.empty(), media.heightPixels());
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    ApplicationDatabaseMigrationRunner.CURRENT_VERSION,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    2,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('media_metadata') "
                            + "WHERE name IN ('width_pixels', 'height_pixels')")
            );
        }
    }

    @Test
    void freshV6SchemaRequiresPairedPositiveDimensions() throws Exception {
        Path database = temporaryDirectory.resolve("fresh-v6.sqlite");
        ApplicationDatabaseContext.open(database);
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            insertUser(statement);
            assertThrows(
                    SQLException.class,
                    () -> statement.executeUpdate("INSERT INTO media_metadata ("
                            + "media_id, reference_type, reference_value, mime_type, "
                            + "width_pixels, created_by, created_at, updated_at, archived) VALUES ("
                            + "'media:invalid', 'UPLOADED_FILE', 'objects/invalid.png', "
                            + "'image/png', 4, 7, '2026-10-07T10:00:00Z', "
                            + "'2026-10-07T10:00:00Z', 0)")
            );
        }
    }

    @Test
    void rollsBackV6WhenHeightColumnConflicts() throws Exception {
        Path database = temporaryDirectory.resolve("rollback-v6.sqlite");
        SQLiteConnectionProvider provider = new SQLiteConnectionProvider(database);
        createV5(provider);
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE media_metadata ADD COLUMN height_pixels INTEGER");
        }

        assertThrows(
                SQLException.class,
                () -> new ApplicationDatabaseMigrationRunner().migrate(provider)
        );

        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            assertEquals(
                    5,
                    scalarInt(statement, "SELECT MAX(version) FROM application_schema_migrations")
            );
            assertEquals(
                    0,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('media_metadata') WHERE name = 'width_pixels'")
            );
            assertEquals(
                    1,
                    scalarInt(statement, "SELECT COUNT(*) FROM "
                            + "pragma_table_info('media_metadata') WHERE name = 'height_pixels'")
            );
        }
    }

    private static void createV5(SQLiteConnectionProvider provider) throws Exception {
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
        applyMigration(
                provider,
                5,
                "link_question_options_to_media",
                "/db/application-migration/V005__link_question_options_to_media.sql"
        );
    }

    private static void applyMigration(
            SQLiteConnectionProvider provider,
            int version,
            String name,
            String resource
    ) throws Exception {
        byte[] migrationBytes;
        try (InputStream input = ApplicationDatabaseV6MigrationTest.class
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

    private static void insertExistingMedia(SQLiteConnectionProvider provider)
            throws SQLException {
        try (Connection connection = provider.getConnection();
             Statement statement = connection.createStatement()) {
            insertUser(statement);
            statement.executeUpdate("INSERT INTO media_metadata ("
                    + "media_id, reference_type, reference_value, mime_type, size_bytes, sha256, "
                    + "created_by, created_at, updated_at, archived) VALUES ("
                    + "'media:existing', 'UPLOADED_FILE', 'objects/existing.png', "
                    + "'image/png', 128, '" + "a".repeat(64) + "', 7, "
                    + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z', 0)");
        }
    }

    private static void insertUser(Statement statement) throws SQLException {
        statement.executeUpdate("INSERT INTO users ("
                + "id, username, display_name, password_hash, role, active, created_at, updated_at"
                + ") VALUES (7, 'admin', 'Administrator', 'hash', 'ADMIN', 1, "
                + "'2026-10-07T10:00:00Z', '2026-10-07T10:00:00Z')");
    }

    private static int scalarInt(Statement statement, String sql) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
