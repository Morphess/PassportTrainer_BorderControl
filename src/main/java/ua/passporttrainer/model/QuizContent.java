package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** Typed subject or answer content; catalogue and authored shapes remain distinct. */
public sealed interface QuizContent permits
        QuizContent.Country,
        QuizContent.Document,
        QuizContent.DocumentTypeValue,
        QuizContent.AuthoredPrompt,
        QuizContent.AuthoredOption {

    String id();

    record Country(String id, String displayName) implements QuizContent {

        public Country {
            id = requireText(id, "id");
            displayName = requireText(displayName, "displayName");
        }
    }

    record Document(
            String id,
            String entityId,
            DocumentType documentType,
            String title,
            String imageId,
            String imageRelativePath
    ) implements QuizContent {

        public Document {
            id = requireText(id, "id");
            entityId = requireText(entityId, "entityId");
            documentType = Objects.requireNonNull(documentType, "documentType");
            if (documentType == DocumentType.UNKNOWN) {
                throw new IllegalArgumentException("documentType must be known");
            }
            title = requireText(title, "title");
            imageId = requireText(imageId, "imageId");
            imageRelativePath = requireText(imageRelativePath, "imageRelativePath");
        }
    }

    record DocumentTypeValue(DocumentType documentType) implements QuizContent {

        public DocumentTypeValue {
            documentType = Objects.requireNonNull(documentType, "documentType");
            if (documentType == DocumentType.UNKNOWN) {
                throw new IllegalArgumentException("documentType must be known");
            }
        }

        @Override
        public String id() {
            return documentType.name();
        }
    }

    record AuthoredPrompt(String id, String text, Optional<ResolvedRuntimeMedia> media, Optional<String> explanation)
            implements QuizContent {
        public AuthoredPrompt {
            id = requireText(id, "id");
            text = requireText(text, "text");
            media = Objects.requireNonNull(media, "media");
            explanation = Objects.requireNonNull(explanation, "explanation");
            explanation.ifPresent(value -> requireText(value, "explanation"));
        }
    }

    record AuthoredOption(String id, String text, Optional<ResolvedRuntimeMedia> media)
            implements QuizContent {
        public AuthoredOption {
            id = requireText(id, "id");
            text = requireText(text, "text");
            media = Objects.requireNonNull(media, "media");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
