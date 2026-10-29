package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.StringJoiner;

import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.terminology.TerminologyRegistry;

/** Localized document names are independent of legacy titles, filenames and serialized classifiers. */
public final class DocumentTerminologyPresentation {
    public record DocumentLabel(String name, String category, String detail, String sourceReference,
                                boolean historical, boolean classificationConflict) { }

    private final Map<String, DocumentLabel> documents;
    private final Map<DocumentType, String> classifications;
    private final Map<String, Map<DocumentType, String>> questionClassifications;
    private final DocumentLabel unknown;

    public DocumentTerminologyPresentation(TerminologyRegistry registry, ResourceBundle resources) {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(resources, "resources");
        Map<DocumentType, String> labels = new EnumMap<>(DocumentType.class);
        for (DocumentType type : DocumentType.values()) {
            labels.put(type, resources.getString("documentType." + type.name()));
        }
        classifications = Map.copyOf(labels);
        unknown = new DocumentLabel(resources.getString("terminology.unknownName"),
                resources.getString("terminology.unknownCategory"),
                resources.getString("terminology.unverified"), "", false, false);
        Map<String, DocumentLabel> values = new HashMap<>();
        Map<String, Map<DocumentType, String>> sourceNamesByIssuer = new HashMap<>();
        Set<String> passportNameIssuers = new HashSet<>();
        for (var entry : registry.entries().values()) {
            if (entry.verificationStatus() != TerminologyRegistry.VerificationStatus.SOURCE_CONFIRMED) continue;
            if (!entry.classificationConflict()) {
                sourceNamesByIssuer.computeIfAbsent(entry.entityId(), ignored -> new EnumMap<>(classifications))
                        .put(entry.legacyType(), questionName(entry, resources));
                if (entry.category() == TerminologyRegistry.Category.PASSPORT) {
                    passportNameIssuers.add(entry.entityId());
                }
            }
            StringJoiner detail = new StringJoiner("\n");
            if (!entry.originalName().equals(entry.ukrainianName())) {
                detail.add(format(resources, "terminology.original", entry.originalName()));
            }
            detail.add(resources.getString(entry.nameKind() == TerminologyRegistry.NameKind.OFFICIAL_UK
                    ? "terminology.officialUk" : "terminology.controlledTranslation"));
            if (!entry.edition().isEmpty()) detail.add(format(resources, "terminology.edition", entry.edition()));
            if (!entry.firstIssued().isEmpty()) detail.add(format(resources, "terminology.firstIssued", entry.firstIssued()));
            boolean historical = entry.historicalStatus() == TerminologyRegistry.HistoricalStatus.HISTORICAL_MODEL;
            if (historical) {
                detail.add(resources.getString("terminology.historical"));
                detail.add(resources.getString("terminology.individualValidityUnknown"));
            }
            if (entry.classificationConflict()) detail.add(format(resources,
                    "terminology.classificationConflict", classificationLabel(entry.legacyType())));
            String sources = format(resources, "terminology.source", entry.sourceAuthority(), entry.verifiedDate())
                    + "\n" + String.join("\n", entry.sources().stream().map(Object::toString).toList());
            if (entry.category() == TerminologyRegistry.Category.PASSPORT) {
                sources += "\n" + resources.getString("terminology.pradoExplanation")
                        + "\n" + resources.getString("terminology.pradoExplanationSource");
            }
            values.put(entry.documentId(), new DocumentLabel(entry.ukrainianName(),
                    categoryLabel(entry.category(), resources),
                    detail.toString(), sources, historical, entry.classificationConflict()));
        }
        documents = Map.copyOf(values);
        sourceNamesByIssuer.replaceAll((issuer, names) -> Map.copyOf(names));
        Map<String, Map<DocumentType, String>> questionNames = new HashMap<>();
        for (var entry : registry.entries().values()) {
            if (entry.verificationStatus() != TerminologyRegistry.VerificationStatus.SOURCE_CONFIRMED
                    || entry.classificationConflict() || !passportNameIssuers.contains(entry.entityId())) continue;
            Map<DocumentType, String> names = sourceNamesByIssuer.get(entry.entityId());
            String name = questionName(entry, resources);
            if (name.equals(names.get(entry.legacyType()))) {
                questionNames.put(entry.documentId(), names);
            } else {
                Map<DocumentType, String> choices = new EnumMap<>(names);
                choices.put(entry.legacyType(), name);
                questionNames.put(entry.documentId(), Map.copyOf(choices));
            }
        }
        questionClassifications = Map.copyOf(questionNames);
    }

    public DocumentLabel document(String documentId) {
        return documents.getOrDefault(Objects.requireNonNull(documentId, "documentId"), unknown);
    }

    /** General quiz classification, never represented as a universal official national name. */
    public String classificationLabel(DocumentType type) {
        return classifications.get(Objects.requireNonNull(type, "type"));
    }

    /** Source-bound names are answer choices, never image captions or a correctness disclosure. */
    public String questionClassificationLabel(DocumentType type, String subjectDocumentId) {
        Objects.requireNonNull(type, "type");
        Map<DocumentType, String> names = questionClassifications.get(
                Objects.requireNonNull(subjectDocumentId, "subjectDocumentId"));
        return names == null ? classificationLabel(type) : names.get(type);
    }

    /** A missing national passport designation requires an explicit classification context, not an invented name. */
    public boolean usesPradoClassification(String subjectDocumentId) {
        return !questionClassifications.containsKey(Objects.requireNonNull(subjectDocumentId, "subjectDocumentId"));
    }

    private static String questionName(TerminologyRegistry.Entry entry, ResourceBundle resources) {
        String key = "question.educationalName." + entry.documentId();
        return entry.category() == TerminologyRegistry.Category.NATIONAL_ID && resources.containsKey(key)
                ? resources.getString(key) : entry.ukrainianName();
    }

    private String categoryLabel(TerminologyRegistry.Category category, ResourceBundle resources) {
        return switch (category) {
            case PASSPORT -> resources.getString("terminology.category.PASSPORT");
            case DIPLOMATIC_PASSPORT -> classificationLabel(DocumentType.DIPLOMATIC_PASSPORT);
            case SERVICE_PASSPORT -> classificationLabel(DocumentType.SERVICE_PASSPORT);
            case NATIONAL_ID -> classificationLabel(DocumentType.NATIONAL_ID);
            case PASSPORT_CARD, OTHER_TRAVEL_DOCUMENT -> resources.getString("terminology.category." + category.name());
        };
    }

    private static String format(ResourceBundle resources, String key, Object... arguments) {
        return MessageFormat.format(resources.getString(key), arguments);
    }
}
