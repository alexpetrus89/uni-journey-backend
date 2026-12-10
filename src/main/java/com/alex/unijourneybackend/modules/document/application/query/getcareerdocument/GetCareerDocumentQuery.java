package com.alex.unijourneybackend.modules.document.application.query.getcareerdocument;

import java.util.Locale;
import java.util.Objects;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.document.application.readmodel.PdfFile;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * A document of one career, as PDF: of the logged-in student ({@code username}) or, for an
 * administrator, of the account {@code accountId}. Exactly one of the two is set.
 *
 * @param register the register of the career (any career of the account, open or closed)
 * @param locale   the language of the document
 */
public record GetCareerDocumentQuery(
    String username,
    UserId accountId,
    String register,
    DocumentType type,
    Locale locale
) implements Query<PdfFile> {

    public GetCareerDocumentQuery {
        if ((username == null) == (accountId == null))
            throw new IllegalArgumentException("Exactly one of username and accountId must be set");
        Objects.requireNonNull(register, "register must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(locale, "locale must not be null");
    }

    public static GetCareerDocumentQuery mine(String username, String register, DocumentType type, Locale locale) {
        return new GetCareerDocumentQuery(username, null, register, type, locale);
    }

    public static GetCareerDocumentQuery of(UserId accountId, String register, DocumentType type, Locale locale) {
        return new GetCareerDocumentQuery(null, accountId, register, type, locale);
    }
}
