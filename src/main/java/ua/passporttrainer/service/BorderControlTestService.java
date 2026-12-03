package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.LongSupplier;

import ua.passporttrainer.model.BorderControlOption;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.repository.BorderControlQuestionRepository;

/**
 * Application-scoped owner of the single active border-control test.
 *
 * <p>Questions and their options are shuffled with one injected seed per run so that the
 * position of the correct answer carries no information.
 */
public final class BorderControlTestService {

    private final List<BorderControlQuestion> bank;
    private final LongSupplier seedSupplier;
    private BorderControlTestSession session;

    public BorderControlTestService(
            BorderControlQuestionRepository repository,
            LongSupplier seedSupplier
    ) {
        Objects.requireNonNull(repository, "repository");
        this.bank = List.copyOf(repository.findAll());
        this.seedSupplier = Objects.requireNonNull(seedSupplier, "seedSupplier");
        if (bank.isEmpty()) {
            throw new IllegalArgumentException("Border-control question bank must not be empty");
        }
    }

    /** Question counts per canonical continent ID, in first-appearance bank order. */
    public Map<String, Integer> questionCountsByContinent() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (BorderControlQuestion question : bank) {
            counts.merge(question.continentId(), 1, Integer::sum);
        }
        return Collections.unmodifiableMap(counts);
    }

    public int totalQuestionCount() {
        return bank.size();
    }

    /** Starts a new test over all questions, or over one continent when a scope is given. */
    public BorderControlTestSession start(Optional<String> continentScope) {
        Objects.requireNonNull(continentScope, "continentScope");
        List<BorderControlQuestion> selected = bank.stream()
                .filter(question -> continentScope.map(question.continentId()::equals).orElse(true))
                .toList();
        if (selected.isEmpty()) {
            throw new IllegalArgumentException(
                    "No border-control questions for continent " + continentScope.orElseThrow()
            );
        }
        Random random = new Random(seedSupplier.getAsLong());
        List<BorderControlQuestion> shuffled = new ArrayList<>(selected);
        Collections.shuffle(shuffled, random);
        List<BorderControlQuestion> prepared = new ArrayList<>(shuffled.size());
        for (BorderControlQuestion question : shuffled) {
            List<BorderControlOption> options = new ArrayList<>(question.options());
            Collections.shuffle(options, random);
            prepared.add(question.withOptions(options));
        }
        session = new BorderControlTestSession(continentScope, prepared);
        return session;
    }

    /** Starts a fresh run with the same scope as the current or last run. */
    public BorderControlTestSession restart() {
        return start(requireSession().continentScope());
    }

    public Optional<BorderControlTestSession> currentSession() {
        return Optional.ofNullable(session);
    }

    public BorderControlAnswerResult submitAnswer(String optionId) {
        return requireSession().submit(optionId);
    }

    public BorderControlQuestion advance() {
        return requireSession().advance();
    }

    public void abandon() {
        session = null;
    }

    private BorderControlTestSession requireSession() {
        if (session == null) {
            throw new IllegalStateException("No border-control test is active");
        }
        return session;
    }
}
