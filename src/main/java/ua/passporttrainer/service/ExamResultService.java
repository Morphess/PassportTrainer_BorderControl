package ua.passporttrainer.service;

import java.util.Objects;

import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.ExamResult;
import ua.passporttrainer.model.QuizAnswer;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizSession;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.QuizSessionCompletion;
import ua.passporttrainer.repository.ResultRepository;

/** Persists authoritative normal or timed-out Examination summaries without derived pass/fail state. */
public final class ExamResultService {

    private final ResultRepository resultRepository;

    public ExamResultService(ResultRepository resultRepository) {
        this.resultRepository = Objects.requireNonNull(resultRepository, "resultRepository");
    }

    public ExamResult saveExamResult(
            long resultId,
            QuizSessionCompletion completion,
            QuestionSetExecutionDescriptor executionDescriptor
    ) {
        Objects.requireNonNull(completion, "completion");
        QuizSession completedSession = completion.session();
        Objects.requireNonNull(executionDescriptor, "executionDescriptor");
        if (executionDescriptor.source() == AssessmentSource.AUTHORED) {
            if (executionDescriptor.questionVersionMapping().size() != completedSession.questions().size()) {
                throw new IllegalArgumentException("Execution origins do not cover this session");
            }
            for (var question : completedSession.questions()) {
                if (!executionDescriptor.questionVersionMapping().containsKey(question.id())) {
                    throw new IllegalArgumentException("Execution origins reference another session");
                }
            }
        }
        if (completedSession.mode() != QuizMode.EXAMINATION) {
            throw new IllegalArgumentException("Quiz session is not an examination");
        }
        if (completion.reason() == QuizCompletionReason.TIMED_OUT) {
            var duration = executionDescriptor.policies().duration().orElseThrow(() ->
                    new IllegalArgumentException("Timeout requires an immutable duration policy"));
            if (!completion.deadline().orElseThrow().equals(completedSession.startedAt().plus(duration))) {
                throw new IllegalArgumentException("Timeout deadline does not match the execution policy");
            }
        }

        int correctAnswers = 0;
        for (QuizAnswer answer : completedSession.answers()) {
            if (answer.correct()) {
                correctAnswers++;
            }
        }
        Long userId = completedSession.userId() == QuizSessionCoordinator.ANONYMOUS_USER_ID
                ? null
                : completedSession.userId();
        ExamResult result = new ExamResult(
                resultId,
                userId,
                completedSession.id(),
                executionDescriptor.source(),
                executionDescriptor.assessmentProvenance(),
                completedSession.startedAt(),
                completedSession.completedAt(),
                correctAnswers,
                completedSession.questions().size()
        );
        return resultRepository.save(result);
    }
}
