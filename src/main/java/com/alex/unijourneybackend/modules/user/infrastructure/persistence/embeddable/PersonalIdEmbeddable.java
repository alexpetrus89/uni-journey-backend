package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import com.alex.unijourneybackend.modules.user.domain.valueobject.ForeignDocument;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * For a foreign document {@code tax_code} holds a placeholder computed from it: one unique index covers every person, and the
 * previous version, which knows only that column, still loads the account. The underscore keeps it apart from a real tax code.
 */
@Embeddable
public record PersonalIdEmbeddable(

    @Column(name = "tax_code", nullable = false, length = TaxCode.LENGTH)  // unique: see UserUniqueConstraints
    String taxCode,

    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", length = 20)
    ForeignDocument.Kind documentKind,

    @Column(name = "document_country", length = 2)
    String documentCountry,

    @Column(name = "document_number", length = 20)
    String documentNumber

) {

    private static final String PLACEHOLDER = "EXT_";

    public static PersonalIdEmbeddable of(PersonalId id) {
        return switch (id) {
            case TaxCode taxCode -> new PersonalIdEmbeddable(taxCode.value(), null, null, null);
            case ForeignDocument document ->
                new PersonalIdEmbeddable(placeholder(document), document.kind(), document.country(), document.number());
        };
    }

    public PersonalId toDomain() {
        return documentKind == null ? new TaxCode(taxCode) : new ForeignDocument(documentKind, documentCountry, documentNumber);
    }

    private static String placeholder(ForeignDocument document) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(document.value().getBytes(StandardCharsets.UTF_8));
            return PLACEHOLDER + HexFormat.of().withUpperCase().formatHex(hash).substring(0, TaxCode.LENGTH - PLACEHOLDER.length());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every JVM has SHA-256
        }
    }
}
