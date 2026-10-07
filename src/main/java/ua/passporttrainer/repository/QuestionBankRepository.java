package ua.passporttrainer.repository;

import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionVersion;

/** Transaction boundary for multi-table Question Bank writes. */
public interface QuestionBankRepository {

    Question create(Question question, QuestionVersion initialVersion);

    QuestionVersion appendVersion(Question updatedQuestion, QuestionVersion version);
}
