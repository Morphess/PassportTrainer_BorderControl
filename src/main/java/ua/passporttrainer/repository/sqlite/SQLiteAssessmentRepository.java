package ua.passporttrainer.repository.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import ua.passporttrainer.database.DatabaseConnectionProvider;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraft;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.repository.AssessmentRepository;
import ua.passporttrainer.repository.RepositoryAccessException;

/** Persists mutable assessment drafts and immutable published snapshots. */
public final class SQLiteAssessmentRepository implements AssessmentRepository {

    private static final String ASSESSMENT_COLUMNS = "assessment_id, state, title, description, "
            + "created_by, created_at, updated_at";
    private static final String DRAFT_COLUMNS = "assessment_id, version_number, "
            + "ordering_policy, randomize_options, duration_seconds, pass_threshold_percent, "
            + "created_by, created_at, updated_by, updated_at, generated_question_count, generation_policy_id, "
            + "geographic_scope_kind, continent_code, scope_policy";
    private static final String VERSION_COLUMNS = "version_id, assessment_id, version_number, "
            + "title, description, question_count, ordering_policy, randomize_options, "
            + "duration_seconds, pass_threshold_percent, created_by, created_at, "
            + "published_by, published_at, generated_question_count, generation_policy_id, "
            + "geographic_scope_kind, continent_code, scope_policy";

    private final DatabaseConnectionProvider connectionProvider;

    public SQLiteAssessmentRepository(DatabaseConnectionProvider connectionProvider) {
        this.connectionProvider = Objects.requireNonNull(connectionProvider, "connectionProvider");
    }

    @Override
    public AssessmentDraftDefinition createDraft(AssessmentDraftDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        return inTransaction("Cannot create assessment draft", connection -> {
            insertAssessment(connection, definition.assessment());
            insertDraft(connection, definition.draft());
            insertDraftQuestions(connection, definition.draft());
            return definition;
        });
    }

    @Override
    public AssessmentDraftDefinition updateDraft(
            AssessmentDraftDefinition expected,
            AssessmentDraftDefinition updated
    ) {
        requireCompatibleDrafts(expected, updated);
        return inTransaction("Cannot update assessment draft", connection -> {
            requireCurrentDraft(connection, expected);
            updateAssessment(connection, updated.assessment());
            updateDraftRow(connection, updated.draft());
            deleteDraftQuestions(connection, updated.assessment().assessmentId());
            insertDraftQuestions(connection, updated.draft());
            return updated;
        });
    }

    @Override
    public AssessmentDraftDefinition createNextDraft(
            AssessmentDefinition expectedPublished,
            AssessmentDraftDefinition nextDraft
    ) {
        requireNextDraft(expectedPublished, nextDraft);
        return inTransaction("Cannot create next assessment draft", connection -> {
            requireCurrentAssessment(connection, expectedPublished);
            if (findDraft(connection, expectedPublished.assessmentId()).isPresent()) {
                throw new SQLException(
                        "Assessment already has a draft: " + expectedPublished.assessmentId()
                );
            }
            updateAssessment(connection, nextDraft.assessment());
            insertDraft(connection, nextDraft.draft());
            insertDraftQuestions(connection, nextDraft.draft());
            return nextDraft;
        });
    }

    @Override
    public AssessmentVersion publish(
            AssessmentDraftDefinition expectedDraft,
            AssessmentDefinition publishedAssessment,
            AssessmentVersion version
    ) {
        requirePublication(expectedDraft, publishedAssessment, version);
        return inTransaction("Cannot publish assessment version", connection -> {
            requireCurrentDraft(connection, expectedDraft);
            insertVersion(connection, version);
            insertVersionQuestions(connection, version);
            updateAssessment(connection, publishedAssessment);
            deleteDraftQuestions(connection, expectedDraft.assessment().assessmentId());
            deleteDraft(connection, expectedDraft.assessment().assessmentId());
            return version;
        });
    }

    @Override
    public AssessmentDefinition archive(
            AssessmentDefinition expected,
            AssessmentDefinition archived
    ) {
        requireArchive(expected, archived);
        return inTransaction("Cannot archive assessment", connection -> {
            requireCurrentAssessment(connection, expected);
            updateAssessment(connection, archived);
            return archived;
        });
    }

    @Override
    public Optional<AssessmentDefinition> findById(String assessmentId) {
        requireId(assessmentId, "assessmentId");
        try (Connection connection = connectionProvider.getConnection()) {
            return findAssessment(connection, assessmentId);
        } catch (SQLException exception) {
            throw new RepositoryAccessException("Cannot read assessment by ID", exception);
        }
    }

    @Override
    public List<AssessmentDefinition> findAll() {
        String sql = "SELECT " + ASSESSMENT_COLUMNS
                + " FROM assessments ORDER BY created_at, assessment_id";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<AssessmentDefinition> assessments = new ArrayList<>();
            while (resultSet.next()) {
                assessments.add(mapAssessment(resultSet));
            }
            return List.copyOf(assessments);
        } catch (SQLException exception) {
            throw new RepositoryAccessException("Cannot list assessments", exception);
        }
    }

    @Override
    public Optional<AssessmentDraftDefinition> findDraftByAssessmentId(String assessmentId) {
        requireId(assessmentId, "assessmentId");
        try (Connection connection = connectionProvider.getConnection()) {
            Optional<AssessmentDefinition> assessment = findAssessment(connection, assessmentId);
            if (assessment.isEmpty()
                    || assessment.orElseThrow().state() == AssessmentState.PUBLISHED) {
                return Optional.empty();
            }
            return findDraft(connection, assessmentId).map(draft ->
                    new AssessmentDraftDefinition(assessment.orElseThrow(), draft)
            );
        } catch (SQLException exception) {
            throw new RepositoryAccessException("Cannot read assessment draft", exception);
        }
    }

    @Override
    public Optional<AssessmentVersion> findVersionById(String versionId) {
        requireId(versionId, "versionId");
        try (Connection connection = connectionProvider.getConnection()) {
            return findVersion(connection, versionId);
        } catch (SQLException exception) {
            throw new RepositoryAccessException("Cannot read assessment version", exception);
        }
    }

    @Override
    public List<AssessmentVersion> findVersionsByAssessmentId(String assessmentId) {
        requireId(assessmentId, "assessmentId");
        String sql = "SELECT version_id FROM assessment_versions "
                + "WHERE assessment_id = ? ORDER BY version_number";
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, assessmentId);
            List<String> versionIds = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    versionIds.add(resultSet.getString("version_id"));
                }
            }
            List<AssessmentVersion> versions = new ArrayList<>(versionIds.size());
            for (String versionId : versionIds) {
                versions.add(findVersion(connection, versionId).orElseThrow(() ->
                        new RepositoryAccessException(
                                "Assessment version disappeared during read: " + versionId
                        )
                ));
            }
            return List.copyOf(versions);
        } catch (SQLException exception) {
            throw new RepositoryAccessException("Cannot list assessment versions", exception);
        }
    }

    private static void insertAssessment(
            Connection connection,
            AssessmentDefinition assessment
    ) throws SQLException {
        String sql = "INSERT INTO assessments (" + ASSESSMENT_COLUMNS
                + ") VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindAssessment(statement, assessment);
            statement.executeUpdate();
        }
    }

    private static void updateAssessment(
            Connection connection,
            AssessmentDefinition assessment
    ) throws SQLException {
        String sql = "UPDATE assessments SET state = ?, title = ?, description = ?, "
                + "updated_at = ? WHERE assessment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, assessment.state().name());
            statement.setString(2, assessment.title());
            setOptionalText(statement, 3, assessment.description());
            statement.setString(4, assessment.updatedAt().toString());
            statement.setString(5, assessment.assessmentId());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Unknown assessment ID: " + assessment.assessmentId());
            }
        }
    }

    private static void bindAssessment(
            PreparedStatement statement,
            AssessmentDefinition assessment
    ) throws SQLException {
        statement.setString(1, assessment.assessmentId());
        statement.setString(2, assessment.state().name());
        statement.setString(3, assessment.title());
        setOptionalText(statement, 4, assessment.description());
        statement.setLong(5, assessment.createdBy());
        statement.setString(6, assessment.createdAt().toString());
        statement.setString(7, assessment.updatedAt().toString());
    }

    private static void insertDraft(Connection connection, AssessmentDraft draft)
            throws SQLException {
        String sql = "INSERT INTO assessment_drafts (" + DRAFT_COLUMNS
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindDraft(statement, draft);
            statement.executeUpdate();
        }
    }

    private static void updateDraftRow(Connection connection, AssessmentDraft draft)
            throws SQLException {
        String sql = "UPDATE assessment_drafts SET version_number = ?, "
                + "ordering_policy = ?, randomize_options = ?, duration_seconds = ?, "
                + "pass_threshold_percent = ?, updated_by = ?, updated_at = ?, "
                + "generated_question_count = ?, generation_policy_id = ?, "
                + "geographic_scope_kind = ?, continent_code = ?, scope_policy = ? "
                + "WHERE assessment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, draft.versionNumber());
            statement.setString(2, draft.orderingPolicy().name());
            statement.setInt(3, draft.randomizeOptions() ? 1 : 0);
            setOptionalDuration(statement, 4, draft.duration());
            setOptionalInt(statement, 5, draft.passThresholdPercent());
            statement.setLong(6, draft.updatedBy());
            statement.setString(7, draft.updatedAt().toString());
            bindGeneratedComponent(statement, 8, draft.generatedComponent());
            bindGeography(statement, 10, draft.geographicScope(), draft.scopePolicy());
            statement.setString(13, draft.assessmentId());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Unknown assessment draft: " + draft.assessmentId());
            }
        }
    }

    private static void bindDraft(PreparedStatement statement, AssessmentDraft draft)
            throws SQLException {
        statement.setString(1, draft.assessmentId());
        statement.setInt(2, draft.versionNumber());
        statement.setString(3, draft.orderingPolicy().name());
        statement.setInt(4, draft.randomizeOptions() ? 1 : 0);
        setOptionalDuration(statement, 5, draft.duration());
        setOptionalInt(statement, 6, draft.passThresholdPercent());
        statement.setLong(7, draft.createdBy());
        statement.setString(8, draft.createdAt().toString());
        statement.setLong(9, draft.updatedBy());
        statement.setString(10, draft.updatedAt().toString());
        bindGeneratedComponent(statement, 11, draft.generatedComponent());
        bindGeography(statement, 13, draft.geographicScope(), draft.scopePolicy());
    }

    private static void insertDraftQuestions(Connection connection, AssessmentDraft draft)
            throws SQLException {
        String sql = "INSERT INTO assessment_draft_questions "
                + "(assessment_id, display_order, question_version_id) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < draft.questionVersionIds().size(); index++) {
                statement.setString(1, draft.assessmentId());
                statement.setInt(2, index);
                statement.setString(3, draft.questionVersionIds().get(index));
                statement.executeUpdate();
            }
        }
    }

    private static void insertVersion(Connection connection, AssessmentVersion version)
            throws SQLException {
        String sql = "INSERT INTO assessment_versions (" + VERSION_COLUMNS
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, version.versionId());
            statement.setString(2, version.assessmentId());
            statement.setInt(3, version.versionNumber());
            statement.setString(4, version.title());
            setOptionalText(statement, 5, version.description());
            statement.setInt(6, version.questionCount());
            statement.setString(7, version.orderingPolicy().name());
            statement.setInt(8, version.randomizeOptions() ? 1 : 0);
            setOptionalDuration(statement, 9, version.duration());
            setOptionalInt(statement, 10, version.passThresholdPercent());
            statement.setLong(11, version.createdBy());
            statement.setString(12, version.createdAt().toString());
            statement.setLong(13, version.publishedBy());
            statement.setString(14, version.publishedAt().toString());
            bindGeneratedComponent(statement, 15, version.generatedComponent());
            bindGeography(statement, 17, version.geographicScope(), version.scopePolicy());
            statement.executeUpdate();
        }
    }

    private static void insertVersionQuestions(
            Connection connection,
            AssessmentVersion version
    ) throws SQLException {
        String sql = "INSERT INTO assessment_version_questions "
                + "(version_id, display_order, question_version_id) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < version.questionVersionIds().size(); index++) {
                statement.setString(1, version.versionId());
                statement.setInt(2, index);
                statement.setString(3, version.questionVersionIds().get(index));
                statement.executeUpdate();
            }
        }
    }

    private static void deleteDraftQuestions(Connection connection, String assessmentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM assessment_draft_questions WHERE assessment_id = ?"
        )) {
            statement.setString(1, assessmentId);
            statement.executeUpdate();
        }
    }

    private static void deleteDraft(Connection connection, String assessmentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM assessment_drafts WHERE assessment_id = ?"
        )) {
            statement.setString(1, assessmentId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Unknown assessment draft: " + assessmentId);
            }
        }
    }

    private static Optional<AssessmentDefinition> findAssessment(
            Connection connection,
            String assessmentId
    ) throws SQLException {
        String sql = "SELECT " + ASSESSMENT_COLUMNS
                + " FROM assessments WHERE assessment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, assessmentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapAssessment(resultSet)) : Optional.empty();
            }
        }
    }

    private static Optional<AssessmentDraft> findDraft(
            Connection connection,
            String assessmentId
    ) throws SQLException {
        String sql = "SELECT " + DRAFT_COLUMNS
                + " FROM assessment_drafts WHERE assessment_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, assessmentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapDraft(
                        resultSet,
                        findQuestionVersionIds(
                                connection,
                                "assessment_draft_questions",
                                "assessment_id",
                                assessmentId
                        )
                ));
            }
        }
    }

    private static Optional<AssessmentVersion> findVersion(
            Connection connection,
            String versionId
    ) throws SQLException {
        String sql = "SELECT " + VERSION_COLUMNS
                + " FROM assessment_versions WHERE version_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, versionId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapVersion(
                        resultSet,
                        findQuestionVersionIds(
                                connection,
                                "assessment_version_questions",
                                "version_id",
                                versionId
                        )
                ));
            }
        }
    }

    private static List<String> findQuestionVersionIds(
            Connection connection,
            String table,
            String ownerColumn,
            String ownerId
    ) throws SQLException {
        String sql = "SELECT display_order, question_version_id FROM " + table
                + " WHERE " + ownerColumn + " = ? ORDER BY display_order";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ownerId);
            List<String> versionIds = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                int expectedOrder = 0;
                while (resultSet.next()) {
                    if (resultSet.getInt("display_order") != expectedOrder++) {
                        throw new SQLException("Non-contiguous assessment question order: " + ownerId);
                    }
                    versionIds.add(resultSet.getString("question_version_id"));
                }
            }
            return List.copyOf(versionIds);
        }
    }

    private static AssessmentDefinition mapAssessment(ResultSet resultSet)
            throws SQLException {
        try {
            return new AssessmentDefinition(
                    resultSet.getString("assessment_id"),
                    AssessmentState.valueOf(resultSet.getString("state")),
                    resultSet.getString("title"),
                    Optional.ofNullable(resultSet.getString("description")),
                    resultSet.getLong("created_by"),
                    Instant.parse(resultSet.getString("created_at")),
                    Instant.parse(resultSet.getString("updated_at"))
            );
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new SQLException("Invalid persisted assessment", exception);
        }
    }

    private static AssessmentDraft mapDraft(
            ResultSet resultSet,
            List<String> questionVersionIds
    ) throws SQLException {
        try {
            return new AssessmentDraft(
                    resultSet.getString("assessment_id"),
                    resultSet.getInt("version_number"),
                    questionVersionIds,
                    AssessmentOrderingPolicy.valueOf(resultSet.getString("ordering_policy")),
                    resultSet.getInt("randomize_options") != 0,
                    optionalDuration(resultSet, "duration_seconds"),
                    optionalInt(resultSet, "pass_threshold_percent"),
                    resultSet.getLong("created_by"),
                    Instant.parse(resultSet.getString("created_at")),
                    resultSet.getLong("updated_by"),
                    Instant.parse(resultSet.getString("updated_at")),
                    generatedComponent(resultSet),
                    geography(resultSet),
                    GeographicScopePolicy.valueOf(resultSet.getString("scope_policy"))
            );
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new SQLException("Invalid persisted assessment draft", exception);
        }
    }

    private static AssessmentVersion mapVersion(
            ResultSet resultSet,
            List<String> questionVersionIds
    ) throws SQLException {
        try {
            return new AssessmentVersion(
                    resultSet.getString("version_id"),
                    resultSet.getString("assessment_id"),
                    resultSet.getInt("version_number"),
                    resultSet.getString("title"),
                    Optional.ofNullable(resultSet.getString("description")),
                    questionVersionIds,
                    resultSet.getInt("question_count"),
                    AssessmentOrderingPolicy.valueOf(resultSet.getString("ordering_policy")),
                    resultSet.getInt("randomize_options") != 0,
                    optionalDuration(resultSet, "duration_seconds"),
                    optionalInt(resultSet, "pass_threshold_percent"),
                    resultSet.getLong("created_by"),
                    Instant.parse(resultSet.getString("created_at")),
                    resultSet.getLong("published_by"),
                    Instant.parse(resultSet.getString("published_at")),
                    generatedComponent(resultSet),
                    geography(resultSet),
                    GeographicScopePolicy.valueOf(resultSet.getString("scope_policy"))
            );
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new SQLException("Invalid persisted assessment version", exception);
        }
    }

    private static GeographicScope geography(ResultSet rows) throws SQLException {
        return GeographicScope.fromStorage(rows.getString("geographic_scope_kind"),
                rows.getString("continent_code"));
    }

    private static void bindGeography(
            PreparedStatement statement, int index, GeographicScope scope, GeographicScopePolicy policy
    ) throws SQLException {
        statement.setString(index, scope.kind());
        setOptionalText(statement, index + 1, scope.continentCode().map(Enum::name));
        statement.setString(index + 2, policy.name());
    }

    private static Optional<GeneratedComponentDefinition> generatedComponent(ResultSet rows)
            throws SQLException {
        long count = rows.getLong("generated_question_count");
        boolean absent = rows.wasNull();
        String policy = rows.getString("generation_policy_id");
        if (absent) {
            if (policy != null) {
                throw new SQLException("Partial generated component");
            }
            return Optional.empty();
        }
        if (policy == null || count <= 0 || count > Integer.MAX_VALUE) {
            throw new SQLException("Invalid generated component");
        }
        return Optional.of(new GeneratedComponentDefinition((int) count, policy));
    }

    private static void bindGeneratedComponent(
            PreparedStatement statement, int index, Optional<GeneratedComponentDefinition> component
    ) throws SQLException {
        if (component.isPresent()) {
            statement.setInt(index, component.orElseThrow().questionCount());
            statement.setString(index + 1, component.orElseThrow().generationPolicyId());
        } else {
            statement.setNull(index, Types.INTEGER);
            statement.setNull(index + 1, Types.VARCHAR);
        }
    }

    private void requireCurrentDraft(
            Connection connection,
            AssessmentDraftDefinition expected
    ) throws SQLException {
        AssessmentDefinition currentAssessment = findAssessment(
                connection, expected.assessment().assessmentId()
        ).orElseThrow(() -> new SQLException(
                "Unknown assessment ID: " + expected.assessment().assessmentId()
        ));
        AssessmentDraft currentDraft = findDraft(
                connection, expected.assessment().assessmentId()
        ).orElseThrow(() -> new SQLException(
                "Unknown assessment draft: " + expected.assessment().assessmentId()
        ));
        AssessmentDraftDefinition current = new AssessmentDraftDefinition(
                currentAssessment, currentDraft
        );
        if (!current.equals(expected)) {
            throw new SQLException(
                    "Assessment draft changed concurrently: " + expected.assessment().assessmentId()
            );
        }
    }

    private static void requireCurrentAssessment(
            Connection connection,
            AssessmentDefinition expected
    ) throws SQLException {
        AssessmentDefinition current = findAssessment(connection, expected.assessmentId())
                .orElseThrow(() -> new SQLException(
                        "Unknown assessment ID: " + expected.assessmentId()
                ));
        if (!current.equals(expected)) {
            throw new SQLException(
                    "Assessment changed concurrently: " + expected.assessmentId()
            );
        }
    }

    private static void requireCompatibleDrafts(
            AssessmentDraftDefinition expected,
            AssessmentDraftDefinition updated
    ) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(updated, "updated");
        AssessmentDefinition before = expected.assessment();
        AssessmentDefinition after = updated.assessment();
        AssessmentDraft beforeDraft = expected.draft();
        AssessmentDraft afterDraft = updated.draft();
        if (!before.assessmentId().equals(after.assessmentId())
                || before.state() != AssessmentState.DRAFT
                || after.state() != AssessmentState.DRAFT
                || before.createdBy() != after.createdBy()
                || !before.createdAt().equals(after.createdAt())
                || !beforeDraft.assessmentId().equals(afterDraft.assessmentId())
                || beforeDraft.versionNumber() != afterDraft.versionNumber()
                || beforeDraft.createdBy() != afterDraft.createdBy()
                || !beforeDraft.createdAt().equals(afterDraft.createdAt())) {
            throw new IllegalArgumentException("Draft update cannot replace stable assessment facts");
        }
    }

    private static void requireNextDraft(
            AssessmentDefinition expectedPublished,
            AssessmentDraftDefinition nextDraft
    ) {
        Objects.requireNonNull(expectedPublished, "expectedPublished");
        Objects.requireNonNull(nextDraft, "nextDraft");
        AssessmentDefinition nextAssessment = nextDraft.assessment();
        if (expectedPublished.state() != AssessmentState.PUBLISHED
                || nextAssessment.state() != AssessmentState.DRAFT
                || !expectedPublished.assessmentId().equals(nextAssessment.assessmentId())
                || expectedPublished.createdBy() != nextAssessment.createdBy()
                || !expectedPublished.createdAt().equals(nextAssessment.createdAt())) {
            throw new IllegalArgumentException("Next draft must continue a published assessment");
        }
    }

    private static void requirePublication(
            AssessmentDraftDefinition expectedDraft,
            AssessmentDefinition publishedAssessment,
            AssessmentVersion version
    ) {
        Objects.requireNonNull(expectedDraft, "expectedDraft");
        Objects.requireNonNull(publishedAssessment, "publishedAssessment");
        Objects.requireNonNull(version, "version");
        AssessmentDefinition draftAssessment = expectedDraft.assessment();
        AssessmentDraft draft = expectedDraft.draft();
        if (publishedAssessment.state() != AssessmentState.PUBLISHED
                || !draftAssessment.assessmentId().equals(publishedAssessment.assessmentId())
                || draftAssessment.createdBy() != publishedAssessment.createdBy()
                || !draftAssessment.createdAt().equals(publishedAssessment.createdAt())
                || !version.assessmentId().equals(draftAssessment.assessmentId())
                || version.versionNumber() != draft.versionNumber()
                || !version.title().equals(draftAssessment.title())
                || !version.description().equals(draftAssessment.description())
                || !version.questionVersionIds().equals(draft.questionVersionIds())
                || version.orderingPolicy() != draft.orderingPolicy()
                || version.randomizeOptions() != draft.randomizeOptions()
                || !version.duration().equals(draft.duration())
                || !version.passThresholdPercent().equals(draft.passThresholdPercent())
                || !version.generatedComponent().equals(draft.generatedComponent())
                || !version.geographicScope().equals(draft.geographicScope())
                || version.scopePolicy() != draft.scopePolicy()
                || version.createdBy() != draft.createdBy()
                || !version.createdAt().equals(draft.createdAt())) {
            throw new IllegalArgumentException("Published version must exactly snapshot the draft");
        }
    }

    private static void requireArchive(
            AssessmentDefinition expected,
            AssessmentDefinition archived
    ) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(archived, "archived");
        if (expected.state() == AssessmentState.ARCHIVED
                || archived.state() != AssessmentState.ARCHIVED
                || !expected.assessmentId().equals(archived.assessmentId())
                || !expected.title().equals(archived.title())
                || !expected.description().equals(archived.description())
                || expected.createdBy() != archived.createdBy()
                || !expected.createdAt().equals(archived.createdAt())) {
            throw new IllegalArgumentException("Invalid assessment archive transition");
        }
    }

    private <T> T inTransaction(String message, SqlWork<T> work) {
        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                if (failure instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new RepositoryAccessException(message, failure);
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new RepositoryAccessException(message, exception);
        }
    }

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static Optional<Duration> optionalDuration(ResultSet resultSet, String column)
            throws SQLException {
        long seconds = resultSet.getLong(column);
        return resultSet.wasNull() ? Optional.empty() : Optional.of(Duration.ofSeconds(seconds));
    }

    private static OptionalInt optionalInt(ResultSet resultSet, String column)
            throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? OptionalInt.empty() : OptionalInt.of(value);
    }

    private static void setOptionalDuration(
            PreparedStatement statement,
            int index,
            Optional<Duration> duration
    ) throws SQLException {
        if (duration.isPresent()) {
            statement.setLong(index, duration.orElseThrow().getSeconds());
        } else {
            statement.setNull(index, Types.INTEGER);
        }
    }

    private static void setOptionalInt(
            PreparedStatement statement,
            int index,
            OptionalInt value
    ) throws SQLException {
        if (value.isPresent()) {
            statement.setInt(index, value.getAsInt());
        } else {
            statement.setNull(index, Types.INTEGER);
        }
    }

    private static void setOptionalText(
            PreparedStatement statement,
            int index,
            Optional<String> value
    ) throws SQLException {
        if (value.isPresent()) {
            statement.setString(index, value.orElseThrow());
        } else {
            statement.setNull(index, Types.VARCHAR);
        }
    }

    private static void requireId(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }
}
