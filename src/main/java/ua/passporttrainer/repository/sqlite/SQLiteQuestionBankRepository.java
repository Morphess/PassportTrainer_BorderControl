package ua.passporttrainer.repository.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.database.DatabaseConnectionProvider;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.repository.QuestionBankRepository;
import ua.passporttrainer.repository.RepositoryAccessException;

/** Executes multi-table Question Bank writes in one application-database transaction. */
public final class SQLiteQuestionBankRepository implements QuestionBankRepository {

    private static final String INSERT_QUESTION = "INSERT INTO questions ("
            + "question_id, lifecycle_state, created_by, created_at, updated_at"
            + ") VALUES (?, ?, ?, ?, ?)";
    private static final String TOUCH_QUESTION = "UPDATE questions SET updated_at = ? "
            + "WHERE question_id = ? AND lifecycle_state = ?";
    private static final String NEXT_VERSION_NUMBER = "SELECT COALESCE(MAX(version_number), 0) + 1 "
            + "FROM question_versions WHERE question_id = ?";
    private static final String AVAILABLE_MEDIA = "SELECT archived FROM media_metadata "
            + "WHERE media_id = ?";

    private final DatabaseConnectionProvider connectionProvider;

    public SQLiteQuestionBankRepository(DatabaseConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public Question create(Question question, QuestionVersion initialVersion) {
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(initialVersion, "initialVersion");
        if (!question.questionId().equals(initialVersion.questionId())
                || initialVersion.versionNumber() != 1) {
            throw new IllegalArgumentException("Initial version does not match its question");
        }
        return transact("Cannot create authored question", connection -> {
            insertQuestion(connection, question);
            requireAvailableMedia(connection, initialVersion);
            SQLiteQuestionVersionWriter.insert(connection, initialVersion);
            return question;
        });
    }

    @Override
    public QuestionVersion appendVersion(Question updatedQuestion, QuestionVersion version) {
        Objects.requireNonNull(updatedQuestion, "updatedQuestion");
        Objects.requireNonNull(version, "version");
        if (!updatedQuestion.questionId().equals(version.questionId())) {
            throw new IllegalArgumentException("Question version belongs to another question");
        }
        return transact("Cannot append authored question version", connection -> {
            requireNextVersionNumber(connection, version);
            touchQuestion(connection, updatedQuestion);
            requireAvailableMedia(connection, version);
            SQLiteQuestionVersionWriter.insert(connection, version);
            return version;
        });
    }

    private <T> T transact(String errorMessage, Transaction<T> transaction) {
        try (Connection connection = connectionProvider.getConnection()) {
            if (!connection.getAutoCommit()) {
                throw new IllegalStateException("Question Bank connection already has a transaction");
            }
            connection.setAutoCommit(false);
            try {
                T result = transaction.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new RepositoryAccessException(errorMessage, exception);
        }
    }

    private static void insertQuestion(Connection connection, Question question)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_QUESTION)) {
            statement.setString(1, question.questionId());
            statement.setString(2, question.lifecycleState().name());
            statement.setLong(3, question.createdBy());
            statement.setString(4, question.createdAt().toString());
            statement.setString(5, question.updatedAt().toString());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Question insert affected an unexpected row count");
            }
        }
    }

    private static void touchQuestion(Connection connection, Question question)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(TOUCH_QUESTION)) {
            statement.setString(1, question.updatedAt().toString());
            statement.setString(2, question.questionId());
            statement.setString(3, question.lifecycleState().name());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Question changed before version append");
            }
        }
    }

    private static void requireNextVersionNumber(
            Connection connection,
            QuestionVersion version
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(NEXT_VERSION_NUMBER)) {
            statement.setString(1, version.questionId());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next() || resultSet.getInt(1) != version.versionNumber()) {
                    throw new SQLException("Question version number is not the next value");
                }
            }
        }
    }

    private static void requireAvailableMedia(
            Connection connection,
            QuestionVersion version
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(AVAILABLE_MEDIA)) {
            requireAvailableMedia(statement, version.mediaId(), "Question version");
            for (QuestionOption option : version.options()) {
                requireAvailableMedia(statement, option.mediaId(), "Question option");
            }
        }
    }

    private static void requireAvailableMedia(
            PreparedStatement statement,
            Optional<String> mediaId,
            String owner
    ) throws SQLException {
        if (mediaId.isEmpty()) {
            return;
        }
        String value = mediaId.get();
        statement.setString(1, value);
        try (ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException(owner + " media metadata does not exist: " + value);
            }
            if (resultSet.getInt("archived") != 0) {
                throw new SQLException(owner + " media metadata is archived: " + value);
            }
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    @FunctionalInterface
    private interface Transaction<T> {
        T execute(Connection connection) throws SQLException;
    }
}
