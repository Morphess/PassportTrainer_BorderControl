package ua.passporttrainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import ua.passporttrainer.controller.AssessmentBuilderController;
import ua.passporttrainer.controller.AssessmentListController;
import ua.passporttrainer.controller.QuestionBankController;
import ua.passporttrainer.controller.QuestionEditorController;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.EntityType;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.model.UserRole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectureTest {

    private static final Path MODEL_SOURCE_DIRECTORY =
            Path.of("src", "main", "java", "ua", "passporttrainer", "model");

    @Test
    void modelLayerDoesNotImportJavaFx() throws IOException {
        try (var sources = Files.walk(MODEL_SOURCE_DIRECTORY)) {
            List<Path> javaSources = sources
                    .filter(path -> path.toString().endsWith(".java"))
                    .toList();

            for (Path source : javaSources) {
                assertFalse(
                        Files.readString(source).contains("import javafx."),
                        () -> "JavaFX dependency found in model: " + source
                );
            }
        }
    }

    @Test
    void documentTypesMatchTheArchitectureContract() {
        assertEquals(
                List.of(
                        "ORDINARY_PASSPORT",
                        "DIPLOMATIC_PASSPORT",
                        "SERVICE_PASSPORT",
                        "NATIONAL_ID",
                        "UNKNOWN"
                ),
                List.of(DocumentType.values()).stream().map(Enum::name).toList()
        );
    }

    @Test
    void quizQuestionTypesMatchTheGenerationContract() {
        assertEquals(
                List.of(
                        "PASSPORT_TO_COUNTRY",
                        "COUNTRY_TO_PASSPORT",
                        "DOCUMENT_TYPE",
                        "FIND_ORDINARY_PASSPORT"
                ),
                List.of(QuizQuestionType.values()).stream().map(Enum::name).toList()
        );
    }

    @Test
    void catalogueClassificationEnumsMatchThePersistedContract() {
        assertEquals(
                List.of(
                        "COUNTRY",
                        "TERRITORY",
                        "ORGANIZATION",
                        "DISPUTED_ENTITY",
                        "AMBIGUOUS_ENTITY"
                ),
                List.of(EntityType.values()).stream().map(Enum::name).toList()
        );
        assertEquals(
                List.of("VERIFIED", "AUTO_CLASSIFIED", "NEEDS_REVIEW", "EXCLUDED"),
                List.of(ReviewStatus.values()).stream().map(Enum::name).toList()
        );
    }

    @Test
    void userRolesMatchTheArchitectureContract() {
        assertEquals(List.of("USER", "ADMIN"),
                List.of(UserRole.values()).stream().map(Enum::name).toList());
    }
    @Test
    void adminContentControllersDependOnServicesInsteadOfPersistence() {
        for (Class<?> controller : List.of(
                QuestionBankController.class,
                QuestionEditorController.class,
                AssessmentListController.class,
                AssessmentBuilderController.class
        )) {
            Arrays.stream(controller.getDeclaredFields())
                    .map(field -> field.getType())
                    .forEach(type -> assertTrue(
                            allowedControllerDependency(type),
                            () -> controller.getSimpleName()
                                    + " has forbidden field dependency " + type.getName()
                    ));
            Arrays.stream(controller.getDeclaredConstructors())
                    .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                    .forEach(type -> assertTrue(
                            allowedControllerDependency(type),
                            () -> controller.getSimpleName()
                                    + " has forbidden constructor dependency " + type.getName()
                    ));
        }
    }

    private static boolean allowedControllerDependency(Class<?> type) {
        String name = type.getName();
        return !name.startsWith("ua.passporttrainer.repository.")
                && !name.startsWith("ua.passporttrainer.database.")
                && !name.startsWith("java.sql.")
                && !name.equals("ua.passporttrainer.media.ManagedMediaStorage")
                && !name.equals("ua.passporttrainer.media.ManagedMediaResolver");
    }

}
