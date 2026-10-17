package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.StringJoiner;

import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.terminology.TerminologyRegistry;

/** Localized document names are independent of legacy titles, filenames and serialized classifiers. */
public final class DocumentTerminologyPresentation {
    public record DocumentLabel(String name, String category, String detail, String sourceReference,
                                boolean historical, boolean classificationConflict) { }

    private final Map<String, DocumentLabel> documents;
    private final Map<DocumentType, String> classifications;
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
        for (var entry : registry.entries().values()) {
            if (entry.verificationStatus() != TerminologyRegistry.VerificationStatus.SOURCE_CONFIRMED) continue;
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
            values.put(entry.documentId(), new DocumentLabel(entry.ukrainianName(),
                    categoryLabel(entry.category(), resources),
                    detail.toString(), sources, historical, entry.classificationConflict()));
        }
        documents = Map.copyOf(values);
    }

    public DocumentLabel document(String documentId) {
        return documents.getOrDefault(Objects.requireNonNull(documentId, "documentId"), unknown);
    }

    /** General quiz classification, never represented as a universal official national name. */
    public String classificationLabel(DocumentType type) {
        return classifications.get(Objects.requireNonNull(type, "type"));
    }

    private String categoryLabel(TerminologyRegistry.Category category, ResourceBundle resources) {
        return switch (category) {
            case PASSPORT -> classificationLabel(DocumentType.ORDINARY_PASSPORT);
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
