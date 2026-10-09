package ua.passporttrainer.controller;

/** UI boundary for irreversible assessment publication and archive confirmations. */
public interface AssessmentActionConfirmation {

    boolean confirmPublish(String title, int questionCount);

    boolean confirmArchive(String title);
}
