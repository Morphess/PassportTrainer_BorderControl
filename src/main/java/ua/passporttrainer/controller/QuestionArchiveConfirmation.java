package ua.passporttrainer.controller;

/** Confirms the terminal archive transition for one authored question. */
@FunctionalInterface
public interface QuestionArchiveConfirmation {

    boolean confirmArchive(String prompt);
}
