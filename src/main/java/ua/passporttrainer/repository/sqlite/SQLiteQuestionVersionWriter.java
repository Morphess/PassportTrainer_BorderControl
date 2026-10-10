package ua.passporttrainer.repository.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Optional;

import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;

/** Shared write mechanics for transactional question-version persistence. */
final class SQLiteQuestionVersionWriter {

    private static final String INSERT_VERSION = "INSERT INTO question_versions ("
            + "version_id, question_id, version_number, question_type, prompt, instructions, "
            + "explanation, difficulty, created_by, created_at, media_id, applicability_kind, continent_code"
            + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String INSERT_OPTION = "INSERT INTO question_options ("
            + "option_id, version_id, display_order, option_text, correct, media_id"
            + ") VALUES (?, ?, ?, ?, ?, ?)";

    private SQLiteQuestionVersionWriter() {
    }

    static void insert(Connection connection, QuestionVersion version) throws SQLException {
        insertVersion(connection, version);
        insertOptions(connection, version);
    }

    private static void insertVersion(Connection connection, QuestionVersion version)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_VERSION)) {
            statement.setString(1, version.versionId());
            statement.setString(2, version.questionId());
            statement.setInt(3, version.versionNumber());
            statement.setString(4, version.questionType().name());
            statement.setString(5, version.prompt());
            setOptionalText(statement, 6, version.instructions());
            setOptionalText(statement, 7, version.explanation());
            setOptionalText(statement, 8, version.difficulty());
            statement.setLong(9, version.createdBy());
            statement.setString(10, version.createdAt().toString());
            setOptionalText(statement, 11, version.mediaId());
            statement.setString(12, version.applicability().kind().name());
            setOptionalText(statement, 13, version.applicability().continentCode().map(Enum::name));
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Question version insert affected an unexpected row count");
            }
        }
    }

    private static void insertOptions(Connection connection, QuestionVersion version)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_OPTION)) {
            for (QuestionOption option : version.options()) {
                statement.setString(1, option.optionId());
                statement.setString(2, version.versionId());
                statement.setInt(3, option.displayOrder());
                statement.setString(4, option.text());
                statement.setInt(5, option.correct() ? 1 : 0);
                setOptionalText(statement, 6, option.mediaId());
                statement.addBatch();
            }
            for (int result : statement.executeBatch()) {
                if (result == 0 || result == Statement.EXECUTE_FAILED) {
                    throw new SQLException("Question option insert failed");
                }
            }
        }
    }

    private static void setOptionalText(
            PreparedStatement statement,
            int index,
            Optional<String> value
    ) throws SQLException {
        if (value.isPresent()) {
            statement.setString(index, value.get());
        } else {
            statement.setNull(index, Types.VARCHAR);
        }
    }
}
