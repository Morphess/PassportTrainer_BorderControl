package ua.passporttrainer.controller;

import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.map.MapDataException;
import ua.passporttrainer.map.WorldMapDefinition;
import ua.passporttrainer.map.WorldMapResourceLoader;
import ua.passporttrainer.map.WorldMapValidator;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.navigation.NavigationControllerFactory;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.presentation.AssessmentPresentationMapper;
import ua.passporttrainer.presentation.AssessmentQuestionPresentationMapper;
import ua.passporttrainer.presentation.QuestionBankPresentationMapper;
import ua.passporttrainer.presentation.QuestionPresentationMapper;
import ua.passporttrainer.presentation.DocumentTerminologyPresentation;
import ua.passporttrainer.terminology.TerminologyRegistry;
import ua.passporttrainer.presentation.QuizGenerationFailureFormatter;
import ua.passporttrainer.presentation.UserResultsPresentationMapper;
import ua.passporttrainer.service.AccountSessionService;
import ua.passporttrainer.service.CurrentUserResultsService;
import ua.passporttrainer.service.ExamResultService;
import ua.passporttrainer.service.ExaminationConfigurationFactory;
import ua.passporttrainer.service.QuizSessionCoordinator;
import ua.passporttrainer.service.PublishedAssessmentQueryService;
import ua.passporttrainer.service.TrainingConfigurationFactory;

import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

/** Creates only the application's explicitly supported FXML controllers. */
public final class ApplicationControllerFactory implements NavigationControllerFactory {

    private final CatalogueApplicationContext catalogueContext;
    private final QuizSessionCoordinator sessionCoordinator;
    private final ExamResultService examResultService;
    private final AccountSessionService accountSessionService;
    private final CurrentUserResultsService currentUserResultsService;
    private final PublishedAssessmentQueryService publishedAssessments;
    private final ua.passporttrainer.service.AuthoredAssessmentSelectionService authoredAssessments;
    private final Optional<AdminQuestionBankUiDependencies> adminUiDependencies;
    private final Optional<AdminAssessmentUiDependencies> assessmentUiDependencies;
    private final Throwable catalogueFailure;
    private final WorldMapDefinition mapDefinition;
    private final ResourceBundle regionLabels;
    private final Throwable mapFailure;
    private final PassportImageLocator imageLocator;
    private final ResourceBundle resources;
    private final SessionAbandonmentConfirmation abandonmentConfirmation;
    private final TrainingConfigurationFactory trainingConfigurationFactory;
    private final Optional<ua.passporttrainer.service.ScopeAvailabilityService> scopeAvailabilityService;
    private final QuestionPresentationMapper questionPresentationMapper;
    private final DocumentTerminologyPresentation documentTerminology;
    private final QuizGenerationFailureFormatter trainingFailureFormatter;
    private final QuizGenerationFailureFormatter examinationFailureFormatter;
    private final ExaminationConfigurationFactory examinationConfigurationFactory;
    private final UserResultsPresentationMapper userResultsPresentationMapper;

    private ApplicationControllerFactory(
            CatalogueApplicationContext catalogueContext,
            QuizSessionCoordinator sessionCoordinator,
            ExamResultService examResultService,
            AccountSessionService accountSessionService,
            CurrentUserResultsService currentUserResultsService,
            PublishedAssessmentQueryService publishedAssessments,
            Optional<AdminQuestionBankUiDependencies> adminUiDependencies,
            Optional<AdminAssessmentUiDependencies> assessmentUiDependencies,
            Throwable catalogueFailure,
            WorldMapDefinition mapDefinition,
            ResourceBundle regionLabels,
            Throwable mapFailure,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources
    ) {
        this.catalogueContext = catalogueContext;
        this.sessionCoordinator = sessionCoordinator;
        this.accountSessionService = accountSessionService;
        this.examResultService = examResultService;
        this.currentUserResultsService = currentUserResultsService;
        this.publishedAssessments = publishedAssessments;
        this.adminUiDependencies = Objects.requireNonNull(
                adminUiDependencies, "adminUiDependencies"
        );
        this.assessmentUiDependencies = Objects.requireNonNull(
                assessmentUiDependencies, "assessmentUiDependencies"
        );
        this.catalogueFailure = catalogueFailure;
        this.mapDefinition = mapDefinition;
        this.regionLabels = regionLabels;
        this.mapFailure = mapFailure;
        this.imageLocator = catalogueContext == null ? imageLocator : Objects.requireNonNull(imageLocator, "imageLocator");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.abandonmentConfirmation = abandonmentConfirmation;
        this.trainingConfigurationFactory = catalogueContext == null ? null : new TrainingConfigurationFactory();
        this.authoredAssessments = catalogueContext == null ? null
                : new ua.passporttrainer.service.AuthoredAssessmentSelectionService(
                        publishedAssessments, sessionCoordinator::preflight);
        this.scopeAvailabilityService = catalogueContext == null ? Optional.empty() : Optional.of(
                new ua.passporttrainer.service.ScopeAvailabilityService(
                        catalogueContext.learningService(),
                        ua.passporttrainer.geography.GeographyRegistry.defaultRegistry(),
                        new ua.passporttrainer.service.GeneratedQuestionSetProvider(
                                catalogueContext.quizGenerationService()),
                        publishedAssessments, trainingConfigurationFactory, authoredAssessments));
        // The unavailable surface must not initialize a resource that caused startup to fail.
        this.documentTerminology = catalogueContext == null ? null
                : new DocumentTerminologyPresentation(TerminologyRegistry.defaultRegistry(), resources);
        this.questionPresentationMapper = catalogueContext == null ? null
                : new QuestionPresentationMapper(resources, documentTerminology);
        this.userResultsPresentationMapper = new UserResultsPresentationMapper(resources);
        this.trainingFailureFormatter = new QuizGenerationFailureFormatter(
                resources, QuizMode.TRAINING
        );
        this.examinationFailureFormatter = new QuizGenerationFailureFormatter(
                resources, QuizMode.EXAMINATION
        );
        this.examinationConfigurationFactory = new ExaminationConfigurationFactory();
    }

    public static ApplicationControllerFactory available(
            CatalogueApplicationContext catalogueContext,
            QuizSessionCoordinator sessionCoordinator,
            ExamResultService examResultService,
            AccountSessionService accountSessionService,
            CurrentUserResultsService currentUserResultsService,
            PublishedAssessmentQueryService publishedAssessments,
            Optional<AdminQuestionBankUiDependencies> adminUiDependencies,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources
    ) {
        return available(
                catalogueContext, sessionCoordinator, examResultService, accountSessionService,
                currentUserResultsService, publishedAssessments, adminUiDependencies, Optional.empty(), imageLocator,
                abandonmentConfirmation, resources
        );
    }

    public static ApplicationControllerFactory available(
            CatalogueApplicationContext catalogueContext,
            QuizSessionCoordinator sessionCoordinator,
            ExamResultService examResultService,
            AccountSessionService accountSessionService,
            CurrentUserResultsService currentUserResultsService,
            PublishedAssessmentQueryService publishedAssessments,
            Optional<AdminQuestionBankUiDependencies> adminUiDependencies,
            Optional<AdminAssessmentUiDependencies> assessmentUiDependencies,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources
    ) {
        return available(catalogueContext, sessionCoordinator, examResultService,
                accountSessionService, currentUserResultsService, publishedAssessments,
                adminUiDependencies, assessmentUiDependencies, imageLocator,
                abandonmentConfirmation, resources, WorldMapResourceLoader::loadDefault);
    }

    public static ApplicationControllerFactory available(
            CatalogueApplicationContext catalogueContext,
            QuizSessionCoordinator sessionCoordinator,
            ExamResultService examResultService,
            AccountSessionService accountSessionService,
            CurrentUserResultsService currentUserResultsService,
            PublishedAssessmentQueryService publishedAssessments,
            Optional<AdminQuestionBankUiDependencies> adminUiDependencies,
            Optional<AdminAssessmentUiDependencies> assessmentUiDependencies,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources,
            java.util.function.Supplier<WorldMapDefinition> mapLoader
    ) {
        Objects.requireNonNull(mapLoader, "mapLoader");
        Objects.requireNonNull(catalogueContext, "catalogueContext");
        Objects.requireNonNull(sessionCoordinator, "sessionCoordinator");
        Objects.requireNonNull(examResultService, "examResultService");
        Objects.requireNonNull(accountSessionService, "accountSessionService");
        Objects.requireNonNull(currentUserResultsService, "currentUserResultsService");
        Objects.requireNonNull(publishedAssessments, "publishedAssessments");
        Objects.requireNonNull(adminUiDependencies, "adminUiDependencies");
        Objects.requireNonNull(assessmentUiDependencies, "assessmentUiDependencies");
        Objects.requireNonNull(abandonmentConfirmation, "abandonmentConfirmation");
        WorldMapDefinition mapDefinition = null;
        ResourceBundle regionLabels = null;
        Throwable mapFailure = null;
        try {
            mapDefinition = Objects.requireNonNull(mapLoader.get(), "map definition");
            regionLabels = ResourceBundle.getBundle("i18n.map-regions");
            WorldMapValidator.validate(
                    mapDefinition,
                    catalogueContext.countryService(),
                    catalogueContext.continentService(),
                    resources,
                    regionLabels
            );
        } catch (RuntimeException exception) {
            mapFailure = exception;
        }
        return new ApplicationControllerFactory(
                catalogueContext, sessionCoordinator, examResultService, accountSessionService,
                currentUserResultsService, publishedAssessments, adminUiDependencies, assessmentUiDependencies,
                null, mapDefinition, regionLabels, mapFailure, imageLocator,
                abandonmentConfirmation, resources
        );
    }

    public static ApplicationControllerFactory unavailable(
            Throwable catalogueFailure,
            PassportImageLocator imageLocator,
            ResourceBundle resources
    ) {
        Throwable failure = Objects.requireNonNull(catalogueFailure, "catalogueFailure");
        return new ApplicationControllerFactory(
                null, null, null, null, null, null, Optional.empty(), Optional.empty(),
                failure, null, null, failure, imageLocator, null, resources
        );
    }

    @Override
    public Object create(Class<?> controllerType, NavigationService navigationService) {
        Objects.requireNonNull(controllerType, "controllerType");
        Objects.requireNonNull(navigationService, "navigationService");
        if (controllerType == StartController.class) {
            return new StartController(
                    navigationService,
                    catalogueContext != null,
                    mapDefinition != null && mapFailure == null,
                    adminAccessAvailable(),
                    assessmentAccessAvailable(),
                    resources,
                    Optional.ofNullable(accountSessionService),
                    scopeAvailabilityService,
                    mapFailure == null ? Optional.ofNullable(mapDefinition) : Optional.empty()
            );
        }
        if (controllerType == FirstRunAdministratorController.class) {
            return new FirstRunAdministratorController(
                    navigationService, requireAccountServices(), resources
            );
        }
        if (controllerType == LoginController.class) {
            return new LoginController(navigationService, requireAccountServices(), resources);
        }
        if (controllerType == AccountCreationController.class) {
            return new AccountCreationController(
                    navigationService, requireAccountServices(), resources
            );
        }
        if (controllerType == MyResultsController.class) {
            return new MyResultsController(
                    navigationService,
                    requireCurrentUserResultsService(),
                    userResultsPresentationMapper,
                    resources
            );
        }
        if (controllerType == QuestionBankController.class) {
            AdminQuestionBankUiDependencies dependencies = requireAdminUiDependencies();
            return new QuestionBankController(
                    navigationService,
                    dependencies.questionService(),
                    dependencies.archiveConfirmation(),
                    new QuestionBankPresentationMapper(resources),
                    resources
            );
        }
        if (controllerType == QuestionEditorController.class) {
            AdminQuestionBankUiDependencies dependencies = requireAdminUiDependencies();
            return new QuestionEditorController(
                    navigationService,
                    dependencies.questionService(),
                    dependencies.mediaService(),
                    dependencies.mediaSourceChooser(),
                    resources
            );
        }
        if (controllerType == CatalogueMediaPickerController.class) {
            AdminQuestionBankUiDependencies dependencies = requireAdminUiDependencies();
            CatalogueApplicationContext context = requireCatalogue();
            var catalogueMediaService = new ua.passporttrainer.service.AdminCatalogueMediaService(
                    dependencies.mediaService(), context.countryService(), context.passportService(),
                    ua.passporttrainer.geography.GeographyRegistry.defaultRegistry(), imageLocator);
            return new CatalogueMediaPickerController(navigationService, catalogueMediaService,
                    new ua.passporttrainer.presentation.CatalogueMediaPresentationMapper(resources, documentTerminology), resources);
        }
        if (controllerType == AssessmentListController.class) {
            AdminAssessmentUiDependencies dependencies = requireAssessmentUiDependencies();
            return new AssessmentListController(
                    navigationService,
                    dependencies.assessmentService(),
                    dependencies.actionConfirmation(),
                    new AssessmentPresentationMapper(resources),
                    resources
            );
        }
        if (controllerType == AssessmentBuilderController.class) {
            AdminAssessmentUiDependencies dependencies = requireAssessmentUiDependencies();
            return new AssessmentBuilderController(
                    navigationService,
                    dependencies.assessmentService(),
                    dependencies.actionConfirmation(),
                    new AssessmentQuestionPresentationMapper(resources),
                    resources
            );
        }
        CatalogueApplicationContext context = requireCatalogue();
        if (controllerType == CatalogueController.class) {
            return new CatalogueController(
                    navigationService, context.continentService(), context.countryService(), resources
            );
        }
        if (controllerType == ModeSelectionController.class) {
            return new ModeSelectionController(navigationService, resources);
        }
        if (controllerType == LearningEntitySelectionController.class) {
            return new LearningEntitySelectionController(
                    navigationService, context.learningService(), resources
            );
        }
        if (controllerType == LearningBrowserController.class) {
            return new LearningBrowserController(
                    navigationService, context.learningService(), imageLocator, documentTerminology, resources
            );
        }
        if (controllerType == TrainingConfigurationController.class) {
            return new TrainingConfigurationController(
                    navigationService,
                    sessionCoordinator,
                    context.learningService(),
                    trainingConfigurationFactory,
                    trainingFailureFormatter,
                    authoredAssessments,
                    resources
            );
        }
        if (controllerType == ExaminationConfirmationController.class) {
            return new ExaminationConfirmationController(
                    navigationService,
                    sessionCoordinator,
                    examinationConfigurationFactory,
                    examinationFailureFormatter,
                    authoredAssessments,
                    resources
            );
        }
        if (controllerType == QuestionController.class) {
            return new QuestionController(
                    navigationService,
                    sessionCoordinator,
                    accountSessionService,
                    questionPresentationMapper,
                    imageLocator,
                    abandonmentConfirmation,
                    resources
            );
        }
        if (controllerType == TrainingResultController.class) {
            return new TrainingResultController(
                    navigationService, sessionCoordinator, trainingFailureFormatter, resources
            );
        }
        if (controllerType == ExaminationResultController.class) {
            return new ExaminationResultController(
                    navigationService, sessionCoordinator, examResultService, resources
            );
        }
        if (controllerType == WorldMapController.class) {
            requireMap();
            return new WorldMapController(
                    navigationService,
                    context.countryService(),
                    mapDefinition,
                    resources,
                    regionLabels
            );
        }
        if (controllerType == PassportListController.class) {
            return new PassportListController(
                    navigationService, context.countryService(), context.passportService(), documentTerminology, resources
            );
        }
        if (controllerType == PassportDetailsController.class) {
            return new PassportDetailsController(
                    navigationService, context.passportService(), imageLocator, documentTerminology, resources
            );
        }
        throw new IllegalArgumentException("Unsupported FXML controller: " + controllerType.getName());
    }

    private CatalogueApplicationContext requireCatalogue() {
        if (catalogueContext == null) {
            throw new IllegalStateException("Catalogue is unavailable", catalogueFailure);
        }
        return catalogueContext;
    }

    private AccountSessionService requireAccountServices() {
        if (accountSessionService == null) {
            throw new IllegalStateException("Account services are unavailable", catalogueFailure);
        }
        return accountSessionService;
    }

    private CurrentUserResultsService requireCurrentUserResultsService() {
        if (currentUserResultsService == null) {
            throw new IllegalStateException("Result services are unavailable", catalogueFailure);
        }
        return currentUserResultsService;
    }

    private boolean adminAccessAvailable() {
        if (adminUiDependencies.isEmpty()) {
            return false;
        }
        try {
            adminUiDependencies.orElseThrow().questionService().requireAdminAccess();
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }
    private boolean assessmentAccessAvailable() {
        if (assessmentUiDependencies.isEmpty()) {
            return false;
        }
        try {
            assessmentUiDependencies.orElseThrow().assessmentService().requireAdminAccess();
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }


    private AdminQuestionBankUiDependencies requireAdminUiDependencies() {
        AdminQuestionBankUiDependencies dependencies = adminUiDependencies.orElseThrow(() ->
                new IllegalStateException("Question Bank Admin UI is unavailable")
        );
        dependencies.questionService().requireAdminAccess();
        return dependencies;
    }
    private AdminAssessmentUiDependencies requireAssessmentUiDependencies() {
        AdminAssessmentUiDependencies dependencies = assessmentUiDependencies.orElseThrow(() ->
                new IllegalStateException("Assessment Builder Admin UI is unavailable")
        );
        dependencies.assessmentService().requireAdminAccess();
        return dependencies;
    }


    private void requireMap() {
        if (mapDefinition == null || regionLabels == null || mapFailure != null) {
            throw new MapDataException("World map is unavailable", mapFailure);
        }
    }
}
