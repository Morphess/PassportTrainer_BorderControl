package ua.passporttrainer.repository.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.BorderControlTopic;
import ua.passporttrainer.repository.RepositoryAccessException;

class ClasspathBorderControlQuestionRepositoryTest {

    private static final String HEADER_LINE = String.join("\t", ClasspathBorderControlQuestionRepository.HEADER);
    private static final String SHA = "a".repeat(64);

    @Test
    void parsesAValidRowWithStableOptionIdentities() throws Exception {
        ClasspathBorderControlQuestionRepository repository = parse(row("bc-eu-001", "B"));

        List<BorderControlQuestion> questions = repository.findAll();
        assertEquals(1, questions.size());
        BorderControlQuestion question = questions.getFirst();
        assertEquals("bc-eu-001", question.id());
        assertEquals("continent:europe", question.continentId());
        assertEquals(BorderControlTopic.DOCUMENT_TYPE, question.topic());
        assertEquals("Європа/Україна/ззп.jpg", question.imageRelativePath());
        assertEquals(List.of("A", "B", "C", "D"), question.options().stream().map(option -> option.id()).toList());
        assertEquals("B", question.correctOptionId());
        assertEquals("Варіант Б", question.options().get(1).text());
    }

    @Test
    void acceptsByteOrderMarkAndCarriageReturns() throws Exception {
        String source = "﻿" + HEADER_LINE + "\r\n" + row("bc-eu-001", "A") + "\r\n";
        ClasspathBorderControlQuestionRepository repository =
                ClasspathBorderControlQuestionRepository.parse(new StringReader(source));
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void rejectsMalformedBanksInsteadOfDroppingRows() {
        assertInvalid("");
        assertInvalid("id\tprompt\n" + row("bc-eu-001", "A"));
        assertInvalid(HEADER_LINE + "\n");
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A") + "\n\n");
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A") + "\n" + row("bc-eu-001", "B"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "E"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("DOCUMENT_TYPE", "UNKNOWN_TOPIC"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace(SHA, "ABC"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("continent:europe", "europe"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("Європа/Україна/ззп.jpg", "/abs/path.jpg"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("Європа/Україна/ззп.jpg", "../escape.jpg"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("Варіант Б", "Варіант А"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A").replace("\tПояснення\t", "\t \t"));
        assertInvalid(HEADER_LINE + "\n" + row("bc-eu-001", "A") + "\tзайве поле");
    }

    @Test
    void reportsMissingResourceAsRepositoryFailure() {
        RepositoryAccessException failure = assertThrows(
                RepositoryAccessException.class,
                () -> ClasspathBorderControlQuestionRepository.loadResource("/border-control/missing.tsv")
        );
        assertTrue(failure.getMessage().contains("missing"));
    }

    @Test
    void bundledBankLoads() {
        assertFalse(ClasspathBorderControlQuestionRepository.loadDefault().findAll().isEmpty());
    }

    private static ClasspathBorderControlQuestionRepository parse(String row) throws Exception {
        return ClasspathBorderControlQuestionRepository.parse(new StringReader(HEADER_LINE + "\n" + row + "\n"));
    }

    private static void assertInvalid(String source) {
        assertThrows(
                RepositoryAccessException.class,
                () -> ClasspathBorderControlQuestionRepository.parse(new StringReader(source))
        );
    }

    private static String row(String id, String correctOption) {
        return String.join("\t",
                id, "continent:europe", "DOCUMENT_TYPE", "Європа/Україна/ззп.jpg", SHA,
                "Визначте вид документа.", "Варіант А", "Варіант Б", "Варіант В", "Варіант Г",
                correctOption, "Пояснення", "Закон України «Про прикордонний контроль»"
        );
    }
}
