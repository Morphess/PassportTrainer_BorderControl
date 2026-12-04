package ua.passporttrainer.repository.resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import ua.passporttrainer.model.BorderControlOption;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.BorderControlTopic;
import ua.passporttrainer.repository.BorderControlQuestionRepository;
import ua.passporttrainer.repository.RepositoryAccessException;

/**
 * Strictly parsed, versioned UTF-8 TSV question bank bundled with the application.
 *
 * <p>The whole bank is validated when loaded; any malformed row rejects the bank instead of
 * silently dropping questions.
 */
public final class ClasspathBorderControlQuestionRepository implements BorderControlQuestionRepository {

    public static final String DEFAULT_RESOURCE = "/border-control/border-control-questions.tsv";

    static final List<String> HEADER = List.of(
            "id", "continentId", "topic", "imagePath", "imageSha256", "prompt",
            "optionA", "optionB", "optionC", "optionD", "correctOption",
            "explanation", "legalBasis"
    );
    private static final List<String> OPTION_IDS = List.of("A", "B", "C", "D");

    private final List<BorderControlQuestion> questions;

    private ClasspathBorderControlQuestionRepository(List<BorderControlQuestion> questions) {
        this.questions = List.copyOf(questions);
    }

    public static ClasspathBorderControlQuestionRepository loadDefault() {
        return loadResource(DEFAULT_RESOURCE);
    }

    public static ClasspathBorderControlQuestionRepository loadResource(String resourcePath) {
        Objects.requireNonNull(resourcePath, "resourcePath");
        InputStream stream = ClasspathBorderControlQuestionRepository.class.getResourceAsStream(resourcePath);
        if (stream == null) {
            throw new RepositoryAccessException("Border-control question bank is missing: " + resourcePath);
        }
        try (Reader reader = new InputStreamReader(
                stream,
                StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
        )) {
            return parse(reader);
        } catch (IOException exception) {
            throw new RepositoryAccessException(
                    "Border-control question bank cannot be read: " + resourcePath, exception
            );
        }
    }

    public static ClasspathBorderControlQuestionRepository parse(Reader source) throws IOException {
        Objects.requireNonNull(source, "source");
        BufferedReader reader = new BufferedReader(source);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            throw invalid(1, "the bank is empty");
        }
        if (headerLine.startsWith("﻿")) {
            headerLine = headerLine.substring(1);
        }
        if (!List.of(stripCarriageReturn(headerLine).split("\t", -1)).equals(HEADER)) {
            throw invalid(1, "unexpected header");
        }

        List<BorderControlQuestion> parsed = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        String line;
        int lineNumber = 1;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            line = stripCarriageReturn(line);
            if (line.isEmpty()) {
                throw invalid(lineNumber, "blank lines are not allowed");
            }
            BorderControlQuestion question = parseRow(lineNumber, line);
            if (!ids.add(question.id())) {
                throw invalid(lineNumber, "duplicate question ID " + question.id());
            }
            parsed.add(question);
        }
        if (parsed.isEmpty()) {
            throw invalid(lineNumber, "the bank contains no questions");
        }
        return new ClasspathBorderControlQuestionRepository(parsed);
    }

    @Override
    public List<BorderControlQuestion> findAll() {
        return questions;
    }

    private static BorderControlQuestion parseRow(int lineNumber, String line) {
        String[] fields = line.split("\t", -1);
        if (fields.length != HEADER.size()) {
            throw invalid(lineNumber, "expected " + HEADER.size() + " fields but found " + fields.length);
        }
        for (int index = 0; index < fields.length; index++) {
            if (fields[index].isBlank() || !fields[index].strip().equals(fields[index])) {
                throw invalid(lineNumber, "field " + HEADER.get(index) + " must be non-blank and trimmed");
            }
        }
        String imagePath = fields[3];
        if (imagePath.startsWith("/") || imagePath.contains("\\") || imagePath.contains("..")) {
            throw invalid(lineNumber, "imagePath must be a relative catalogue source path");
        }
        BorderControlTopic topic;
        try {
            topic = BorderControlTopic.valueOf(fields[2]);
        } catch (IllegalArgumentException exception) {
            throw invalid(lineNumber, "unknown topic " + fields[2]);
        }
        String correctOption = fields[10].toUpperCase(Locale.ROOT);
        if (!OPTION_IDS.contains(correctOption)) {
            throw invalid(lineNumber, "correctOption must be one of " + OPTION_IDS);
        }
        List<BorderControlOption> options = new ArrayList<>();
        for (int index = 0; index < OPTION_IDS.size(); index++) {
            options.add(new BorderControlOption(OPTION_IDS.get(index), fields[6 + index]));
        }
        try {
            return new BorderControlQuestion(
                    fields[0], fields[1], topic, imagePath, fields[4], fields[5],
                    options, correctOption, fields[11], fields[12]
            );
        } catch (IllegalArgumentException exception) {
            throw invalid(lineNumber, exception.getMessage());
        }
    }

    private static String stripCarriageReturn(String line) {
        return line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
    }

    private static RepositoryAccessException invalid(int lineNumber, String reason) {
        return new RepositoryAccessException(
                "Invalid border-control question bank at line " + lineNumber + ": " + reason
        );
    }
}
