package ua.passporttrainer.repository;

import java.util.List;

import ua.passporttrainer.model.BorderControlQuestion;

/** Read-only source of authored border-control questions. */
public interface BorderControlQuestionRepository {

    /** Returns every question in stable bank order. */
    List<BorderControlQuestion> findAll();
}
