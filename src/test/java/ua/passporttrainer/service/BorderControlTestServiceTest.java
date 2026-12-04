package ua.passporttrainer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import ua.passporttrainer.model.BorderControlOption;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.BorderControlTopic;
import ua.passporttrainer.repository.BorderControlQuestionRepository;
import ua.passporttrainer.repository.resource.ClasspathBorderControlQuestionRepository;

class BorderControlTestServiceTest {

    private static final String SHA = "b".repeat(64);

    @Test
    void countsQuestionsPerContinent() {
        BorderControlTestService service = service(fixtureBank(), 1L);

        assertEquals(Map.of("continent:europe", 3, "continent:asia", 2), service.questionCountsByContinent());
        assertEquals(5, service.totalQuestionCount());
    }

    @Test
    void scopedTestContainsOnlyQuestionsOfTheChosenContinent() {
        BorderControlTestService service = service(fixtureBank(), 1L);

        BorderControlTestSession session = service.start(Optional.of("continent:asia"));

        assertEquals(2, session.totalQuestions());
        assertTrue(session.questions().stream().allMatch(q -> q.continentId().equals("continent:asia")));
        assertEquals(Optional.of("continent:asia"), session.continentScope());
    }

    @Test
    void unscopedTestContainsEveryQuestionExactlyOnce() {
        BorderControlTestService service = service(fixtureBank(), 7L);

        BorderControlTestSession session = service.start(Optional.empty());

        assertEquals(
                Set.of("eu-1", "eu-2", "eu-3", "as-1", "as-2"),
                new HashSet<>(session.questions().stream().map(BorderControlQuestion::id).toList())
        );
    }

    @Test
    void unknownContinentIsRejected() {
        BorderControlTestService service = service(fixtureBank(), 1L);

        assertThrows(IllegalArgumentException.class, () -> service.start(Optional.of("continent:oceania")));
        assertTrue(service.currentSession().isEmpty());
    }

    @Test
    void equalSeedsReproduceOrderAndDifferentSeedsMoveTheCorrectOption() {
        List<BorderControlQuestion> bank = ClasspathBorderControlQuestionRepository.loadDefault().findAll();
        List<String> first = order(service(bank, 42L).start(Optional.empty()));
        List<String> second = order(service(bank, 42L).start(Optional.empty()));
        assertEquals(first, second);

        Set<Integer> correctPositions = new HashSet<>();
        for (long seed = 0; seed < 32; seed++) {
            BorderControlTestSession session = service(bank, seed).start(Optional.empty());
            for (BorderControlQuestion question : session.questions()) {
                correctPositions.add(indexOfCorrect(question));
            }
        }
        assertEquals(Set.of(0, 1, 2, 3), correctPositions, "Correct answer must not keep a fixed position");
        assertNotEquals(first, order(service(bank, 43L).start(Optional.empty())));
    }

    @Test
    void shufflingKeepsTheCorrectAnswerTextAttachedToItsOption() {
        List<BorderControlQuestion> bank = ClasspathBorderControlQuestionRepository.loadDefault().findAll();
        BorderControlTestSession session = service(bank, 5L).start(Optional.empty());
        for (BorderControlQuestion shuffled : session.questions()) {
            BorderControlQuestion original = bank.stream()
                    .filter(candidate -> candidate.id().equals(shuffled.id()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(correctText(original), correctText(shuffled), shuffled.id());
        }
    }

    @Test
    void answeringGivesFeedbackAndCompletesTheTest() {
        BorderControlTestService service = service(fixtureBank(), 3L);
        BorderControlTestSession session = service.start(Optional.of("continent:europe"));

        BorderControlQuestion first = session.currentQuestion();
        BorderControlAnswerResult correct = service.submitAnswer(first.correctOptionId());
        assertTrue(correct.correct());
        assertEquals(first.explanation(), correct.explanation());
        assertEquals(first.legalBasis(), correct.legalBasis());
        assertFalse(correct.lastQuestion());
        assertThrows(IllegalStateException.class, () -> service.submitAnswer(first.correctOptionId()));

        service.advance();
        BorderControlQuestion second = session.currentQuestion();
        String wrong = second.options().stream()
                .map(BorderControlOption::id)
                .filter(id -> !id.equals(second.correctOptionId()))
                .findFirst()
                .orElseThrow();
        BorderControlAnswerResult incorrect = service.submitAnswer(wrong);
        assertFalse(incorrect.correct());
        assertEquals(second.correctOptionId(), incorrect.correctOptionId());

        service.advance();
        assertThrows(IllegalStateException.class, service::advance);
        assertThrows(IllegalArgumentException.class, () -> service.submitAnswer("Z"));
        BorderControlAnswerResult last = service.submitAnswer(session.currentQuestion().correctOptionId());
        assertTrue(last.lastQuestion());
        assertTrue(session.completed());
        assertEquals(2, session.correctCount());
        assertEquals(3, session.answeredCount());
        assertThrows(IllegalStateException.class, service::advance);
    }

    @Test
    void restartKeepsScopeAndAbandonClearsTheSession() {
        AtomicLong seeds = new AtomicLong(10L);
        BorderControlTestService service = new BorderControlTestService(() -> fixtureBank(), seeds::getAndIncrement);
        BorderControlTestSession first = service.start(Optional.of("continent:asia"));
        service.submitAnswer(first.currentQuestion().correctOptionId());

        BorderControlTestSession restarted = service.restart();

        assertEquals(Optional.of("continent:asia"), restarted.continentScope());
        assertEquals(0, restarted.answeredCount());
        service.abandon();
        assertTrue(service.currentSession().isEmpty());
        assertThrows(IllegalStateException.class, service::restart);
    }

    @Test
    void sessionTracksStreaksTopicsMistakesAndElapsedTime() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        BorderControlTestService service = new BorderControlTestService(() -> fixtureBank(), () -> 5L, clock);
        BorderControlTestSession session = service.start(Optional.of("continent:europe"));

        answer(service, session, true);
        clock.advance(Duration.ofSeconds(30));
        assertEquals(Duration.ofSeconds(30), session.elapsed());
        service.advance();
        answer(service, session, true);
        assertEquals(2, session.currentStreak());
        service.advance();
        clock.advance(Duration.ofSeconds(45));
        answer(service, session, false);
        clock.advance(Duration.ofMinutes(5));

        assertEquals(0, session.currentStreak());
        assertEquals(2, session.bestStreak());
        assertEquals(1, session.incorrectCount());
        assertEquals(1, session.mistakes().size());
        assertFalse(session.mistakes().getFirst().correct());
        assertEquals(Duration.ofSeconds(75), session.elapsed(), "time stops at the last answer");
        assertEquals(
                List.of(new BorderControlTopicScore(BorderControlTopic.DOCUMENT_TYPE, 2, 3)),
                session.topicScores()
        );
        assertFalse(session.mistakesReview());
    }

    @Test
    void retryMistakesRepeatsOnlyIncorrectlyAnsweredQuestionsWithTheSameScope() {
        BorderControlTestService service = service(fixtureBank(), 9L);
        BorderControlTestSession session = service.start(Optional.of("continent:europe"));
        assertThrows(IllegalStateException.class, service::retryMistakes);

        answer(service, session, false);
        String missed = session.currentQuestion().id();
        service.advance();
        answer(service, session, true);
        service.advance();
        answer(service, session, true);

        BorderControlTestSession review = service.retryMistakes();

        assertTrue(review.mistakesReview());
        assertEquals(Optional.of("continent:europe"), review.continentScope());
        assertEquals(List.of(missed), review.questions().stream().map(BorderControlQuestion::id).toList());
        answer(service, review, true);
        assertThrows(IllegalStateException.class, service::retryMistakes, "no mistakes left");
    }

    @Test
    void gradeThresholds() {
        assertEquals(BorderControlGrade.EXCELLENT, BorderControlGrade.of(9, 10));
        assertEquals(BorderControlGrade.GOOD, BorderControlGrade.of(7, 10));
        assertEquals(BorderControlGrade.GOOD, BorderControlGrade.of(3, 4));
        assertEquals(BorderControlGrade.NEEDS_WORK, BorderControlGrade.of(6, 10));
        assertThrows(IllegalArgumentException.class, () -> BorderControlGrade.of(1, 0));
    }

    @Test
    void emptyBankIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new BorderControlTestService(List::of, () -> 1L));
    }

    private static BorderControlTestService service(List<BorderControlQuestion> bank, long seed) {
        BorderControlQuestionRepository repository = () -> bank;
        return new BorderControlTestService(repository, () -> seed);
    }

    private static void answer(BorderControlTestService service, BorderControlTestSession session, boolean correct) {
        BorderControlQuestion question = session.currentQuestion();
        String optionId = question.options().stream()
                .map(BorderControlOption::id)
                .filter(id -> id.equals(question.correctOptionId()) == correct)
                .findFirst()
                .orElseThrow();
        service.submitAnswer(optionId);
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static List<String> order(BorderControlTestSession session) {
        List<String> order = new ArrayList<>();
        for (BorderControlQuestion question : session.questions()) {
            order.add(question.id() + ":" + question.options().stream().map(BorderControlOption::id).toList());
        }
        return order;
    }

    private static int indexOfCorrect(BorderControlQuestion question) {
        for (int index = 0; index < question.options().size(); index++) {
            if (question.options().get(index).id().equals(question.correctOptionId())) {
                return index;
            }
        }
        throw new AssertionError("No correct option");
    }

    private static String correctText(BorderControlQuestion question) {
        return question.options().stream()
                .filter(option -> option.id().equals(question.correctOptionId()))
                .findFirst()
                .orElseThrow()
                .text();
    }

    private static List<BorderControlQuestion> fixtureBank() {
        return List.of(
                question("eu-1", "continent:europe"),
                question("eu-2", "continent:europe"),
                question("eu-3", "continent:europe"),
                question("as-1", "continent:asia"),
                question("as-2", "continent:asia")
        );
    }

    private static BorderControlQuestion question(String id, String continentId) {
        return new BorderControlQuestion(
                id,
                continentId,
                BorderControlTopic.DOCUMENT_TYPE,
                "Континент/країна/" + id + ".jpg",
                SHA,
                "Питання " + id,
                List.of(
                        new BorderControlOption("A", "Відповідь А " + id),
                        new BorderControlOption("B", "Відповідь Б " + id),
                        new BorderControlOption("C", "Відповідь В " + id),
                        new BorderControlOption("D", "Відповідь Г " + id)
                ),
                "A",
                "Пояснення " + id,
                "Закон України «Про прикордонний контроль»"
        );
    }
}
