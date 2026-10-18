package ua.passporttrainer.repository;

import java.util.List;
import java.util.Optional;

import ua.passporttrainer.model.PassportDocument;
import ua.passporttrainer.model.PassportImage;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.LearningImage;

public interface PassportRepository {

    Optional<PassportDocument> findById(String id);

    List<PassportDocument> findByCountryId(String countryId);

    List<PassportImage> findImagesByDocumentId(String passportDocumentId);

    /** All registered image identities, independently of review, activation and canonicality. */
    List<LearningImage> findLearningImages();

    List<QuizCandidate> findQuizEligibleCandidates();
}
