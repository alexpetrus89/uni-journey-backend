package com.alex.unijourneybackend.modules.document.domain.enums;

import java.util.Arrays;
import java.util.Optional;

import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;

/**
 * The documents a student career can produce, with the career states each one is issued for.
 * The {@link #slug()} names the document in URLs, link relations and file names.
 */
public enum DocumentType {

    /** Printout of the booklet: every exam registered in the career, with grades and averages. */
    BOOKLET("booklet", true, true, true),

    /** Transcript of records: formal statement of the exams passed, CFU earned and averages. */
    TRANSCRIPT("transcript", true, true, true),

    /** Certificate of enrollment in the current academic year: only while the career is open. */
    ENROLLMENT_CERTIFICATE("enrollment-certificate", true, false, false),

    /** Degree certificate (with the exams): only once the degree has been awarded. */
    DEGREE_CERTIFICATE("degree-certificate", false, true, false);

    private final String slug;
    private final boolean forActive;
    private final boolean forGraduated;
    private final boolean forTransferred;

    DocumentType(String slug, boolean forActive, boolean forGraduated, boolean forTransferred) {
        this.slug = slug;
        this.forActive = forActive;
        this.forGraduated = forGraduated;
        this.forTransferred = forTransferred;
    }

    public String slug() { return slug; }

    /** True if the document can be issued for a career in this state. */
    public boolean isAvailableFor(CareerStatus status) {
        return switch (status) {
            case ACTIVE -> forActive;
            case GRADUATED -> forGraduated;
            case TRANSFERRED -> forTransferred;
        };
    }

    public static Optional<DocumentType> fromSlug(String slug) {
        return Arrays.stream(values()).filter(type -> type.slug.equals(slug)).findFirst();
    }
}
