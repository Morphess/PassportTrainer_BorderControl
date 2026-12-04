package ua.passporttrainer.service;

import java.time.Clock;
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
    private final Clock clock;
    private BorderControlTestSession session;

    public BorderControlTestService(
            BorderControlQuestionRepository repository,
            LongSupplier seedSupplier
    ) {
        this(repository, seedSupplier, Clock.systemUTC());
    }

    public BorderControlTestService(
            BorderControlQuestionRepository repository,
            LongSupplier seedSupplier,
            Clock clock
    ) {
        this.clock = Objects.requireNonNull(clock, "clock");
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
        session = new BorderControlTestSession(continentScope, false, prepare(selected), clock);
        return session;
    }

    /** Starts a run over only the questions answered incorrectly in the completed current run. */
    public BorderControlTestSession retryMistakes() {
        BorderControlTestSession previous = requireSession();
        if (!previous.completed()) {
            throw new IllegalStateException("Mistakes can be repeated only after completing the test");
        }
        List<BorderControlQuestion> mistakes = previous.mistakes().stream()
                .map(BorderControlTestSession.Answer::question)
                .toList();
        if (mistakes.isEmpty()) {
            throw new IllegalStateException("The completed test has no mistakes to repeat");
        }
        session = new BorderControlTestSession(previous.continentScope(), true, prepare(mistakes), clock);
        return session;
    }

    private List<BorderControlQuestion> prepare(List<BorderControlQuestion> selected) {
        Random random = new Random(seedSupplier.getAsLong());
        List<BorderControlQuestion> shuffled = new ArrayList<>(selected);
        Collections.shuffle(shuffled, random);
        List<BorderControlQuestion> prepared = new ArrayList<>(shuffled.size());
        for (BorderControlQuestion question : shuffled) {
            List<BorderControlOption> options = new ArrayList<>(question.options());
            Collections.shuffle(options, random);
            prepared.add(question.withOptions(options));
        }
        return prepared;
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
