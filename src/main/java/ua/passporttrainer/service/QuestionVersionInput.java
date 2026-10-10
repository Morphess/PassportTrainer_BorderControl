package ua.passporttrainer.service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionApplicability;

/** Unpersisted authored content for an initial or subsequent immutable version. */
public record QuestionVersionInput(
        AuthoredQuestionType questionType,
        String prompt,
        Optional<String> instructions,
        Optional<String> explanation,
        Optional<String> difficulty,
        List<QuestionOption> options,
        Optional<String> mediaId,
        QuestionApplicability applicability
) {
    public QuestionVersionInput {
        instructions = Objects.requireNonNull(instructions, "instructions");
        explanation = Objects.requireNonNull(explanation, "explanation");
        difficulty = Objects.requireNonNull(difficulty, "difficulty");
        options = List.copyOf(Objects.requireNonNull(options, "options"));
        mediaId = Objects.requireNonNull(mediaId, "mediaId");
        applicability = Objects.requireNonNull(applicability, "applicability");
    }
}
